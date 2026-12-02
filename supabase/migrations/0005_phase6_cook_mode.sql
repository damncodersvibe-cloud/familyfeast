-- =============================================================================
-- FAMILY FEAST — PHASE 6: INTERACTIVE COOKING EXPERIENCE & SMART COOK MODE
-- Reference PostgreSQL / Supabase Migration (Non-Destructive)
-- NOTE: Do NOT deploy to production without explicit authorization.
-- =============================================================================

-- 1. Cooking Sessions (references existing recipes without duplicating recipe records)
CREATE TABLE IF NOT EXISTS public.cooking_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    recipe_id UUID NOT NULL REFERENCES public.recipes(id) ON DELETE RESTRICT,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    chef_name TEXT NOT NULL DEFAULT 'Family Chef' CHECK (char_length(chef_name) BETWEEN 1 AND 100),
    recipe_title_snapshot TEXT NOT NULL CHECK (char_length(recipe_title_snapshot) BETWEEN 1 AND 140),
    recipe_version_snapshot INTEGER NOT NULL DEFAULT 1 CHECK (recipe_version_snapshot >= 1),
    status TEXT NOT NULL DEFAULT 'preparing'
        CHECK (status IN ('preparing', 'cooking', 'paused', 'completed', 'abandoned')),
    base_servings NUMERIC(6,2) NOT NULL DEFAULT 4.0 CHECK (base_servings > 0 AND base_servings <= 100),
    adjusted_servings NUMERIC(6,2) NOT NULL DEFAULT 4.0 CHECK (adjusted_servings > 0 AND adjusted_servings <= 100),
    total_steps INTEGER NOT NULL DEFAULT 0 CHECK (total_steps >= 0 AND total_steps <= 200),
    completed_steps_count INTEGER NOT NULL DEFAULT 0 CHECK (completed_steps_count >= 0 AND completed_steps_count <= 200),
    started_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    paused_at TIMESTAMPTZ NULL,
    accumulated_pause_ms BIGINT NOT NULL DEFAULT 0 CHECK (accumulated_pause_ms >= 0),
    completed_at TIMESTAMPTZ NULL,
    notes_summary TEXT NOT NULL DEFAULT '' CHECK (char_length(notes_summary) <= 2000),
    revision BIGINT NOT NULL DEFAULT 1 CHECK (revision >= 1),
    device_id TEXT NOT NULL DEFAULT '' CHECK (char_length(device_id) <= 128),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_cooking_sessions_family_updated
    ON public.cooking_sessions (family_id, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_cooking_sessions_user_status
    ON public.cooking_sessions (family_id, user_id, status);
CREATE INDEX IF NOT EXISTS idx_cooking_sessions_recipe
    ON public.cooking_sessions (family_id, recipe_id);

-- 2. Cooking Session Progress (step position, completed/skipped steps, ingredient prep state)
CREATE TABLE IF NOT EXISTS public.cooking_session_progress (
    session_id UUID PRIMARY KEY REFERENCES public.cooking_sessions(id) ON DELETE CASCADE,
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    current_step_index INTEGER NOT NULL DEFAULT 0 CHECK (current_step_index >= 0 AND current_step_index <= 200),
    completed_step_indices INTEGER[] NOT NULL DEFAULT '{}',
    skipped_step_indices INTEGER[] NOT NULL DEFAULT '{}',
    prepared_ingredient_ids TEXT[] NOT NULL DEFAULT '{}',
    unavailable_ingredient_ids TEXT[] NOT NULL DEFAULT '{}',
    ingredient_overrides JSONB NOT NULL DEFAULT '{}'::jsonb,
    revision BIGINT NOT NULL DEFAULT 1 CHECK (revision >= 1),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_cooking_progress_family_user
    ON public.cooking_session_progress (family_id, user_id);

-- 3. Cooking Timers (timestamp-based rather than continuous background DB ticks)
CREATE TABLE IF NOT EXISTS public.cooking_timers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id UUID NOT NULL REFERENCES public.cooking_sessions(id) ON DELETE CASCADE,
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    label TEXT NOT NULL CHECK (char_length(label) BETWEEN 1 AND 120),
    step_number INTEGER NULL CHECK (step_number IS NULL OR step_number >= 1),
    duration_seconds INTEGER NOT NULL CHECK (duration_seconds > 0 AND duration_seconds <= 86400),
    remaining_seconds_at_pause INTEGER NOT NULL DEFAULT 0 CHECK (remaining_seconds_at_pause >= 0 AND remaining_seconds_at_pause <= 86400),
    started_at TIMESTAMPTZ NULL,
    target_end_at TIMESTAMPTZ NULL,
    status TEXT NOT NULL DEFAULT 'paused'
        CHECK (status IN ('running', 'paused', 'completed', 'cancelled')),
    sound_enabled BOOLEAN NOT NULL DEFAULT true,
    notified_at TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_cooking_timers_session
    ON public.cooking_timers (session_id, status);

-- 4. Cooking Session Notes (step observations & post-cook reflections)
CREATE TABLE IF NOT EXISTS public.cooking_session_notes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id UUID NOT NULL REFERENCES public.cooking_sessions(id) ON DELETE CASCADE,
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    recipe_id UUID NOT NULL REFERENCES public.recipes(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    author_name TEXT NOT NULL DEFAULT 'Family Chef' CHECK (char_length(author_name) BETWEEN 1 AND 100),
    step_number INTEGER NULL CHECK (step_number IS NULL OR step_number >= 1),
    note_text TEXT NOT NULL CHECK (char_length(note_text) BETWEEN 1 AND 1000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_cooking_notes_session
    ON public.cooking_session_notes (session_id, created_at DESC);

-- 5. Anti-stale-overwrite guard trigger on cooking_sessions & cooking_session_progress
CREATE OR REPLACE FUNCTION public.guard_cooking_session_revision()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF NEW.revision < OLD.revision THEN
        RAISE EXCEPTION 'Stale cooking session update rejected (incoming revision % < current revision %)', NEW.revision, OLD.revision;
    END IF;
    NEW.updated_at := now();
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_guard_cooking_sessions_revision ON public.cooking_sessions;
CREATE TRIGGER trg_guard_cooking_sessions_revision
    BEFORE UPDATE ON public.cooking_sessions
    FOR EACH ROW EXECUTE FUNCTION public.guard_cooking_session_revision();

DROP TRIGGER IF EXISTS trg_guard_cooking_progress_revision ON public.cooking_session_progress;
CREATE TRIGGER trg_guard_cooking_progress_revision
    BEFORE UPDATE ON public.cooking_session_progress
    FOR EACH ROW EXECUTE FUNCTION public.guard_cooking_session_revision();

-- 6. Strict Family-Scoped & User-Owned Row-Level Security (RLS)
ALTER TABLE public.cooking_sessions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.cooking_sessions FORCE ROW LEVEL SECURITY;

ALTER TABLE public.cooking_session_progress ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.cooking_session_progress FORCE ROW LEVEL SECURITY;

ALTER TABLE public.cooking_timers ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.cooking_timers FORCE ROW LEVEL SECURITY;

ALTER TABLE public.cooking_session_notes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.cooking_session_notes FORCE ROW LEVEL SECURITY;

-- Family members can read family cooking history; each member manages their own active sessions
CREATE POLICY cooking_sessions_member_select ON public.cooking_sessions
    FOR SELECT USING (public.is_family_member(family_id));

CREATE POLICY cooking_sessions_self_insert ON public.cooking_sessions
    FOR INSERT WITH CHECK (
        public.is_family_member(family_id)
        AND user_id = auth.uid()
    );

CREATE POLICY cooking_sessions_self_update ON public.cooking_sessions
    FOR UPDATE USING (
        public.is_family_member(family_id)
        AND user_id = auth.uid()
    ) WITH CHECK (
        public.is_family_member(family_id)
        AND user_id = auth.uid()
    );

CREATE POLICY cooking_sessions_self_or_owner_delete ON public.cooking_sessions
    FOR DELETE USING (
        public.is_family_member(family_id)
        AND (user_id = auth.uid() OR public.is_family_owner(family_id))
    );

CREATE POLICY cooking_progress_member_select ON public.cooking_session_progress
    FOR SELECT USING (public.is_family_member(family_id));

CREATE POLICY cooking_progress_self_write ON public.cooking_session_progress
    FOR ALL USING (
        public.is_family_member(family_id)
        AND user_id = auth.uid()
    ) WITH CHECK (
        public.is_family_member(family_id)
        AND user_id = auth.uid()
    );

CREATE POLICY cooking_timers_member_select ON public.cooking_timers
    FOR SELECT USING (public.is_family_member(family_id));

CREATE POLICY cooking_timers_self_write ON public.cooking_timers
    FOR ALL USING (
        public.is_family_member(family_id)
        AND user_id = auth.uid()
    ) WITH CHECK (
        public.is_family_member(family_id)
        AND user_id = auth.uid()
    );

CREATE POLICY cooking_notes_member_select ON public.cooking_session_notes
    FOR SELECT USING (public.is_family_member(family_id));

CREATE POLICY cooking_notes_self_insert ON public.cooking_session_notes
    FOR INSERT WITH CHECK (
        public.is_family_member(family_id)
        AND user_id = auth.uid()
    );

CREATE POLICY cooking_notes_self_delete ON public.cooking_session_notes
    FOR DELETE USING (
        public.is_family_member(family_id)
        AND (user_id = auth.uid() OR public.is_family_owner(family_id))
    );
