# Family Feast — AI Kitchen Intelligence (`AI_KITCHEN_INTELLIGENCE.md`)

## 1. Architecture Upgrade (`v5.0-smart-kitchen`)
Phase 5 extends the Phase 4 AI Kitchen Agent (`AiPromptManager`, `AiToolRegistry`, `AiProvider`, `AiAssistantViewModel`) so the assistant understands the family's live **Meal Plan**, **Pantry Inventory** (including expiry & low-stock flags), **Active Leftovers**, and **Shopping Lists** — strictly scoped to the active `familyId`.

## 2. Phase 5 Authorized Tools
Registered in `AiToolRegistry` with RBAC enforcement and append-only `aiActionLogs` auditing:
1. **`generate_meal_plan_proposal`** *(Editor/Owner)*: Generates a structured 1–7 day meal plan proposal (`List<AiMealPlanProposalSlot>`) respecting dietary filters, prep time, budget (INR default), and pantry/leftover context. Explicitly tags each slot as **COOKBOOK** (`isExistingFamilyRecipe = true`) vs **AI IDEA** (`isExistingFamilyRecipe = false`).
2. **`find_expiring_ingredient_recipes`** *(All members)*: Matches expiring pantry ingredients against saved family cookbook recipes to help reduce food waste.
3. **`suggest_leftover_recipes`** *(All members)*: Surfaces active family leftovers with storage reminders and pairs them with relevant family recipes.
4. **`identify_low_stock_items`** *(All members)*: Reports pantry items at or below their `minStockThreshold` (and transparently states when no pantry items or thresholds are recorded).
5. **`generate_meal_plan_shopping_proposal`** *(Editor/Owner)*: Aggregates scheduled week meals against current pantry stock using `SmartKitchenEngine.buildShoppingProposal` (non-destructive, unit-safe).

## 3. Human-in-the-Loop & Honesty Guardrails
- **Zero Auto-Mutations**: AI proposals render interactive `ProposedActionCard` approval cards with **Approve** and **Decline** buttons. Nothing is scheduled into the Meal Planner, added to Shopping Lists, or deducted from Pantry until the user explicitly approves.
- **Strict Pantry Grounding**: If pantry inventory is empty or an item is not listed, the agent states this honestly and never invents unrecorded pantry quantities.
- **No Unverified Food-Safety Claims**: All expiring/leftover suggestions include reminders to inspect food before eating.
- **Provider Abstraction**: `AiProvider` remains cleanly decoupled (`FirebaseGeminiAiProvider` in production, `FakeAiProvider` in deterministic tests).
