# FAMILY FEAST — COMPLETE PRODUCT MODULE INVENTORY

> **Document Status:** `Active (Phases 1–3 Complete)`  
> **Implementation Status:** `Modules 1–4 Implemented (Phase 3 Complete); Module 5+ Planned`  
> **Total Modules:** 18 (14 Requested Core Modules + 4 Essential Supporting Modules Identified During Discovery)

---

## Module Priority Legend
- **P0**: Essential foundation (must exist before feature work).
- **P1**: Required for v1 MVP release.
- **P2**: High-value post-MVP release (Phases 5–7).
- **P3**: Advanced & long-term release (Phases 7–8+).

---

## Module 1 — Authentication (`P0` | MVP | `Completed`)
- **Objective**: Securely verify user identity, manage sessions, and gate all workspace and AI resources behind authenticated accounts.
- **Target User**: All users.
- **Features**:
  - *Android Track*: Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption`), silent returning sign-in (`GetGoogleIdOption`), explicit sign-out with listener teardown.
  - *Web Reference Track*: Supabase Auth with Email/Password, Google OAuth, password reset flow, email verification, secure JWT session refresh, and logout.
- **User Actions**: Sign up, sign in, reset password (web), sign out, revoke active sessions.
- **Data Required**: `user_id`, `email`, `display_name`, `avatar_url`, `auth_provider`, `last_sign_in_at`.
- **Database Dependencies**: `profiles`, `user_preferences`.
- **Backend Requirements**: Auth token verification middleware, profile auto-provisioning trigger/hook on first login, session revocation.
- **Frontend Pages/Screens**: Sign-In / Sign-Up Screen, Forgot Password Screen (Web), Auth Loading Gate.
- **API / Service Requirements**: Firebase Auth + Credential Manager (Android); Supabase Auth SDK + `/api/auth/callback` (Web).
- **AI Involvement**: None.
- **Security Requirements**: No anonymous auth fallback; rate-limited auth attempts; no tokens stored in insecure `localStorage` if cookie/bearer memory pattern is used; strict `key(uid)` UI state isolation on user switch.
- **Testing Requirements**: Valid login, canceled login, expired session refresh, unauthenticated route rejection, sign-out cache/listener cleanup.
- **Dependencies**: None (foundational).

---

## Module 2 — Family Workspace (`P0` | MVP | `Completed`)
- **Objective**: Enable users to create, join, and switch between multiple private family workspaces with role-based permissions.
- **Target User**: Family creators (Owners), Household organizers (Admins), Contributors (Editors), Relatives (Viewers).
- **Features**: Create family workspace, active Workspace Switcher, generate expiring single-use invite links/codes, accept/decline invites, manage member roles, remove member, leave family, transfer ownership.
- **User Actions**: Create family, switch active family, invite member by email/link, accept invite, change member role, leave family.
- **Data Required**: `family_id`, `name`, `slug/avatar`, `role` (`owner`, `admin`, `editor`, `viewer`), `invite_token_hash`, `expires_at`.
- **Database Dependencies**: `families`, `family_members`, `invitations`, `activity_logs`.
- **Backend Requirements**: Atomic family creation (creates family + assigns creator as `owner`), invite token generation & cryptographic hashing, invite redemption transaction validating expiry and email/token match, last-owner protection (cannot leave/demote sole owner).
- **Frontend Pages/Screens**: Create/Join Family Onboarding, Workspace Switcher Sheet/Dropdown, Family Members & Invites Management Screen, Invite Accept Landing Page.
- **API / Service Requirements**: `POST /api/families`, `POST /api/families/:id/invitations`, `POST /api/invitations/accept`, `PATCH /api/families/:id/members/:uid` (Web); Firestore transactional `FamilyRepository` (Android).
- **AI Involvement**: None (supplies active `family_id` context to AI).
- **Security Requirements**: Strict RLS/Firestore isolation so non-members cannot read or infer family existence; invite tokens hashed at rest and expire in 72 hours.
- **Testing Requirements**: Multi-family switching isolation, expired/reused invite rejection, role escalation prevention, cross-family access denial.
- **Dependencies**: Module 1 (Authentication).

---

## Module 3 — Home Dashboard (`P1` | Lightweight MVP -> Full Post-MVP | `Completed — Recipe Dashboard Live`)
- **Objective**: Provide a welcoming, actionable daily kitchen hub tailored to the active family workspace.
- **Target User**: All signed-in family members.
- **Features**: Active workspace header + switcher, real DB stats strip (recipes, favourites, collections, contributors), shopping list shortcut with live badge, recently added recipes carousel, pinned favourites, collections row, family contributions filter chips, combinable search/filters/sorting, grid/list view toggle, and pagination.
- **User Actions**: Switch workspace, search/filter/sort recipes, toggle grid/list views, open shopping list, create/open recipes, accept incoming invites.
- **Data Required**: Active family metadata, workspace recipes, user favourites, collections, shopping items, incoming invitations.
- **Database Dependencies**: `families`, `recipes`, `favorites`, `collections`, `shoppingItems`, `invitations`.
- **Backend Requirements**: Aggregated dashboard summary endpoint (Web) or scoped reactive Firestore queries (Android).
- **Frontend Pages/Screens**: `RecipeDashboardScreen.kt` (primary Recipes bottom-nav tab).
- **API / Service Requirements**: `RecipeRepository` + `RecipeViewModel` + `WorkspaceViewModel` (Android).
- **AI Involvement**: Deferred to Phase 4.
- **Security Requirements**: All dashboard widgets strictly scoped to `active_family_id` verified against membership; Viewers see published recipes only.
- **Testing Requirements**: Empty-state new family view, populated workspace rendering, workspace switch refreshes all widgets cleanly without stale bleed.
- **Dependencies**: Modules 1, 2, 4.

---

## Module 4 — Recipe Management (`P0` / `P1` | MVP | `Completed`)
- **Objective**: Serve as the authoritative, structured digital cookbook for each family with rich media, scaling, collections, Cook Mode, and immutable version history.
- **Target User**: Family Archivists, Home Cooks, Viewers.
- **Features**: Create/edit/delete recipes with draft & publish workflow; structured ingredients (`groupName`, `name`, `quantity`, `unit`, `prepNote`, `optional`, reorder); interactive ordered cooking steps (`instruction`, `durationMinutes`, `note`, optional step photo, reorder); zero-permission Photo Picker main + multi-photo gallery with EXIF GPS stripping & compression; dynamic servings scaler (`0.5x`, `1x`, `2x`, custom `-`/`+` with culinary fractions); multi-facet search/filter/sort; per-user favourites; custom family collections with reordering; immutable `recipe_versions` history & safe restore; recipe-to-shopping-list push (never combining incompatible units); guided Cook Mode with wake lock & countdown timers; native family share sheet.
- **User Actions**: Save draft or publish recipe, edit/delete recipe, pick/replace/remove photos, scale servings, favourite, assign to collections, inspect & restore prior versions, push ingredients to shopping list, start Cook Mode, share recipe.
- **Data Required**: Recipe metadata, ingredient rows, step rows, private media docs, immutable version snapshots, tags, dietary labels, collection links, shopping items.
- **Database Dependencies**: `recipes`, `media`, `versions`, `favorites`, `collections`, `shoppingItems`, `activityLogs` (Firestore) & `supabase/migrations/0002_phase3_recipes.sql` (PostgreSQL Web Reference).
- **Backend Requirements**: Atomic batch writes for recipe + media + version snapshot + audit log; server-enforced Owner/Editor/Viewer RBAC and immutable `familyId`.
- **Frontend Pages/Screens**: `RecipeDashboardScreen.kt`, `RecipeEditorScreen.kt`, `RecipeDetailScreen.kt`, `CollectionsAndCookModeScreens.kt`.
- **API / Service Requirements**: `RecipeRepository.kt`, `RecipeViewModel.kt`, `RecipeEngine.kt`, `ImageProcessor.kt`.
- **AI Involvement**: Ready to receive approved AI drafts in Phase 4.
- **Security Requirements**: Role-gated write/delete; Viewer strictly read-only on published recipes; immutable versions; private family-scoped media with MIME/size validation.
- **Testing Requirements**: Full CRUD lifecycle, servings scaling fraction accuracy, incompatible-unit preservation, version snapshot immutability, Viewer & cross-family isolation rules tests.
- **Dependencies**: Modules 1, 2.

---

## Module 5 — AI Kitchen Agent (`P1` | MVP Core + P2 Extensions | `Planned`)
- **Objective**: Dramatically lower kitchen friction by transforming conversation, voice, and photos into structured recipe drafts and intelligent kitchen recommendations under strict human oversight.
- **Target User**: All Editors, Admins, and Owners (Viewers restricted to read-only cooking Q&A, no write proposals).
- **Features**:
  - *MVP*: Multi-turn chat interface, structured recipe extraction from natural text, handwritten/printed recipe photo OCR extraction, voice-to-recipe dictation, missing-information detection & clarifying questions, visual Fact vs. Assumption badges, interactive Draft Review Card with one-tap "Edit or Save to Cookbook", ingredient substitution Q&A.
  - *Post-MVP (P2)*: Pantry-based dish suggestions ("What can I cook with what's left?"), 7-day meal plan drafting, smart shopping list suggestions.
- **User Actions**: Chat with AI Chef, snap/pick recipe photo, hold-to-speak recipe, answer clarifying follow-ups, inspect/edit draft fields, approve or discard proposed action.
- **Data Required**: Conversation history, messages, structured draft JSON payload, active family dietary preferences, unit system, optional recipe/pantry context window.
- **Database Dependencies**: `ai_conversations`, `ai_messages`, `user_preferences`, read-only context from `recipes`, `pantry_items` (P2), `meal_plans` (P2).
- **Backend Requirements**: Server-side AI orchestration (Web) or App-Check-attested Firebase AI Logic `gemini-3.8-flash` (Android); strict JSON `responseSchema`; tool/function dispatcher validating user permissions before execution; per-user/family token & request rate limiter; 30–60s coroutine/request timeout handling.
- **Frontend Pages/Screens**: AI Kitchen Agent Chat & Voice Screen, Photo-to-Recipe Scanner Sheet, Structured Draft Review & Approval Drawer.
- **API / Service Requirements**: `POST /api/ai/chat`, `POST /api/ai/extract-image`, `POST /api/ai/transcribe`, `POST /api/ai/actions/confirm` (Web); `AiKitchenRepository` using `Firebase.ai.generativeModel("gemini-3.8-flash")` (Android).
- **AI Involvement**: Core module.
- **Security Requirements**: Zero direct DB access for LLM; prompt-injection isolation between user input and system instructions; App Check (Android) / server-only API keys (Web); rate limiting; explicit allergen verification disclaimer.
- **Testing Requirements**: Schema validation tests, missing-field detection tests, blurry-photo graceful degradation, timeout & cancellation recovery, Viewer cannot confirm write tools.
- **Dependencies**: Modules 1, 2, 4, 12, 17.

---

## Module 6 — Meal Planner (`P2` | Phase 5 | `Planned`)
- **Objective**: Help families organize daily and weekly meals collaboratively and feed directly into automated grocery lists.
- **Target User**: Weekday Home Cooks, Household Planners.
- **Features**: 7-day calendar grid (Breakfast, Lunch, Dinner, Snack slots), assign family recipe or free-text meal note, adjust planned servings per meal, copy previous week, drag/reassign meals between days, AI weekly meal suggestion draft, one-tap "Generate Shopping List from Week".
- **User Actions**: Open weekly planner, assign recipe to day/slot, adjust servings, ask AI to fill empty dinner slots, convert selected days into a shopping list.
- **Data Required**: `meal_plan_id`, `week_start_date`, `meal_date`, `slot_type`, `recipe_id` (nullable), `custom_title`, `servings_override`, `notes`.
- **Database Dependencies**: `meal_plans`, `meal_plan_items`, `recipes`, `recipe_ingredients`.
- **Backend Requirements**: Weekly plan upsert, ingredient aggregation engine (combines identical ingredients across recipes, scales by `servings_override / recipe.servings`, converts compatible units).
- **Frontend Pages/Screens**: Weekly Meal Calendar Screen, Day Detail Sheet, Recipe Picker Modal, Generate Shopping List Preview Dialog.
- **API / Service Requirements**: `/api/families/:id/meal-plans/*` (Web); `MealPlanRepository` (Android).
- **AI Involvement**: Optional weekly meal suggestion tool respecting family dietary preferences and avoiding consecutive repeats.
- **Security Requirements**: Family-scoped RLS/Rules; Viewer read-only.
- **Testing Requirements**: Date/timezone boundary tests, serving multiplier scaling, multi-recipe ingredient unit aggregation accuracy.
- **Dependencies**: Modules 2, 4, 7 (and optionally 5, 8).

---

## Module 7 — Shopping Manager (`P1` MVP Core + `P2` Meal Plan/Pantry Sync | `Planned`)
- **Objective**: Provide fast, collaborative, real-time grocery checklists automatically populated from recipes and meal plans.
- **Target User**: Home Cooks, Grocery Runners.
- **Features**:
  - *MVP*: Multiple family shopping lists (e.g., *"Weekly Groceries"*, *"Costco"*), one-tap add ingredients from any recipe (with serving scale), manual quick-add, automatic grocery aisle categorization (*Produce, Dairy, Spices, Pantry Staples, Bakery, Frozen, Other*), real-time collaborative checkoffs showing who checked an item, clear completed items.
  - *P2*: Auto-generation from 7-day Meal Plan with optional Pantry stock deduction and conflict preview.
- **User Actions**: Create list, add recipe ingredients, add manual item, check/uncheck items live in store, edit quantity, archive/clear checked items.
- **Data Required**: `shopping_list_id`, `name`, `status`, item `ingredient_name`, `quantity`, `unit`, `aisle_category`, `is_checked`, `checked_by`, `source_recipe_id`.
- **Database Dependencies**: `shopping_lists`, `shopping_list_items`, `recipes`, `recipe_ingredients`, `pantry_items` (P2).
- **Backend Requirements**: Real-time subscriptions (Supabase Realtime / Firestore `snapshots()`), atomic item-level checkoff updates (prevents full-list overwrite conflicts), ingredient consolidation helper.
- **Frontend Pages/Screens**: Shopping Lists Hub, Active Checklist Screen (Aisle-Grouped), Quick-Add Bar, Recipe-to-List Import Sheet.
- **API / Service Requirements**: `/api/families/:id/shopping-lists/*` + Realtime channel (Web); `ShoppingRepository` with item-document granularity (Android).
- **AI Involvement**: Optional aisle categorization for unrecognized custom items and smart consolidation suggestions.
- **Security Requirements**: Family-scoped RLS/Rules; Editor+ can add/check; Viewer read-only (configurable per family preference).
- **Testing Requirements**: Concurrent two-user checkoff simulation, duplicate ingredient merging, offline checkoff resilience (P2).
- **Dependencies**: Modules 1, 2, 4 (and 6, 8 in P2).

---

## Module 8 — Pantry Manager (`P2` | Phase 6 | `Planned`)
- **Objective**: Track available home ingredients, minimize food waste via expiry tracking, and power pantry-aware cooking recommendations.
- **Target User**: Weekday Home Cooks, Budget-Conscious Households.
- **Features**: Add/edit/consume pantry items (manual, voice/AI bulk add, or move checked shopping items into pantry), storage location (*Fridge, Freezer, Pantry, Spice Rack*), quantity & low-stock threshold, expiry date tracking with visual freshness badges (*Fresh, Expiring Soon, Expired*), "What can I cook?" launcher.
- **User Actions**: Log pantry items, mark item low/empty, transfer purchased groceries to pantry, filter expiring items, ask AI for recipes using expiring items.
- **Data Required**: `pantry_item_id`, `name`, `normalized_name`, `quantity`, `unit`, `location`, `expires_at`, `low_stock_threshold`.
- **Database Dependencies**: `pantry_items`, `shopping_list_items` (transfer link), `recipes`.
- **Backend Requirements**: Expiry query filters, shopping-to-pantry batch transfer, pantry-recipe ingredient matching query.
- **Frontend Pages/Screens**: Pantry Inventory Screen (grouped by location), Expiring Soon Banner, Add/Edit Pantry Item Sheet.
- **API / Service Requirements**: `/api/families/:id/pantry/*` (Web); `PantryRepository` (Android).
- **AI Involvement**: Powers Journey I (*"What can I cook with available ingredients?"*) and smart pantry deduction suggestions when generating shopping lists.
- **Security Requirements**: Family-scoped RLS/Rules.
- **Testing Requirements**: Expiry date calculations, shopping-to-pantry transfer atomicity, pantry-recipe match ranking.
- **Dependencies**: Modules 2, 4, 5, 7.

---

## Module 9 — Cook Mode (`P2` | Phase 7 | `Planned`)
- **Objective**: Deliver a distraction-free, hands-friendly step-by-step cooking view built for real kitchen conditions.
- **Target User**: Active Cooks in the kitchen.
- **Features**: High-contrast dark/warm display with `KEEP_SCREEN_ON` wake lock, large legible step typography, interactive ingredient checklist side-drawer/sheet, automatic detection of step durations into one-tap concurrent countdown timers, voice commands (*"Next step"*, *"Repeat"*, *"Start timer"*), quick AI sous-chef Q&A (*"I'm out of buttermilk, what can I use?"*).
- **User Actions**: Launch Cook Mode from any recipe, swipe/tap/speak next step, check off used ingredients, start/pause multiple timers, ask quick substitution question, exit Cook Mode.
- **Data Required**: Read-only recipe steps, scaled ingredients, local active timer state, cooking session progress.
- **Database Dependencies**: Reads `recipes`, `recipe_ingredients`, `recipe_steps`.
- **Backend Requirements**: Primarily client-side state; optional AI substitution query via Module 5.
- **Frontend Pages/Screens**: Full-Screen Cook Mode View, Active Timers Bar, Ingredients Peek Sheet.
- **API / Service Requirements**: Android WakeLock / Screen Wake Lock API (Web), local timer notifications / audio chime, SpeechRecognizer / Web Speech API.
- **AI Involvement**: Contextual on-demand cooking Q&A grounded in the currently active step and recipe.
- **Security Requirements**: Microphone permission requested only when voice control is toggled on.
- **Testing Requirements**: Multi-timer accuracy, screen wake lock release on exit, orientation/tablet split-view layout.
- **Dependencies**: Modules 4, 5.

---

## Module 10 — Family Memories (`P3` | Phase 7 | `Planned`)
- **Objective**: Preserve the emotional heritage behind family recipes — who taught the dish, vintage photos, stories, and short audio clips.
- **Target User**: Family Archivists, Multi-Generational Relatives.
- **Features**: Attach "Story Behind This Dish" narratives, contributor attribution (*"Nani's 1978 Recipe"*), vintage/family gathering photo timeline per recipe, short voice recordings (≤3 min) with opt-in storage, family cooking notes/comments (*"Added extra cardamom for Diwali 2026"*).
- **User Actions**: Add story note, attach heirloom photo, record/play voice memory, tag contributor name/generation.
- **Data Required**: `memory_id`, `recipe_id`, `story_text`, `contributor_label`, `media_url`, `audio_url`, `recorded_year`, `created_by`.
- **Database Dependencies**: `recipe_media` (extended metadata) + optional `recipe_memories` table (or structured `memories` field), `recipes`, `activity_logs`.
- **Backend Requirements**: Private audio/image upload validation, signed streaming URLs, storage quota enforcement per family.
- **Frontend Pages/Screens**: Recipe Memories Tab, Family Heritage Timeline, Audio Memory Recorder/Player.
- **API / Service Requirements**: Private media upload/signed download endpoints.
- **AI Involvement**: Optional transcription of recorded voice memories into searchable story captions (user-initiated).
- **Security Requirements**: Strict private family access only; audio files encrypted at rest and deleted cleanly upon user/family deletion.
- **Testing Requirements**: Audio duration cap enforcement, private signed URL expiration, cleanup on recipe/account deletion.
- **Dependencies**: Modules 2, 4, 17.

---

## Module 11 — Notifications (`P2` | Phase 8 | `Planned`)
- **Objective**: Deliver timely, non-intrusive reminders for family collaboration, grocery trips, expiring pantry items, and scheduled meal suggestions.
- **Target User**: All active family members.
- **Features**: In-app notification inbox with unread count, push notifications (FCM on Android, Web Push on PWA), email notifications (invites & security alerts only), granular per-category opt-in/opt-out and quiet hours.
- **User Actions**: View inbox, mark read/all read, tap notification to deep-link to screen, toggle notification categories and quiet hours.
- **Data Required**: `notification_id`, `user_id`, `family_id`, `type`, `title`, `body`, `deep_link`, `read_at`, `created_at`.
- **Database Dependencies**: `notifications`, `user_preferences`.
- **Backend Requirements**: Event-driven notification creation, FCM/Web Push token registry, quiet-hours suppression logic.
- **Frontend Pages/Screens**: Notification Center Screen/Drawer, Notification Preferences Section in Settings.
- **API / Service Requirements**: FCM (Android), Web Push VAPID (Web), transactional email provider for invites.
- **AI Involvement**: Delivers summaries when an automated AI meal suggestion draft is ready for review.
- **Security Requirements**: Runtime `POST_NOTIFICATIONS` permission on Android 13+; push payloads contain minimal PII (no full sensitive contents on lock screens).
- **Testing Requirements**: Deep-link routing, quiet-hours suppression, permission-denied graceful fallback to in-app inbox.
- **Dependencies**: Modules 1, 2, 12 (and 7, 8, 13 as producers).

---

## Module 12 — Settings & Personalization (`P1` Essential / `P2` Extended | `Planned`)
- **Objective**: Let each user customize units, dietary filters, visual theme, language, and AI behavior preferences.
- **Target User**: All authenticated users.
- **Features**: Profile name/avatar editing, measurement unit system (`metric` / `imperial` / `original`), dietary preferences & allergen alerts (e.g., vegetarian, nut allergy, gluten-free — surfaced to AI with safety disclaimers), light/dark/system theme toggle, language preference (i18n-ready), AI voice retention toggle, notification preferences (P2).
- **User Actions**: Edit profile, switch units, configure allergens/dietary profile, toggle theme, manage privacy/export/deletion links.
- **Data Required**: `user_id`, `unit_system`, `dietary_tags[]`, `allergens[]`, `theme_mode`, `locale`, `retain_voice_clips`, `notification_prefs`.
- **Database Dependencies**: `profiles`, `user_preferences`.
- **Backend Requirements**: User-scoped preferences read/update; immediate propagation to AI context builder.
- **Frontend Pages/Screens**: Settings Screen, Dietary & Allergen Profile Sheet, Account & Privacy Screen.
- **API / Service Requirements**: `GET/PATCH /api/me/preferences` (Web); DataStore cache + Firestore user preferences sync (Android).
- **AI Involvement**: AI reads `unit_system`, `dietary_tags`, and `allergens` as grounding constraints on every prompt.
- **Security Requirements**: Strictly self-owned (`auth.uid == user_id`).
- **Testing Requirements**: Unit preference persistence across sessions, dietary tags reflected in AI prompt context.
- **Dependencies**: Module 1.

---

## Module 13 — Automation Engine (`P3` | Phase 8 | `Planned`)
- **Objective**: Automate repetitive weekly kitchen routines through transparent, user-controlled rules with full execution auditability.
- **Target User**: Family Owners & Admins.
- **Features**: Rule builder with preset templates (*Weekly Meal Plan Draft every Sunday*, *Expiring Pantry Digest every Wednesday*, *Low-Stock Shopping Prompt*), schedule/event triggers, enable/pause toggle, manual "Run Now" test, execution history log with status/error details, circuit-breaker auto-pause after 3 consecutive failures.
- **User Actions**: Enable preset automation, configure schedule/parameters, review generated draft, pause/delete rule, inspect execution logs.
- **Data Required**: `rule_id`, `family_id`, `trigger_type`, `schedule_cron`, `action_type`, `config_json`, `is_enabled`, `last_run_at`, execution status logs.
- **Database Dependencies**: `automation_rules`, `automation_executions`, `notifications`, `activity_logs`.
- **Backend Requirements**: Idempotent background scheduler/worker (Vercel Cron / Supabase Edge Cron / Cloud Scheduler), per-family execution quotas, retry with exponential backoff, never performs destructive mutations automatically (creates *drafts/notifications* only).
- **Frontend Pages/Screens**: Automations Hub, Rule Configuration Modal, Execution Log Inspector.
- **API / Service Requirements**: `/api/families/:id/automations/*`, secured internal cron webhook with HMAC/secret verification.
- **AI Involvement**: Invokes AI Kitchen Agent in non-interactive draft mode (e.g., generating a suggested weekly meal plan awaiting approval).
- **Security Requirements**: Only family `owner`/`admin` can create/modify rules; cron endpoints reject unauthenticated public callers; strict per-family daily run caps to prevent cost runaway.
- **Testing Requirements**: Idempotency (no duplicate runs), timezone schedule accuracy, failure circuit-breaker test, permission enforcement.
- **Dependencies**: Modules 2, 5, 6, 8, 11.

---

## Module 14 — Administration & Security (`P0` Foundation / `P2` Full Admin | `Planned`)
- **Objective**: Provide family governance, immutable audit trails, privacy compliance (data export & account deletion), and operational security controls.
- **Target User**: Family Owners/Admins (workspace governance) and All Users (account export/deletion).
- **Features**: Role & permission matrix enforcement, Family Activity & Audit Log viewer, full Family Cookbook JSON export (Owner), individual Account Deletion workflow (anonymizes/removes personal PII while handling sole-owner family transfer or deletion cleanly), invite revocation, rate-limit & abuse protection.
- **User Actions**: Inspect family audit log, revoke pending invites, export family data, request account deletion.
- **Data Required**: `activity_logs`, `invitations`, export job metadata.
- **Database Dependencies**: `activity_logs` + read/cascade access across all 23 tables.
- **Backend Requirements**: Centralized audit logger helper, transactional account deletion service, rate-limit middleware, export serializer.
- **Frontend Pages/Screens**: Family Admin & Audit Log Screen, Privacy & Data Management Screen.
- **API / Service Requirements**: `/api/families/:id/audit-logs`, `/api/families/:id/export`, `DELETE /api/me/account`.
- **AI Involvement**: Logs all AI action executions (`ai_draft_saved`, `ai_action_confirmed`) into `activity_logs`.
- **Security Requirements**: Re-authentication required before account deletion or ownership transfer; audit logs are append-only (no client update/delete).
- **Testing Requirements**: Sole-owner deletion blocker, full PII scrub verification, append-only audit log enforcement.
- **Dependencies**: Modules 1, 2.

---

## Supporting Modules Identified During Discovery (Essential Gaps Filled)

### Module 15 — Onboarding & Data Portability (`P1` Onboarding / `P2` Portability | `Planned`)
- **Objective**: Eliminate blank-canvas drop-off for new families and prevent lock-in.
- **Features**: 3-step guided setup (*Name your family → Set dietary/unit preferences → Add your first recipe via AI or Photo*), optional interactive sample recipe walkthrough (clearly marked as removable starter guide, never fake user data), JSON/Markdown cookbook export (P2).
- **Dependencies**: Modules 1, 2, 4, 5, 12.

### Module 16 — Search, Filtering & Tagging Engine (`P1` | MVP | `Planned`)
- **Objective**: Let users find any family dish in under 2 seconds by title, ingredient, category, tag, prep time, or contributor.
- **Features**: Instant search bar with PostgreSQL `tsvector`/GIN full-text index (Web) and normalized tokenized search keywords (Android), multi-facet filter chips (*<30 min, Vegetarian, Breakfast, Favorites*), collection filtering.
- **Dependencies**: Module 4.

### Module 17 — Media Processing Pipeline (`P1` | MVP | `Planned`)
- **Objective**: Handle recipe photographs safely, fast, and cheaply across mobile and web.
- **Features**: Zero-permission Android Photo Picker (`PickVisualMedia`), client-side resize/compression (max 1600px, WebP/JPEG ≤1.5 MB), EXIF metadata & GPS coordinate stripping before upload, MIME & magic-byte validation, private bucket storage with short-lived signed URLs, orphan media cleanup on recipe deletion.
- **Dependencies**: Modules 2, 4, 5, 10.

### Module 18 — Offline Cache & Sync Reconciliation (`P2` | Phase 6/9 | `Planned`)
- **Objective**: Keep saved recipes readable in low-signal kitchens and allow grocery list checkoffs inside basement supermarkets.
- **Features**: Firestore native offline persistence / Room local cache (Android) and PWA Service Worker + IndexedDB cache (Web); queued item-level shopping checkoffs replaying deterministically upon reconnect with clear "Offline — changes will sync" indicator.
- **Dependencies**: Modules 4, 7, 9.
