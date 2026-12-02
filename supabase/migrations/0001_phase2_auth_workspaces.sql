-- =============================================================================
-- FAMILY FEAST — PHASE 2 POSTGRESQL / SUPABASE MIGRATION (WEB REFERENCE TRACK)
-- Tables: profiles, families, family_members, family_invitations, user_preferences
-- Security: Strict PostgreSQL Row Level Security (RLS), single-use hashed invites,
--           anti-privilege-escalation checks, and multi-family data isolation.
-- =============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- -----------------------------------------------------------------------------
-- 1. PROFILES
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.profiles (
  id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
  email TEXT NOT NULL UNIQUE,
  display_name TEXT NOT NULL CHECK (char_length(display_name) BETWEEN 1 AND 80),
  avatar_url TEXT CHECK (avatar_url IS NULL OR char_length(avatar_url) <= 500),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- -----------------------------------------------------------------------------
-- 2. FAMILIES (MULTI-FAMILY WORKSPACES)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.families (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  name TEXT NOT NULL CHECK (char_length(name) BETWEEN 2 AND 60),
  description TEXT NOT NULL DEFAULT '' CHECK (char_length(description) <= 240),
  avatar_emoji TEXT NOT NULL DEFAULT '🍲' CHECK (char_length(avatar_emoji) BETWEEN 1 AND 16),
  accent_color TEXT NOT NULL DEFAULT '#8B5CF6' CHECK (char_length(accent_color) BETWEEN 4 AND 16),
  owner_id UUID NOT NULL REFERENCES public.profiles(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_families_owner_id ON public.families(owner_id);

-- -----------------------------------------------------------------------------
-- 3. FAMILY MEMBERS (AUTHORITATIVE MULTI-FAMILY RBAC)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.family_members (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
  user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  role TEXT NOT NULL CHECK (role IN ('owner', 'editor', 'viewer')),
  joined_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (family_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_family_members_user_id ON public.family_members(user_id);
CREATE INDEX IF NOT EXISTS idx_family_members_family_role ON public.family_members(family_id, role);

-- -----------------------------------------------------------------------------
-- 4. FAMILY INVITATIONS (SINGLE-USE, EXPIRING, SHA-256 HASHED)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.family_invitations (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
  invited_by UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  invitee_email TEXT NOT NULL DEFAULT '',
  role TEXT NOT NULL CHECK (role IN ('editor', 'viewer')),
  token_hash TEXT NOT NULL UNIQUE CHECK (char_length(token_hash) = 64),
  status TEXT NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'accepted', 'rejected', 'revoked')),
  accepted_by UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
  expires_at TIMESTAMPTZ NOT NULL CHECK (expires_at > created_at),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_family_invitations_family_status
  ON public.family_invitations(family_id, status, expires_at);
CREATE INDEX IF NOT EXISTS idx_family_invitations_email
  ON public.family_invitations(lower(invitee_email))
  WHERE status = 'pending';

-- -----------------------------------------------------------------------------
-- 5. USER PREFERENCES (ACTIVE WORKSPACE + PERSONALIZATION)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.user_preferences (
  user_id UUID PRIMARY KEY REFERENCES public.profiles(id) ON DELETE CASCADE,
  active_family_id UUID REFERENCES public.families(id) ON DELETE SET NULL,
  unit_system TEXT NOT NULL DEFAULT 'metric' CHECK (unit_system IN ('metric', 'imperial')),
  theme_mode TEXT NOT NULL DEFAULT 'dark' CHECK (theme_mode IN ('dark', 'light', 'system')),
  dietary_tags TEXT[] NOT NULL DEFAULT '{}' CHECK (coalesce(array_length(dietary_tags, 1), 0) <= 15),
  allergens TEXT[] NOT NULL DEFAULT '{}' CHECK (coalesce(array_length(allergens, 1), 0) <= 15),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- -----------------------------------------------------------------------------
-- 6. SECURITY DEFINER AUTHORIZATION HELPERS
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.is_family_member(target_family_id UUID)
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
  SELECT EXISTS (
    SELECT 1
    FROM public.family_members fm
    WHERE fm.family_id = target_family_id
      AND fm.user_id = auth.uid()
  );
$$;

CREATE OR REPLACE FUNCTION public.has_family_role(target_family_id UUID, allowed_roles TEXT[])
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
  SELECT EXISTS (
    SELECT 1
    FROM public.family_members fm
    WHERE fm.family_id = target_family_id
      AND fm.user_id = auth.uid()
      AND fm.role = ANY(allowed_roles)
  );
$$;

-- -----------------------------------------------------------------------------
-- 7. ATOMIC INVITATION ACCEPTANCE RPC (PREVENTS PRIVILEGE ESCALATION)
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.accept_family_invitation(raw_token TEXT)
RETURNS UUID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_uid UUID := auth.uid();
  v_email TEXT;
  v_hash TEXT;
  v_inv RECORD;
BEGIN
  IF v_uid IS NULL THEN
    RAISE EXCEPTION 'Authentication required';
  END IF;

  SELECT email INTO v_email FROM public.profiles WHERE id = v_uid;
  v_hash := encode(digest(trim(raw_token), 'sha256'), 'hex');

  SELECT * INTO v_inv
  FROM public.family_invitations
  WHERE token_hash = v_hash
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'Invalid invitation token';
  END IF;
  IF v_inv.status <> 'pending' THEN
    RAISE EXCEPTION 'Invitation is no longer active';
  END IF;
  IF v_inv.expires_at <= now() THEN
    RAISE EXCEPTION 'Invitation has expired';
  END IF;
  IF v_inv.invitee_email <> '' AND lower(v_inv.invitee_email) <> lower(coalesce(v_email, '')) THEN
    RAISE EXCEPTION 'Invitation is addressed to a different email';
  END IF;

  UPDATE public.family_invitations
  SET status = 'accepted', accepted_by = v_uid, updated_at = now()
  WHERE id = v_inv.id;

  INSERT INTO public.family_members (family_id, user_id, role)
  VALUES (v_inv.family_id, v_uid, v_inv.role)
  ON CONFLICT (family_id, user_id) DO NOTHING;

  UPDATE public.user_preferences
  SET active_family_id = v_inv.family_id, updated_at = now()
  WHERE user_id = v_uid;

  RETURN v_inv.family_id;
END;
$$;

-- -----------------------------------------------------------------------------
-- 8. STRICT ROW LEVEL SECURITY (RLS) POLICIES
-- -----------------------------------------------------------------------------
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.profiles FORCE ROW LEVEL SECURITY;

ALTER TABLE public.families ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.families FORCE ROW LEVEL SECURITY;

ALTER TABLE public.family_members ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.family_members FORCE ROW LEVEL SECURITY;

ALTER TABLE public.family_invitations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.family_invitations FORCE ROW LEVEL SECURITY;

ALTER TABLE public.user_preferences ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_preferences FORCE ROW LEVEL SECURITY;

-- Profiles: own profile + co-members inside shared families
CREATE POLICY "profiles_select_self_or_shared_family" ON public.profiles
  FOR SELECT USING (
    id = auth.uid()
    OR EXISTS (
      SELECT 1 FROM public.family_members fm1
      JOIN public.family_members fm2 ON fm1.family_id = fm2.family_id
      WHERE fm1.user_id = auth.uid() AND fm2.user_id = profiles.id
    )
  );

CREATE POLICY "profiles_insert_self" ON public.profiles
  FOR INSERT WITH CHECK (id = auth.uid());

CREATE POLICY "profiles_update_self" ON public.profiles
  FOR UPDATE USING (id = auth.uid()) WITH CHECK (id = auth.uid());

-- Families: members read; owners edit/delete; authenticated creates own
CREATE POLICY "families_select_members" ON public.families
  FOR SELECT USING (public.is_family_member(id));

CREATE POLICY "families_insert_owner" ON public.families
  FOR INSERT WITH CHECK (owner_id = auth.uid());

CREATE POLICY "families_update_owner" ON public.families
  FOR UPDATE USING (public.has_family_role(id, ARRAY['owner']))
  WITH CHECK (public.has_family_role(id, ARRAY['owner']));

CREATE POLICY "families_delete_owner" ON public.families
  FOR DELETE USING (public.has_family_role(id, ARRAY['owner']));

-- Family Members: members read; owners manage roles/removal; non-owners may leave
CREATE POLICY "family_members_select_members" ON public.family_members
  FOR SELECT USING (public.is_family_member(family_id));

CREATE POLICY "family_members_insert_creator_owner" ON public.family_members
  FOR INSERT WITH CHECK (
    user_id = auth.uid()
    AND role = 'owner'
    AND EXISTS (
      SELECT 1 FROM public.families f
      WHERE f.id = family_id AND f.owner_id = auth.uid()
    )
  );

CREATE POLICY "family_members_update_owner_only" ON public.family_members
  FOR UPDATE USING (public.has_family_role(family_id, ARRAY['owner']))
  WITH CHECK (public.has_family_role(family_id, ARRAY['owner']));

CREATE POLICY "family_members_delete_owner_or_self_non_owner" ON public.family_members
  FOR DELETE USING (
    (public.has_family_role(family_id, ARRAY['owner']) AND user_id <> auth.uid())
    OR (user_id = auth.uid() AND role <> 'owner')
  );

-- Family Invitations: owners manage; verified invitees view/reject own pending invites
CREATE POLICY "invitations_select_owner_or_invitee" ON public.family_invitations
  FOR SELECT USING (
    public.has_family_role(family_id, ARRAY['owner'])
    OR (
      invitee_email <> ''
      AND lower(invitee_email) = lower(coalesce((auth.jwt() ->> 'email'), ''))
    )
  );

CREATE POLICY "invitations_insert_owner" ON public.family_invitations
  FOR INSERT WITH CHECK (
    invited_by = auth.uid()
    AND role IN ('editor', 'viewer')
    AND status = 'pending'
    AND public.has_family_role(family_id, ARRAY['owner'])
  );

CREATE POLICY "invitations_update_owner_revoke_or_invitee_reject" ON public.family_invitations
  FOR UPDATE USING (
    status = 'pending'
    AND (
      public.has_family_role(family_id, ARRAY['owner'])
      OR (invitee_email <> '' AND lower(invitee_email) = lower(coalesce((auth.jwt() ->> 'email'), '')))
    )
  )
  WITH CHECK (status IN ('revoked', 'rejected'));

-- User Preferences: strictly self-scoped; active_family_id must be a family the user belongs to
CREATE POLICY "user_preferences_all_self" ON public.user_preferences
  FOR ALL USING (user_id = auth.uid())
  WITH CHECK (
    user_id = auth.uid()
    AND (active_family_id IS NULL OR public.is_family_member(active_family_id))
  );
