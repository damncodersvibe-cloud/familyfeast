package com.example.core

import com.example.data.model.Recipe
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeSortOption
import com.example.data.model.RecipeStatus
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

data class RecipeFilterState(
    val searchQuery: String = "",
    val mealCategory: String? = null,
    val cuisine: String? = null,
    val difficulty: String? = null,
    val maxPrepMinutes: Int? = null,
    val maxCookMinutes: Int? = null,
    val dietaryLabel: String? = null,
    val ingredientQuery: String = "",
    val tag: String? = null,
    val contributorName: String? = null,
    val favoritesOnly: Boolean = false,
    val statusFilter: String? = null, // null = all permitted, "published", "draft"
    val collectionId: String? = null,
    val sortOption: RecipeSortOption = RecipeSortOption.NEWEST,
) {
    fun activeFilterCount(): Int {
        var count = 0
        if (!mealCategory.isNullOrBlank()) count++
        if (!cuisine.isNullOrBlank()) count++
        if (!difficulty.isNullOrBlank()) count++
        if (maxPrepMinutes != null) count++
        if (maxCookMinutes != null) count++
        if (!dietaryLabel.isNullOrBlank()) count++
        if (ingredientQuery.isNotBlank()) count++
        if (!tag.isNullOrBlank()) count++
        if (!contributorName.isNullOrBlank()) count++
        if (favoritesOnly) count++
        if (!statusFilter.isNullOrBlank()) count++
        if (!collectionId.isNullOrBlank()) count++
        return count
    }
}

data class AggregatedShoppingIngredient(
    val name: String,
    val quantity: Double?,
    val unit: String,
    val prepNote: String,
)

object RecipeEngine {

    /**
     * Scales a structured numeric ingredient quantity smoothly when adjusting servings.
     * Returns null when the ingredient has no numeric quantity (e.g., "to taste").
     */
    fun scaleQuantity(quantity: Double?, baseServings: Double, targetServings: Double): Double? {
        if (quantity == null || quantity <= 0.0) return null
        val safeBase = if (baseServings > 0.0) baseServings else 1.0
        val safeTarget = if (targetServings > 0.0) targetServings else safeBase
        val scaled = quantity * (safeTarget / safeBase)
        return (scaled * 100.0).roundToInt() / 100.0
    }

    /**
     * Formats numeric quantities cleanly for cooks (e.g., 0.5 -> "½", 1.25 -> "1 ¼", 2.0 -> "2").
     */
    fun formatCulinaryQuantity(value: Double?): String {
        if (value == null || value <= 0.0) return ""
        val whole = floor(value).toInt()
        val frac = value - whole

        if (frac < 0.03) return whole.toString()
        if (frac > 0.97) return (whole + 1).toString()

        val fractionSymbol = when {
            abs(frac - 0.125) < 0.03 -> "⅛"
            abs(frac - 0.25) < 0.04 -> "¼"
            abs(frac - 0.333) < 0.04 -> "⅓"
            abs(frac - 0.5) < 0.04 -> "½"
            abs(frac - 0.666) < 0.04 -> "⅔"
            abs(frac - 0.75) < 0.04 -> "¾"
            else -> null
        }

        return if (fractionSymbol != null) {
            if (whole > 0) "$whole $fractionSymbol" else fractionSymbol
        } else {
            val formatted = String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
            formatted
        }
    }

    /**
     * Strictly determines whether two measurement units can be combined safely.
     * NEVER auto-combines incompatible units (e.g., "g" vs "pieces", "cup" vs "ml").
     */
    fun canCombineUnits(unitA: String, unitB: String): Boolean {
        val normA = unitA.trim().lowercase(Locale.US)
        val normB = unitB.trim().lowercase(Locale.US)
        if (normA.isEmpty() || normB.isEmpty()) return normA == normB
        return normA == normB
    }

    /**
     * Prepares scaled recipe ingredients for the family shopping list.
     * Combines duplicate ingredient names ONLY when measurement units are strictly identical;
     * incompatible units remain separate rows so quantities are never corrupted.
     */
    fun aggregateIngredientsForShopping(
        ingredients: List<RecipeIngredient>,
        baseServings: Double,
        targetServings: Double,
    ): List<AggregatedShoppingIngredient> {
        val grouped = linkedMapOf<String, AggregatedShoppingIngredient>()
        val unmerged = mutableListOf<AggregatedShoppingIngredient>()

        for (ing in ingredients) {
            val cleanName = ing.name.trim()
            if (cleanName.isBlank()) continue
            val cleanUnit = ing.unit.trim()
            val scaledQty = scaleQuantity(ing.quantity, baseServings, targetServings)

            if (scaledQty == null) {
                unmerged.add(
                    AggregatedShoppingIngredient(
                        name = cleanName,
                        quantity = null,
                        unit = cleanUnit,
                        prepNote = ing.prepNote.trim(),
                    )
                )
                continue
            }

            // Key strictly includes normalized unit so incompatible units NEVER merge
            val key = "${cleanName.lowercase(Locale.US)}|${cleanUnit.lowercase(Locale.US)}"
            val existing = grouped[key]
            if (existing != null && existing.quantity != null && canCombineUnits(existing.unit, cleanUnit)) {
                val summed = ((existing.quantity + scaledQty) * 100.0).roundToInt() / 100.0
                val mergedNote = listOf(existing.prepNote, ing.prepNote.trim())
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString("; ")
                    .take(160)
                grouped[key] = existing.copy(quantity = summed, prepNote = mergedNote)
            } else {
                grouped[key] = AggregatedShoppingIngredient(
                    name = cleanName,
                    quantity = scaledQty,
                    unit = cleanUnit,
                    prepNote = ing.prepNote.trim(),
                )
            }
        }

        return grouped.values.toList() + unmerged
    }

    /**
     * Combinable real-data search, multi-facet filtering, and sorting across workspace recipes.
     */
    fun filterAndSortRecipes(
        recipes: List<Recipe>,
        favoriteRecipeIds: Set<String>,
        collectionRecipeIds: Set<String>?,
        filter: RecipeFilterState,
    ): List<Recipe> {
        val q = filter.searchQuery.trim().lowercase(Locale.US)
        val ingQ = filter.ingredientQuery.trim().lowercase(Locale.US)

        val filtered = recipes.filter { recipe ->
            val matchesCollection = collectionRecipeIds == null || recipe.id in collectionRecipeIds
            val matchesFavorites = !filter.favoritesOnly || recipe.id in favoriteRecipeIds
            val matchesStatus = filter.statusFilter.isNullOrBlank() ||
                recipe.status.equals(filter.statusFilter, ignoreCase = true)
            val matchesCategory = filter.mealCategory.isNullOrBlank() ||
                recipe.mealCategory.equals(filter.mealCategory, ignoreCase = true)
            val matchesCuisine = filter.cuisine.isNullOrBlank() ||
                recipe.cuisine.equals(filter.cuisine, ignoreCase = true)
            val matchesDifficulty = filter.difficulty.isNullOrBlank() ||
                recipe.difficulty.equals(filter.difficulty, ignoreCase = true)
            val matchesMaxPrep = filter.maxPrepMinutes == null || recipe.prepMinutes <= filter.maxPrepMinutes
            val matchesMaxCook = filter.maxCookMinutes == null || recipe.cookMinutes <= filter.maxCookMinutes
            val matchesDietary = filter.dietaryLabel.isNullOrBlank() ||
                recipe.dietaryLabels.any { it.equals(filter.dietaryLabel, ignoreCase = true) }
            val matchesTag = filter.tag.isNullOrBlank() ||
                recipe.tags.any { it.equals(filter.tag, ignoreCase = true) }
            val matchesContributor = filter.contributorName.isNullOrBlank() ||
                recipe.contributorName.equals(filter.contributorName, ignoreCase = true)
            val matchesIngredient = ingQ.isBlank() ||
                recipe.ingredients.any {
                    it.name.lowercase(Locale.US).contains(ingQ) ||
                        it.prepNote.lowercase(Locale.US).contains(ingQ)
                }
            val matchesQuery = q.isBlank() ||
                recipe.title.lowercase(Locale.US).contains(q) ||
                recipe.shortDescription.lowercase(Locale.US).contains(q) ||
                recipe.cuisine.lowercase(Locale.US).contains(q) ||
                recipe.mealCategory.lowercase(Locale.US).contains(q) ||
                recipe.contributorName.lowercase(Locale.US).contains(q) ||
                recipe.tags.any { it.lowercase(Locale.US).contains(q) } ||
                recipe.dietaryLabels.any { it.lowercase(Locale.US).contains(q) } ||
                recipe.ingredients.any { it.name.lowercase(Locale.US).contains(q) }

            matchesCollection &&
                matchesFavorites &&
                matchesStatus &&
                matchesCategory &&
                matchesCuisine &&
                matchesDifficulty &&
                matchesMaxPrep &&
                matchesMaxCook &&
                matchesDietary &&
                matchesTag &&
                matchesContributor &&
                matchesIngredient &&
                matchesQuery
        }

        return when (filter.sortOption) {
            RecipeSortOption.NEWEST -> filtered.sortedByDescending {
                it.createdAt?.seconds ?: it.updatedAt?.seconds ?: 0L
            }
            RecipeSortOption.OLDEST -> filtered.sortedBy {
                it.createdAt?.seconds ?: it.updatedAt?.seconds ?: Long.MAX_VALUE
            }
            RecipeSortOption.ALPHABETICAL -> filtered.sortedBy {
                it.title.lowercase(Locale.US)
            }
            RecipeSortOption.RECENTLY_UPDATED -> filtered.sortedByDescending {
                it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L
            }
            RecipeSortOption.MOST_FAVOURITED -> filtered.sortedWith(
                compareByDescending<Recipe> { it.favoriteCount }
                    .thenByDescending { it.updatedAt?.seconds ?: 0L }
            )
        }
    }

    /**
     * Detects meaningful edits between an existing recipe and a newly saved revision so
     * Recipe History snapshots accurately summarize changed ingredients, quantities,
     * instructions, photographs, description, or metadata.
     */
    fun detectVersionChanges(
        oldRecipe: Recipe?,
        newRecipe: Recipe,
        photosChanged: Boolean = false,
    ): Pair<List<String>, String> {
        if (oldRecipe == null) {
            val statusLabel = if (newRecipe.parsedStatus() == RecipeStatus.DRAFT) "draft" else "published recipe"
            return listOf("Initial Version") to "Created initial $statusLabel"
        }

        val sections = mutableListOf<String>()

        if (oldRecipe.title != newRecipe.title || oldRecipe.shortDescription != newRecipe.shortDescription) {
            sections.add("Description")
        }

        val oldIngNames = oldRecipe.ingredients.map { it.name.trim().lowercase(Locale.US) to it.groupName.trim() }
        val newIngNames = newRecipe.ingredients.map { it.name.trim().lowercase(Locale.US) to it.groupName.trim() }
        val oldQtyUnits = oldRecipe.ingredients.map { Triple(it.name.trim().lowercase(Locale.US), it.quantity, it.unit.trim()) }
        val newQtyUnits = newRecipe.ingredients.map { Triple(it.name.trim().lowercase(Locale.US), it.quantity, it.unit.trim()) }

        if (oldIngNames != newIngNames) {
            sections.add("Ingredients")
        } else if (oldQtyUnits != newQtyUnits || oldRecipe.ingredients != newRecipe.ingredients) {
            sections.add("Quantities")
        }

        val oldSteps = oldRecipe.steps.map { Triple(it.instruction.trim(), it.durationMinutes, it.note.trim()) }
        val newSteps = newRecipe.steps.map { Triple(it.instruction.trim(), it.durationMinutes, it.note.trim()) }
        if (oldSteps != newSteps) {
            sections.add("Instructions")
        }

        if (photosChanged || oldRecipe.coverMediaId != newRecipe.coverMediaId || oldRecipe.coverImageData != newRecipe.coverImageData) {
            sections.add("Photographs")
        }

        if (
            oldRecipe.cuisine != newRecipe.cuisine ||
            oldRecipe.mealCategory != newRecipe.mealCategory ||
            oldRecipe.prepMinutes != newRecipe.prepMinutes ||
            oldRecipe.cookMinutes != newRecipe.cookMinutes ||
            oldRecipe.servings != newRecipe.servings ||
            oldRecipe.difficulty != newRecipe.difficulty ||
            oldRecipe.tags != newRecipe.tags ||
            oldRecipe.dietaryLabels != newRecipe.dietaryLabels ||
            oldRecipe.familyStory != newRecipe.familyStory ||
            oldRecipe.sourceInfo != newRecipe.sourceInfo ||
            oldRecipe.status != newRecipe.status
        ) {
            sections.add("Details")
        }

        if (sections.isEmpty()) {
            return emptyList<String>() to "Saved without structural changes"
        }

        val summary = "Updated ${sections.joinToString(", ")}"
        return sections to summary.take(300)
    }

    /**
     * Builds a clean human-readable family share text block for Android share sheet.
     */
    fun buildShareSummary(recipe: Recipe, familyName: String, targetServings: Double): String {
        val sb = StringBuilder()
        sb.appendLine("🍲 ${recipe.title} — from $familyName on Family Feast")
        if (recipe.shortDescription.isNotBlank()) {
            sb.appendLine(recipe.shortDescription)
        }
        sb.appendLine("⏱ Total: ${recipe.totalMinutes} min • Serves: ${formatCulinaryQuantity(targetServings)} • ${recipe.difficulty}")
        if (recipe.ingredients.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Ingredients:")
            recipe.ingredients.forEach { ing ->
                val qty = formatCulinaryQuantity(scaleQuantity(ing.quantity, recipe.servings, targetServings))
                val unit = ing.unit.trim()
                val prefix = listOf(qty, unit).filter { it.isNotBlank() }.joinToString(" ")
                val note = ing.prepNote.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                val opt = if (ing.optional) " [optional]" else ""
                sb.appendLine("• ${if (prefix.isNotBlank()) "$prefix " else ""}${ing.name}$note$opt")
            }
        }
        if (recipe.steps.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Instructions:")
            recipe.steps.forEachIndexed { idx, step ->
                val dur = step.durationMinutes?.let { " (${it}m)" }.orEmpty()
                sb.appendLine("${idx + 1}. ${step.instruction}$dur")
            }
        }
        if (recipe.familyStory.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("Family Story: ${recipe.familyStory}")
        }
        return sb.toString().trim()
    }
}
