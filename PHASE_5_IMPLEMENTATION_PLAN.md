# FAMILY FEAST — PHASE 5 IMPLEMENTATION PLAN
## Smart Kitchen Management System

**Date**: 2026-11-28
**Status**: Ready for Execution (All Phase 1–4 Prerequisites Verified)
**Deployment Rule**: **DO NOT DEPLOY** — Local build, JVM/Robolectric tests, and local Firestore Emulator rules verification only.

---

## 1. Prerequisite Project Audit (Phases 1–4)

| Phase | Area Audited | Status | Key Findings |
|---|---|---|---|
| **Phase 1** | Foundation, Lexend typography (`res/font/lexend.ttf`), M3 Dark/Light tokens, responsive shells, edge-to-edge insets | **PASS** | All theme tokens, `FloatingNavPillBar`, single-line buttons, and `compile_applet` verified cleanly. |
| **Phase 2** | Google Sign-In + Guest Local Mode, Multi-Family Workspace Switcher, RBAC (`owner` / `editor` / `viewer`), single-use SHA-256 invites, append-only `activityLogs` | **PASS** | `firestore.rules` enforces strict family isolation and non-escalation; `WorkspaceViewModel` handles multi-family switching cleanly. |
| **Phase 3** | Recipe Dashboard, Create/Edit/Draft/Publish, Private EXIF-stripped Media, Immutable Version History, Dynamic Serving Scaling, Collections, Cook Mode, Quick Shopping List | **PASS** | Existing `/families/{familyId}/shoppingItems` preserved for 100% backward compatibility alongside Phase 5 multi-list system. |
| **Phase 4** | Firebase AI Logic (`Firebase.ai`) Provider, Structured JSON Schema, Multimodal Vision OCR, Voice Input, Live Editable Drafts with Manual-Edit Locks, Pantry Basics, Rate Limiting & Telemetry | **PASS** | `AiModels`, `AiPromptAndContext`, `AiProvider`, `AiToolRegistry`, and `AiAssistantViewModel` cleanly modularized for Phase 5 extensions. |

**Prerequisite Blockers Found**: **None (0)**. No working Phase 1–4 module needs rebuilding.

---

## 2. Architecture & Data Model Plan

### Dual-Track Schema Alignment
- **Track A (Live Android Cloud Firestore + Guest Local Mode)**:
  - Named database (`R.string.firestore_database_id`) with dual-mode `SmartKitchenRepository` (`db != null` for Cloud Firestore; `db == null` for Guest local in-memory mode with zero Firestore calls).
  - Subcollections scoped strictly under `/families/{familyId}/`:
    1. `mealPlans/{planId}` — Named/dated meal plan containers (`title`, `startDateIso`, `endDateIso`, `notes`, `currency`, `budgetLimit`, `createdByUid`, `updatedByUid`, `createdAt`, `updatedAt`).
    2. `mealPlanItems/{itemId}` — Individual scheduled meals (`planId`, `dateIso`, `mealCategory`, `sortOrder`, `recipeId`, `recipeTitle`, `customTitle`, `servings`, `notes`, `status`, `sourceType`, `createdByUid`, `updatedByUid`, `createdAt`, `updatedAt`).
    3. `pantryItems/{itemId}` — Backward-compatible extension of Phase 4 `pantryItems` adding optional `purchaseDateEpochMs`, `expiryDateEpochMs`, `storageLocation`, `estimatedCost`, `currency`, `minStockThreshold`, `notes`, `adminNegativeOverride`.
    4. `pantryTransactions/{txId}` — Immutable append-only ledger (`pantryItemId`, `itemName`, `transactionType`, `deltaQuantity`, `previousQuantity`, `resultingQuantity`, `unit`, `estimatedCost`, `currency`, `reason`, `isAdminCorrection`, `actorUid`, `actorName`, `createdAt`).
    5. `shoppingLists/{listId}` — Multiple shared family shopping lists (`title`, `sourceType`, `linkedPlanId`, `status`, `currency`, `budgetLimit`, `estimatedTotal`, `notes`, `createdByUid`, `updatedByUid`, `createdAt`, `updatedAt`).
    6. `shoppingLists/{listId}/items/{itemId}` — Individual items (`listId`, `name`, `normalizedName`, `quantity`, `unit`, `category`, `optional`, `incompatibleUnitWarning`, `pantryAvailableQty`, `pantryAvailableUnit`, `deductedFromPantry`, `sourceRecipeIds`, `sourceRecipeTitles`, `estimatedCost`, `currency`, `assignedToUid`, `assignedToName`, `purchased`, `purchasedByUid`, `notes`, `createdByUid`, `createdAt`, `updatedAt`).
    7. `shoppingHistory/{entryId}` — Append-only shopping completion/purchase log.
    8. `leftoverItems/{leftoverId}` — Leftovers (`dishName`, `sourceRecipeId`, `quantityText`, `servingsRemaining`, `preparedDateEpochMs`, `storageMethod`, `useByDateEpochMs`, `notes`, `status`, `createdByUid`, `updatedByUid`, `createdAt`, `updatedAt`).
    9. `notifications/{notifId}` — Family/member alert records with deterministic `idempotencyKey` preventing duplicate alerts.
    10. `notificationPreferences/{userId}` — Per-member alert timing (`expiryLeadDays`, `notifyExpiringSoon`, `notifyExpired`, `notifyLowStock`, `notifyShoppingUpdates`, `notifyMealPlanReminders`, `quietHoursStart`, `quietHoursEnd`, `updatedAt`).
    11. `automationEvents/{eventId}` — Immutable idempotent domain event log keyed by deterministic `idempotencyKey` (`meal_plan_finalized`, `shopping_list_generated`, `pantry_quantity_updated`, `ingredient_approaching_expiry`, `ingredient_below_threshold`, `leftover_recorded`).
- **Track B (PostgreSQL / Supabase Web Reference)**:
  - `/supabase/migrations/0004_phase5_smart_kitchen.sql` with normalized tables, FKs, `CHECK` constraints, indexes, update triggers, and `FORCE ROW LEVEL SECURITY` family-role policies.

---

## 3. Core Pure Logic Engine (`SmartKitchenEngine.kt`)

1. **Ingredient Normalization & Unit-Safe Aggregation**:
   - Normalizes names (`trim`, lowercase, basic singularization such as `tomatoes -> tomato`, `onions -> onion`).
   - Supports safe intra-dimension conversions only:
     - **Mass**: `mg <-> g <-> kg`, `oz <-> lb` (normalizes to `g`/`kg` cleanly).
     - **Volume**: `ml <-> l`, `tsp <-> tbsp <-> cup` (normalizes to `ml`/`l` or `tbsp`/`cup` cleanly).
     - **Count**: `piece/pieces/pcs/unit/units/clove/cloves`.
   - **Zero Unsafe Conversions**: Never converts mass to volume (e.g., `g` to `cup`) or mass to count (e.g., `g` to `pieces`). Keeps incompatible entries separate with `incompatibleUnitWarning = true` and displays both clearly.
   - Tracks `optional`, `prepNotes`, `sourceRecipeIds`, and `sourceRecipeTitles`.
2. **Non-Destructive Pantry Deduction Proposal**:
   - Computes `requiredQty`, `pantryAvailableQty`, and `netToBuyQty` only when units are compatible.
   - Produces an editable `PantryDeductionProposal` allowing the user to toggle deduction ON/OFF per item or override quantity.
   - **Never mutates pantry stock automatically** — stock changes happen only on explicit user purchase/consumption/adjustment action.
3. **Expiry & Low-Stock Evaluation**:
   - Classifies pantry & leftover items into `EXPIRED`, `EXPIRING_TODAY`, `EXPIRING_SOON` (configurable `expiryLeadDays`, default 3 days), and `FRESH`.
   - Always pairs expiry status with the explicit food-safety disclaimer: *"Recorded expiry dates are reminders only and do not guarantee that an item is safe to consume."*
   - Flags `isLowStock` whenever `minStockThreshold != null && quantity != null && quantity <= minStockThreshold`.
4. **Meal Planner Intelligence**:
   - Scores and filters recipes by dietary tags, cuisine, max prep/cook minutes, variety (penalizes meals scheduled within the past 7 days), pantry match %, expiring-ingredient rescue score, and active leftover awareness.
   - **Never auto-schedules meals** without explicit user approval.
5. **Idempotent Automation Events**:
   - Deterministic keys prevent duplicate notifications, duplicate shopping entries, and duplicate alert emissions across retries or app restarts.

---

## 4. AI Kitchen Agent Phase 5 Extensions

- Extend `AuthorizedFamilyContext` with active `mealPlanItems`, rich `pantryItems` (with expiry/threshold), `leftoverItems`, `shoppingLists`, and active currency (`INR` default).
- Add authorized Phase 5 tools to `AiToolRegistry`:
  - `generate_meal_plan_proposal` (handles multi-day plans, vegetarian/dietary filters, budget caps like `₹2,000`, quick breakfasts, single-day swaps, and pantry-first planning; separates existing cookbook recipes vs new AI ideas).
  - `find_expiring_ingredient_recipes`
  - `suggest_leftover_recipes`
  - `identify_low_stock_items`
  - `generate_meal_plan_shopping_proposal`
- Add `AiProposedActionType.APPLY_MEAL_PLAN` and `AiProposedActionType.CREATE_SHOPPING_LIST` with interactive editable review cards before saving.
- Grounding rule: AI never fabricates pantry stock, never auto-schedules without approval, and never makes unsupported food-safety claims.

---

## 5. Responsive UI & Navigation Integration

- Add **Smart Kitchen Hub (`ROUTE_KITCHEN`)** into the primary app shell (`FloatingNavPillBar` + `NavigationRail`) with live alert badge count, keeping Collections directly accessible from Recipes header & NavigationRail so zero Phase 1–4 flows or tests regress.
- Inside Smart Kitchen Hub, sleek single-line segmented pill tabs (Lexend typography, 48dp+ targets):
  1. **Planner** (`MealPlannerScreens.kt`) — Daily / Weekly / Monthly overview, prev/next week nav, today highlight, Breakfast/Lunch/Dinner/Snacks + custom categories, add saved/custom meal, edit servings, replace, duplicate, move date, reorder/swap, notes, meal history, smart suggestions, and "Ask AI to Plan Week".
  2. **Shopping** (`ShoppingSystemScreens.kt`) — Multiple shared lists, mobile-first check-off + Undo banner, category grouping, member responsibility assignment, INR (configurable) estimated costs & budget bar, share update, shopping history, and Meal-Plan/Recipe Generator with non-destructive Pantry Deduction Review & per-item overrides.
  3. **Pantry** (`PantryAndLeftoverScreens.kt`) — Search, category filter, sort by expiry, Low Stock / Expired filters, +/- quick stock buttons, Record Purchase, Record Consumption, Owner-only Admin Adjustment, and Pantry Transaction History sheet.
  4. **Leftovers** (`PantryAndLeftoverScreens.kt`) — Leftover CRUD, storage method & use-by tracking, responsible storage notes (no unsupported safety claims), and "Suggest Leftover Recipes with AI".
  5. **Alerts** (`PantryAndLeftoverScreens.kt`) — Grouped Expiring Today / Expiring Soon / Expired / Low Stock alerts with safety disclaimer, per-member Notification Preferences, and recent idempotent Automation Event trace.

---

## 6. Verification & Documentation Plan

- **Unit Tests** (`SmartKitchenPhase5EngineTest.kt`): Covers all 25 Phase 5 workflows (meal CRUD, serving updates, AI meal plan approval, compatible & incompatible unit aggregation, non-destructive pantry deduction + override, negative stock prevention + owner admin override, consumption/purchase ledgers, expiry/low-stock alerts, leftovers & leftover AI suggestions, idempotent automation events, RBAC, workspace isolation, failure recovery).
- **Robolectric UI Tests** (`Phase5UiRobolectricTest.kt`): Verifies Meal Planner calendar switching & scheduling, Shopping List check-off/undo & budget display, Pantry dashboard & low-stock/expiry alerts, Leftover Manager, and AI Meal Plan approval card.
- **Firestore Security Rules Tests** (`firestore.test.js`): Extended locally against Firestore emulator on port `8085` covering all new Phase 5 subcollections (Viewer read-only enforcement, Editor writes, Owner admin override, cross-family isolation, immutable ledgers & automation events, per-user notification preferences).
- **Build Gate**: `compile_applet` + `gradle :app:testDebugUnitTest` + local emulator rules test. **No deployment performed.**
- **Documentation**: Create/update all 10 docs files + `PHASE_5_COMPLETION_REPORT.md`.
