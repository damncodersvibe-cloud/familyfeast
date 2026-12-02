# FAMILY FEAST — TASK BACKLOG, WORKFLOW & CRITICAL PATH

> **Document Status:** `Active (Phases 1–5 Complete)`  
> **Implementation Status:** `Phases 0, 1, 2, 3, 4A & 5 Completed — Production Deployment Intentionally Deferred`  
> **Workflow Recommendation:** Lightweight **Kanban Board** (GitHub Projects / Linear / Markdown Board) with a strict **WIP Limit of 2 active tasks** for a solo developer.

---

## 1. Task Status Definitions & Transition Policy

| Status | Meaning | Entry Criteria | Exit Criteria |
| :--- | :--- | :--- | :--- |
| **`Backlog`** | Identified scope not yet ready for active sprint | Task defined with ID, Phase, Priority, Description | Dependencies resolved & Acceptance Criteria crisp |
| **`Ready`** | Actionable, unblocked, sized ≤2 dev days | All upstream dependencies `Completed` | Developer actively pulls into today's session |
| **`In Progress`** | Actively being coded/built (Max WIP = 2) | Pull from `Ready` | Implementation builds cleanly & meets all Acceptance Criteria |
| **`Code Review`** | Self-review (solo) or PR review (team) | Feature working locally; diff inspected for security/style | Zero lint/compile issues; security invariants verified |
| **`Testing`** | Automated + manual journey verification | Passed Code Review | Unit, Rules/RLS, and target User Journey tests pass |
| **`Blocked`** | Waiting on external decision, quota, or dependency | Explicit blocker documented with owner & unblock date | Blocker resolved → return to `Ready` or `In Progress` |
| **`Completed`** | Verified, documented, and merged/committed | Passed `Testing` + docs/changelog updated | Immutable unless reopened by regression bug |

---

## 2. Critical Path & Dependency Map

```mermaid
flowchart LR
    FF001["FF-001/002<br/>Identity & Build"] --> FF003["FF-003/005<br/>Theme & Nav Shell"]
    FF003 --> FF006["FF-006/008<br/>Backend + Auth Gate"]
    FF006 --> FF009["FF-009/011<br/>Multi-Family + Switcher"]
    FF009 --> FF012["FF-012/015<br/>Invites + RBAC Rules"]
    FF012 --> FF016["FF-016/019<br/>Recipe CRUD + Versioning"]
    FF016 --> FF022["FF-022/024<br/>Media + Search"]
    FF016 --> FF028["FF-028/030<br/>AI Agent + Draft Gate"]
    FF022 --> FF032["FF-032<br/>Photo OCR Recipe"]
    FF028 --> FF032
    FF028 --> FF034["FF-034<br/>Voice Recipe"]
    FF016 --> FF037["FF-037/041<br/>MVP Shopping Manager"]
    FF032 --> FF042["FF-042/046<br/>MVP Hardening & Launch"]
    FF034 --> FF042
    FF037 --> FF042
    FF042 --> P5["Phase 5: Meal Planner<br/>(FF-047..051)"]
    P5 --> P6["Phase 6: Pantry + Plan→List<br/>(FF-052..056)"]
    FF042 --> P7["Phase 7: Cook Mode & Memories<br/>(FF-057..061)"]
    P6 --> P8["Phase 8: Automation & Notifs<br/>(FF-062..066)"]
    P7 --> P9["Phase 9/10: Audit & GA<br/>(FF-067..072)"]
    P8 --> P9
```

**Critical Path (Longest Blocking Chain to MVP):**  
`FF-001 → FF-003 → FF-006 → FF-009 → FF-015 → FF-016 → FF-028 → FF-030 → FF-032 → FF-042 → FF-046` (~42 dev days solo).

---

## 3. Prioritized Master Task Backlog

> **Legend:** Owner defaults to `Solo Dev (Unassigned)` until Phase 1 starts. Testing Status: `Not Started` (`Planned`) for all future implementation tasks.

### Phase 0 — Discovery & Architecture (`Completed`)
| Task ID | Title & Description | Phase | Priority | Status | Effort | Dependencies | Acceptance Criteria | Owner | Testing Status |
| :--- | :--- | :---: | :---: | :---: | :---: | :--- | :--- | :---: | :---: |
| `FF-000` | **Complete 18-Document Discovery & Architecture Suite** — Produce consistent product, technical, DB, AI, security, UX, roadmap, and routine docs. | P0 | P0 | `Completed` | 2d | None | All 18 files agree 100%, zero fake implementation claims, user approved Phase 1 start. | Architect / PM | `N/A (Docs)` |

### Phase 1 — Setup & Design System (`MVP` | `Completed`)
| Task ID | Title & Description | Phase | Priority | Status | Effort | Dependencies | Acceptance Criteria | Owner | Testing Status |
| :--- | :--- | :---: | :---: | :---: | :---: | :--- | :--- | :---: | :---: |
| `FF-001` | **Project Identity & Build Config** — Unique Android `applicationId` (`com.aistudio.familyfeast.kxrmvq`), app name (`Family Feast`), `settings.gradle.kts`, clean build baseline. | P1 | P0 | `Completed` | 0.5d | `FF-000` | Clean compile; zero hardcoded secrets; signing configs preserved. | Solo Dev | `Verified` |
| `FF-002` | **Custom Adaptive Launcher Icon & Hero Artwork** — Custom Family Feast adaptive launcher icon + density PNGs + Neon Editorial hero art (`img_family_kitchen_hero.jpg`). | P1 | P0 | `Completed` | 0.5d | `FF-001` | Custom adaptive icon renders cleanly; no default green Android icon. | Solo Dev | `Verified` |
| `FF-003` | **Design System Tokens & Bundled Typography** — Bundled `Outfit`, `Plus Jakarta Sans`, `JetBrains Mono` in `res/font/`; Neon Dark + Warm Cream light `FamilyFeastTheme`. | P1 | P0 | `Completed` | 1d | `FF-001` | Semantic M3 tokens & extended pastel card palette implemented. | Solo Dev | `Verified` |
| `FF-004` | **Core Reusable Component Library** — `FamilyFeastComponents.kt` with buttons, pastel cards, workspace switcher pill, role badges, banners, pickers, ≥48dp targets & `testTag`s. | P1 | P1 | `Completed` | 1d | `FF-003` | Renders cleanly in dark & light themes with accessibility labels. | Solo Dev | `Verified` |
| `FF-005` | **Adaptive Navigation Shell & Insets** — `enableEdgeToEdge()`, `FloatingNavPillBar` (`navigationBarsPadding()`), Tablet `NavigationRail`, and `BackHandler`. | P1 | P0 | `Completed` | 1d | `FF-004` | Zero notch/system-bar clipping; back stack returns cleanly to Home. | Solo Dev | `Verified` |

### Phase 2 — Authentication & Multi-Family Workspaces (`MVP` | `Completed`)
| Task ID | Title & Description | Phase | Priority | Status | Effort | Dependencies | Acceptance Criteria | Owner | Testing Status |
| :--- | :--- | :---: | :---: | :---: | :---: | :--- | :--- | :---: | :---: |
| `FF-006` | **Backend Provisioning & App Check Wiring** — Provisioned Firebase (`firestore` + `ai_logic`, named DB); wired `configureAppCheck(this, intent)` first in `MainActivity.onCreate()`. | P2 | P0 | `Completed` | 1d | `FF-005` | Named Firestore DB configured; App Check runs before UI/ViewModels. | Solo Dev | `Verified` |
| `FF-007` | **Authentication Flow & Auth Gate** — Credential Manager Google Sign-In (`GetSignInWithGoogleOption` + `GetGoogleIdOption`), `AuthScreen`, recovery help sheet, `key(uid)` Auth Gate, `NonCancellable` sign-out. | P2 | P0 | `Completed` | 1d | `FF-006` | Zero anonymous/dummy auth; cancel handled cleanly; unauth never opens listeners. | Solo Dev | `Verified` |
| `FF-008` | **Profile & User Preferences Bootstrap** — Auto-create `/users/{uid}` profile + editable display name, unit system, and live theme mode (`SettingsScreen.kt`). | P2 | P0 | `Completed` | 0.5d | `FF-007` | Returning user loads existing profile; new user gets defaults. | Solo Dev | `Verified` |
| `FF-009` | **Family Schema Blueprint & Security Rules** — Authored `firebase-blueprint.json`, hardened `/firestore.rules`, and PostgreSQL RLS migration `supabase/migrations/0001_phase2_auth_workspaces.sql`. | P2 | P0 | `Completed` | 1d | `FF-008` | Default-deny rules enforce membership, RBAC, and zero `get()` in list rules. | Solo Dev | `Passed (8/8)` |
| `FF-010` | **Create Family & Guided Onboarding Flow** — Atomic creation of `/families/{id}`, owner `/members/{uid}`, audit log, active family pref, plus `FamilyOnboardingScreen`. | P2 | P0 | `Completed` | 1d | `FF-009` | Creator enters workspace as Owner; atomic batch prevents orphan docs. | Solo Dev | `Verified` |
| `FF-011` | **Multi-Family Workspace Switcher** — `WorkspaceSwitcherPill` + `WorkspaceSwitcherBottomSheet` switching workspaces without logout and clearing scoped state before re-subscribing. | P2 | P0 | `Completed` | 1d | `FF-010` | Active family persisted in DataStore + Firestore; zero stale cross-family data. | Solo Dev | `Verified` |
| `FF-012` | **Secure Tokenized Family Invitations** — 60-bit `SecureRandom` codes (`FF-XXXX-XXXX-XXXX`), SHA-256 deterministic IDs, 72h expiry, single-use terminal lock, share sheet, accept/reject/revoke. | P2 | P0 | `Completed` | 1.5d | `FF-011` | Role server-locked; expired/reused/unverified invites rejected by rules. | Solo Dev | `Passed` |
| `FF-013` | **Member & Role Management Screen** — `MembersAndInvitesScreen.kt` supporting Owner/Editor/Viewer RBAC, role toggles, member removal, leave workspace, transfer ownership, sole-owner delete. | P2 | P1 | `Completed` | 0.5d | `FF-012` | Sole owner cannot leave without transfer; Editor/Viewer writes denied server-side. | Solo Dev | `Passed` |
| `FF-014` | **Append-Only Activity & Audit Logger** — Atomic audit log writes across workspace mutations; `allow update, delete: if false` in rules. | P2 | P0 | `Completed` | 0.5d | `FF-009` | Clients cannot update or delete audit entries. | Solo Dev | `Passed` |
| `FF-015` | **Phase 2 Automated Rules Verification & Deploy** — Executed `firestore.test.js` (8/8 passed on emulator port 8085), JVM/Robolectric tests, parity scan, and deployed verified rules via `fax.DeployRules`. | P2 | P0 | `Completed` | 1d | `FF-013`, `FF-014` | 100% pass on unauth, cross-family, and role-escalation denial tests; rules live. | Solo Dev | `Passed` |

### Phase 3 — Recipe Management, Photos, Search & Home Dashboard (`MVP` | `Completed`)
| Task ID | Title & Description | Phase | Priority | Status | Effort | Dependencies | Acceptance Criteria | Owner | Testing Status |
| :--- | :--- | :---: | :---: | :---: | :---: | :--- | :--- | :---: | :---: |
| `FF-016` | **Recipe Data Layer & Rules Parity** — Implemented `Phase3Models.kt`, `RecipeRepository.kt`, `RecipeViewModel.kt`, extended `firestore.rules`, `firebase-blueprint.json`, and `supabase/migrations/0002_phase3_recipes.sql`. | P3 | P0 | `Completed` | 1.5d | `FF-015` | Owner/Editor CRUD; Viewer published read-only; immutable `familyId` & versions. | Solo Dev | `Passed (12/12)` |
| `FF-017` | **Recipe Library Grid/List & Pagination UI** — `RecipeVisualComponents.kt` and `RecipeDashboardScreen.kt` with responsive grid/list toggle, Load More pagination, empty/loading states. | P3 | P1 | `Completed` | 1d | `FF-016` | Real DB stats & cards; zero mock data; empty & loading states verified. | Solo Dev | `Passed` |
| `FF-018` | **Recipe Detail Screen & Cook Mode** — `RecipeDetailScreen.kt` (phone + tablet 2-pane) + `CookModeScreen` (wake lock + countdown timers) + native Share sheet + Shopping List push. | P3 | P1 | `Completed` | 1d | `FF-017` | All actions functional; Viewer hides edit/delete; 48dp touch targets. | Solo Dev | `Passed` |
| `FF-019` | **Recipe Editor (Draft & Publish) + Structured Ingredients & Steps** — `RecipeEditorScreen.kt` with group/qty/unit/prep/optional/reorder ingredients & timed steps with step photos. | P3 | P0 | `Completed` | 1.5d | `FF-016` | Incomplete recipes save as drafts; publishes create v1 snapshot atomically. | Solo Dev | `Passed` |
| `FF-020` | **Dynamic Servings Scaler** — `RecipeEngine.scaleQuantity` + `formatCulinaryQuantity` with live `- / +` & `½x / 1x / 2x` controls. | P3 | P1 | `Completed` | 0.5d | `FF-018` | Scales structured quantities cleanly without mutating stored recipe. | Solo Dev | `Passed` |
| `FF-021` | **Immutable Recipe Version History & Restore** — Automatic revision snapshots on create/meaningful edits + `VersionHistorySheet` + confirmed restore preserving history. | P3 | P1 | `Completed` | 1d | `FF-019` | Prior versions immutable (`allow update, delete: if false`); restore creates new revision. | Solo Dev | `Passed` |
| `FF-022` | **Private Media Pipeline & Photo Gallery** — Zero-permission `PickVisualMedia` / `PickMultipleVisualMedia`, `ImageProcessor.kt` MIME/size validation, EXIF GPS stripping, compression, gallery. | P3 | P1 | `Completed` | 1.5d | `FF-019` | Rejects >10 MB or invalid MIME; strips EXIF GPS; private family RBAC enforced. | Solo Dev | `Passed` |
| `FF-023` | **Instant Search & Multi-Facet Filter/Sort Engine** — `RecipeEngine.filterAndSortRecipes` supporting combinable search, category, cuisine, difficulty, prep/cook times, dietary, ingredient, tag, contributor, favourites, draft/published, and 5 sorts. | P3 | P1 | `Completed` | 1d | `FF-017` | Combinable filters & sorting verified by unit tests. | Solo Dev | `Passed` |
| `FF-024` | **Favorites & Custom Family Collections** — Per-user favourite toggles + `CollectionsScreen` with presets, CRUD, assignment, and recipe reordering. | P3 | P1 | `Completed` | 1d | `FF-017` | Favourites scoped per user; collections shared across family with Owner/Editor writes. | Solo Dev | `Passed` |
| `FF-025` | **Live Recipe Home Dashboard** — Real DB statistics strip, Recently Added, Favourites, Collections, Family Contributions, and Shopping List sheet. | P3 | P1 | `Completed` | 1d | `FF-024` | Zero stale data across workspace switch; zero fake data. | Solo Dev | `Passed` |
| `FF-026` | **Essential Settings & Personalization** — Metric/imperial unit system, display name, and live dark/light/system theme toggle (`SettingsScreen.kt`). | P3 | P1 | `Completed` | 1d | `FF-008` | Persists across restarts via DataStore + Firestore. | Solo Dev | `Verified` |
| `FF-027` | **Phase 3 QA, Rules Deploy & Completion Report** — 12/12 Firestore rules tests, JVM/Robolectric tests, clean compile, rules deployed via `fax.DeployRules`, `PHASE_3_COMPLETION_REPORT.md`. | P3 | P1 | `Completed` | 1d | `FF-025`, `FF-026` | Zero P0/P1 defects; Phase 4 not started. | Solo Dev | `Passed` |

### Phase 4 — AI Kitchen Agent (`4A Completed`) & Enhanced Shopping Manager (`4B Planned`)
| Task ID | Title & Description | Phase | Priority | Status | Effort | Dependencies | Acceptance Criteria | Owner | Testing Status |
| :--- | :--- | :---: | :---: | :---: | :---: | :--- | :--- | :---: | :---: |
| `FF-028` | **AI Orchestrator & Strict JSON Recipe Schema** — Replaceable `AiProvider` + lazy `FirebaseGeminiAiProvider` (`Firebase.ai`, `gemini-3.8-flash`, `Schema.obj`), `AiPromptManager` (`v4.0-family-feast`), `AiResponseValidator`, 60s timeout & retry. | P4A | P1 | `Completed` | 1.5d | `FF-016`, `FF-026` | Strict JSON schema parse; missing fields tracked with provenance; `CancellationException` preserved. | Solo Dev | `Passed` |
| `FF-029` | **AI Kitchen Agent Chat UI & Persistence** — Adaptive `AiAssistantScreen` (split panel on tablet, chat/draft toggle on phone), `AiAssistantQuickSheet`, floating AI button, user-private `aiConversations`/`aiMessages` persistence, 10-turn sliding window & condensation. | P4A | P1 | `Completed` | 1.5d | `FF-028` | Workspace switch wipes state cleanly; retry + error recovery banner verified. | Solo Dev | `Passed` |
| `FF-030` | **Interactive Draft Card, Manual-Edit Lock & Human Approval Gate** — `AiLiveDraftPanel` with provenance pills, manual-edit lock preservation (`mergeDraftPreservingManualEdits`), explicit Save Draft / Publish / Approve-Reject action gates. | P4A | P0 | `Completed` | 1.5d | `FF-029` | Zero writes before user tap; manual edits preserved across follow-up turns; Viewer blocked client & server-side. | Solo Dev | `Passed` |
| `FF-031` | **Clarifying Question Loop, Rate Limiting & Telemetry** — Targeted follow-up spotlight, `AiRateLimiter` (30/hr, 100/day, 15 vision/day), append-only `aiUsageLogs` & `aiActionLogs`, RBAC + cross-family denial tests. | P4A | P1 | `Completed` | 1d | `FF-030` | Rate limits enforced cleanly; 14/14 Firestore rules tests passed & deployed live. | Solo Dev | `Passed (14/14)` |
| `FF-032` | **Multi-Photo Recipe OCR Pipeline** — Multi-image upload strip (up to 4 photos via zero-permission Photo Picker), multimodal `content { text; image }`, raw OCR text & uncertainty flags viewer in live draft panel. | P4A | P1 | `Completed` | 1.5d | `FF-022`, `FF-030` | Extracts structured recipes from photos while preserving uncertainty markers & raw text. | Solo Dev | `Passed (Mocked Provider)` |
| `FF-033` | **12-Tool Registry & Pantry Inventory** — Allow-listed `AiToolRegistry` (cookbook search, draft create/update, detail lookup, ingredient match, scaling, substitutions, meal suggestions, pantry read, shopping proposal/approval, preferences) + Pantry Manager dialog. | P4A | P1 | `Completed` | 1d | `FF-032` | Distinguishes `IN YOUR COOKBOOK` vs `NEW AI IDEA`; forbidden tools denied & logged. | Solo Dev | `Passed` |
| `FF-034` | **Voice-to-Recipe Capture (Journey E)** — `VoiceInputController` (`SpeechRecognizer`), runtime `RECORD_AUDIO` permission request, 8 language options, editable transcript review before submission, graceful text fallback. | P4A | P1 | `Completed` | 1.5d | `FF-030` | Mic denied falls back to text cleanly; raw audio never stored permanently. | Solo Dev | `Verified (Build + Fallback)` |
| `FF-035` | **AI Substitution, Scaling & Cooking Q&A Mode** — Contextual Q&A grounded in family cookbook, pantry, and dietary/allergen profile with automatic allergen verification disclaimer enforcement. | P4A | P1 | `Completed` | 1d | `FF-029` | Allergen queries automatically enforce verification disclaimer; never guarantees allergen safety. | Solo Dev | `Passed` |
| `FF-036` | **AI Safety, Engine & UI Test Suite + Docs** — `AiPhase4EngineTest.kt` (10 tests), `Phase4UiRobolectricTest.kt` (2 Compose UI tests), `firestore.test.js` (14 rules tests), `0003_phase4_ai_agent.sql`, 6 AI docs, and `PHASE_4_COMPLETION_REPORT.md`. | P4A | P1 | `Completed` | 1d | `FF-034`, `FF-035` | 32/32 JVM/Robolectric + 14/14 Firestore rules tests pass; clean compile; zero API key leaks. | Solo Dev | `Passed (32/32)` |
| `FF-037` | **Shopping Lists Data Layer & Rules** — `shoppingLists` & item-level `items` schema, `0004_phase5_smart_kitchen.sql`, Firestore rules & emulator tests. | P5 | P1 | `Completed` | 1d | `FF-015` | Item-level updates avoid overwrite conflicts; Viewer read-only. | Solo Dev | `Passed (16/16)` |
| `FF-038` | **Deterministic Unit Normalization & Aisle Classifier** — `SmartKitchenEngine` merges compatible quantities (`g↔kg`, `ml↔l`, `tsp↔tbsp`), preserves incompatible units with warnings, classifies grocery aisles. | P5 | P1 | `Completed` | 1.5d | `FF-037` | 100% unit test coverage on normalization & multi-unit merge edge cases. | Solo Dev | `Passed` |
| `FF-039` | **Multi-List Shopping Checklist UI + Undo + Budget (INR)** — Category-grouped list, INR default configurable currency, member assignment, Undo banner, native share, trip history. | P5 | P1 | `Completed` | 1.5d | `FF-038` | Verified in `Phase5UiRobolectricTest.kt`. | Solo Dev | `Passed` |
| `FF-040` | **Meal Plan / Recipe → Non-Destructive Pantry Deduction Review** — Two-step review sheet comparing compatible pantry stock with per-item override toggles before creating a new list. | P5 | P1 | `Completed` | 1d | `FF-039` | Never auto-deducts pantry stock or overwrites existing lists. | Solo Dev | `Passed` |
| `FF-041` | **Pantry Inventory, Atomic Stock Ledger, Leftovers & Alerts** — Search/filter/expiry badges, negative-stock guard + Owner-only override, leftovers, food-safety reminders, idempotent alerts & preferences. | P5 | P1 | `Completed` | 2d | `FF-040` | Verified in JVM, Robolectric, and Firestore emulator suites. | Solo Dev | `Passed` |
| `FF-047`–`FF-051` | **Smart Meal Planner & AI Kitchen Intelligence** — Daily/Weekly/Monthly calendar, scheduling/edit/duplicate/move/reorder/history, intelligent recommendations, 5 new AI Phase 5 tools with approval gates. | P5 | P1 | `Completed` | 3d | `FF-036` | Zero auto-scheduling; COOKBOOK vs AI IDEA badges verified. | Solo Dev | `Passed` |
| `FF-042`–`FF-046` | **MVP Hardening, Security Penetration Audit, Accessibility & Pilot Release** — Full RLS/Rules audit, TalkBack/WCAG AA check, onboarding polish, backup/alerting setup, MVP launch. | P9A/10A | P0 | `Backlog` | 6d | `FF-051` | Zero P0/P1 bugs; security checklist 100% green; v1 MVP ready for real families. | Solo Dev | `Not Started` |

### Remaining Post-Phase 5 Roadmap (`P2` & `P3` | `Planned`)
| Task Range | Phase | Priority | Summary & Key Deliverables | Est. Effort | Dependencies | Status |
| :--- | :---: | :---: | :--- | :---: | :--- | :---: |
| `FF-057`–`FF-061` | **Phase 6** | P2/P3 | **Family Memories & Hands-Free Voice Cook Mode**: Story timelines, vintage photos, opt-in 3-min audio memories, voice step control. | 6d | `FF-051` | `Backlog` |
| `FF-062`–`FF-066` | **Phase 7** | P2/P3 | **Server-Side Scheduled Worker Deploy & Push Delivery**: Deploy Cloud Functions / `pg_cron` scheduled expiry workers, FCM push dispatch, i18n packs. | 6d | `FF-051` | `Backlog` |
| `FF-067`–`FF-070` | **Phase 8** | P2 | **Offline Sync, Data Export, Account Deletion & Full Audit**: Offline cookbook + queued grocery checkoffs, Family JSON export, transactional account deletion with sole-owner guard. | 7d | `FF-066` | `Backlog` |
| `FF-071`–`FF-072` | **Phase 9** | P1 | **GA Launch Readiness**: Production Firestore/SQL deployment, PITR restore drill, Play Store release, monitoring dashboards. | 4d | `FF-070` | `Backlog` |
