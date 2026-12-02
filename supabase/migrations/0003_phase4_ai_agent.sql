-- =============================================================================
-- FAMILY FEAST — PHASE 4 MIGRATION: AI KITCHEN AGENT, CONVERSATIONS, DRAFTS & AUDIT
-- Track B (PostgreSQL / Supabase Web Reference)
-- Non-destructive additive migration preserving Phases 1–3 intact.
-- =============================================================================

BEGIN;

-- -----------------------------------------------------------------------------
-- 1. Optional Pantry Inventory Table (Read-Only Authorized Context for AI Tools)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.pantry_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    name TEXT NOT NULL CHECK (char_length(trim(name)) BETWEEN 1 AND 120),
    quantity NUMERIC(10, 2) CHECK (quantity IS NULL OR quantity >= 0),
    unit TEXT NOT NULL DEFAULT '' CHECK (char_length(unit) <= 24),
    category TEXT NOT NULL DEFAULT 'Pantry' CHECK (char_length(category) <= 48),
    expires_on DATE,
    updated_by UUID REFERENCES auth.users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_pantry_items_family ON public.pantry_items(family_id, lower(name));

-- -----------------------------------------------------------------------------
-- 2. AI Conversations (Strictly Scoped to User + Active Family Workspace)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.ai_conversations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    title TEXT NOT NULL DEFAULT 'Kitchen Chat' CHECK (char_length(title) BETWEEN 1 AND 120),
    context_summary TEXT NOT NULL DEFAULT '' CHECK (char_length(context_summary) <= 2000),
    active_draft_id UUID,
    message_count INTEGER NOT NULL DEFAULT 0 CHECK (message_count >= 0),
    provider TEXT NOT NULL DEFAULT 'openai' CHECK (char_length(provider) <= 40),
    model_name TEXT NOT NULL DEFAULT 'gpt-4o-mini' CHECK (char_length(model_name) <= 64),
    last_message_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_ai_conversations_family_user
    ON public.ai_conversations(family_id, user_id, last_message_at DESC);

-- -----------------------------------------------------------------------------
-- 3. AI Messages (Structured Turn Content + Extraction & Tool Metadata)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.ai_messages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id UUID NOT NULL REFERENCES public.ai_conversations(id) ON DELETE CASCADE,
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    role TEXT NOT NULL CHECK (role IN ('user', 'assistant', 'tool', 'system')),
    content TEXT NOT NULL CHECK (char_length(content) <= 12000),
    input_modality TEXT NOT NULL DEFAULT 'text' CHECK (input_modality IN ('text', 'voice', 'image', 'multimodal')),
    structured_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    extraction_metadata JSONB NOT NULL DEFAULT '{}'::jsonb,
    tool_calls JSONB NOT NULL DEFAULT '[]'::jsonb,
    prompt_tokens INTEGER NOT NULL DEFAULT 0 CHECK (prompt_tokens >= 0),
    completion_tokens INTEGER NOT NULL DEFAULT 0 CHECK (completion_tokens >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_ai_messages_conversation_time
    ON public.ai_messages(conversation_id, created_at ASC);
CREATE INDEX IF NOT EXISTS idx_ai_messages_family_user
    ON public.ai_messages(family_id, user_id);

-- -----------------------------------------------------------------------------
-- 4. AI Draft Recipes (Live Structured Drafts with Provenance & Manual Edit Locks)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.ai_draft_recipes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    conversation_id UUID REFERENCES public.ai_conversations(id) ON DELETE SET NULL,
    linked_recipe_id UUID REFERENCES public.recipes(id) ON DELETE SET NULL,
    status TEXT NOT NULL DEFAULT 'collecting'
        CHECK (status IN ('collecting', 'ready_for_review', 'saved_draft', 'published', 'discarded')),
    draft_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    field_provenance JSONB NOT NULL DEFAULT '{}'::jsonb,
    manually_edited_fields TEXT[] NOT NULL DEFAULT '{}',
    uncertain_fields TEXT[] NOT NULL DEFAULT '{}',
    missing_fields TEXT[] NOT NULL DEFAULT '{}',
    extracted_raw_text TEXT NOT NULL DEFAULT '' CHECK (char_length(extracted_raw_text) <= 8000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_ai_draft_recipes_family_user
    ON public.ai_draft_recipes(family_id, user_id, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_ai_draft_recipes_conversation
    ON public.ai_draft_recipes(conversation_id);

ALTER TABLE public.ai_conversations
    DROP CONSTRAINT IF EXISTS fk_ai_conversations_active_draft;
ALTER TABLE public.ai_conversations
    ADD CONSTRAINT fk_ai_conversations_active_draft
    FOREIGN KEY (active_draft_id) REFERENCES public.ai_draft_recipes(id) ON DELETE SET NULL;

-- -----------------------------------------------------------------------------
-- 5. AI Usage Logs (Append-Only Cost, Token & Latency Telemetry)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.ai_usage_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    conversation_id UUID REFERENCES public.ai_conversations(id) ON DELETE SET NULL,
    provider TEXT NOT NULL CHECK (char_length(provider) BETWEEN 1 AND 40),
    model_name TEXT NOT NULL CHECK (char_length(model_name) BETWEEN 1 AND 64),
    request_type TEXT NOT NULL CHECK (request_type IN ('chat', 'vision_ocr', 'voice_extract', 'tool_call', 'summarize')),
    prompt_tokens INTEGER NOT NULL DEFAULT 0 CHECK (prompt_tokens >= 0),
    completion_tokens INTEGER NOT NULL DEFAULT 0 CHECK (completion_tokens >= 0),
    total_tokens INTEGER NOT NULL DEFAULT 0 CHECK (total_tokens >= 0),
    estimated_cost_usd NUMERIC(10, 6) NOT NULL DEFAULT 0 CHECK (estimated_cost_usd >= 0),
    latency_ms INTEGER NOT NULL DEFAULT 0 CHECK (latency_ms >= 0),
    success BOOLEAN NOT NULL DEFAULT true,
    error_code TEXT NOT NULL DEFAULT '' CHECK (char_length(error_code) <= 80),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_ai_usage_logs_family_time
    ON public.ai_usage_logs(family_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ai_usage_logs_user_time
    ON public.ai_usage_logs(user_id, created_at DESC);

-- -----------------------------------------------------------------------------
-- 6. AI Action Logs (Append-Only Tool Execution & Human Approval Audit Trail)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.ai_action_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    conversation_id UUID REFERENCES public.ai_conversations(id) ON DELETE SET NULL,
    recipe_id UUID REFERENCES public.recipes(id) ON DELETE SET NULL,
    tool_name TEXT NOT NULL CHECK (char_length(tool_name) BETWEEN 1 AND 80),
    action_status TEXT NOT NULL CHECK (action_status IN ('executed', 'proposed', 'approved', 'rejected', 'denied', 'failed')),
    actor_role TEXT NOT NULL CHECK (actor_role IN ('owner', 'editor', 'viewer')),
    input_summary JSONB NOT NULL DEFAULT '{}'::jsonb,
    result_summary TEXT NOT NULL DEFAULT '' CHECK (char_length(result_summary) <= 500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_ai_action_logs_family_time
    ON public.ai_action_logs(family_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ai_action_logs_conversation
    ON public.ai_action_logs(conversation_id);

-- -----------------------------------------------------------------------------
-- 7. Immutable family_id Guard Triggers (Prevents Cross-Family Record Move)
-- -----------------------------------------------------------------------------
DROP TRIGGER IF EXISTS trg_ai_conversations_immutable_family ON public.ai_conversations;
CREATE TRIGGER trg_ai_conversations_immutable_family
    BEFORE UPDATE ON public.ai_conversations
    FOR EACH ROW EXECUTE FUNCTION public.prevent_family_id_change();

DROP TRIGGER IF EXISTS trg_ai_draft_recipes_immutable_family ON public.ai_draft_recipes;
CREATE TRIGGER trg_ai_draft_recipes_immutable_family
    BEFORE UPDATE ON public.ai_draft_recipes
    FOR EACH ROW EXECUTE FUNCTION public.prevent_family_id_change();

-- -----------------------------------------------------------------------------
-- 8. Row Level Security (FORCE RLS — Strict User + Family Workspace Isolation)
-- -----------------------------------------------------------------------------
ALTER TABLE public.pantry_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.pantry_items FORCE ROW LEVEL SECURITY;

ALTER TABLE public.ai_conversations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.ai_conversations FORCE ROW LEVEL SECURITY;

ALTER TABLE public.ai_messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.ai_messages FORCE ROW LEVEL SECURITY;

ALTER TABLE public.ai_draft_recipes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.ai_draft_recipes FORCE ROW LEVEL SECURITY;

ALTER TABLE public.ai_usage_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.ai_usage_logs FORCE ROW LEVEL SECURITY;

ALTER TABLE public.ai_action_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.ai_action_logs FORCE ROW LEVEL SECURITY;

-- Pantry items: family members read; owner/editor write
CREATE POLICY pantry_items_member_read ON public.pantry_items
    FOR SELECT USING (public.is_family_member(family_id));
CREATE POLICY pantry_items_editor_write ON public.pantry_items
    FOR ALL USING (public.is_family_editor_or_owner(family_id))
    WITH CHECK (public.is_family_editor_or_owner(family_id));

-- AI Conversations: strictly private to owning user inside an active family membership
CREATE POLICY ai_conversations_self_family_select ON public.ai_conversations
    FOR SELECT USING (user_id = auth.uid() AND public.is_family_member(family_id));
CREATE POLICY ai_conversations_self_family_insert ON public.ai_conversations
    FOR INSERT WITH CHECK (user_id = auth.uid() AND public.is_family_member(family_id));
CREATE POLICY ai_conversations_self_family_update ON public.ai_conversations
    FOR UPDATE USING (user_id = auth.uid() AND public.is_family_member(family_id))
    WITH CHECK (user_id = auth.uid() AND public.is_family_member(family_id));
CREATE POLICY ai_conversations_self_family_delete ON public.ai_conversations
    FOR DELETE USING (user_id = auth.uid() AND public.is_family_member(family_id));

-- AI Messages: strictly private to owning user within family membership; append-only + delete via cascade
CREATE POLICY ai_messages_self_family_select ON public.ai_messages
    FOR SELECT USING (user_id = auth.uid() AND public.is_family_member(family_id));
CREATE POLICY ai_messages_self_family_insert ON public.ai_messages
    FOR INSERT WITH CHECK (
        user_id = auth.uid()
        AND public.is_family_member(family_id)
        AND EXISTS (
            SELECT 1 FROM public.ai_conversations c
            WHERE c.id = conversation_id AND c.family_id = family_id AND c.user_id = auth.uid()
        )
    );
CREATE POLICY ai_messages_self_family_delete ON public.ai_messages
    FOR DELETE USING (user_id = auth.uid() AND public.is_family_member(family_id));

-- AI Draft Recipes: user-owned drafts in family workspace; creation/updates require editor+
CREATE POLICY ai_draft_recipes_self_family_select ON public.ai_draft_recipes
    FOR SELECT USING (user_id = auth.uid() AND public.is_family_member(family_id));
CREATE POLICY ai_draft_recipes_editor_insert ON public.ai_draft_recipes
    FOR INSERT WITH CHECK (user_id = auth.uid() AND public.is_family_editor_or_owner(family_id));
CREATE POLICY ai_draft_recipes_editor_update ON public.ai_draft_recipes
    FOR UPDATE USING (user_id = auth.uid() AND public.is_family_editor_or_owner(family_id))
    WITH CHECK (user_id = auth.uid() AND public.is_family_editor_or_owner(family_id));
CREATE POLICY ai_draft_recipes_self_delete ON public.ai_draft_recipes
    FOR DELETE USING (user_id = auth.uid() AND public.is_family_member(family_id));

-- AI Usage Logs: append-only; readable by actor or family owner
CREATE POLICY ai_usage_logs_read ON public.ai_usage_logs
    FOR SELECT USING (
        public.is_family_member(family_id)
        AND (user_id = auth.uid() OR public.is_family_owner(family_id))
    );
CREATE POLICY ai_usage_logs_insert ON public.ai_usage_logs
    FOR INSERT WITH CHECK (user_id = auth.uid() AND public.is_family_member(family_id));

-- AI Action Logs: append-only; readable by actor or family owner
CREATE POLICY ai_action_logs_read ON public.ai_action_logs
    FOR SELECT USING (
        public.is_family_member(family_id)
        AND (user_id = auth.uid() OR public.is_family_owner(family_id))
    );
CREATE POLICY ai_action_logs_insert ON public.ai_action_logs
    FOR INSERT WITH CHECK (user_id = auth.uid() AND public.is_family_member(family_id));

COMMIT;
