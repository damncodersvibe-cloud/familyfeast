# Family Feast — Database Schema (Phases 2–4)

Family Feast maintains 1:1 structural parity between the **live Android Cloud Firestore Enterprise schema** (`firebase-blueprint.json` + `firestore.rules`) and the **PostgreSQL / Supabase Web Reference migrations** (`supabase/migrations/0001_phase2_auth_workspaces.sql`, `0002_phase3_recipes.sql`, `0003_phase4_ai_agent.sql`).

---

## 1. Live Cloud Firestore Schema

- **Named Database ID**: `ai-studio-android-familyfe-e0990405-9492-4597-9156-f991f302d0f2` (configured in `app/src/main/res/values/firebase_applet_config.xml` and `firebase.json`).

### `/users/{userId}` (Profiles & Preferences)
| Field | Type | Constraints |
|---|---|---|
| `userId` | string | Must equal `{userId}` and `request.auth.uid` (immutable) |
| `email` | string | Max 254 chars |
| `displayName` | string | 1..80 chars |
| `avatarUrl` | string (opt) | Max 500 chars |
| `activeFamilyId` | string (opt) | Empty or valid family ID |
| `unitSystem` | enum string | `'metric'` \| `'imperial'` |
| `themeMode` | enum string | `'dark'` \| `'light'` \| `'system'` |
| `dietaryTags` | list<string> | Max 15 items |
| `allergens` | list<string> | Max 15 items |
| `createdAt`, `updatedAt` | timestamp | Server timestamp (`<= request.time`); `createdAt` immutable |

### `/families/{familyId}` (Multi-Family Workspaces)
| Field | Type | Constraints |
|---|---|---|
| `name` | string | 2..60 chars |
| `description` | string | 0..240 chars |
| `avatarEmoji` | string | 1..16 chars |
| `accentColor` | string | 4..16 chars (hex) |
| `ownerId` | string | Must be present in `memberUids` |
| `memberUids` | list<string> | 1..50 UIDs; supports single-field `array-contains` membership queries |
| `memberCount` | int | Must strictly equal `memberUids.size()` |
| `createdAt`, `updatedAt` | timestamp | Server timestamp; `createdAt` immutable |

### `/families/{familyId}/members/{memberUid}` (Membership & RBAC)
| Field | Type | Constraints |
|---|---|---|
| `userId` | string | Must equal `{memberUid}` (immutable) |
| `familyId` | string | Must equal `{familyId}` (immutable) |
| `ownerId` | string | Denormalized family owner UID (enables zero-`get()` owner queries) |
| `displayName` | string | 1..80 chars |
| `email` | string | Max 254 chars |
| `avatarUrl` | string (opt) | Max 500 chars |
| `role` | enum string | `'owner'` \| `'editor'` \| `'viewer'` |
| `inviteId` | string (opt) | Invite doc ID used when joining via invitation |
| `joinedAt`, `updatedAt` | timestamp | Server timestamp; `joinedAt` immutable |

### `/invitations/{inviteId}` (Single-Use Expiring Invitations)
- Document ID is deterministic `inv_<first 32 hex chars of SHA-256(normalizedCode)>` so secret-code lookup works via single-document `get` without permitting unindexed collection scans.

| Field | Type | Constraints |
|---|---|---|
| `familyId`, `familyName` | string | Valid family reference (immutable) |
| `ownerId`, `invitedByUid`, `invitedByName` | string | Verified family Owner (immutable) |
| `inviteeEmail` | string | Normalized lowercase email or `""` for secret-code invite (immutable) |
| `role` | enum string | `'editor'` \| `'viewer'` (never `'owner'`, immutable) |
| `tokenHash` | string | Exact 64-char SHA-256 hex digest (immutable) |
| `inviteCode` | string | 6..24 chars (`FF-XXXX-XXXX-XXXX`, immutable) |
| `status` | enum string | `'pending'` → terminal `'accepted'` \| `'rejected'` \| `'revoked'` |
| `acceptedByUid` | string (opt) | Set atomically on acceptance to `request.auth.uid` |
| `expiresAt` | timestamp | Must be `> request.time` at create & accept (72h default, immutable) |
| `createdAt`, `updatedAt` | timestamp | Server timestamps |

### `/families/{familyId}/activityLogs/{logId}` (Append-Only Audit Log)
- Records `familyId`, `ownerId`, `actorUid`, `actorName`, `actionType`, `summary`, `createdAt`.
- Strictly append-only: `allow update, delete: if false`.

---

## 2. Phase 3 Live Cloud Firestore Subcollections (`/families/{familyId}/...`)

### `/families/{familyId}/recipes/{recipeId}`
- Stores structured recipes scoped immutably to `familyId` (`title`, `shortDescription`, `cuisine`, `mealCategory`, `prepMinutes`, `cookMinutes`, `totalMinutes == prep + cook`, `servings`, `difficulty`, `ingredients[]`, `steps[]`, `tags[]`, `dietaryLabels[]`, `contributorUid`, `contributorName`, `familyStory`, `sourceInfo`, `status` in `'draft'|'published'`, `coverMediaId`, `coverImageData`, `currentVersion`, `favoriteCount`, `createdByUid`, `updatedByUid`, `createdAt`, `updatedAt`).
- **RBAC**: Owners/Editors read drafts & published and create/edit; Viewers read `published` only (`status == 'published'`) and can toggle `favoriteCount` by `+/-1` atomically with `/favorites`; Owners delete any workspace recipe, Editors delete own recipes; `familyId`, `createdByUid`, and `createdAt` are strictly immutable.

### `/families/{familyId}/recipes/{recipeId}/media/{mediaId}`
- Private family-scoped recipe photographs (`main`, `additional`, `step`) processed client-side via zero-permission Android Photo Picker (`PickVisualMedia`/`PickMultipleVisualMedia`) with EXIF GPS stripping, MIME enforcement (`image/jpeg|png|webp`), and byte-size cap (`<= 350 KB`).

### `/families/{familyId}/recipes/{recipeId}/versions/{versionId}`
- Strictly immutable recipe revision snapshots (`allow update, delete: if false`) tracking `versionNumber`, `editedByUid`, `editorName`, `changeSummary`, `changedSections[]`, and complete recipe field snapshots for safe non-destructive restore.

### `/families/{familyId}/favorites/{userId}_{recipeId}`
- Self-scoped favourite records (`favId == uid + '_' + recipeId`) allowing any family member (including Viewers) to bookmark/unbookmark published recipes.

### `/families/{familyId}/collections/{collectionId}`
- Family recipe collections (`name`, `description`, `emoji`, `accentColor`, ordered `recipeIds[]`, `createdByUid`, timestamps) supporting creation, editing, deletion, recipe assignment, and drag/arrow reordering.

### `/families/{familyId}/shoppingItems/{itemId}`
- Family-scoped shopping items pushed from recipes with scaled structured quantities (never auto-combining incompatible units), source recipe metadata, and collaborative `checked` status.

---

## 3. Phase 4 Live Cloud Firestore Subcollections (`/families/{familyId}/...`)

### `/families/{familyId}/pantryItems/{itemId}`
- Family-scoped kitchen pantry inventory (`familyId`, `name`, `quantity`, `unit`, `category`, `notes`, `updatedByUid`, `createdAt`, `updatedAt`).
- **RBAC**: Any verified family member can read; Owners and Editors can create, update, and delete; Viewers are strictly read-only. `familyId` and `createdAt` are immutable.

### `/families/{familyId}/aiConversations/{conversationId}`
- User-scoped AI Kitchen Agent conversation threads inside the active family workspace (`familyId`, `userId`, `title`, `contextSummary`, `messageCount`, `activeDraftId`, `createdAt`, `updatedAt`).
- **RBAC**: Strictly scoped to the owning user (`userId == request.auth.uid`) within an active family membership (`isFamilyMember(familyId)`). Other family members and cross-family users are denied read/write access.

### `/families/{familyId}/aiConversations/{conversationId}/messages/{messageId}`
- Conversation turns (`familyId`, `conversationId`, `userId`, `role` in `'user'|'assistant'|'system'`, `modality` in `'text'|'voice'|'photo'|'multimodal'`, `content`, `structuredPayloadJson`, `promptVersion`, `modelName`, `createdAt`).
- **RBAC**: Append-only (`allow update, delete: if false`) for the owning conversation user inside their verified family.

### `/families/{familyId}/aiDraftRecipes/{draftId}`
- Structured AI-generated and photo/voice-extracted recipe drafts (`familyId`, `conversationId`, `userId`, `title`, `shortDescription`, `cuisine`, `mealCategory`, `prepMinutes`, `cookMinutes`, `servings`, `difficulty`, `ingredients[]`, `steps[]`, `tags[]`, `dietaryLabels[]`, `familyStory`, `sourceInfo`, `rawExtractedText`, `uncertaintyFlags[]`, `fieldProvenance`, `manuallyEditedFields[]`, `status` in `'in_progress'|'saved_draft'|'published'|'discarded'`, `publishedRecipeId`, `createdAt`, `updatedAt`).
- **RBAC**: Private to the authoring user (`userId == request.auth.uid`) within the verified family; `familyId`, `userId`, and `createdAt` are immutable. Drafts never publish to `/recipes` without explicit user confirmation and Owner/Editor role.

### `/families/{familyId}/aiUsageLogs/{logId}`
- Append-only AI telemetry and cost governance records (`familyId`, `userId`, `conversationId`, `requestType` in `'chat'|'voice_cleanup'|'photo_extraction'|'meal_suggestion'|'shopping_proposal'`, `modelName`, `promptVersion`, `promptTokens`, `completionTokens`, `totalTokens`, `estimatedCostUsd`, `latencyMs`, `status` in `'success'|'error'|'rate_limited'|'cancelled'`, `errorCode`, `createdAt`).
- **RBAC**: Owning user can create and read their own logs; Family Owner can read all workspace usage logs for cost visibility; `allow update, delete: if false`.

### `/families/{familyId}/aiActionLogs/{logId}`
- Append-only audit log for every AI tool call and proposed/approved/rejected application action (`familyId`, `userId`, `conversationId`, `toolName`, `actionType`, `proposalStatus` in `'executed_read'|'proposed'|'approved'|'rejected'|'denied_rbac'|'denied_scope'`, `targetEntityType`, `targetEntityId`, `summary`, `createdAt`).
- **RBAC**: Owning user can create and read their own logs; Family Owner can read all workspace AI action logs; `allow update, delete: if false`.

---

## 4. PostgreSQL / Supabase Web Reference Migrations

- **`supabase/migrations/0001_phase2_auth_workspaces.sql`**:
  - Tables: `public.profiles`, `public.families`, `public.family_members`, `public.family_invitations`, `public.user_preferences`.
  - Enforces `FORCE ROW LEVEL SECURITY`, cascading FKs, automatic `updated_at`, and atomic `SECURITY DEFINER` `accept_family_invitation`.
- **`supabase/migrations/0002_phase3_recipes.sql`** *(non-destructive)*:
  - Tables: `public.recipes`, `public.recipe_ingredients`, `public.recipe_steps`, `public.recipe_media`, `public.recipe_tags`, `public.recipe_favorites`, `public.recipe_collections`, `public.collection_recipes`, `public.recipe_versions`.
  - Includes `prevent_family_id_change()` trigger (blocks cross-family recipe moves), GIN & composite indexes, `FORCE ROW LEVEL SECURITY` on all 9 tables, and private `family-feast-media` Supabase Storage bucket with MIME/size limits and family-member RLS policies.
- **`supabase/migrations/0003_phase4_ai_agent.sql`** *(non-destructive)*:
  - Tables: `public.pantry_items`, `public.ai_conversations`, `public.ai_messages`, `public.ai_draft_recipes`, `public.ai_usage_logs`, `public.ai_action_logs`.
  - Enforces cascading FKs, composite workspace/user/timestamp indexes, immutable `family_id` triggers, append-only immutability on `ai_messages`/`ai_usage_logs`/`ai_action_logs`, and `FORCE ROW LEVEL SECURITY` on all 6 tables.
- **`supabase/migrations/0004_phase5_smart_kitchen.sql`** *(non-destructive)*:
  - Extends `public.pantry_items` with storage location, purchase/expiry timestamps, estimated cost, `currency` (`INR` default), `min_stock_threshold`, and owner-only `admin_negative_override` guard.
  - Adds tables: `public.pantry_transactions` (append-only), `public.meal_plans`, `public.meal_plan_items`, `public.shopping_lists`, `public.shopping_list_items`, `public.shopping_assignments`, `public.shopping_history` (append-only), `public.leftover_items`, `public.notifications`, `public.notification_preferences` (strictly self-scoped), `public.automation_events` (append-only, unique `(family_id, idempotency_key)`).

---

## 5. Phase 5 Live Cloud Firestore Subcollections (`/families/{familyId}/...`)
- `/families/{familyId}/mealPlans/{planId}` & `/mealPlanItems/{itemId}` — Members read; Owner/Editor write.
- `/families/{familyId}/pantryItems/{itemId}` — Extended with optional Phase 5 fields; negative quantities rejected unless `adminNegativeOverride == true` AND `isOwnerOfThisFamily()`.
- `/families/{familyId}/pantryTransactions/{txId}` — Strictly immutable append-only audit ledger (`allow update, delete: if false`).
- `/families/{familyId}/shoppingLists/{listId}` & `/items/{itemId}` — Multi-list shopping with INR default currency, budget, unit-warning metadata, member assignment, and non-destructive pantry match metadata.
- `/families/{familyId}/shoppingHistory/{entryId}` — Strictly immutable append-only trip log (`allow update, delete: if false`).
- `/families/{familyId}/leftoverItems/{leftoverId}` — Members read; Owner/Editor write.
- `/families/{familyId}/notifications/{notifId}` — Idempotent alert feed; members read & mark `read` only.
- `/families/{familyId}/notificationPreferences/{targetUid}` — Strictly self-scoped (`targetUid == request.auth.uid`, `allow list: if false`).
- `/families/{familyId}/automationEvents/{eventId}` — Strictly immutable append-only SHA-256 idempotent event log (`allow update, delete: if false`).


