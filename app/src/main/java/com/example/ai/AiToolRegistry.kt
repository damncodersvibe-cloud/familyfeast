package com.example.ai

import com.example.core.RecipeEngine
import com.example.core.RecipeFilterState
import com.example.core.SmartKitchenEngine
import com.example.data.model.ExpiryStatus
import com.example.data.model.FamilyRole
import com.example.data.model.LeftoverStatus
import com.example.data.model.Recipe
import java.util.Locale
import java.util.UUID

data class AiToolExecutionOutput(
    val result: AiToolExecutionResult,
    val actionLog: AiActionLogRecord,
)

/**
 * Validated, role-checked, family-scoped tool registry & action executor.
 *
 * Security Invariants:
 * 1. Every tool verifies active family membership and [FamilyRole] permissions.
 * 2. Unknown or destructive actions (deleting recipes, changing roles, arbitrary SQL,
 *    auto-publishing, unapproved shopping list writes, cross-family access) are strictly denied.
 * 3. Every invocation emits an immutable [AiActionLogRecord] for auditability.
 * 4. [mergeDraftPreservingManualEdits] guarantees AI updates NEVER overwrite user-edited draft fields.
 */
object AiToolRegistry {

    val ALLOWED_TOOLS: Set<String> = setOf(
        "search_recipes",
        "create_recipe_draft",
        "update_recipe_draft",
        "retrieve_recipe_details",
        "find_recipes_by_ingredients",
        "scale_recipe_servings",
        "suggest_ingredient_substitutions",
        "generate_meal_suggestions",
        "read_pantry_inventory",
        "generate_shopping_list_proposal",
        "add_approved_shopping_items",
        "retrieve_family_food_preferences",
        // Phase 5 Smart Kitchen tools
        "generate_meal_plan_proposal",
        "find_expiring_ingredient_recipes",
        "suggest_leftover_recipes",
        "identify_low_stock_items",
        "generate_meal_plan_shopping_proposal",
    )

    private val EDITOR_REQUIRED_TOOLS: Set<String> = setOf(
        "create_recipe_draft",
        "update_recipe_draft",
        "generate_shopping_list_proposal",
        "add_approved_shopping_items",
        "generate_meal_plan_proposal",
        "generate_meal_plan_shopping_proposal",
    )

    private val COMMON_SUBSTITUTIONS: Map<String, List<String>> = mapOf(
        "butter" to listOf("Ghee (1:1 for rich flavor)", "Olive oil (3/4 amount for baking/sautéing)", "Coconut oil (1:1 dairy-free)"),
        "milk" to listOf("Oat milk (1:1 creamy neutral)", "Almond milk (1:1 lighter body)", "Coconut milk diluted 1:1 with water"),
        "heavy cream" to listOf("Full-fat coconut cream (1:1 dairy-free)", "Cashew cream (soaked & blended 1:1)", "Greek yogurt whisked off-heat (for tangy curries)"),
        "egg" to listOf("Flax egg: 1 tbsp ground flax + 3 tbsp water per egg", "Unsweetened applesauce (1/4 cup per egg for baking)", "Mashed ripe banana (1/4 cup per egg)"),
        "all-purpose flour" to listOf("1:1 certified gluten-free flour blend", "Whole wheat pastry flour (1:1, slightly heartier)", "Oat flour (for pancakes/quick breads)"),
        "paneer" to listOf("Extra-firm pressed tofu (1:1 plant-based)", "Halloumi (rinse first to reduce saltiness)"),
        "buttermilk" to listOf("1 cup milk + 1 tbsp lemon juice or vinegar (rest 5 min)", "Plain yogurt thinned with water (3:1)"),
        "soy sauce" to listOf("Tamari (1:1 gluten-free option)", "Coconut aminos (1:1 soy-free, slightly sweeter)"),
        "sugar" to listOf("Maple syrup or honey (3/4 cup per 1 cup sugar, reduce liquid slightly)", "Coconut sugar (1:1)", "Jaggery (1:1 for traditional Indian sweets)"),
        "garlic" to listOf("Garlic powder (1/4 tsp per clove)", "Asafoetida / hing pinch (for garlic-free cooking)"),
        "onion" to listOf("Shallots (milder, sweeter)", "Leeks (white & light green parts, well washed)"),
        "lemon juice" to listOf("Lime juice (1:1)", "Apple cider vinegar (1/2 amount for acidity)"),
        "cilantro" to listOf("Fresh flat-leaf parsley + squeeze of lime", "Fresh mint (sparingly for bright herbal lift)"),
        "sour cream" to listOf("Plain full-fat Greek yogurt (1:1)", "Unsweetened coconut yogurt (dairy-free)"),
    )

    fun executeTool(
        request: AiToolCallRequest,
        context: AuthorizedFamilyContext,
        conversationId: String,
        activeDraft: AiRecipeDraft?,
        userExplicitlyApproved: Boolean = false,
    ): AiToolExecutionOutput {
        val toolName = request.toolName.trim().lowercase(Locale.US)
        val role = context.userRole

        fun buildLog(status: String, summary: String, recipeId: String = ""): AiActionLogRecord =
            AiActionLogRecord(
                id = "act_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                familyId = context.familyId,
                userId = context.userId,
                conversationId = conversationId,
                recipeId = recipeId,
                toolName = toolName.ifBlank { "unknown_tool" }.take(80),
                actionStatus = status,
                actorRole = role.wireValue,
                summary = summary.take(500),
            )

        // 1. Strict allow-list check (blocks destructive/forbidden tools like delete_recipe, change_role, SQL)
        if (toolName !in ALLOWED_TOOLS) {
            val msg = "Tool \"$toolName\" is not permitted. Family Feast AI cannot execute unauthorized or destructive operations."
            return AiToolExecutionOutput(
                result = AiToolExecutionResult(
                    toolName = toolName,
                    success = false,
                    authorized = false,
                    summary = msg,
                    errorMessage = msg,
                ),
                actionLog = buildLog("denied", msg),
            )
        }

        // 2. Role permission enforcement
        val canWrite = role == FamilyRole.OWNER || role == FamilyRole.EDITOR
        if (toolName in EDITOR_REQUIRED_TOOLS && !canWrite) {
            val msg = "Viewer accounts are read-only in ${context.familyName} and cannot run $toolName."
            return AiToolExecutionOutput(
                result = AiToolExecutionResult(
                    toolName = toolName,
                    success = false,
                    authorized = false,
                    summary = msg,
                    errorMessage = msg,
                ),
                actionLog = buildLog("denied", msg),
            )
        }

        // 3. Explicit user approval enforcement for mutations
        if (toolName == "add_approved_shopping_items" && !userExplicitlyApproved) {
            val msg = "Adding items to the shopping list requires explicit user confirmation first."
            return AiToolExecutionOutput(
                result = AiToolExecutionResult(
                    toolName = toolName,
                    success = false,
                    authorized = false,
                    summary = msg,
                    errorMessage = msg,
                ),
                actionLog = buildLog("denied", msg),
            )
        }

        return when (toolName) {
            "search_recipes" -> executeSearchRecipes(request, context, ::buildLog)
            "create_recipe_draft" -> executeCreateRecipeDraft(request, context, ::buildLog)
            "update_recipe_draft" -> executeUpdateRecipeDraft(request, activeDraft, ::buildLog)
            "retrieve_recipe_details" -> executeRetrieveRecipeDetails(request, context, ::buildLog)
            "find_recipes_by_ingredients" -> executeFindByIngredients(request, context, ::buildLog)
            "scale_recipe_servings" -> executeScaleServings(request, context, ::buildLog)
            "suggest_ingredient_substitutions" -> executeSuggestSubstitutions(request, context, ::buildLog)
            "generate_meal_suggestions" -> executeGenerateMealSuggestions(request, context, ::buildLog)
            "read_pantry_inventory" -> executeReadPantry(request, context, ::buildLog)
            "generate_shopping_list_proposal" -> executeShoppingProposal(request, context, ::buildLog)
            "add_approved_shopping_items" -> {
                val msg = "User-approved shopping list items validated for ${context.familyName}."
                AiToolExecutionOutput(
                    result = AiToolExecutionResult(
                        toolName = toolName,
                        success = true,
                        authorized = true,
                        summary = msg,
                    ),
                    actionLog = buildLog("approved", msg),
                )
            }
            "retrieve_family_food_preferences" -> executeRetrievePreferences(context, ::buildLog)
            "generate_meal_plan_proposal" -> executeGenerateMealPlanProposal(request, context, ::buildLog)
            "find_expiring_ingredient_recipes" -> executeFindExpiringIngredientRecipes(context, ::buildLog)
            "suggest_leftover_recipes" -> executeSuggestLeftoverRecipes(context, ::buildLog)
            "identify_low_stock_items" -> executeIdentifyLowStockItems(context, ::buildLog)
            "generate_meal_plan_shopping_proposal" -> executeMealPlanShoppingProposal(context, ::buildLog)
            else -> {
                val msg = "Unsupported tool: $toolName"
                AiToolExecutionOutput(
                    result = AiToolExecutionResult(toolName, false, false, msg, errorMessage = msg),
                    actionLog = buildLog("denied", msg),
                )
            }
        }
    }

    private fun executeSearchRecipes(
        request: AiToolCallRequest,
        context: AuthorizedFamilyContext,
        buildLog: (String, String, String) -> AiActionLogRecord,
    ): AiToolExecutionOutput {
        val query = request.arguments["query"].orEmpty().trim()
        val mealCat = request.arguments["mealCategory"]?.takeIf { it.isNotBlank() }
            ?: request.arguments["mealType"]?.takeIf { it.isNotBlank() }
        val cuisine = request.arguments["cuisine"]?.takeIf { it.isNotBlank() }
        val dietary = request.arguments["dietary"]?.takeIf { it.isNotBlank() }
        val maxMinutes = request.arguments["maxMinutes"]?.toIntOrNull()

        val filtered = RecipeEngine.filterAndSortRecipes(
            recipes = context.recipes,
            favoriteRecipeIds = emptySet(),
            collectionRecipeIds = null,
            filter = RecipeFilterState(
                searchQuery = query,
                mealCategory = mealCat,
                cuisine = cuisine,
                dietaryLabel = dietary,
            ),
        ).let { list ->
            if (maxMinutes != null && maxMinutes > 0) {
                list.filter { it.totalMinutes <= maxMinutes || it.totalMinutes == 0 }
            } else list
        }

        val summary = if (filtered.isEmpty()) {
            "Found 0 recipes in ${context.familyName} matching \"$query\"."
        } else {
            "Found ${filtered.size} recipe(s) in ${context.familyName}: " +
                filtered.take(6).joinToString(", ") { "\"${it.title}\" (${it.totalMinutes}m)" }
        }

        val structured = filtered.take(8).joinToString("\n") { r ->
            "- [${r.id}] ${r.title} | ${r.cuisine}/${r.mealCategory} | ${r.totalMinutes}m | serves ${r.servings}"
        }

        val suggestions = filtered.take(6).map { r ->
            AiMealSuggestion(
                title = r.title,
                description = r.shortDescription.ifBlank { "${r.cuisine} ${r.mealCategory}".trim() },
                estimatedMinutes = r.totalMinutes.coerceAtLeast(5),
                servings = r.servings,
                isExistingFamilyRecipe = true,
                existingRecipeId = r.id,
                matchedIngredients = r.ingredients.take(4).map { it.name },
            )
        }

        return AiToolExecutionOutput(
            result = AiToolExecutionResult(
                toolName = "search_recipes",
                success = true,
                authorized = true,
                summary = summary,
                structuredData = structured,
                matchedRecipeIds = filtered.map { it.id },
                mealSuggestions = suggestions,
            ),
            actionLog = buildLog("executed", summary, filtered.firstOrNull()?.id.orEmpty()),
        )
    }

    private fun executeCreateRecipeDraft(
        request: AiToolCallRequest,
        context: AuthorizedFamilyContext,
        buildLog: (String, String, String) -> AiActionLogRecord,
    ): AiToolExecutionOutput {
        val title = request.arguments["title"].orEmpty().ifBlank { request.arguments["query"].orEmpty() }
        val summary = if (title.isNotBlank()) {
            "Initialized editable recipe draft \"$title\" in ${context.familyName}."
        } else {
            "Initialized editable recipe draft in ${context.familyName}."
        }
        return AiToolExecutionOutput(
            result = AiToolExecutionResult("create_recipe_draft", true, true, summary),
            actionLog = buildLog("executed", summary, ""),
        )
    }

    private fun executeUpdateRecipeDraft(
        request: AiToolCallRequest,
        activeDraft: AiRecipeDraft?,
        buildLog: (String, String, String) -> AiActionLogRecord,
    ): AiToolExecutionOutput {
        val lockedCount = activeDraft?.manuallyEditedFields?.size ?: 0
        val note = request.arguments["summary"].orEmpty().ifBlank { "Updated structured recipe draft fields." }
        val summary = if (lockedCount > 0) {
            "$note Preserved $lockedCount manually edited field(s)."
        } else {
            note
        }
        return AiToolExecutionOutput(
            result = AiToolExecutionResult("update_recipe_draft", true, true, summary),
            actionLog = buildLog("executed", summary, activeDraft?.linkedRecipeId.orEmpty()),
        )
    }

    private fun executeRetrieveRecipeDetails(
        request: AiToolCallRequest,
        context: AuthorizedFamilyContext,
        buildLog: (String, String, String) -> AiActionLogRecord,
    ): AiToolExecutionOutput {
        val recipe = findRecipeInContext(request, context)
            ?: return AiToolExecutionOutput(
                result = AiToolExecutionResult(
                    toolName = "retrieve_recipe_details",
                    success = false,
                    authorized = true,
                    summary = "No authorized recipe found matching request in ${context.familyName}.",
                    errorMessage = "Recipe not found in active family workspace.",
                ),
                actionLog = buildLog("failed", "Recipe lookup returned no match in ${context.familyName}.", ""),
            )

        val details = RecipeEngine.buildShareSummary(recipe, context.familyName, recipe.servings)
        val summary = "Loaded recipe details for \"${recipe.title}\" (${recipe.ingredients.size} ingredients, ${recipe.steps.size} steps)."
        return AiToolExecutionOutput(
            result = AiToolExecutionResult(
                toolName = "retrieve_recipe_details",
                success = true,
                authorized = true,
                summary = summary,
                structuredData = details,
                matchedRecipeIds = listOf(recipe.id),
            ),
            actionLog = buildLog("executed", summary, recipe.id),
        )
    }

    private fun executeFindByIngredients(
        request: AiToolCallRequest,
        context: AuthorizedFamilyContext,
        buildLog: (String, String, String) -> AiActionLogRecord,
    ): AiToolExecutionOutput {
        val rawTokens = request.arguments["ingredients"].orEmpty()
            .ifBlank { request.arguments["query"].orEmpty() }
            .split(",", ";", " and ")
            .map { it.trim().lowercase(Locale.US) }
            .filter { it.length >= 2 }

        val effectiveTerms = if (rawTokens.isNotEmpty()) {
            rawTokens
        } else {
            context.pantryItems.map { it.name.trim().lowercase(Locale.US) }.filter { it.length >= 2 }
        }

        if (effectiveTerms.isEmpty()) {
            val msg = "No ingredients specified and pantry inventory is empty."
            return AiToolExecutionOutput(
                result = AiToolExecutionResult("find_recipes_by_ingredients", true, true, msg),
                actionLog = buildLog("executed", msg, ""),
            )
        }

        val scored = context.recipes.mapNotNull { recipe ->
            val matched = effectiveTerms.filter { term ->
                recipe.ingredients.any { ing -> ing.name.lowercase(Locale.US).contains(term) } ||
                    recipe.title.lowercase(Locale.US).contains(term)
            }.distinct()
            if (matched.isEmpty()) null else recipe to matched
        }.sortedByDescending { it.second.size }

        val suggestions = scored.take(6).map { (r, matched) ->
            AiMealSuggestion(
                title = r.title,
                description = "Uses ${matched.joinToString(", ")} from your kitchen.",
                estimatedMinutes = r.totalMinutes.coerceAtLeast(5),
                servings = r.servings,
                isExistingFamilyRecipe = true,
                existingRecipeId = r.id,
                matchedIngredients = matched,
            )
        }

        val summary = if (scored.isEmpty()) {
            "No saved recipes in ${context.familyName} directly matched: ${effectiveTerms.joinToString(", ")}."
        } else {
            "Matched ${scored.size} saved family recipe(s) using ${effectiveTerms.take(5).joinToString(", ")}."
        }
        val structured = scored.take(6).joinToString("\n") { (r, m) ->
            "- [${r.id}] ${r.title}: matched ${m.joinToString(", ")}"
        }

        return AiToolExecutionOutput(
            result = AiToolExecutionResult(
                toolName = "find_recipes_by_ingredients",
                success = true,
                authorized = true,
                summary = summary,
                structuredData = structured,
                matchedRecipeIds = scored.map { it.first.id },
                mealSuggestions = suggestions,
            ),
            actionLog = buildLog("executed", summary, scored.firstOrNull()?.first?.id.orEmpty()),
        )
    }

    private fun executeScaleServings(
        request: AiToolCallRequest,
        context: AuthorizedFamilyContext,
        buildLog: (String, String, String) -> AiActionLogRecord,
    ): AiToolExecutionOutput {
        val recipe = findRecipeInContext(request, context)
            ?: return AiToolExecutionOutput(
                result = AiToolExecutionResult(
                    toolName = "scale_recipe_servings",
                    success = false,
                    authorized = true,
                    summary = "Could not find that recipe in ${context.familyName} to scale.",
                    errorMessage = "Recipe not found.",
                ),
                actionLog = buildLog("failed", "Scale servings failed: recipe not found.", ""),
            )

        val targetServings = request.arguments["targetServings"]?.toDoubleOrNull()?.coerceIn(0.5, 100.0)
            ?: return AiToolExecutionOutput(
                result = AiToolExecutionResult(
                    toolName = "scale_recipe_servings",
                    success = false,
                    authorized = true,
                    summary = "Invalid targetServings parameter.",
                    errorMessage = "Please provide a valid serving number between 0.5 and 100.",
                ),
                actionLog = buildLog("failed", "Invalid targetServings for ${recipe.title}", recipe.id),
            )

        val scaledLines = recipe.ingredients.map { ing ->
            val scaledQty = RecipeEngine.scaleQuantity(ing.quantity, recipe.servings, targetServings)
            val qtyStr = RecipeEngine.formatCulinaryQuantity(scaledQty)
            val prefix = listOf(qtyStr, ing.unit).filter { it.isNotBlank() }.joinToString(" ")
            val note = ing.prepNote.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            "• ${if (prefix.isNotBlank()) "$prefix " else ""}${ing.name}$note"
        }.joinToString("\n")

        val baseLabel = RecipeEngine.formatCulinaryQuantity(recipe.servings)
        val targetLabel = RecipeEngine.formatCulinaryQuantity(targetServings)
        val summary = "Scaled \"${recipe.title}\" from $baseLabel to $targetLabel servings."

        return AiToolExecutionOutput(
            result = AiToolExecutionResult(
                toolName = "scale_recipe_servings",
                success = true,
                authorized = true,
                summary = summary,
                structuredData = scaledLines,
                matchedRecipeIds = listOf(recipe.id),
            ),
            actionLog = buildLog("executed", summary, recipe.id),
        )
    }

    private fun executeSuggestSubstitutions(
        request: AiToolCallRequest,
        context: AuthorizedFamilyContext,
        buildLog: (String, String, String) -> AiActionLogRecord,
    ): AiToolExecutionOutput {
        val rawIngredient = request.arguments["ingredient"].orEmpty()
            .ifBlank { request.arguments["query"].orEmpty() }
            .trim()
        val dietaryNeed = request.arguments["dietaryNeed"].orEmpty()
            .ifBlank { request.arguments["dietary"].orEmpty() }
            .trim()

        val key = rawIngredient.lowercase(Locale.US)
        val matches = COMMON_SUBSTITUTIONS.entries.firstOrNull { (k, _) ->
            key.contains(k) || k.contains(key)
        }?.value

        val body = if (matches != null) {
            "Common swaps for $rawIngredient:\n" + matches.joinToString("\n") { "• $it" }
        } else {
            "Check pantry equivalents matching the texture, fat, or acidity role of \"$rawIngredient\"."
        }
        val caution = "Safety note: Always double-check packaged labels for allergens" +
            if (context.allergens.isNotEmpty()) " (family allergens on file: ${context.allergens.joinToString(", ")})." else "."
        val summary = "Generated substitution options for \"${rawIngredient.ifBlank { "ingredient" }}\"${if (dietaryNeed.isNotBlank()) " ($dietaryNeed)" else ""}."

        return AiToolExecutionOutput(
            result = AiToolExecutionResult(
                toolName = "suggest_ingredient_substitutions",
                success = true,
                authorized = true,
                summary = summary,
                structuredData = "$body\n$caution",
            ),
            actionLog = buildLog("executed", summary, ""),
        )
    }

    private fun executeGenerateMealSuggestions(
        request: AiToolCallRequest,
        context: AuthorizedFamilyContext,
        buildLog: (String, String, String) -> AiActionLogRecord,
    ): AiToolExecutionOutput {
        val mealType = request.arguments["mealType"]?.takeIf { it.isNotBlank() }
        val dietary = request.arguments["dietary"]?.takeIf { it.isNotBlank() }
        val maxMinutes = request.arguments["maxMinutes"]?.toIntOrNull()
        val rawIngs = request.arguments["ingredients"].orEmpty()
            .split(",", ";")
            .map { it.trim().lowercase(Locale.US) }
            .filter { it.length >= 2 }

        val candidates = context.recipes.filter { r ->
            val okMeal = mealType == null || r.mealCategory.equals(mealType, ignoreCase = true)
            val okDiet = dietary == null || r.dietaryLabels.any { it.equals(dietary, ignoreCase = true) } ||
                r.tags.any { it.equals(dietary, ignoreCase = true) }
            val okTime = maxMinutes == null || r.totalMinutes <= maxMinutes || r.totalMinutes == 0
            okMeal && okDiet && okTime
        }

        val ranked = candidates.map { r ->
            val matchedIngs = if (rawIngs.isNotEmpty()) {
                rawIngs.filter { term -> r.ingredients.any { it.name.lowercase(Locale.US).contains(term) } }
            } else {
                context.pantryItems.map { it.name.lowercase(Locale.US) }
                    .filter { p -> r.ingredients.any { it.name.lowercase(Locale.US).contains(p) } }
                    .take(4)
            }
            r to matchedIngs
        }.sortedByDescending { it.second.size }

        val cookbookSuggestions = ranked.take(5).map { (r, matched) ->
            AiMealSuggestion(
                title = r.title,
                description = r.shortDescription.ifBlank { "Saved in ${context.familyName}'s cookbook" },
                estimatedMinutes = r.totalMinutes.coerceAtLeast(10),
                servings = r.servings,
                isExistingFamilyRecipe = true,
                existingRecipeId = r.id,
                matchedIngredients = matched,
            )
        }

        val summary = "Matched ${cookbookSuggestions.size} existing family cookbook recipe(s) for meal suggestions."
        val structured = cookbookSuggestions.joinToString("\n") { s ->
            "- [EXISTING id=${s.existingRecipeId}] ${s.title} (${s.estimatedMinutes}m)"
        }

        return AiToolExecutionOutput(
            result = AiToolExecutionResult(
                toolName = "generate_meal_suggestions",
                success = true,
                authorized = true,
                summary = summary,
                structuredData = structured,
                matchedRecipeIds = cookbookSuggestions.map { it.existingRecipeId },
                mealSuggestions = cookbookSuggestions,
            ),
            actionLog = buildLog("executed", summary, cookbookSuggestions.firstOrNull()?.existingRecipeId.orEmpty()),
        )
    }

    private fun executeReadPantry(
        request: AiToolCallRequest,
        context: AuthorizedFamilyContext,
        buildLog: (String, String, String) -> AiActionLogRecord,
    ): AiToolExecutionOutput {
        val filter = request.arguments["filter"].orEmpty().ifBlank { request.arguments["query"].orEmpty() }.trim().lowercase(Locale.US)
        val items = if (filter.isBlank()) {
            context.pantryItems
        } else {
            context.pantryItems.filter {
                it.name.lowercase(Locale.US).contains(filter) || it.category.lowercase(Locale.US).contains(filter)
            }
        }
        val summary = if (items.isEmpty()) {
            "Pantry inventory for ${context.familyName} currently has 0 matching items."
        } else {
            "Read ${items.size} pantry item(s) in ${context.familyName}."
        }
        val structured = items.joinToString("\n") { item ->
            val qty = item.quantity?.let { "${RecipeEngine.formatCulinaryQuantity(it)} ${item.unit}".trim() }.orEmpty()
            "• ${item.name}${if (qty.isNotBlank()) " ($qty)" else ""} [${item.category}]"
        }
        return AiToolExecutionOutput(
            result = AiToolExecutionResult("read_pantry_inventory", true, true, summary, structured),
            actionLog = buildLog("executed", summary, ""),
        )
    }

    private fun executeShoppingProposal(
        request: AiToolCallRequest,
        context: AuthorizedFamilyContext,
        buildLog: (String, String, String) -> AiActionLogRecord,
    ): AiToolExecutionOutput {
        val recipe = findRecipeInContext(request, context)
            ?: return AiToolExecutionOutput(
                result = AiToolExecutionResult(
                    toolName = "generate_shopping_list_proposal",
                    success = false,
                    authorized = true,
                    summary = "No saved recipe matched to build a shopping list proposal.",
                    errorMessage = "Recipe not found.",
                ),
                actionLog = buildLog("failed", "Shopping list proposal failed: recipe not found.", ""),
            )

        val targetServings = request.arguments["targetServings"]?.toDoubleOrNull()?.coerceIn(0.5, 100.0)
            ?: recipe.servings

        val aggregated = RecipeEngine.aggregateIngredientsForShopping(
            ingredients = recipe.ingredients,
            baseServings = recipe.servings,
            targetServings = targetServings,
        )

        val proposals = aggregated.map { agg ->
            AiShoppingProposalItem(
                name = agg.name,
                quantity = agg.quantity,
                unit = agg.unit,
                prepNote = agg.prepNote,
                sourceRecipeId = recipe.id,
                sourceRecipeTitle = recipe.title,
            )
        }

        val summary = "Prepared ${proposals.size} shopping list item(s) for \"${recipe.title}\" (serves ${RecipeEngine.formatCulinaryQuantity(targetServings)}). Awaiting user approval."
        val structured = proposals.joinToString("\n") { p ->
            val qty = RecipeEngine.formatCulinaryQuantity(p.quantity)
            val prefix = listOf(qty, p.unit).filter { it.isNotBlank() }.joinToString(" ")
            "• ${if (prefix.isNotBlank()) "$prefix " else ""}${p.name}"
        }

        return AiToolExecutionOutput(
            result = AiToolExecutionResult(
                toolName = "generate_shopping_list_proposal",
                success = true,
                authorized = true,
                summary = summary,
                structuredData = structured,
                matchedRecipeIds = listOf(recipe.id),
                shoppingProposals = proposals,
            ),
            actionLog = buildLog("proposed", summary, recipe.id),
        )
    }

    private fun executeRetrievePreferences(
        context: AuthorizedFamilyContext,
        buildLog: (String, String, String) -> AiActionLogRecord,
    ): AiToolExecutionOutput {
        val structured = buildString {
            appendLine("Unit System: ${context.unitSystem}")
            appendLine("Preferred Servings: ${RecipeEngine.formatCulinaryQuantity(context.preferredServings)}")
            appendLine("Dietary Preferences: ${context.dietaryPreferences.joinToString(", ").ifBlank { "None recorded" }}")
            appendLine("Allergens: ${context.allergens.joinToString(", ").ifBlank { "None recorded" }}")
        }.trim()
        val summary = "Retrieved food preferences for ${context.familyName}."
        return AiToolExecutionOutput(
            result = AiToolExecutionResult("retrieve_family_food_preferences", true, true, summary, structured),
            actionLog = buildLog("executed", summary, ""),
        )
    }

    private fun findRecipeInContext(request: AiToolCallRequest, context: AuthorizedFamilyContext): Recipe? {
        val byId = request.arguments["recipeId"]?.trim().orEmpty()
        if (byId.isNotBlank()) {
            return context.recipes.firstOrNull { it.id == byId }
        }
        val query = request.arguments["title"].orEmpty()
            .ifBlank { request.arguments["query"].orEmpty() }
            .trim()
            .lowercase(Locale.US)
        if (query.isBlank()) return null
        return context.recipes.firstOrNull { it.title.equals(query, ignoreCase = true) }
            ?: context.recipes.firstOrNull { it.title.lowercase(Locale.US).contains(query) }
    }

    /**
     * Merges an incoming AI recipe draft patch into an existing draft while
     * STRICTLY preserving every field listed in [AiRecipeDraft.manuallyEditedFields].
     * Guarantees AI follow-up turns never silently overwrite manual user edits.
     */
    fun mergeDraftPreservingManualEdits(
        existing: AiRecipeDraft?,
        patch: AiRecipeDraft,
        familyId: String,
        userId: String,
        conversationId: String,
    ): AiRecipeDraft {
        if (existing == null) {
            return patch.copy(
                familyId = familyId,
                userId = userId,
                conversationId = conversationId,
            )
        }
        val locked = existing.manuallyEditedFields
        val mergedProvenance = existing.fieldProvenance.toMutableMap()
        patch.fieldProvenance.forEach { (field, prov) ->
            if (field !in locked) {
                mergedProvenance[field] = prov
            }
        }

        val nextTitle = if ("title" in locked || patch.title.isBlank()) existing.title else patch.title
        val nextDesc = if ("shortDescription" in locked || patch.shortDescription.isBlank()) existing.shortDescription else patch.shortDescription
        val nextCuisine = if ("cuisine" in locked || patch.cuisine.isBlank()) existing.cuisine else patch.cuisine
        val nextCategory = if ("mealCategory" in locked || patch.mealCategory.isBlank()) existing.mealCategory else patch.mealCategory
        val nextPrep = if ("prepMinutes" in locked || patch.prepMinutes == null) existing.prepMinutes else patch.prepMinutes
        val nextCook = if ("cookMinutes" in locked || patch.cookMinutes == null) existing.cookMinutes else patch.cookMinutes
        val nextServings = if ("servings" in locked || patch.servings == null) existing.servings else patch.servings
        val nextDifficulty = if ("difficulty" in locked || patch.difficulty.isBlank()) existing.difficulty else patch.difficulty
        val nextIngredients = if ("ingredients" in locked || patch.ingredients.isEmpty()) existing.ingredients else patch.ingredients
        val nextSteps = if ("steps" in locked || patch.steps.isEmpty()) existing.steps else patch.steps
        val nextTags = if ("tags" in locked || patch.tags.isEmpty()) existing.tags else (existing.tags + patch.tags).distinct().take(20)
        val nextDietary = if ("dietaryLabels" in locked || patch.dietaryLabels.isEmpty()) existing.dietaryLabels else (existing.dietaryLabels + patch.dietaryLabels).distinct().take(15)
        val nextStory = if ("familyStory" in locked || patch.familyStory.isBlank()) existing.familyStory else patch.familyStory
        val nextSource = if ("sourceInfo" in locked || patch.sourceInfo.isBlank()) existing.sourceInfo else patch.sourceInfo

        val nextRawText = when {
            patch.extractedRawText.isBlank() -> existing.extractedRawText
            existing.extractedRawText.isBlank() -> patch.extractedRawText
            existing.extractedRawText.contains(patch.extractedRawText) -> existing.extractedRawText
            else -> "${existing.extractedRawText}\n---\n${patch.extractedRawText}".take(8000)
        }

        val mergedPhotos = (existing.attachedPhotoDataUris + patch.attachedPhotoDataUris).distinct().take(4)

        return existing.copy(
            familyId = familyId,
            userId = userId,
            conversationId = conversationId,
            status = if (existing.status == AiDraftStatus.PUBLISHED) existing.status else patch.status,
            title = nextTitle,
            shortDescription = nextDesc,
            cuisine = nextCuisine,
            mealCategory = nextCategory,
            prepMinutes = nextPrep,
            cookMinutes = nextCook,
            servings = nextServings,
            difficulty = nextDifficulty,
            ingredients = nextIngredients,
            steps = nextSteps,
            tags = nextTags,
            dietaryLabels = nextDietary,
            familyStory = nextStory,
            sourceInfo = nextSource,
            fieldProvenance = mergedProvenance,
            manuallyEditedFields = locked,
            uncertainFields = patch.uncertainFields.ifEmpty { existing.uncertainFields },
            missingFields = patch.missingFields,
            extractedRawText = nextRawText,
            attachedPhotoDataUris = mergedPhotos,
        )
    }

    // =========================================================================
    // Phase 5 Smart Kitchen Tool Executors (Strictly Grounded in Workspace Data)
    // =========================================================================

    private fun executeGenerateMealPlanProposal(
        request: AiToolCallRequest,
        context: AuthorizedFamilyContext,
        buildLog: (String, String, String) -> AiActionLogRecord,
    ): AiToolExecutionOutput {
        val days = request.arguments["days"]?.toIntOrNull()?.coerceIn(1, 7) ?: 7
        val dietary = request.arguments["dietary"]?.takeIf { it.isNotBlank() }
        val maxMinutes = request.arguments["maxMinutes"]?.toIntOrNull()
        val budgetInr = request.arguments["budgetInr"]?.toDoubleOrNull()
        val servings = request.arguments["targetServings"]?.toDoubleOrNull() ?: context.preferredServings
        val mealTypeArg = request.arguments["mealType"]?.trim().orEmpty()
        val categories = if (mealTypeArg.isNotBlank()) {
            mealTypeArg.split(",").map { it.trim().replaceFirstChar { c -> c.uppercaseChar() } }.filter { it.isNotBlank() }
        } else {
            listOf("Breakfast", "Lunch", "Dinner")
        }

        val slots = SmartKitchenEngine.buildStructuredMealPlanProposal(
            startDateIso = SmartKitchenEngine.todayIso(),
            days = days,
            mealCategories = categories,
            recipes = context.recipes,
            pantryItems = context.pantryItems,
            recentMeals = context.mealPlanItems,
            leftovers = context.leftoverItems,
            dietaryFilter = dietary,
            maxMinutes = maxMinutes,
            budgetLimitInr = budgetInr,
            servings = servings,
        )

        val cookbookCount = slots.count { it.isExistingFamilyRecipe }
        val ideaCount = slots.size - cookbookCount
        val summary = "Prepared a $days-day meal plan proposal (${slots.size} meals: $cookbookCount from ${context.familyName} cookbook, $ideaCount new AI ideas). Awaiting user approval."
        val structured = slots.take(12).joinToString("\n") { s ->
            val tag = if (s.isExistingFamilyRecipe) "COOKBOOK" else "AI IDEA"
            "- ${s.dayLabel} ${s.mealCategory}: ${s.title} [$tag] (${s.estimatedMinutes}m, serves ${s.servings})"
        }

        return AiToolExecutionOutput(
            result = AiToolExecutionResult(
                toolName = "generate_meal_plan_proposal",
                success = true,
                summary = summary,
                structuredData = structured,
                mealPlanSlots = slots,
            ),
            actionLog = buildLog("proposed", summary, ""),
        )
    }

    private fun executeFindExpiringIngredientRecipes(
        context: AuthorizedFamilyContext,
        buildLog: (String, String, String) -> AiActionLogRecord,
    ): AiToolExecutionOutput {
        val expiringItems = context.pantryItems.filter { item ->
            val st = SmartKitchenEngine.evaluateExpiryStatus(item.expiryDateEpochMs)
            (item.quantity ?: 1.0) > 0.0 && (st == ExpiryStatus.EXPIRING_TODAY || st == ExpiryStatus.EXPIRING_SOON)
        }
        if (expiringItems.isEmpty()) {
            val msg = "No pantry items are currently recorded as expiring soon in ${context.familyName}."
            return AiToolExecutionOutput(
                result = AiToolExecutionResult("find_expiring_ingredient_recipes", true, true, msg, structuredData = msg),
                actionLog = buildLog("executed", msg, ""),
            )
        }

        val recs = SmartKitchenEngine.recommendRecipesForPlanner(
            recipes = context.recipes,
            pantryItems = context.pantryItems,
            recentMealPlanItems = context.mealPlanItems,
            leftovers = context.leftoverItems,
        ).filter { it.expiringRescuedIngredients.isNotEmpty() }

        val expiringNames = expiringItems.joinToString(", ") { it.name }
        val structured = buildString {
            appendLine("Expiring soon in ${context.familyName} pantry: $expiringNames")
            if (recs.isEmpty()) {
                appendLine("No saved family cookbook recipes directly use these expiring items yet.")
            } else {
                recs.take(5).forEach { r ->
                    val missing = if (r.missingIngredients.isEmpty()) "all ingredients on hand" else "missing: ${r.missingIngredients.take(4).joinToString(", ")}"
                    appendLine("- ${r.recipe.title} [IN COOKBOOK] rescues: ${r.expiringRescuedIngredients.joinToString(", ")} ($missing)")
                }
            }
            appendLine("Note: ${SmartKitchenEngine.FOOD_SAFETY_DISCLAIMER}")
        }.trim()

        val suggestions = recs.take(5).map { r ->
            AiMealSuggestion(
                title = r.recipe.title,
                description = r.reason,
                estimatedMinutes = r.recipe.totalMinutes.coerceAtLeast(10),
                servings = r.recipe.servings,
                isExistingFamilyRecipe = true,
                existingRecipeId = r.recipe.id,
                matchedIngredients = r.expiringRescuedIngredients,
            )
        }
        val summary = "Found ${expiringItems.size} expiring pantry item(s) and ${recs.size} matching cookbook recipe(s)."
        return AiToolExecutionOutput(
            result = AiToolExecutionResult(
                toolName = "find_expiring_ingredient_recipes",
                success = true,
                summary = summary,
                structuredData = structured,
                mealSuggestions = suggestions,
            ),
            actionLog = buildLog("executed", summary, ""),
        )
    }

    private fun executeSuggestLeftoverRecipes(
        context: AuthorizedFamilyContext,
        buildLog: (String, String, String) -> AiActionLogRecord,
    ): AiToolExecutionOutput {
        val activeLeftovers = context.leftoverItems.filter { it.status == LeftoverStatus.ACTIVE.wireValue }
        if (activeLeftovers.isEmpty()) {
            val msg = "No active leftovers are currently logged in ${context.familyName}."
            return AiToolExecutionOutput(
                result = AiToolExecutionResult("suggest_leftover_recipes", true, true, msg, structuredData = msg),
                actionLog = buildLog("executed", msg, ""),
            )
        }
        val structured = buildString {
            appendLine("Active leftovers in ${context.familyName}:")
            activeLeftovers.forEach { left ->
                val exp = SmartKitchenEngine.evaluateExpiryStatus(left.useByDateEpochMs)
                appendLine("- ${left.dishName} (${left.quantityText.ifBlank { "${left.servingsRemaining} servings" }}, ${left.storageMethod}, ${exp.label})")
            }
            appendLine("Safety note: ${SmartKitchenEngine.LEFTOVER_STORAGE_GUIDANCE}")
        }.trim()
        val summary = "Reviewed ${activeLeftovers.size} active leftover(s) for creative meal ideas."
        return AiToolExecutionOutput(
            result = AiToolExecutionResult("suggest_leftover_recipes", true, true, summary, structuredData = structured),
            actionLog = buildLog("executed", summary, ""),
        )
    }

    private fun executeIdentifyLowStockItems(
        context: AuthorizedFamilyContext,
        buildLog: (String, String, String) -> AiActionLogRecord,
    ): AiToolExecutionOutput {
        val lowItems = context.pantryItems.filter { SmartKitchenEngine.isLowStock(it) }
        if (lowItems.isEmpty()) {
            val msg = "No pantry items are currently below their minimum stock threshold."
            return AiToolExecutionOutput(
                result = AiToolExecutionResult("identify_low_stock_items", true, true, msg, structuredData = msg),
                actionLog = buildLog("executed", msg, ""),
            )
        }
        val structured = lowItems.joinToString("\n") { item ->
            "- ${item.name}: ${item.quantity ?: 0.0} ${item.unit} (min threshold: ${item.minStockThreshold} ${item.unit})"
        }
        val proposals = lowItems.map { item ->
            val restockQty = ((item.minStockThreshold ?: 1.0) * 2.0 - (item.quantity ?: 0.0)).coerceAtLeast(1.0)
            AiShoppingProposalItem(
                name = item.name,
                quantity = restockQty,
                unit = item.unit,
                prepNote = "Low-stock restock",
            )
        }
        val summary = "Identified ${lowItems.size} low-stock pantry item(s)."
        return AiToolExecutionOutput(
            result = AiToolExecutionResult(
                toolName = "identify_low_stock_items",
                success = true,
                summary = summary,
                structuredData = structured,
                shoppingProposals = proposals,
            ),
            actionLog = buildLog("executed", summary, ""),
        )
    }

    private fun executeMealPlanShoppingProposal(
        context: AuthorizedFamilyContext,
        buildLog: (String, String, String) -> AiActionLogRecord,
    ): AiToolExecutionOutput {
        val recipesById = context.recipes.associateBy { it.id }
        val contributions = context.mealPlanItems.mapNotNull { m ->
            val r = recipesById[m.recipeId] ?: return@mapNotNull null
            SmartKitchenEngine.RecipeContribution(recipe = r, targetServings = m.servings)
        }
        if (contributions.isEmpty()) {
            val msg = "No recipe-linked meals are currently scheduled in the meal plan."
            return AiToolExecutionOutput(
                result = AiToolExecutionResult("generate_meal_plan_shopping_proposal", false, true, msg, errorMessage = msg),
                actionLog = buildLog("failed", msg, ""),
            )
        }
        val proposal = SmartKitchenEngine.buildShoppingProposal(
            sourceTitle = "Scheduled Meal Plan",
            contributions = contributions,
            pantryItems = context.pantryItems,
            currency = context.defaultCurrency,
        )
        val proposals = proposal.items.filter { it.includeInList }.map { p ->
            AiShoppingProposalItem(
                name = p.name,
                quantity = if (p.applyPantryDeduction) p.netQuantityToBuy else p.requiredQuantity,
                unit = p.unit,
                prepNote = p.prepNotes,
                sourceRecipeId = p.sourceRecipeIds.firstOrNull().orEmpty(),
                sourceRecipeTitle = p.sourceRecipeTitles.joinToString(", "),
            )
        }
        val summary = "Prepared unit-safe shopping proposal with ${proposals.size} net item(s) (${proposal.pantryMatchedCount} compared against pantry non-destructively)."
        return AiToolExecutionOutput(
            result = AiToolExecutionResult(
                toolName = "generate_meal_plan_shopping_proposal",
                success = true,
                summary = summary,
                shoppingProposals = proposals,
            ),
            actionLog = buildLog("proposed", summary, ""),
        )
    }
}
