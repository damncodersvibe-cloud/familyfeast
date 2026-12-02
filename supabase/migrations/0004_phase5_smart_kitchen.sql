-- =============================================================================
-- FAMILY FEAST — PHASE 5: SMART KITCHEN MANAGEMENT SYSTEM
-- PostgreSQL / Supabase Web Reference Migration (0004_phase5_smart_kitchen.sql)
-- =============================================================================
-- Strict family-workspace isolation via FORCE ROW LEVEL SECURITY,
-- role-based authorization (owner / editor / viewer), non-negative inventory
-- guards with explicit owner admin-override auditability, and idempotent
-- domain automation events.
-- =============================================================================

-- 1. EXTEND PANTRY ITEMS (Backward-compatible with Phase 4)
ALTER TABLE IF EXISTS public.pantry_items
    ADD COLUMN IF NOT EXISTS purchase_date TIMESTAMPTZ NULL,
    ADD COLUMN IF NOT EXISTS expiry_date TIMESTAMPTZ NULL,
    ADD COLUMN IF NOT EXISTS storage_location TEXT NOT NULL DEFAULT 'Pantry'
        CHECK (char_length(storage_location) <= 60),
    ADD COLUMN IF NOT EXISTS estimated_cost NUMERIC(12, 2) NULL
        CHECK (estimated_cost IS NULL OR estimated_cost >= 0),
    ADD COLUMN IF NOT EXISTS currency TEXT NOT NULL DEFAULT 'INR'
        CHECK (currency IN ('INR', 'USD', 'EUR', 'GBP')),
    ADD COLUMN IF NOT EXISTS min_stock_threshold NUMERIC(12, 3) NULL
        CHECK (min_stock_threshold IS NULL OR min_stock_threshold >= 0),
    ADD COLUMN IF NOT EXISTS notes TEXT NOT NULL DEFAULT ''
        CHECK (char_length(notes) <= 500),
    ADD COLUMN IF NOT EXISTS admin_negative_override BOOLEAN NOT NULL DEFAULT FALSE;

-- Prevent accidental negative stock unless an explicit owner admin correction is flagged
ALTER TABLE IF EXISTS public.pantry_items
    DROP CONSTRAINT IF EXISTS pantry_items_non_negative_qty_chk;
ALTER TABLE IF EXISTS public.pantry_items
    ADD CONSTRAINT pantry_items_non_negative_qty_chk
    CHECK (quantity IS NULL OR quantity >= 0 OR admin_negative_override = TRUE);

CREATE INDEX IF NOT EXISTS idx_pantry_items_family_expiry
    ON public.pantry_items (family_id, expiry_date NULLS LAST);

-- 2. IMMUTABLE PANTRY TRANSACTIONS (AUDIT LEDGER)
CREATE TABLE IF NOT EXISTS public.pantry_transactions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    pantry_item_id UUID NOT NULL REFERENCES public.pantry_items(id) ON DELETE CASCADE,
    item_name TEXT NOT NULL CHECK (char_length(item_name) BETWEEN 1 AND 120),
    transaction_type TEXT NOT NULL CHECK (
        transaction_type IN ('purchase', 'consumption', 'adjustment', 'spoilage', 'admin_correction')
    ),
    delta_quantity NUMERIC(12, 3) NOT NULL,
    previous_quantity NUMERIC(12, 3) NULL,
    resulting_quantity NUMERIC(12, 3) NULL,
    unit TEXT NOT NULL DEFAULT '' CHECK (char_length(unit) <= 24),
    estimated_cost NUMERIC(12, 2) NULL CHECK (estimated_cost IS NULL OR estimated_cost >= 0),
    currency TEXT NOT NULL DEFAULT 'INR' CHECK (currency IN ('INR', 'USD', 'EUR', 'GBP')),
    reason TEXT NOT NULL DEFAULT '' CHECK (char_length(reason) <= 300),
    is_admin_correction BOOLEAN NOT NULL DEFAULT FALSE,
    actor_uid UUID NOT NULL REFERENCES auth.users(id) ON DELETE RESTRICT,
    actor_name TEXT NOT NULL DEFAULT '' CHECK (char_length(actor_name) <= 100),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_pantry_tx_family_item_created
    ON public.pantry_transactions (family_id, pantry_item_id, created_at DESC);

-- 3. MEAL PLANS & SCHEDULED MEAL PLAN ITEMS
CREATE TABLE IF NOT EXISTS public.meal_plans (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    title TEXT NOT NULL CHECK (char_length(title) BETWEEN 1 AND 120),
    start_date DATE NOT NULL,
    end_date DATE NOT NULL CHECK (end_date >= start_date),
    notes TEXT NOT NULL DEFAULT '' CHECK (char_length(notes) <= 1000),
    currency TEXT NOT NULL DEFAULT 'INR' CHECK (currency IN ('INR', 'USD', 'EUR', 'GBP')),
    budget_limit NUMERIC(12, 2) NULL CHECK (budget_limit IS NULL OR budget_limit >= 0),
    created_by_uid UUID NOT NULL REFERENCES auth.users(id) ON DELETE RESTRICT,
    updated_by_uid UUID NOT NULL REFERENCES auth.users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.meal_plan_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    plan_id UUID NULL REFERENCES public.meal_plans(id) ON DELETE SET NULL,
    scheduled_date DATE NOT NULL,
    meal_category TEXT NOT NULL CHECK (char_length(meal_category) BETWEEN 1 AND 48),
    sort_order INTEGER NOT NULL DEFAULT 0 CHECK (sort_order >= 0),
    recipe_id UUID NULL REFERENCES public.recipes(id) ON DELETE SET NULL,
    recipe_title TEXT NOT NULL DEFAULT '' CHECK (char_length(recipe_title) <= 140),
    custom_title TEXT NOT NULL DEFAULT '' CHECK (char_length(custom_title) <= 140),
    servings NUMERIC(6, 2) NOT NULL DEFAULT 4 CHECK (servings > 0 AND servings <= 100),
    notes TEXT NOT NULL DEFAULT '' CHECK (char_length(notes) <= 500),
    status TEXT NOT NULL DEFAULT 'planned' CHECK (status IN ('planned', 'cooked', 'skipped')),
    source_type TEXT NOT NULL DEFAULT 'manual' CHECK (source_type IN ('manual', 'saved_recipe', 'ai_approved')),
    created_by_uid UUID NOT NULL REFERENCES auth.users(id) ON DELETE RESTRICT,
    updated_by_uid UUID NOT NULL REFERENCES auth.users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT meal_plan_item_title_present_chk CHECK (
        char_length(trim(recipe_title)) > 0 OR char_length(trim(custom_title)) > 0
    )
);

CREATE INDEX IF NOT EXISTS idx_meal_plan_items_family_date
    ON public.meal_plan_items (family_id, scheduled_date, sort_order);

-- 4. MULTI-LIST SHOPPING SYSTEM, ASSIGNMENTS & HISTORY
CREATE TABLE IF NOT EXISTS public.shopping_lists (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    title TEXT NOT NULL CHECK (char_length(title) BETWEEN 1 AND 120),
    source_type TEXT NOT NULL DEFAULT 'manual'
        CHECK (source_type IN ('manual', 'meal_plan', 'recipe', 'ai_proposal')),
    linked_plan_id UUID NULL REFERENCES public.meal_plans(id) ON DELETE SET NULL,
    status TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'completed', 'archived')),
    currency TEXT NOT NULL DEFAULT 'INR' CHECK (currency IN ('INR', 'USD', 'EUR', 'GBP')),
    budget_limit NUMERIC(12, 2) NULL CHECK (budget_limit IS NULL OR budget_limit >= 0),
    estimated_total NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (estimated_total >= 0),
    notes TEXT NOT NULL DEFAULT '' CHECK (char_length(notes) <= 500),
    created_by_uid UUID NOT NULL REFERENCES auth.users(id) ON DELETE RESTRICT,
    updated_by_uid UUID NOT NULL REFERENCES auth.users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.shopping_list_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    list_id UUID NOT NULL REFERENCES public.shopping_lists(id) ON DELETE CASCADE,
    name TEXT NOT NULL CHECK (char_length(name) BETWEEN 1 AND 120),
    normalized_name TEXT NOT NULL CHECK (char_length(normalized_name) BETWEEN 1 AND 120),
    quantity NUMERIC(12, 3) NULL CHECK (quantity IS NULL OR quantity >= 0),
    unit TEXT NOT NULL DEFAULT '' CHECK (char_length(unit) <= 24),
    category TEXT NOT NULL DEFAULT 'Pantry' CHECK (char_length(category) <= 48),
    is_optional BOOLEAN NOT NULL DEFAULT FALSE,
    incompatible_unit_warning BOOLEAN NOT NULL DEFAULT FALSE,
    pantry_available_qty NUMERIC(12, 3) NULL CHECK (pantry_available_qty IS NULL OR pantry_available_qty >= 0),
    pantry_available_unit TEXT NOT NULL DEFAULT '' CHECK (char_length(pantry_available_unit) <= 24),
    deducted_from_pantry BOOLEAN NOT NULL DEFAULT FALSE,
    source_recipe_ids TEXT[] NOT NULL DEFAULT '{}',
    source_recipe_titles TEXT[] NOT NULL DEFAULT '{}',
    estimated_cost NUMERIC(12, 2) NULL CHECK (estimated_cost IS NULL OR estimated_cost >= 0),
    currency TEXT NOT NULL DEFAULT 'INR' CHECK (currency IN ('INR', 'USD', 'EUR', 'GBP')),
    assigned_to_uid UUID NULL REFERENCES auth.users(id) ON DELETE SET NULL,
    assigned_to_name TEXT NOT NULL DEFAULT '' CHECK (char_length(assigned_to_name) <= 100),
    purchased BOOLEAN NOT NULL DEFAULT FALSE,
    purchased_by_uid UUID NULL REFERENCES auth.users(id) ON DELETE SET NULL,
    notes TEXT NOT NULL DEFAULT '' CHECK (char_length(notes) <= 300),
    created_by_uid UUID NOT NULL REFERENCES auth.users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_shopping_list_items_list
    ON public.shopping_list_items (family_id, list_id, purchased, category);

CREATE TABLE IF NOT EXISTS public.shopping_assignments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    list_id UUID NOT NULL REFERENCES public.shopping_lists(id) ON DELETE CASCADE,
    item_id UUID NULL REFERENCES public.shopping_list_items(id) ON DELETE CASCADE,
    assigned_to_uid UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    assigned_by_uid UUID NOT NULL REFERENCES auth.users(id) ON DELETE RESTRICT,
    status TEXT NOT NULL DEFAULT 'assigned' CHECK (status IN ('assigned', 'in_progress', 'completed')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.shopping_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    list_id UUID NULL REFERENCES public.shopping_lists(id) ON DELETE SET NULL,
    list_title TEXT NOT NULL CHECK (char_length(list_title) BETWEEN 1 AND 120),
    purchased_item_count INTEGER NOT NULL CHECK (purchased_item_count >= 0),
    total_estimated_cost NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (total_estimated_cost >= 0),
    currency TEXT NOT NULL DEFAULT 'INR' CHECK (currency IN ('INR', 'USD', 'EUR', 'GBP')),
    actor_uid UUID NOT NULL REFERENCES auth.users(id) ON DELETE RESTRICT,
    actor_name TEXT NOT NULL DEFAULT '' CHECK (char_length(actor_name) <= 100),
    summary TEXT NOT NULL DEFAULT '' CHECK (char_length(summary) <= 500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 5. LEFTOVER MANAGEMENT
CREATE TABLE IF NOT EXISTS public.leftover_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    dish_name TEXT NOT NULL CHECK (char_length(dish_name) BETWEEN 1 AND 140),
    source_recipe_id UUID NULL REFERENCES public.recipes(id) ON DELETE SET NULL,
    quantity_text TEXT NOT NULL DEFAULT '' CHECK (char_length(quantity_text) <= 80),
    servings_remaining NUMERIC(6, 2) NOT NULL DEFAULT 2 CHECK (servings_remaining >= 0 AND servings_remaining <= 100),
    prepared_date TIMESTAMPTZ NOT NULL DEFAULT now(),
    storage_method TEXT NOT NULL DEFAULT 'Refrigerator'
        CHECK (storage_method IN ('Refrigerator', 'Freezer', 'Countertop', 'Other')),
    use_by_date TIMESTAMPTZ NULL,
    notes TEXT NOT NULL DEFAULT '' CHECK (char_length(notes) <= 500),
    status TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'consumed', 'discarded')),
    created_by_uid UUID NOT NULL REFERENCES auth.users(id) ON DELETE RESTRICT,
    updated_by_uid UUID NOT NULL REFERENCES auth.users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_leftover_items_family_status
    ON public.leftover_items (family_id, status, use_by_date NULLS LAST);

-- 6. NOTIFICATIONS & PER-MEMBER PREFERENCES
CREATE TABLE IF NOT EXISTS public.notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    user_id UUID NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    category TEXT NOT NULL CHECK (
        category IN ('expiring_soon', 'expiring_today', 'expired', 'low_stock', 'shopping_update', 'meal_plan')
    ),
    title TEXT NOT NULL CHECK (char_length(title) BETWEEN 1 AND 140),
    body TEXT NOT NULL CHECK (char_length(body) BETWEEN 1 AND 500),
    related_entity_id TEXT NOT NULL DEFAULT '' CHECK (char_length(related_entity_id) <= 128),
    idempotency_key TEXT NOT NULL CHECK (char_length(idempotency_key) BETWEEN 4 AND 160),
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (family_id, idempotency_key)
);

CREATE TABLE IF NOT EXISTS public.notification_preferences (
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    expiry_lead_days INTEGER NOT NULL DEFAULT 3 CHECK (expiry_lead_days BETWEEN 1 AND 30),
    notify_expiring_soon BOOLEAN NOT NULL DEFAULT TRUE,
    notify_expired BOOLEAN NOT NULL DEFAULT TRUE,
    notify_low_stock BOOLEAN NOT NULL DEFAULT TRUE,
    notify_shopping_updates BOOLEAN NOT NULL DEFAULT TRUE,
    notify_meal_plan_reminders BOOLEAN NOT NULL DEFAULT TRUE,
    quiet_hours_start TEXT NOT NULL DEFAULT '22:00' CHECK (char_length(quiet_hours_start) <= 8),
    quiet_hours_end TEXT NOT NULL DEFAULT '07:00' CHECK (char_length(quiet_hours_end) <= 8),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (family_id, user_id)
);

-- 7. IDEMPOTENT AUTOMATION EVENTS (SERVER-SIDE SCHEDULED EXECUTION READY)
CREATE TABLE IF NOT EXISTS public.automation_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    event_type TEXT NOT NULL CHECK (
        event_type IN (
            'meal_plan_finalized',
            'shopping_list_generated',
            'pantry_quantity_updated',
            'ingredient_approaching_expiry',
            'ingredient_below_threshold',
            'leftover_recorded'
        )
    ),
    idempotency_key TEXT NOT NULL CHECK (char_length(idempotency_key) BETWEEN 4 AND 160),
    actor_uid UUID NOT NULL REFERENCES auth.users(id) ON DELETE RESTRICT,
    payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    delivery_status TEXT NOT NULL DEFAULT 'recorded'
        CHECK (delivery_status IN ('recorded', 'dispatched', 'skipped_duplicate', 'failed')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (family_id, idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_automation_events_family_created
    ON public.automation_events (family_id, created_at DESC);

-- =============================================================================
-- 8. ROW LEVEL SECURITY (FORCE RLS + STRICT WORKSPACE & ROLE ENFORCEMENT)
-- =============================================================================
DO $$
DECLARE
    tbl TEXT;
BEGIN
    FOREACH tbl IN ARRAY ARRAY[
        'pantry_transactions',
        'meal_plans',
        'meal_plan_items',
        'shopping_lists',
        'shopping_list_items',
        'shopping_assignments',
        'shopping_history',
        'leftover_items',
        'notifications',
        'notification_preferences',
        'automation_events'
    ] LOOP
        EXECUTE format('ALTER TABLE public.%I ENABLE ROW LEVEL SECURITY;', tbl);
        EXECUTE format('ALTER TABLE public.%I FORCE ROW LEVEL SECURITY;', tbl);
    END LOOP;
END $$;

-- Helper note: assumes public.is_family_member(family_id) and public.is_family_editor(family_id)
-- established in 0001_phase2_auth_workspaces.sql.

-- Meal Plans & Items: Members read; Owner/Editor write
CREATE POLICY meal_plans_member_select ON public.meal_plans
    FOR SELECT USING (public.is_family_member(family_id));
CREATE POLICY meal_plans_editor_write ON public.meal_plans
    FOR ALL USING (public.is_family_editor(family_id))
    WITH CHECK (public.is_family_editor(family_id));

CREATE POLICY meal_plan_items_member_select ON public.meal_plan_items
    FOR SELECT USING (public.is_family_member(family_id));
CREATE POLICY meal_plan_items_editor_write ON public.meal_plan_items
    FOR ALL USING (public.is_family_editor(family_id))
    WITH CHECK (public.is_family_editor(family_id));

-- Shopping Lists, Items, Assignments, History
CREATE POLICY shopping_lists_member_select ON public.shopping_lists
    FOR SELECT USING (public.is_family_member(family_id));
CREATE POLICY shopping_lists_editor_write ON public.shopping_lists
    FOR ALL USING (public.is_family_editor(family_id))
    WITH CHECK (public.is_family_editor(family_id));

CREATE POLICY shopping_list_items_member_select ON public.shopping_list_items
    FOR SELECT USING (public.is_family_member(family_id));
CREATE POLICY shopping_list_items_editor_write ON public.shopping_list_items
    FOR ALL USING (public.is_family_editor(family_id))
    WITH CHECK (public.is_family_editor(family_id));

CREATE POLICY shopping_assignments_member_select ON public.shopping_assignments
    FOR SELECT USING (public.is_family_member(family_id));
CREATE POLICY shopping_assignments_editor_write ON public.shopping_assignments
    FOR ALL USING (public.is_family_editor(family_id))
    WITH CHECK (public.is_family_editor(family_id));

CREATE POLICY shopping_history_member_select ON public.shopping_history
    FOR SELECT USING (public.is_family_member(family_id));
CREATE POLICY shopping_history_editor_insert ON public.shopping_history
    FOR INSERT WITH CHECK (public.is_family_editor(family_id) AND actor_uid = auth.uid());

-- Pantry Transactions: Append-only audit log
CREATE POLICY pantry_tx_member_select ON public.pantry_transactions
    FOR SELECT USING (public.is_family_member(family_id));
CREATE POLICY pantry_tx_editor_insert ON public.pantry_transactions
    FOR INSERT WITH CHECK (public.is_family_editor(family_id) AND actor_uid = auth.uid());

-- Leftovers
CREATE POLICY leftovers_member_select ON public.leftover_items
    FOR SELECT USING (public.is_family_member(family_id));
CREATE POLICY leftovers_editor_write ON public.leftover_items
    FOR ALL USING (public.is_family_editor(family_id))
    WITH CHECK (public.is_family_editor(family_id));

-- Notifications & Preferences
CREATE POLICY notifications_member_select ON public.notifications
    FOR SELECT USING (public.is_family_member(family_id) AND (user_id IS NULL OR user_id = auth.uid()));
CREATE POLICY notifications_editor_insert ON public.notifications
    FOR INSERT WITH CHECK (public.is_family_member(family_id));
CREATE POLICY notifications_member_mark_read ON public.notifications
    FOR UPDATE USING (public.is_family_member(family_id) AND (user_id IS NULL OR user_id = auth.uid()));

CREATE POLICY notif_prefs_self_all ON public.notification_preferences
    FOR ALL USING (public.is_family_member(family_id) AND user_id = auth.uid())
    WITH CHECK (public.is_family_member(family_id) AND user_id = auth.uid());

-- Automation Events: Append-only idempotent event stream
CREATE POLICY automation_events_member_select ON public.automation_events
    FOR SELECT USING (public.is_family_member(family_id));
CREATE POLICY automation_events_member_insert ON public.automation_events
    FOR INSERT WITH CHECK (public.is_family_member(family_id) AND actor_uid = auth.uid());
