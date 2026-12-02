# Family Feast — Multi-List Shopping System (`SHOPPING_SYSTEM.md`)

## 1. Overview
Family Feast provides a multi-list household grocery management system connected directly to the Meal Planner and Pantry Inventory, with **INR (`₹`)** as the default currency (configurable to `INR`, `USD`, `EUR`, or `GBP`). No real payments or external grocery checkouts are executed.

## 2. Unit-Safe Aggregation Engine
Implemented in `SmartKitchenEngine.buildShoppingProposal(...)`:
- **Compatible Conversions Only**:
  - `MASS`: `mg`, `g`, `kg`, `oz`, `lb` -> combined cleanly and formatted into human-friendly units (`g` / `kg`).
  - `VOLUME`: `ml`, `l`, `tsp`, `tbsp`, `cup` -> combined cleanly and formatted into `ml` / `l`.
  - `COUNT`: `pcs` / `piece` / `whole` -> combined as `pcs`.
- **Incompatible Units Preserved Safely**:
  - Cross-dimension combinations (e.g., `300 g` tomatoes + `2 pcs` tomatoes, or `g` vs `l`) are **NEVER** merged.
  - Both rows are preserved separately and flagged with `incompatibleUnitWarning = true` plus an explicit UI warning so the user can verify quantities.
- **Source Provenance**: Each aggregated row tracks contributing `sourceRecipeIds` and `sourceRecipeTitles`.

## 3. Non-Destructive Pantry Comparison & Two-Step Review
1. **Review Proposal**: Generating a shopping list from the weekly Meal Plan opens the **Pantry Deduction Review Dialog**, displaying required quantity, compatible pantry stock, and net quantity to buy.
2. **Per-Item Overrides**: Users can toggle `Deduct pantry match` or `Include in list` on any ingredient.
3. **Non-Destructive Guarantee**: Generating a shopping list **NEVER deducts or mutates pantry stock**, and **NEVER silently overwrites an existing shopping list** — approved proposals always create a new list.

## 4. In-Store & Household Collaboration
- **Multiple Lists**: Create and switch between lists (e.g., *Weekly Bazaar*, *Festival Prep*, *Costco Run*).
- **One-Tap Check-Off + Undo**: Fast mobile purchase check-off grouped by grocery category with an instant **Undo** banner for both check-off and deletion.
- **Member Assignment**: Assign individual items to specific family members.
- **Budget Tracking**: Optional per-list budget limit with live estimated spend progress bar (over-budget highlighted).
- **Sharing & Trip History**: Native Android share-sheet export (`Intent.ACTION_SEND`) and append-only `shoppingHistory`. Completing a trip includes an **opt-in switch** (default OFF) asking whether to add purchased items to Pantry.
