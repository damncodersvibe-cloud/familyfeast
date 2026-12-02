# Family Feast — Smart Meal Planner (`MEAL_PLANNER.md`)

## 1. Overview
The Smart Meal Planner connects Family Feast's saved family cookbook, live pantry inventory, leftover tracker, and AI Kitchen Agent into an interactive, role-protected household calendar.

## 2. Calendar & Scheduling Capabilities
- **Views**: Daily view, Weekly view (Monday–Sunday planning week with weekly overview), and Monthly compact overview.
- **Navigation**: Previous/Next week navigation arrows plus one-tap **Today** jump with current-day visual highlighting.
- **Meal Categories**: Standard `Breakfast`, `Lunch`, `Dinner`, and `Snacks`, plus member-defined **custom meal categories** (e.g., Tiffin, Brunch, Supper).
- **Scheduling Operations**:
  - Schedule any saved family recipe or add a custom meal without a recipe.
  - Adjust serving quantities per scheduled entry (`0.5` to `100.0`).
  - Replace the linked recipe, update status (`Planned`, `Cooked`, `Skipped`), or edit meal notes.
  - Duplicate meals to another date, move meals between dates, reorder meals within a day, or delete entries.
  - Inspect past & cooked meals in **Meal History**.

## 3. Intelligent Recommendations & AI Integration
- **Deterministic Planner Ranking (`SmartKitchenEngine.recommendRecipesForPlanner`)**:
  - Scores saved cookbook recipes using pantry ingredient match %, expiring-ingredient rescue boost (`+25` per expiring ingredient used), active leftover pairing (`+20`), quick prep bonus (`≤30m`), and 7-day variety penalty (`-35` for recently cooked recipes).
  - Supports dietary, cuisine, prep-time, and meal-category filters.
- **AI Meal Plan Proposals (Approval-Gated)**:
  - The AI Chef's `generate_meal_plan_proposal` tool builds structured multi-day proposals respecting family cookbook recipes, pantry stock, dietary needs, and budgets (INR default).
  - Proposals visually distinguish **COOKBOOK** recipes from new **AI IDEA** dishes and **NEVER auto-schedule** — meals are only written after explicit user approval.

## 4. Security & Role Enforcement
- **Owner & Editor**: Full create, edit, duplicate, move, reorder, and delete access inside the active family workspace.
- **Viewer**: Strictly read-only in both UI (`canMutate == false`) and Firestore Security Rules / PostgreSQL RLS.
- **Workspace Isolation**: All `mealPlans` and `mealPlanItems` are strictly scoped to `familyId`.
