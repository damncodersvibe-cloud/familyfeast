# FAMILY FEAST — PHASED DEVELOPMENT ROADMAP

> **Document Status:** `Active (Phases 1–5 Complete)`  
> **Implementation Status:** `Phases 0, 1, 2, 3, 4A & 5 Completed — Production Deployment Intentionally Deferred`  
> **Solo Developer Assumptions:** 1 full-stack/mobile engineer, **4–6 focused development hours/day**, **5–6 working days/week** (~25–30 focused hrs/week).  
> **Team Assumptions (Comparison):** 3 engineers (1 Mobile/Frontend, 1 Backend/AI, 1 Full-Stack/QA) working full-time (35–40 focused hrs/week each).

---

## 1. Realistic Timeline Summary (Honest Effort Assessment)

> **Honest Scope Check:** At 4–6 focused solo hours/day, **30 calendar days is NOT sufficient to ship a hardened production MVP.** Day 30 realistically delivers a **Functional Core Alpha** (Phases 1–3 complete + Phase 4 AI Chef foundation underway). Shipping a polished, secure, real-world **Scoped MVP** (Auth + Multi-Family + Recipes + AI Kitchen Agent + Shared Shopping Lists + Hardening) requires **8–10 weeks solo (42–50 dev days)**.

| Milestone | Phases Included | Solo Dev Effort (4–6h/day) | Solo Calendar Time | 3-Person Team Time |
| :--- | :--- | :---: | :---: | :---: |
| **Phase 0: Discovery & Architecture** | Phase 0 | 2–3 days | Complete (Current) | Complete |
| **Milestone A: Core Cookbook Alpha** | Phases 1, 2, 3 + early 4 | 24–26 dev days | **~4.5 weeks (Day 30)** | ~1.5 weeks |
| **Milestone B: Scoped v1 MVP Launch** | Phases 1–4 + Shopping (6A) + Hardening (9A/10A) | **42–50 dev days** | **8–10 weeks** | **3.5–4.5 weeks** |
| **Milestone C: Connected Kitchen (v1.5)** | Phase 5 (Meal Plan) + Phase 6B (Pantry) + Phase 7 (Cook Mode & Memories) | +28–34 dev days | Weeks 11–16 | Weeks 5–7.5 |
| **Milestone D: Full 18-Module Product (v2.0)** | Phase 8 (Automation & Notifications) + Phase 9B/10B (Full Polish & GA) | +18–22 dev days | **Weeks 17–22 (Total 18–22 wks)** | **Weeks 8–10 (Total 8–10 wks)** |

---

## 2. Phase-by-Phase Execution Breakdown

### Phase 0: Product Discovery & Architecture (`P0` | `Completed`)
- **Objectives**: Align on product vision, dual-track architecture, database schema, AI guardrails, security posture, UX direction, and realistic timeline before writing code.
- **Deliverables**: Complete 18-document discovery suite (`docs/*.md`, `README.md`, `.env.example`).
- **Completion Condition**: Completed and approved.

---

### Phase 1: Project Setup, Foundation & Design System (`P0` | `Completed`)
- **Objectives**: Establish project scaffolding, custom branding/launcher icon, design tokens, typography, navigation shell, and automated test runner.
- **Features**: App identity (`com.aistudio.familyfeast.kxrmvq`, `Family Feast`) & custom adaptive launcher icon; Neon Editorial Kitchen Pop theme tokens (`DeepInk`, `NeonViolet`, `HotCoral`, `ElectricLime`, `SoftLavenderCard`, `SoftLimeCard`, `WarmHoneyCard`, `WarmCream` light mode); bundled `Outfit`, `Plus Jakarta Sans`, and `JetBrains Mono` typography; reusable component kit (`FamilyFeastComponents.kt`); adaptive `FloatingNavPillBar` + `NavigationRail` shell; hero artwork (`img_family_kitchen_hero.jpg`).
- **Verification**: Audited and remediated in `PHASE_1_VERIFICATION.md`.

---

### Phase 2: Authentication & Multi-Family Workspaces (`P0` | `Completed`)
- **Objectives**: Implement secure sign-in, multi-family workspace creation, Workspace Switcher, RBAC permissions, and tokenized family invitations.
- **Features**: Passwordless Google Sign-In via Credential Manager (`GetSignInWithGoogleOption` + `GetGoogleIdOption`), Auth Gate (`key(uid)`), `NonCancellable` sign-out, App Check (`configureAppCheck`), Profile & Preferences bootstrap, Atomic Create/Edit/Delete Family, Multi-Family Workspace Switcher with zero stale data bleed, 72h SHA-256 single-use expiring invitations (email & secret code), Owner/Editor/Viewer RBAC, Ownership Transfer, Append-Only Activity Logs, hardened `firestore.rules` (tested & deployed), plus PostgreSQL RLS migration (`supabase/migrations/0001_phase2_auth_workspaces.sql`).
- **Verification**: Documented in `PHASE_2_COMPLETION_REPORT.md`. Phase 3 remains `Planned` pending explicit go-ahead.

---

### Phase 3: Recipe Management, Photos, Search & Home Dashboard (`P0/P1` | `Completed`)
- **Objectives**: Deliver a rock-solid, joyful family cookbook with structured editing, private photo uploads, scaling, version history, search, collections, Cook Mode, and Recipe Dashboard.
- **Features**: Recipe Dashboard with real DB counts, recently added/favourites/collections/contributions, combinable search/filters/sorting, grid/list toggle & pagination; full Recipe Create/Edit with draft & publish support; structured ingredients (quantities, standard units, groups, prep notes, optional, reorder) & timed cooking steps with optional step photos; zero-permission Android Photo Picker (`PickVisualMedia`/`PickMultipleVisualMedia`) with EXIF GPS stripping & compression; live Servings Scaler with culinary fractions; Collections & Favourites; immutable `recipe_versions` history + safe restore; guided Cook Mode (wake lock + countdown timers); shopping list bridge preserving incompatible units; extended `firestore.rules` (12/12 tests passed & deployed via `fax.DeployRules`) and `supabase/migrations/0002_phase3_recipes.sql`.
- **Verification**: Documented in `PHASE_3_COMPLETION_REPORT.md`. Phase 4 remains `Planned` pending explicit go-ahead.

---

### Phase 4: AI Kitchen Agent (`P1` | `4A Completed`, `4B Planned`)
> *Note: Phase 4A (Advanced AI Kitchen Agent, Pantry Inventory, Structured Recipe Drafting, Multi-Photo OCR, Voice Dictation, Tool Calling, Human Approval Gates, Audit/Usage Telemetry, and Firestore/PostgreSQL Rules) is **Completed** and verified in `PHASE_4_COMPLETION_REPORT.md`. Dedicated Multi-List Shopping Manager enhancements (`4B`) and Phase 5 (Meal Planner) remain `Planned`.*

- **Objectives**: Build a production-oriented, modular AI Kitchen Agent integrated into Family Feast with structured outputs, multi-photo OCR, voice dictation, 12 allow-listed tools, strict truthfulness/approval gates, and full workspace isolation.
- **Delivered in Phase 4A**:
  - Modular AI engine (`com.example.ai`): replaceable `AiProvider` interface + live `FirebaseGeminiAiProvider` (`Firebase.ai` + `gemini-3.8-flash` + App Check, enforced `Schema.obj(...)` JSON schema, 60s timeout, cancellation safety, 1 transient retry); `AiPromptManager` (`v4.0-family-feast` with `<user_input>` prompt-injection delimiters & allergy rules); `AiContextBuilder` (RBAC/family scoping + 10-turn sliding window & condensation); `AiToolRegistry` (12 allow-listed tools with RBAC + scope enforcement + `AiActionLogRecord` audit trail); `AiRateLimiter` (30/hr, 100/day, 15 vision/day); `AiResponseValidator` (allergy disclaimer enforcement); `VoiceInputController` (`SpeechRecognizer` with 8 languages & text fallback); `AiRepository` (named Firestore DB + zero-Firestore Guest Mode); `AiAssistantViewModel`.
  - Adaptive UI (`AiAssistantScreen`, `AiAssistantQuickSheet`, `AiChatComponents`, `AiDraftPreviewComponents`, floating Neon Violet AI button + dedicated AI Chef tab): live editable draft preview with provenance pills, manual-edit lock preservation, OCR raw-text/uncertainty viewer, **`IN YOUR COOKBOOK`** vs **`NEW AI IDEA`** meal badges, interactive **Approve / Reject** action cards, multi-photo upload strip (up to 4), voice transcript review, conversation history, and pantry inventory manager.
  - Database & Security: `supabase/migrations/0003_phase4_ai_agent.sql`, `firebase-blueprint.json`, deployed `firestore.rules` (14/14 emulator tests passing), and 32/32 JVM/Robolectric tests passing.
- **Verification**: Documented in `PHASE_4_COMPLETION_REPORT.md`. Phase 5 remains `Planned` pending explicit go-ahead.

---

### Phase 4C / 9A / 10A: MVP Hardening & First Usable Release Gate (`P1` | `Planned`)
- **Objectives**: Essential Settings (metric/imperial units, dietary exclusions, theme), Onboarding polish, Security/RLS audit, bug bash, and MVP Beta Release.
- **Estimated Effort**: **6–8 dev days** (Solo ~1.5 weeks | Team ~3 days).
- **Completion Condition (MVP Launch Ready)**: Zero P0/P1 bugs, 100% passing security rules & core flow tests, documented privacy/allergen safeguards, real family dogfooding complete.

---

### Phase 5: Smart Kitchen Management System (`P1/P2` | `Completed` — Deployment Deferred)
- **Objectives**: Connect recipes, AI capabilities, meal planning, multi-list shopping, pantry inventory, leftovers, and idempotent kitchen alerts into one unified household platform.
- **Delivered in Phase 5**:
  - **Smart Meal Planner**: Daily/Weekly/Monthly calendar, prev/next week & Today navigation, custom meal categories, recipe & custom meal scheduling, edit/duplicate/move/reorder/history, deterministic pantry-aware recipe ranking, and approval-gated AI Meal Plan proposals (`COOKBOOK` vs `AI IDEA`).
  - **Multi-List Shopping System**: Multiple lists, INR (`₹`) default configurable currency (`INR`/`USD`/`EUR`/`GBP`), budget tracking, unit-safe compatible aggregation (`g↔kg`, `ml↔l`, `tsp↔tbsp`) preserving incompatible units with warnings, non-destructive two-step Pantry Deduction Review Dialog, one-tap check-off with Undo, member assignment, native share export, and opt-in pantry restock on trip completion.
  - **Pantry & Leftover Manager**: Search/category/expiry/low-stock filters, atomic concurrent-safe stock transactions with immutable `pantryTransactions` audit ledger, negative-stock protection with Owner-only admin override, leftover lifecycle tracking, and mandatory food-safety reminders.
  - **AI Kitchen Intelligence & Automation Events**: 5 new authorized AI tools, SHA-256 idempotent `notifications` & `automationEvents`, per-member `notificationPreferences` (`1..30` lead days + quiet hours), PostgreSQL migration `0004_phase5_smart_kitchen.sql`, and hardened `firestore.rules` (16/16 emulator tests passing; deployment intentionally skipped per Phase 5 instructions).
- **Verification**: Documented in `PHASE_5_COMPLETION_REPORT.md`.

---

### Phase 6: Pantry Manager & Meal-Plan-to-Shopping Intelligence (`P2` | Post-MVP | `Planned`)
- **Objectives**: Close the full kitchen loop by tracking home inventory, minimizing food waste, and auto-generating pantry-adjusted shopping lists from weekly meal plans.
- **Features**: Pantry inventory by storage location (*Fridge/Freezer/Pantry/Spices*); expiry dates & freshness badges; batch add via voice/AI or "Move Checked Groceries to Pantry"; **Meal Plan → Aggregated Shopping List** with optional pantry subtraction preview; AI **"What Can I Cook?"** grounded in family recipes + expiring pantry items.
- **Prerequisites**: Phases 4B & 5.
- **Estimated Effort**: **10 dev days** (Solo ~2 weeks | Team ~4–5 days).
- **Tests**: Multi-recipe unit aggregation & pantry diff accuracy tests; expiry date classification tests; pantry-to-recipe matching tests.
- **Acceptance Criteria**: Converting a 7-day meal plan generates an accurate deduplicated grocery list flagging pantry-covered items.
- **Risks**: Ingredient name synonym matching (*"scallions"* vs *"green onions"*) — mitigated via normalized alias dictionary + user preview.

---

### Phase 7: Cook Mode & Family Memories (`P2/P3` | Post-MVP | `Planned`)
- **Objectives**: Elevate in-kitchen execution and deepen emotional heritage preservation.
- **Features**:
  - *Cook Mode (P2)*: Full-screen Deep Ink high-contrast step view; `KEEP_SCREEN_ON` wake lock; inline one-tap concurrent timers; collapsible scaled ingredients drawer; voice step navigation (*"Next step"* / *"Repeat"*); step-aware AI substitution Q&A.
  - *Family Memories (P3)*: Story narratives, contributor/generation attribution, vintage photo timelines, opt-in 3-minute voice memory recordings with private signed playback.
- **Prerequisites**: Phase 3 & Phase 4A.
- **Estimated Effort**: **10 dev days** (6 days Cook Mode + 4 days Family Memories) (Solo ~2 weeks | Team ~4 days).
- **Tests**: Multi-timer background drift tests; wake-lock release lifecycle tests; audio size/duration cap & private URL expiration tests.
- **Acceptance Criteria**: Cook completes a multi-step recipe hands-free with running timers and attaches a family story/photo memory cleanly.
- **Risks**: Background timer reliability across Android OEM battery optimizations & iOS Safari PWA sleep.

---

### Phase 8: Automation Engine, Notifications & Localization (`P2/P3` | Post-MVP | `Planned`)
- **Objectives**: Automate recurring weekly planning/expiry digests transparently under owner/admin control and add push/in-app notifications.
- **Features**: Notification inbox + FCM / Web Push + quiet hours; Automation Hub with preset rules (*Weekly Meal Draft*, *Expiring Pantry Digest*, *Low-Stock Prompt*); idempotent scheduled cron worker; execution audit logs + 3-failure circuit breaker; i18n groundwork & initial second language pack.
- **Prerequisites**: Phases 5, 6.
- **Estimated Effort**: **10 dev days** (Solo ~2 weeks | Team ~4–5 days).
- **Tests**: Cron idempotency tests, timezone DST shift tests, circuit-breaker auto-pause test, notification deep-link routing.
- **Acceptance Criteria**: Enabled weekly meal rule fires once at scheduled local time, creates a pending draft without overwriting active plans, and notifies family admins.
- **Risks**: Duplicate triggers or runaway AI spend from buggy cron schedules (mitigated by unique idempotency keys + hard daily caps).

---

### Phase 9: Full Security Audit, Offline Sync & Performance Optimization (`P1/P2` | `Planned`)
- **Objectives**: Harden the complete 18-module product for scale, offline grocery aisles, privacy compliance, and speed.
- **Features**: Full offline cookbook cache + queued shopping checkoff sync reconciliation (Module 18); Family JSON Data Export & Transactional Account Deletion (Module 14); full security red-team audit (RLS/Rules, storage, rate limits, prompt injection); image lazy-loading & query profiling; accessibility audit (TalkBack / WCAG AA).
- **Prerequisites**: Phases 5–8.
- **Estimated Effort**: **7 dev days** (Solo ~1.5 weeks | Team ~3 days).
- **Tests**: Offline airplane-mode test suite; full RLS penetration checklist; account deletion PII scrub verification; Lighthouse / Android Macrobenchmark profiling.
- **Acceptance Criteria**: Offline checkoffs sync cleanly upon reconnect; 100% security audit checklist passes; P95 recipe load < 300ms.

---

### Phase 10: Release Readiness & Launch (`P1/P2` | `Planned`)
- **Objectives**: Ship confidently with backups, observability, store assets, and post-launch incident playbooks.
- **Features**: Production environment verification (App Check Play Integrity / reCAPTCHA, PITR backups verified via restore drill, cost/error alerting dashboards); Play Store listing metadata & privacy policy disclosures / Web PWA domain & headers; staged rollout to pilot families → public launch.
- **Prerequisites**: Phase 9.
- **Estimated Effort**: **4 dev days** (Solo ~1 week | Team ~2 days).
- **Acceptance Criteria**: Successful backup restore drill, zero unresolved critical security findings, store/PWA release smoke test passing in production.
