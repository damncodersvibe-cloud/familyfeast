# FAMILY FEAST — TESTING & QUALITY ASSURANCE STRATEGY

> **Document Status:** `Active (Phases 1–5 Verified)`  
> **Implementation Status:** `Firestore Rules Suite (16/16), JVM Unit & Robolectric Compose UI Tests (46/46) Passing`  
> **Core Rule:** *"No security rule, ingredient calculation, or AI approval gate ships without automated verification."*

---

## 1. Testing Pyramid & Tooling Across Both Tracks

| Test Layer | Track A: Native Android | Track B: Next.js Web/PWA Reference | Speed | Frequency |
| :--- | :--- | :--- | :---: | :--- |
| **Unit Tests** | JUnit 4 + `kotlinx-coroutines-test` | Vitest | Milliseconds | Every commit / end-of-day |
| **Database Security & Isolation Tests** | `@firebase/rules-unit-testing` + `node:test` (`firestore.test.js` on emulator port `8085`) | PostgreSQL RLS SQL test suite (Vitest against local Supabase PG / pgTAP) | Seconds | Every schema or rule change (MANDATORY) |
| **Component / UI Logic Tests** | Robolectric + Compose UI Test (`testTag` selectors) — *zero `androidTest` emulator dependency* | Vitest + React Testing Library | Seconds | Per feature PR / phase |
| **End-to-End (E2E) User Journeys** | Robolectric CUJ tests + manual Streaming Emulator walkthrough | Playwright (Chromium Mobile & Desktop viewports) | 1–3 min | Weekly / Pre-Release Gate |
| **AI Quality & Safety Regression** | Golden fixture schema & prompt validation tests | Golden fixture JSON & prompt-injection tests | 30–60 sec | Before AI prompt/model changes |

---

## 2. Critical Test Suites by Domain

### 2.1 Security & Multi-Family Isolation Suite (Zero Tolerance)
Every schema change must verify:
1. **Unauthenticated Rejection**: All tables / Firestore collections reject `auth == null` reads and writes.
2. **Cross-Family Isolation**: Member of Family A cannot `SELECT`/`GET`, `LIST`, `INSERT`, `UPDATE`, or `DELETE` any recipe, meal plan, shopping list, pantry item, pantry transaction, leftover, notification, automation event, media record, or audit log belonging to Family B.
3. **RBAC Role Matrix**:
   - `viewer` can read recipes, meal plans, shopping lists, pantry items, and leftovers; cannot mutate recipes, meal plans, shopping items, pantry stock, or approve AI drafts/proposals.
   - `editor` can create/edit meal plans, shopping lists, pantry stock (non-negative only), and leftovers; cannot use Owner negative-stock override or edit other members' notification preferences.
   - `owner` holds full authority including explicit negative-stock audit correction (`admin_correction`) and workspace management; sole `owner` cannot demote/leave without transferring ownership.
4. **Invite Security**: Expired (>72h), revoked, wrong-hash, and already-accepted invites fail cleanly.
5. **Immutable Records**: `recipe_versions`, `activity_logs`, `pantry_transactions`, `shopping_history`, `ai_action_logs`, and `automation_events` deny client `UPDATE` and `DELETE`.

### 2.2 Culinary Math & Deterministic Engine Tests
- **Serving Scaler**: Tests `0.5x`, `1.5x`, `2x`, `3x`, fractional values (`1/3`, `3/4`), null quantities (*"salt to taste"* stays unchanged), zero/negative serving guard.
- **Unit-Safe Ingredient Aggregation (Phase 5 Shopping System)**:
  - Same ingredient + compatible units: `300 g` + `1 kg` → `1.3 kg`; `250 ml` + `1 l` → `1.25 l`; `2 tbsp` + `3 tsp` → `45 ml`.
  - Same ingredient + incompatible units: `1.3 kg tomatoes` + `2 pcs tomatoes` → kept strictly separate with `incompatibleUnitWarning = true` (never fabricated!).
  - Non-destructive pantry deduction: computes net quantity to buy without mutating pantry inventory, allows per-item override, and commits to a new shopping list only on explicit user confirmation.
- **Currency Formatting**: Defaults to **INR (`₹`)** and formats `INR`, `USD`, `EUR`, and `GBP` accurately.

### 2.3 AI Kitchen Agent Truthfulness, RBAC & Phase 5 Smart Kitchen Tests
- **Phase 4 Engine & Safety (`AiPhase4EngineTest` — 10/10)**: Structured extraction provenance, manual edit lock preservation, prompt-injection resistance, Viewer RBAC denial, unapproved shopping mutation denial, and timeout/error resilience.
- **Phase 5 Smart Kitchen Engine (`SmartKitchenPhase5EngineTest` — 9/9)**:
  - INR default & multi-currency formatting.
  - Unit-safe aggregation & incompatible-unit separation.
  - Non-destructive pantry deduction review math.
  - Pantry negative-stock prevention + Owner-only `admin_correction` override + immutable transaction ledger.
  - Expiry status classification (`EXPIRED`, `EXPIRING_TODAY`, `EXPIRING_SOON`, `FRESH`), configurable expiry lead days, low-stock detection, and idempotent automation event deduplication (`skipped_duplicate`).
  - Intelligent planner recommendations boosting expiring-ingredient rescue and penalizing recently scheduled meals.
  - Phase 5 AI tools (`generate_meal_plan_proposal`, `find_expiring_ingredient_recipes`, `suggest_leftover_recipes`, `identify_low_stock_items`) enforcing RBAC (`VIEWER` denied meal plan proposal), distinguishing `COOKBOOK` vs `AI IDEA`, and reporting empty pantry honestly.
  - Cross-workspace isolation across families in `SmartKitchenRepository`.
  - Approval-gated `APPLY_MEAL_PLAN` flow ensuring zero scheduled writes on reject and exact writes on explicit approval.

### 2.4 Real-Time Collaboration, Robolectric UI & Offline Tests
- **Robolectric Compose UI Suites (18/18 across Phases 1–5)**:
  - `ExampleRobolectricTest` (1/1)
  - `Phase2UiRobolectricTest` (6/6)
  - `Phase3UiRobolectricTest` (4/4)
  - `Phase4UiRobolectricTest` (2/2)
  - `Phase5UiRobolectricTest` (5/5): Daily/Weekly/Monthly planner & Viewer RBAC hiding; Shopping INR budget + Undo + grouped items; Non-destructive Pantry Deduction Review Dialog warning & new-list commit; Alerts mandatory food-safety disclaimer & preference persistence; AI meal plan proposal card `COOKBOOK` vs `AI IDEA` badges & approval gate.
- **Firestore Security Rules Emulator Suite (`firestore.test.js` — 16/16)**:
  - Covers Phases 2–5 collections including negative-stock rule enforcement, Owner override, immutable ledger/history/automation logs, per-member notification preference isolation, Viewer denial, and cross-family isolation.

---

## 3. Release Quality Gates

| Gate | Required Pass Criteria |
| :--- | :--- |
| **Daily Commit Gate** | Project compiles (`compile_applet`), unit tests for touched module pass, zero hardcoded secrets. |
| **Phase Completion Gate** | 100% of Phase acceptance criteria verified, DB Rules/RLS tests green, Robolectric UI suites green. |
| **MVP Release Gate** | Zero P0/P1 defects, 100% security checklist verified, AI safety suite green, accessibility check (48dp targets, WCAG AA, TalkBack) complete, backup verified. |
| **Production Deployment Gate** | Explicit user authorization to deploy Firestore rules, SQL migrations, and scheduled server-side notification/automation workers. |
