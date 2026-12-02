# Family Feast — Authorized AI Tool Registry (`AI_TOOLS.md`)

All AI tool invocations pass through `AiToolRegistry.executeTool(...)`. Unlisted or destructive tool names (such as `delete_recipe`, `change_role`, `execute_sql`, or cross-family lookups) are immediately rejected (`authorized = false`) and logged with `actionStatus = "denied"`.

## Authorized Tool Catalog (12 Tools)

| # | Tool Name | Min Role | Explicit Approval Required? | Behavior |
| --- | --- | --- | --- | --- |
| 1 | `search_recipes` | Viewer | No (Read) | Runs `RecipeEngine.filterAndSortRecipes` across the active family's authorized recipes (published only for Viewer; drafts + published for Editor/Owner). |
| 2 | `create_recipe_draft` | Editor | Draft only (Publish requires user approval) | Initializes a new editable `AiRecipeDraft` scoped to `(userId, familyId)`. |
| 3 | `update_recipe_draft` | Editor | Draft only | Applies structured updates via `mergeDraftPreservingManualEdits`, strictly preserving every field in `manuallyEditedFields`. |
| 4 | `retrieve_recipe_details` | Viewer | No (Read) | Retrieves structured recipe summary for a verified active-family recipe ID/title. |
| 5 | `find_recipes_by_ingredients` | Viewer | No (Read) | Matches saved family recipes against requested ingredients or active family pantry items. |
| 6 | `scale_recipe_servings` | Viewer | No (Compute) | Uses `RecipeEngine.scaleQuantity` and `formatCulinaryQuantity` to compute exact scaled quantities for `0.5..100.0` servings. |
| 7 | `suggest_ingredient_substitutions` | Viewer | No (Advisory) | Returns common culinary swaps plus a mandatory allergy label-verification notice. |
| 8 | `generate_meal_suggestions` | Viewer | No (Read/Suggest) | Surfaces real saved cookbook recipes first (`isExistingFamilyRecipe = true` + `existingRecipeId`) so they are clearly distinguished from new AI ideas. |
| 9 | `read_pantry_inventory` | Viewer | No (Read) | Reads the active family's `pantryItems` collection. |
| 10 | `generate_shopping_list_proposal` | Editor | Creates Proposal Card | Aggregates scaled recipe ingredients via `RecipeEngine.aggregateIngredientsForShopping` without mutating the shopping list. |
| 11 | `add_approved_shopping_items` | Editor | **YES (`userExplicitlyApproved = true`)** | Denied unless triggered by an explicit user tap on the **Approve** button. Writes approved items to `/families/{familyId}/shoppingItems`. |
| 12 | `retrieve_family_food_preferences` | Viewer | No (Read) | Returns unit system, dietary preferences, allergens, and default serving preference. |
