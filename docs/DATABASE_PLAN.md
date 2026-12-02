# FAMILY FEAST — DATABASE PLAN & DATA ISOLATION DESIGN

> **Document Status:** `Approved (Discovery Baseline)`  
> **Implementation Status:** `Planned` (No real database created or migrated during Discovery)  
> **Primary Relational Blueprint:** Normalized PostgreSQL (Supabase) with Strict Row Level Security (RLS)  
> **Android NoSQL Parity Blueprint:** Named Cloud Firestore Database (`/families/{familyId}/...`) with Zero-`get()` Family Security Rules

---

## 1. Data Isolation Architecture (Multi-Family Model)

Family Feast supports **multi-family membership**: a single authenticated user can belong to multiple private family workspaces (e.g., *"My Household"* and *"Parents' Kitchen"*) with different roles (`owner`, `admin`, `editor`, `viewer`) in each.

### Isolation Invariants
1. **Mandatory Partition Key**: Every family-scoped table includes a non-null `family_id UUID REFERENCES families(id) ON DELETE CASCADE`.
2. **Database-Enforced Authorization**: PostgreSQL **Row Level Security (`ENABLE` + `FORCE ROW LEVEL SECURITY`)** and **Firestore Security Rules** enforce family membership and minimum role on every `SELECT`, `INSERT`, `UPDATE`, and `DELETE`.
3. **Helper Authorization Functions (PostgreSQL)**:
   - `public.is_family_member(target_family_id UUID) RETURNS BOOLEAN` (`SECURITY DEFINER`, checks `family_members` where `user_id = auth.uid()` and `status = 'active'`).
   - `public.has_family_role(target_family_id UUID, allowed_roles TEXT[]) RETURNS BOOLEAN` (`SECURITY DEFINER`, checks role membership).

---

## 2. Entity-Relationship Overview

```mermaid
erDiagram
    PROFILES ||--o{ FAMILY_MEMBERS : joins
    FAMILIES ||--o{ FAMILY_MEMBERS : has
    FAMILIES ||--o{ INVITATIONS : issues
    FAMILIES ||--o{ RECIPES : owns
    RECIPES ||--o{ RECIPE_INGREDIENTS : contains
    RECIPES ||--o{ RECIPE_STEPS : defines
    RECIPES ||--o{ RECIPE_MEDIA : attaches
    RECIPES ||--o{ RECIPE_VERSIONS : snapshots
    FAMILIES ||--o{ COLLECTIONS : organizes
    PROFILES ||--o{ FAVOURITES : marks
    RECIPES ||--o{ FAVOURITES : favorited_in
    FAMILIES ||--o{ MEAL_PLANS : schedules
    MEAL_PLANS ||--o{ MEAL_PLAN_ITEMS : includes
    FAMILIES ||--o{ PANTRY_ITEMS : tracks
    FAMILIES ||--o{ SHOPPING_LISTS : maintains
    SHOPPING_LISTS ||--o{ SHOPPING_LIST_ITEMS : lists
    FAMILIES ||--o{ AI_CONVERSATIONS : scopes
    AI_CONVERSATIONS ||--o{ AI_MESSAGES : records
    FAMILIES ||--o{ AUTOMATION_RULES : configures
    AUTOMATION_RULES ||--o{ AUTOMATION_EXECUTIONS : logs
    PROFILES ||--o{ NOTIFICATIONS : receives
    PROFILES ||--|| USER_PREFERENCES : sets
    FAMILIES ||--o{ ACTIVITY_LOGS : audits
```

---

## 3. Complete 23-Table Normalized PostgreSQL Schema Plan

> **Common Conventions**: Primary keys use `UUID DEFAULT gen_random_uuid()`. Timestamps use `TIMESTAMPTZ NOT NULL DEFAULT now()`. Soft deletes use `deleted_at TIMESTAMPTZ NULL` where appropriate for undo/audit safety.

### 1. `profiles` (`P0` | `Planned`)
- **Purpose**: Public-within-family user profile mirroring auth identity.
- **PK / FKs**: `id UUID PK` (references `auth.users(id)` on cascade).
- **Key Fields**: `email TEXT UNIQUE NOT NULL`, `display_name TEXT NOT NULL`, `avatar_url TEXT`, `default_family_id UUID NULL`, `created_at`, `updated_at`.
- **Indexes**: PK on `id`, unique index on `lower(email)`.
- **RLS Rules**: Users can read/update own profile; users can read `display_name` and `avatar_url` of members sharing an active family.
- **Retention**: Deleted/scrubbed immediately on user account deletion.

### 2. `families` (`P0` | `Planned`)
- **Purpose**: Represents a private family cookbook & kitchen workspace.
- **PK / FKs**: `id UUID PK`, `created_by UUID FK -> profiles(id)`.
- **Key Fields**: `name TEXT NOT NULL (2..80 chars)`, `description TEXT`, `cover_image_path TEXT`, `default_unit_system TEXT DEFAULT 'metric'`, `created_at`, `updated_at`, `deleted_at`.
- **Indexes**: PK on `id`, index on `created_by`.
- **RLS Rules**: `SELECT` if `is_family_member(id)`; `INSERT` if authenticated (`created_by = auth.uid()`); `UPDATE` if `has_family_role(id, ARRAY['owner','admin'])`; `DELETE` if `has_family_role(id, ARRAY['owner'])`.
- **Retention**: Soft-deleted 30 days on owner deletion before hard purge.

### 3. `family_members` (`P0` | `Planned`)
- **Purpose**: Many-to-many join linking users to multiple families with explicit RBAC roles.
- **PK / FKs**: `id UUID PK`, `family_id UUID FK -> families(id)`, `user_id UUID FK -> profiles(id)`, `invited_by UUID FK -> profiles(id) NULL`.
- **Key Fields**: `role TEXT CHECK (role IN ('owner','admin','editor','viewer'))`, `status TEXT DEFAULT 'active'`, `joined_at TIMESTAMPTZ`.
- **Constraints & Indexes**: `UNIQUE (family_id, user_id)`, index on `(user_id, status)`, index on `(family_id, role)`.
- **RLS Rules**: `SELECT` if `is_family_member(family_id)`; `INSERT` via controlled backend invite-redemption or family-creation RPC; `UPDATE/DELETE` if `owner`/`admin` (cannot demote/remove sole `owner`), or user deleting own membership to leave.
- **Retention**: Removed immediately when member leaves or is removed.

### 4. `invitations` (`P0` | `Planned`)
- **Purpose**: Secure, expiring, single-use family invitation records.
- **PK / FKs**: `id UUID PK`, `family_id UUID FK -> families(id)`, `invited_by UUID FK -> profiles(id)`.
- **Key Fields**: `invitee_email TEXT NULL`, `role TEXT CHECK (role IN ('admin','editor','viewer'))`, `token_hash TEXT UNIQUE NOT NULL`, `status TEXT CHECK (status IN ('pending','accepted','revoked','expired'))`, `expires_at TIMESTAMPTZ NOT NULL`, `accepted_by UUID NULL`, `accepted_at TIMESTAMPTZ NULL`, `created_at`.
- **Indexes**: Unique on `token_hash`, composite on `(family_id, status, expires_at)`.
- **RLS Rules**: `SELECT/INSERT/UPDATE` for `owner`/`admin` of `family_id`; redemption executed strictly via server-side validated function checking hash, status, and `expires_at > now()`.
- **Retention**: Expired/revoked records purged after 90 days.

### 5. `recipes` (`P0` | `Planned`)
- **Purpose**: Core family recipe header record.
- **PK / FKs**: `id UUID PK`, `family_id UUID FK -> families(id)`, `created_by UUID FK -> profiles(id)`, `updated_by UUID FK -> profiles(id)`, `ai_conversation_id UUID FK -> ai_conversations(id) NULL`.
- **Key Fields**: `title TEXT NOT NULL`, `subtitle TEXT`, `story_excerpt TEXT`, `category TEXT`, `tags TEXT[] DEFAULT '{}'`, `dietary_flags TEXT[] DEFAULT '{}'`, `dietary_verified_by_user BOOLEAN DEFAULT FALSE`, `servings NUMERIC(6,2) DEFAULT 4`, `prep_minutes INT`, `cook_minutes INT`, `difficulty TEXT`, `source TEXT CHECK (source IN ('manual','ai_chat','ai_photo','ai_voice','import'))`, `current_version INT DEFAULT 1`, `is_archived BOOLEAN DEFAULT FALSE`, `search_vector TSVECTOR` (generated column), `created_at`, `updated_at`, `deleted_at`.
- **Indexes**: `(family_id, deleted_at, updated_at DESC)`, GIN index on `search_vector`, GIN index on `tags`.
- **RLS Rules**: `SELECT` if `is_family_member(family_id)`; `INSERT` if `has_family_role(family_id, ARRAY['owner','admin','editor'])`; `UPDATE/DELETE` if `owner`/`admin` OR (`editor` AND `created_by = auth.uid()`).
- **Retention**: Soft-deleted 30 days (recoverable by Admin/Owner), then purged with media cleanup.

### 6. `recipe_ingredients` (`P0` | `Planned`)
- **Purpose**: Normalized, scalable ingredient rows belonging to a recipe.
- **PK / FKs**: `id UUID PK`, `recipe_id UUID FK -> recipes(id) ON DELETE CASCADE`, `family_id UUID FK -> families(id)`.
- **Key Fields**: `sort_order INT NOT NULL`, `group_name TEXT` (e.g., *"Marinade"*), `raw_text TEXT NOT NULL`, `name TEXT NOT NULL`, `normalized_name TEXT NOT NULL`, `quantity NUMERIC(10,3) NULL`, `unit TEXT NULL`, `preparation_note TEXT NULL`, `aisle_category TEXT DEFAULT 'other'`, `is_optional BOOLEAN DEFAULT FALSE`, `provenance TEXT CHECK (provenance IN ('user_fact','ai_assumption','needs_verification')) DEFAULT 'user_fact'`.
- **Indexes**: `(recipe_id, sort_order)`, `(family_id, normalized_name)` (for pantry matching & search).
- **RLS Rules**: Inherits `family_id` membership and parent recipe edit permissions.
- **Retention**: Cascades with `recipes`.

### 7. `recipe_steps` (`P0` | `Planned`)
- **Purpose**: Sequential cooking instructions with optional embedded timer metadata.
- **PK / FKs**: `id UUID PK`, `recipe_id UUID FK -> recipes(id) ON DELETE CASCADE`, `family_id UUID FK -> families(id)`.
- **Key Fields**: `step_number INT NOT NULL`, `title TEXT NULL`, `instruction TEXT NOT NULL`, `timer_seconds INT NULL`, `tip_note TEXT NULL`.
- **Indexes**: `UNIQUE (recipe_id, step_number)`.
- **RLS Rules**: Inherits `family_id` membership and parent recipe edit permissions.
- **Retention**: Cascades with `recipes`.

### 8. `recipe_media` (`P1` | `Planned`)
- **Purpose**: Private photos (dish photos, scanned handwritten cards) and future family memory audio clips attached to a recipe.
- **PK / FKs**: `id UUID PK`, `recipe_id UUID FK -> recipes(id) ON DELETE CASCADE`, `family_id UUID FK -> families(id)`, `uploaded_by UUID FK -> profiles(id)`.
- **Key Fields**: `media_type TEXT CHECK (media_type IN ('dish_photo','handwritten_scan','memory_photo','memory_audio'))`, `storage_path TEXT NOT NULL`, `mime_type TEXT NOT NULL`, `size_bytes INT NOT NULL`, `caption TEXT`, `contributor_label TEXT`, `is_cover BOOLEAN DEFAULT FALSE`, `sort_order INT DEFAULT 0`, `created_at`.
- **Indexes**: `(recipe_id, sort_order)`, `(family_id, media_type)`.
- **RLS Rules**: `SELECT` if `is_family_member(family_id)`; `INSERT/DELETE` if `editor`+ with recipe access. Storage bucket policies mirror `family_id` prefix check.
- **Retention**: Deleted from storage via cleanup trigger/job on record deletion.

### 9. `recipe_versions` (`P1` | `Planned`)
- **Purpose**: Immutable snapshot history whenever a recipe is created or meaningfully edited.
- **PK / FKs**: `id UUID PK`, `recipe_id UUID FK -> recipes(id) ON DELETE CASCADE`, `family_id UUID FK -> families(id)`, `edited_by UUID FK -> profiles(id)`.
- **Key Fields**: `version_number INT NOT NULL`, `change_summary TEXT`, `snapshot_json JSONB NOT NULL`, `created_at`.
- **Indexes**: `UNIQUE (recipe_id, version_number)`.
- **RLS Rules**: `SELECT` for family members; `INSERT` only via server/transactional recipe save; `UPDATE/DELETE` **denied** (immutable history).
- **Retention**: Retained for recipe lifetime (cap display at latest 50 versions; prune >100 if needed).

### 10. `collections` (`P1` | `Planned`)
- **Purpose**: Named family cookbooks/folders (e.g., *"Sunday Brunch"*, *"Grandma's Classics"*). Includes join table `collection_recipes (collection_id, recipe_id, family_id, added_at)`.
- **PK / FKs**: `id UUID PK`, `family_id UUID FK -> families(id)`, `created_by UUID FK -> profiles(id)`.
- **Key Fields**: `name TEXT NOT NULL`, `description TEXT`, `icon_name TEXT`, `accent_color TEXT`, `created_at`, `updated_at`.
- **Indexes**: `(family_id, name)`.
- **RLS Rules**: `SELECT` for family members; `INSERT/UPDATE/DELETE` for `editor`+.
- **Retention**: Retained until deleted by Admin/Owner or creator.

### 11. `favourites` (`P1` | `Planned`)
- **Purpose**: Per-user bookmarked favorite recipes within each family workspace.
- **PK / FKs**: `user_id UUID FK -> profiles(id)`, `recipe_id UUID FK -> recipes(id) ON DELETE CASCADE`, `family_id UUID FK -> families(id)`. Composite PK `(user_id, recipe_id)`.
- **Key Fields**: `created_at`.
- **Indexes**: `(user_id, family_id, created_at DESC)`.
- **RLS Rules**: Strictly self-scoped (`user_id = auth.uid()` AND `is_family_member(family_id)`).
- **Retention**: Cascades with user or recipe.

### 12. `meal_plans` (`P2` | `Planned`)
- **Purpose**: Weekly household meal schedule container.
- **PK / FKs**: `id UUID PK`, `family_id UUID FK -> families(id)`, `created_by UUID FK -> profiles(id)`.
- **Key Fields**: `week_start_date DATE NOT NULL`, `status TEXT CHECK (status IN ('draft','active','archived')) DEFAULT 'active'`, `source TEXT DEFAULT 'manual'`, `notes TEXT`, `created_at`, `updated_at`.
- **Indexes**: `UNIQUE (family_id, week_start_date) WHERE status = 'active'`, `(family_id, week_start_date DESC)`.
- **RLS Rules**: `SELECT` for family members; `INSERT/UPDATE/DELETE` for `editor`+.
- **Retention**: Archived plans retained 2 years for "copy past week" convenience.

### 13. `meal_plan_items` (`P2` | `Planned`)
- **Purpose**: Individual meal entries inside a weekly plan.
- **PK / FKs**: `id UUID PK`, `meal_plan_id UUID FK -> meal_plans(id) ON DELETE CASCADE`, `family_id UUID FK -> families(id)`, `recipe_id UUID FK -> recipes(id) ON DELETE SET NULL`.
- **Key Fields**: `meal_date DATE NOT NULL`, `slot_type TEXT CHECK (slot_type IN ('breakfast','lunch','dinner','snack'))`, `custom_title TEXT NULL`, `servings_override NUMERIC(6,2) NULL`, `notes TEXT`, `sort_order INT DEFAULT 0`.
- **Indexes**: `(meal_plan_id, meal_date, slot_type)`, `(family_id, meal_date)`.
- **RLS Rules**: Inherits `family_id` membership and `editor`+ mutation rules.
- **Retention**: Cascades with `meal_plans`.

### 14. `pantry_items` (`P2` | `Planned`)
- **Purpose**: Tracks ingredients currently available in the family's kitchen.
- **PK / FKs**: `id UUID PK`, `family_id UUID FK -> families(id)`, `updated_by UUID FK -> profiles(id)`.
- **Key Fields**: `name TEXT NOT NULL`, `normalized_name TEXT NOT NULL`, `quantity NUMERIC(10,3) NULL`, `unit TEXT NULL`, `location TEXT CHECK (location IN ('fridge','freezer','pantry','spices','other')) DEFAULT 'pantry'`, `expires_at DATE NULL`, `low_stock_threshold NUMERIC(10,3) NULL`, `status TEXT CHECK (status IN ('in_stock','low','out')) DEFAULT 'in_stock'`, `updated_at`.
- **Indexes**: `(family_id, status)`, `(family_id, expires_at)` (expiry alerts), `(family_id, normalized_name)`.
- **RLS Rules**: `SELECT` for family members; `INSERT/UPDATE/DELETE` for `editor`+.
- **Retention**: Active inventory; `out` items pruned after 60 days if untouched.

### 15. `shopping_lists` (`P1` | `Planned`)
- **Purpose**: Collaborative family grocery list container.
- **PK / FKs**: `id UUID PK`, `family_id UUID FK -> families(id)`, `created_by UUID FK -> profiles(id)`.
- **Key Fields**: `name TEXT NOT NULL`, `status TEXT CHECK (status IN ('active','completed','archived')) DEFAULT 'active'`, `is_default BOOLEAN DEFAULT FALSE`, `created_at`, `updated_at`.
- **Indexes**: `(family_id, status, updated_at DESC)`.
- **RLS Rules**: `SELECT` for family members; `INSERT/UPDATE/DELETE` for `editor`+.
- **Retention**: Archived lists retained 1 year.

### 16. `shopping_list_items` (`P1` | `Planned`)
- **Purpose**: Atomic, real-time checkable items inside a shopping list.
- **PK / FKs**: `id UUID PK`, `shopping_list_id UUID FK -> shopping_lists(id) ON DELETE CASCADE`, `family_id UUID FK -> families(id)`, `source_recipe_id UUID FK -> recipes(id) ON DELETE SET NULL`, `added_by UUID FK -> profiles(id)`, `checked_by UUID FK -> profiles(id) NULL`.
- **Key Fields**: `name TEXT NOT NULL`, `normalized_name TEXT NOT NULL`, `quantity NUMERIC(10,3) NULL`, `unit TEXT NULL`, `quantity_display TEXT`, `aisle_category TEXT DEFAULT 'other'`, `is_checked BOOLEAN DEFAULT FALSE`, `checked_at TIMESTAMPTZ NULL`, `notes TEXT`, `created_at`, `updated_at`.
- **Indexes**: `(shopping_list_id, is_checked, aisle_category)`, `(family_id, shopping_list_id)`.
- **RLS Rules**: `SELECT` for family members; `INSERT/UPDATE/DELETE` for `editor`+ (atomic row updates prevent concurrent overwrite conflicts).
- **Retention**: Cascades with `shopping_lists`.

### 17. `ai_conversations` (`P1` | `Planned`)
- **Purpose**: Scopes multi-turn AI Kitchen Agent sessions per user inside a specific family workspace.
- **PK / FKs**: `id UUID PK`, `family_id UUID FK -> families(id)`, `user_id UUID FK -> profiles(id)`.
- **Key Fields**: `title TEXT`, `intent_type TEXT CHECK (intent_type IN ('recipe_draft','photo_ocr','voice_recipe','pantry_match','meal_plan','cooking_qa'))`, `active_draft_json JSONB NULL`, `draft_status TEXT CHECK (draft_status IN ('none','collecting','ready_for_approval','approved','discarded')) DEFAULT 'none'`, `created_at`, `updated_at`.
- **Indexes**: `(user_id, family_id, updated_at DESC)`.
- **RLS Rules**: Private to initiating user inside active family (`user_id = auth.uid()` AND `is_family_member(family_id)`).
- **Retention**: User can delete anytime; auto-archived after 180 days of inactivity.

### 18. `ai_messages` (`P1` | `Planned`)
- **Purpose**: Ordered chat turns, tool proposals, and token accounting for an AI conversation.
- **PK / FKs**: `id UUID PK`, `conversation_id UUID FK -> ai_conversations(id) ON DELETE CASCADE`, `family_id UUID FK -> families(id)`, `user_id UUID FK -> profiles(id)`.
- **Key Fields**: `role TEXT CHECK (role IN ('user','assistant','tool_proposal','tool_result'))`, `content_text TEXT`, `structured_payload JSONB NULL`, `input_mode TEXT CHECK (input_mode IN ('text','voice','image')) DEFAULT 'text'`, `model_used TEXT`, `prompt_tokens INT`, `completion_tokens INT`, `created_at`.
- **Indexes**: `(conversation_id, created_at ASC)`, `(family_id, created_at DESC)` (for quota monitoring).
- **RLS Rules**: Strictly `user_id = auth.uid()` AND `is_family_member(family_id)`.
- **Retention**: Cascades with `ai_conversations`; raw voice audio never stored here.

### 19. `automation_rules` (`P3` | `Planned`)
- **Purpose**: User-configured scheduled or event-driven kitchen automations.
- **PK / FKs**: `id UUID PK`, `family_id UUID FK -> families(id)`, `created_by UUID FK -> profiles(id)`.
- **Key Fields**: `name TEXT NOT NULL`, `rule_type TEXT CHECK (rule_type IN ('weekly_meal_draft','expiring_pantry_digest','low_stock_prompt'))`, `trigger_type TEXT CHECK (trigger_type IN ('schedule','event'))`, `schedule_cron TEXT NULL`, `timezone TEXT NOT NULL`, `config_json JSONB NOT NULL`, `is_enabled BOOLEAN DEFAULT TRUE`, `consecutive_failures INT DEFAULT 0`, `next_run_at TIMESTAMPTZ NULL`, `last_run_at TIMESTAMPTZ NULL`, `created_at`, `updated_at`.
- **Indexes**: `(is_enabled, next_run_at)` (scheduler polling), `(family_id, is_enabled)`.
- **RLS Rules**: `SELECT` for family members; `INSERT/UPDATE/DELETE` strictly `owner`/`admin`.
- **Retention**: Retained until deleted by Admin/Owner.

### 20. `automation_executions` (`P3` | `Planned`)
- **Purpose**: Immutable execution ledger for debugging, idempotency, and auditability.
- **PK / FKs**: `id UUID PK`, `rule_id UUID FK -> automation_rules(id) ON DELETE CASCADE`, `family_id UUID FK -> families(id)`.
- **Key Fields**: `idempotency_key TEXT UNIQUE NOT NULL`, `status TEXT CHECK (status IN ('running','success','failed','skipped'))`, `started_at TIMESTAMPTZ`, `finished_at TIMESTAMPTZ`, `result_summary TEXT`, `error_message TEXT`, `tokens_used INT DEFAULT 0`.
- **Indexes**: `(rule_id, started_at DESC)`, unique on `idempotency_key`.
- **RLS Rules**: `SELECT` for `owner`/`admin`; `INSERT/UPDATE` restricted exclusively to backend service worker.
- **Retention**: Pruned after 90 days.

### 21. `notifications` (`P2` | `Planned`)
- **Purpose**: In-app notification inbox and push delivery tracking per user.
- **PK / FKs**: `id UUID PK`, `user_id UUID FK -> profiles(id) ON DELETE CASCADE`, `family_id UUID FK -> families(id) ON DELETE CASCADE`.
- **Key Fields**: `type TEXT NOT NULL`, `title TEXT NOT NULL`, `body TEXT NOT NULL`, `deep_link TEXT`, `read_at TIMESTAMPTZ NULL`, `created_at`.
- **Indexes**: `(user_id, read_at, created_at DESC)`.
- **RLS Rules**: Strictly `user_id = auth.uid()` for `SELECT` and marking `read_at`; inserts performed by backend service.
- **Retention**: Read notifications purged after 60 days; unread after 180 days.

### 22. `user_preferences` (`P0/P1` | `Planned`)
- **Purpose**: Individual user settings (units, dietary exclusions, theme, locale, privacy flags).
- **PK / FKs**: `user_id UUID PK FK -> profiles(id) ON DELETE CASCADE`.
- **Key Fields**: `unit_system TEXT DEFAULT 'metric'`, `dietary_tags TEXT[] DEFAULT '{}'`, `allergens TEXT[] DEFAULT '{}'`, `theme_mode TEXT DEFAULT 'system'`, `locale TEXT DEFAULT 'en-US'`, `retain_voice_clips BOOLEAN DEFAULT FALSE`, `notification_prefs JSONB DEFAULT '{}'`, `updated_at`.
- **Indexes**: PK on `user_id`.
- **RLS Rules**: Strictly self-scoped (`user_id = auth.uid()`).
- **Retention**: Cascades with `profiles`.

### 23. `activity_logs` (`P0` | `Planned`)
- **Purpose**: Append-only family activity feed and security audit trail.
- **PK / FKs**: `id UUID PK`, `family_id UUID FK -> families(id) ON DELETE CASCADE`, `actor_user_id UUID FK -> profiles(id) ON DELETE SET NULL`.
- **Key Fields**: `action_type TEXT NOT NULL` (e.g., `recipe_created`, `member_invited`, `role_updated`, `ai_draft_approved`, `export_requested`), `entity_type TEXT`, `entity_id UUID`, `metadata_json JSONB`, `created_at`.
- **Indexes**: `(family_id, created_at DESC)`, `(family_id, action_type)`.
- **RLS Rules**: `SELECT` for family members (security-sensitive events filtered for `owner`/`admin` in Admin view); `INSERT` via server/validated write path; `UPDATE/DELETE` **strictly prohibited**.
- **Retention**: Retained 12 months, then archived/pruned.

---

## 4. PostgreSQL Row Level Security (RLS) Reference Pattern

```sql
-- Example RLS pattern for family-scoped tables (Design Blueprint — Not Yet Executed)
ALTER TABLE public.recipes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.recipes FORCE ROW LEVEL SECURITY;

CREATE POLICY "recipes_select_family_members"
  ON public.recipes FOR SELECT
  USING (deleted_at IS NULL AND public.is_family_member(family_id));

CREATE POLICY "recipes_insert_editors"
  ON public.recipes FOR INSERT
  WITH CHECK (
    created_by = auth.uid()
    AND public.has_family_role(family_id, ARRAY['owner', 'admin', 'editor'])
  );

CREATE POLICY "recipes_update_role_scoped"
  ON public.recipes FOR UPDATE
  USING (
    public.has_family_role(family_id, ARRAY['owner', 'admin'])
    OR (created_by = auth.uid() AND public.has_family_role(family_id, ARRAY['editor']))
  );
```

---

## 5. Android Track: Firestore Collection Parity Blueprint

To keep the Android Firebase track 1:1 aligned with the 23 relational tables while honoring Firestore Operational Invariants (zero-`get()` high-frequency reads, named database via `R.string.firestore_database_id`, `FieldValue.serverTimestamp()`):

- `/users/{uid}` → `profiles` + `user_preferences` + `familyIds[]`
- `/users/{uid}/notifications/{notificationId}` → `notifications`
- `/families/{familyId}` → `families` + denormalized `memberRoles: Map<uid, role>` & `memberUids: List<uid>`
- `/families/{familyId}/recipes/{recipeId}` → `recipes` (embeds `ingredients[]`, `steps[]`, `media[]`, `memberUids` for atomic reads & single-document rules)
- `/families/{familyId}/recipes/{recipeId}/versions/{versionId}` → `recipe_versions` (immutable)
- `/families/{familyId}/collections/{collectionId}` → `collections`
- `/families/{familyId}/shoppingLists/{listId}` → `shopping_lists`
- `/families/{familyId}/shoppingLists/{listId}/items/{itemId}` → `shopping_list_items` (item-level atomic checkoffs)
- `/families/{familyId}/mealPlans/{weekId}` → `meal_plans` + `items[]` (P2)
- `/families/{familyId}/pantryItems/{itemId}` → `pantry_items` (P2)
- `/families/{familyId}/aiConversations/{convId}` + `/messages/{msgId}` → scoped to `userId == request.auth.uid`
- `/families/{familyId}/activityLogs/{logId}` → append-only `activity_logs`
- `/invitations/{tokenHash}` → expiring single-use invite lookup

Every Firestore rule will be verified locally against the Firestore emulator (`port 8085`) via `@firebase/rules-unit-testing` in `firestore.test.js` prior to deployment in Phase 2.
