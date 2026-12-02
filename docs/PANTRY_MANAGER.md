# Family Feast — Pantry & Leftover Manager (`PANTRY_MANAGER.md`)

## 1. Pantry Inventory Tracking
Each family workspace maintains an isolated pantry inventory (`/families/{familyId}/pantryItems/{itemId}` and `pantry_items` in PostgreSQL):
- **Tracked Attributes**: Name, numeric quantity, unit, grocery category, storage location (`Pantry`, `Refrigerator`, `Freezer`, `Spice Rack`, `Countertop`), purchase date, expiry date, estimated cost, currency (`INR` default), low-stock `minStockThreshold`, and notes.
- **Filtering & Sorting**: Real-time search across name/category/storage, category chips, quick status filters (`All`, `Low Stock`, `Expiring Soon`, `Expired`), and Expiry-date vs Name sorting.

## 2. Stock Transactions & Negative-Stock Protection
- **Atomic Ledger**: Every purchase, consumption, spoilage, manual adjustment, or admin correction writes an immutable audit record to `pantryTransactions` (`allow update, delete: if false` in Firestore Rules; append-only RLS in PostgreSQL).
- **Concurrent-Safe Transactions**: Cloud stock adjustments execute inside a Firestore `runTransaction` block so concurrent family updates never clobber each other.
- **Negative-Stock Guard**:
  - Standard adjustments that would result in `quantity < 0` are rejected in the repository, Firestore Security Rules, and PostgreSQL CHECK constraints.
  - Only a **Family Owner** executing an explicit **Admin Correction** (`adminNegativeOverride = true` / `isAdminCorrection = true`) can record a negative reconciliation value, with full audit trail.

## 3. Leftover Management
- Tracks cooked dishes (`leftoverItems` / `leftover_items`) with dish name, optional source recipe link, quantity/servings remaining, prepared date, storage method (`Refrigerator`, `Freezer`, `Countertop`, `Other`), use-by reminder date, and lifecycle status (`Available`, `Consumed`, `Discarded`).
- Connected directly to the AI Kitchen Agent (`suggest_leftover_recipes`) and Smart Meal Planner recommendations.

## 4. Food Safety & Honesty Standard
Family Feast never claims an item is guaranteed safe to eat:
- Every Pantry, Leftover, and Alert screen displays `SmartKitchenEngine.FOOD_SAFETY_DISCLAIMER` or `LEFTOVER_STORAGE_GUIDANCE`, making clear that recorded expiry and use-by dates are reminders only and users must always inspect food before consumption.
