package com.example.core

import com.example.ai.PantryItem
import com.example.data.model.AggregatedShoppingProposalItem
import com.example.data.model.AiMealPlanProposalSlot
import com.example.data.model.AutomationEventType
import com.example.data.model.CurrencyOption
import com.example.data.model.DefaultMealCategories
import com.example.data.model.ExpiryStatus
import com.example.data.model.LeftoverItem
import com.example.data.model.LeftoverStatus
import com.example.data.model.MealPlanItem
import com.example.data.model.NotificationPreference
import com.example.data.model.PantryDeductionProposal
import com.example.data.model.Recipe
import com.example.data.model.RecipeIngredient
import com.example.data.model.SmartRecipeRecommendation
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure deterministic engine powering Phase 5 Smart Kitchen Management:
 * - Ingredient normalization & unit-safe aggregation (compatible mass/volume/count only)
 * - Non-destructive pantry deduction proposals with per-item overrides
 * - Expiry & low-stock classification with mandatory food-safety disclaimer
 * - Intelligent recipe recommendations for meal planning (dietary, cuisine, prep time,
 *   7-day variety, pantry availability, expiring rescue, leftover awareness)
 * - Idempotent automation event keys & alert generation
 * - Currency formatting (INR ₹ default, configurable) & calendar ISO date helpers
 */
object SmartKitchenEngine {

    const val FOOD_SAFETY_DISCLAIMER =
        "Recorded expiry dates are helpful reminders only and do not guarantee that an item is safe to consume. Always inspect food before eating."

    const val LEFTOVER_STORAGE_GUIDANCE =
        "Store leftovers promptly in clean, airtight containers and label the date. Recorded use-by dates are reminders only—always check smell, appearance, and temperature before consuming."

    private const val DAY_MS = 86_400_000L

    // -------------------------------------------------------------------------
    // 1. Date & Calendar Helpers (ISO yyyy-MM-dd, API-level independent)
    // -------------------------------------------------------------------------

    fun todayIso(nowMs: Long = System.currentTimeMillis()): String = formatIsoDate(nowMs)

    fun formatIsoDate(epochMs: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(epochMs))
    }

    fun parseIsoDateToEpochMs(iso: String): Long {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            sdf.isLenient = false
            sdf.parse(iso.trim())?.time ?: startOfDayMs(System.currentTimeMillis())
        } catch (_: Exception) {
            startOfDayMs(System.currentTimeMillis())
        }
    }

    fun startOfDayMs(epochMs: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = epochMs
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun addDaysIso(iso: String, deltaDays: Int): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = parseIsoDateToEpochMs(iso)
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        return formatIsoDate(cal.timeInMillis)
    }

    fun weekDatesIso(anchorIso: String): List<String> {
        val cal = Calendar.getInstance()
        cal.timeInMillis = parseIsoDateToEpochMs(anchorIso)
        // Normalize to Monday as start of planning week
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val diffToMonday = when (dayOfWeek) {
            Calendar.SUNDAY -> -6
            else -> Calendar.MONDAY - dayOfWeek
        }
        cal.add(Calendar.DAY_OF_MONTH, diffToMonday)
        return (0 until 7).map { offset ->
            val dayCal = cal.clone() as Calendar
            dayCal.add(Calendar.DAY_OF_MONTH, offset)
            formatIsoDate(dayCal.timeInMillis)
        }
    }

    fun monthDatesIso(anchorIso: String): List<String> {
        val cal = Calendar.getInstance()
        cal.timeInMillis = parseIsoDateToEpochMs(anchorIso)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return (1..maxDay).map { day ->
            cal.set(Calendar.DAY_OF_MONTH, day)
            formatIsoDate(cal.timeInMillis)
        }
    }

    fun shortDayLabel(iso: String): String {
        val sdf = SimpleDateFormat("EEE", Locale.US)
        return sdf.format(Date(parseIsoDateToEpochMs(iso)))
    }

    fun shortDateHeader(iso: String): String {
        val sdf = SimpleDateFormat("EEE, d MMM", Locale.US)
        return sdf.format(Date(parseIsoDateToEpochMs(iso)))
    }

    fun monthYearHeader(iso: String): String {
        val sdf = SimpleDateFormat("MMMM yyyy", Locale.US)
        return sdf.format(Date(parseIsoDateToEpochMs(iso)))
    }

    fun formatShortEpochDate(epochMs: Long?): String {
        if (epochMs == null || epochMs <= 0L) return "Not set"
        val sdf = SimpleDateFormat("d MMM yyyy", Locale.US)
        return sdf.format(Date(epochMs))
    }

    // -------------------------------------------------------------------------
    // 2. Currency Formatting (INR ₹ default, configurable)
    // -------------------------------------------------------------------------

    fun formatMoney(amount: Double?, currencyCode: String = CurrencyOption.INR.code): String {
        if (amount == null) return "—"
        val opt = CurrencyOption.fromCode(currencyCode)
        val rounded = (amount * 100.0).roundToInt() / 100.0
        val text = if (abs(rounded - rounded.roundToInt()) < 0.005) {
            rounded.roundToInt().toString()
        } else {
            String.format(Locale.US, "%.2f", rounded)
        }
        return "${opt.symbol}$text"
    }

    // -------------------------------------------------------------------------
    // 3. Ingredient Normalization & Unit-Safe Conversion (NEVER unsafe!)
    // -------------------------------------------------------------------------

    enum class UnitDimension { MASS, VOLUME, COUNT, OTHER }

    data class NormalizedUnit(
        val canonicalUnit: String,
        val dimension: UnitDimension,
        val factorToBase: Double, // grams for MASS, ml for VOLUME, 1.0 for COUNT/OTHER
    )

    fun normalizeIngredientName(raw: String): String {
        val cleaned = raw.trim()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\s-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.length <= 3) return cleaned
        return when {
            cleaned.endsWith("oes") -> cleaned.dropLast(2) // tomatoes -> tomato, potatoes -> potato
            cleaned.endsWith("ies") && cleaned.length > 4 -> cleaned.dropLast(3) + "y" // berries -> berry
            cleaned.endsWith("ves") && cleaned.length > 4 -> cleaned.dropLast(3) + "f" // leaves -> leaf
            cleaned.endsWith("s") && !cleaned.endsWith("ss") && !cleaned.endsWith("us") -> cleaned.dropLast(1)
            else -> cleaned
        }
    }

    fun parseUnit(rawUnit: String): NormalizedUnit {
        val norm = rawUnit.trim().lowercase(Locale.US).trimEnd('.')
        return when (norm) {
            "mg", "milligram", "milligrams" -> NormalizedUnit("mg", UnitDimension.MASS, 0.001)
            "g", "gm", "gms", "gram", "grams" -> NormalizedUnit("g", UnitDimension.MASS, 1.0)
            "kg", "kgs", "kilogram", "kilograms", "kilo", "kilos" -> NormalizedUnit("kg", UnitDimension.MASS, 1000.0)
            "oz", "ounce", "ounces" -> NormalizedUnit("oz", UnitDimension.MASS, 28.3495)
            "lb", "lbs", "pound", "pounds" -> NormalizedUnit("lb", UnitDimension.MASS, 453.592)

            "ml", "milliliter", "milliliters", "millilitre", "millilitres" -> NormalizedUnit("ml", UnitDimension.VOLUME, 1.0)
            "l", "lt", "ltr", "liter", "liters", "litre", "litres" -> NormalizedUnit("l", UnitDimension.VOLUME, 1000.0)
            "tsp", "teaspoon", "teaspoons" -> NormalizedUnit("tsp", UnitDimension.VOLUME, 5.0)
            "tbsp", "tablespoon", "tablespoons" -> NormalizedUnit("tbsp", UnitDimension.VOLUME, 15.0)
            "cup", "cups" -> NormalizedUnit("cup", UnitDimension.VOLUME, 240.0)

            "pc", "pcs", "piece", "pieces", "unit", "units", "whole", "nos", "no" -> NormalizedUnit("pcs", UnitDimension.COUNT, 1.0)
            "clove", "cloves" -> NormalizedUnit("cloves", UnitDimension.OTHER, 1.0)
            "pinch", "pinches" -> NormalizedUnit("pinch", UnitDimension.OTHER, 1.0)
            "bunch", "bunches" -> NormalizedUnit("bunch", UnitDimension.OTHER, 1.0)
            "pack", "packs", "packet", "packets" -> NormalizedUnit("pack", UnitDimension.OTHER, 1.0)
            "can", "cans" -> NormalizedUnit("can", UnitDimension.OTHER, 1.0)
            "slice", "slices" -> NormalizedUnit("slices", UnitDimension.OTHER, 1.0)
            "" -> NormalizedUnit("", UnitDimension.OTHER, 1.0)
            else -> NormalizedUnit(norm, UnitDimension.OTHER, 1.0)
        }
    }

    /**
     * Returns true ONLY when two units belong to the same convertible physical dimension
     * (MASS<->MASS, VOLUME<->VOLUME, COUNT<->COUNT) or are identical OTHER units.
     * NEVER claims MASS <-> VOLUME or MASS <-> COUNT are compatible!
     */
    fun areUnitsCompatible(unitA: String, unitB: String): Boolean {
        val a = parseUnit(unitA)
        val b = parseUnit(unitB)
        if (a.dimension == UnitDimension.OTHER || b.dimension == UnitDimension.OTHER) {
            return a.canonicalUnit == b.canonicalUnit
        }
        return a.dimension == b.dimension
    }

    /**
     * Converts a numeric quantity from one compatible unit to another.
     * Returns null if units are incompatible (no unsafe conversion ever occurs).
     */
    fun convertCompatibleQuantity(qty: Double, fromUnit: String, toUnit: String): Double? {
        if (!areUnitsCompatible(fromUnit, toUnit)) return null
        val from = parseUnit(fromUnit)
        val to = parseUnit(toUnit)
        if (from.canonicalUnit == to.canonicalUnit) return round2(qty)
        val inBase = qty * from.factorToBase
        return round2(inBase / to.factorToBase)
    }

    /**
     * Formats an aggregated base-dimension quantity into the cleanest human-friendly unit
     * (e.g., 1500 g -> 1.5 kg, 1200 ml -> 1.2 l).
     */
    fun formatFriendlyDimensionAmount(baseQty: Double, dimension: UnitDimension, fallbackUnit: String): Pair<Double, String> {
        return when (dimension) {
            UnitDimension.MASS -> {
                if (baseQty >= 1000.0) round2(baseQty / 1000.0) to "kg"
                else round2(baseQty) to "g"
            }
            UnitDimension.VOLUME -> {
                if (baseQty >= 1000.0) round2(baseQty / 1000.0) to "l"
                else round2(baseQty) to "ml"
            }
            UnitDimension.COUNT -> round2(baseQty) to "pcs"
            UnitDimension.OTHER -> round2(baseQty) to fallbackUnit
        }
    }

    fun inferGroceryCategory(ingredientName: String): String {
        val n = ingredientName.lowercase(Locale.US)
        return when {
            listOf("tomato", "onion", "potato", "spinach", "pepper", "carrot", "garlic", "ginger", "cilantro", "coriander", "lemon", "apple", "banana", "broccoli", "pea", "chili", "lettuce", "cucumber", "mushroom").any { n.contains(it) } -> "Produce"
            listOf("milk", "paneer", "cheese", "butter", "yogurt", "curd", "cream", "egg", "ghee").any { n.contains(it) } -> "Dairy & Eggs"
            listOf("rice", "flour", "atta", "dal", "lentil", "chickpea", "oats", "pasta", "noodle", "quinoa", "bread", "semolina").any { n.contains(it) } -> "Grains & Pulses"
            listOf("salt", "turmeric", "cumin", "masala", "chili powder", "paprika", "pepper", "oil", "vinegar", "soy sauce", "cardamom", "cinnamon", "mustard", "sugar", "honey").any { n.contains(it) } -> "Spices & Condiments"
            listOf("chicken", "fish", "mutton", "beef", "pork", "shrimp", "prawn", "tofu", "salmon").any { n.contains(it) } -> "Protein & Meat"
            listOf("tea", "coffee", "juice", "coconut milk", "broth", "stock").any { n.contains(it) } -> "Beverages"
            else -> "Pantry"
        }
    }

    // -------------------------------------------------------------------------
    // 4. Multi-Recipe / Meal-Plan Aggregation + Non-Destructive Pantry Deduction
    // -------------------------------------------------------------------------

    data class RecipeContribution(
        val recipe: Recipe,
        val targetServings: Double,
    )

    /**
     * Aggregates ingredients across multiple recipes (or scheduled meal-plan entries),
     * combining compatible units safely (`g + kg`, `ml + l`, `tsp + tbsp`), preserving
     * incompatible units as distinct warning-tagged rows, and calculating a NON-DESTRUCTIVE
     * pantry deduction proposal without ever modifying pantry inventory.
     */
    fun buildShoppingProposal(
        sourceTitle: String,
        contributions: List<RecipeContribution>,
        pantryItems: List<PantryItem>,
        currency: String = CurrencyOption.INR.code,
    ): PantryDeductionProposal {
        data class Bucket(
            val displayName: String,
            val normalizedName: String,
            val dimension: UnitDimension,
            val canonicalUnit: String,
            var baseTotal: Double?,
            var allOptional: Boolean,
            val recipeIds: MutableSet<String>,
            val recipeTitles: MutableSet<String>,
            val prepNotes: MutableSet<String>,
        )

        val buckets = linkedMapOf<String, Bucket>()
        val dimensionsByIngredient = mutableMapOf<String, MutableSet<String>>()

        for (contrib in contributions) {
            val recipe = contrib.recipe
            val baseServings = if (recipe.servings > 0.0) recipe.servings else 1.0
            val targetServings = if (contrib.targetServings > 0.0) contrib.targetServings else baseServings

            for (ing: RecipeIngredient in recipe.ingredients) {
                val rawName = ing.name.trim()
                if (rawName.isBlank()) continue
                val normName = normalizeIngredientName(rawName)
                val parsedUnit = parseUnit(ing.unit)
                val scaledQty = RecipeEngine.scaleQuantity(ing.quantity, baseServings, targetServings)

                val dimKey = if (parsedUnit.dimension == UnitDimension.OTHER) {
                    "OTHER:${parsedUnit.canonicalUnit}"
                } else {
                    parsedUnit.dimension.name
                }
                dimensionsByIngredient.getOrPut(normName) { mutableSetOf() }.add(dimKey)

                val bucketKey = if (scaledQty == null) {
                    "$normName|$dimKey|unquantified"
                } else {
                    "$normName|$dimKey"
                }

                val existing = buckets[bucketKey]
                val addBase = scaledQty?.let { it * parsedUnit.factorToBase }
                if (existing == null) {
                    buckets[bucketKey] = Bucket(
                        displayName = rawName,
                        normalizedName = normName,
                        dimension = parsedUnit.dimension,
                        canonicalUnit = parsedUnit.canonicalUnit,
                        baseTotal = addBase,
                        allOptional = ing.optional,
                        recipeIds = linkedSetOf(recipe.id),
                        recipeTitles = linkedSetOf(recipe.title),
                        prepNotes = linkedSetOf<String>().apply {
                            if (ing.prepNote.isNotBlank()) add(ing.prepNote.trim())
                        },
                    )
                } else {
                    if (existing.baseTotal != null && addBase != null) {
                        existing.baseTotal = existing.baseTotal!! + addBase
                    }
                    existing.allOptional = existing.allOptional && ing.optional
                    existing.recipeIds.add(recipe.id)
                    existing.recipeTitles.add(recipe.title)
                    if (ing.prepNote.isNotBlank()) existing.prepNotes.add(ing.prepNote.trim())
                }
            }
        }

        // Index pantry items by normalized ingredient name
        val pantryByNorm = pantryItems.groupBy { normalizeIngredientName(it.name) }

        var incompatibleCount = 0
        var pantryMatchedCount = 0

        val proposals = buckets.entries.map { (bucketKey, b) ->
            val hasIncompatible = (dimensionsByIngredient[b.normalizedName]?.size ?: 1) > 1
            if (hasIncompatible) incompatibleCount++

            val (reqQty, reqUnit) = if (b.baseTotal != null) {
                formatFriendlyDimensionAmount(b.baseTotal!!, b.dimension, b.canonicalUnit)
            } else {
                null to b.canonicalUnit
            }

            // Non-destructive pantry comparison: sum compatible positive pantry stock
            val matchingPantry = pantryByNorm[b.normalizedName].orEmpty()
            var compatiblePantryInReqUnit = 0.0
            var foundCompatiblePantry = false
            var anyPantryUnitMismatch = false
            var pantryUnitLabel = ""

            for (pItem in matchingPantry) {
                val pQty = pItem.quantity ?: continue
                if (pQty <= 0.0) continue
                if (reqQty != null && areUnitsCompatible(pItem.unit, reqUnit)) {
                    val converted = convertCompatibleQuantity(pQty, pItem.unit, reqUnit)
                    if (converted != null) {
                        compatiblePantryInReqUnit += converted
                        foundCompatiblePantry = true
                        pantryUnitLabel = reqUnit
                    }
                } else if (reqQty != null) {
                    anyPantryUnitMismatch = true
                    pantryUnitLabel = pItem.unit
                }
            }

            if (foundCompatiblePantry) pantryMatchedCount++
            val finalIncompatible = hasIncompatible || (anyPantryUnitMismatch && !foundCompatiblePantry)
            val roundedPantryAvail = if (foundCompatiblePantry) round2(compatiblePantryInReqUnit) else null
            val netToBuy = if (reqQty != null && roundedPantryAvail != null) {
                round2(max(0.0, reqQty - roundedPantryAvail))
            } else {
                reqQty
            }

            val autoInclude = if (netToBuy != null) netToBuy > 0.0 else true
            val noteParts = mutableListOf<String>()
            if (b.prepNotes.isNotEmpty()) noteParts.add(b.prepNotes.joinToString("; "))
            if (finalIncompatible) noteParts.add("Incompatible units kept separate—verify quantity")
            if (foundCompatiblePantry && netToBuy == 0.0) noteParts.add("Covered by pantry (uncheck deduction to buy anyway)")

            AggregatedShoppingProposalItem(
                key = bucketKey,
                name = b.displayName,
                normalizedName = b.normalizedName,
                requiredQuantity = reqQty,
                unit = reqUnit,
                category = inferGroceryCategory(b.displayName),
                optional = b.allOptional,
                incompatibleUnitWarning = finalIncompatible,
                pantryAvailableQty = roundedPantryAvail,
                pantryAvailableUnit = pantryUnitLabel,
                netQuantityToBuy = netToBuy,
                applyPantryDeduction = foundCompatiblePantry,
                includeInList = autoInclude,
                sourceRecipeIds = b.recipeIds.toList(),
                sourceRecipeTitles = b.recipeTitles.toList(),
                prepNotes = noteParts.joinToString(" • ").take(280),
            )
        }

        return PantryDeductionProposal(
            sourceTitle = sourceTitle,
            currency = currency,
            items = proposals,
            incompatibleUnitCount = incompatibleCount,
            pantryMatchedCount = pantryMatchedCount,
        )
    }

    // -------------------------------------------------------------------------
    // 5. Expiry & Low-Stock Evaluation
    // -------------------------------------------------------------------------

    fun evaluateExpiryStatus(
        expiryDateEpochMs: Long?,
        leadDays: Int = 3,
        nowMs: Long = System.currentTimeMillis(),
    ): ExpiryStatus {
        if (expiryDateEpochMs == null || expiryDateEpochMs <= 0L) return ExpiryStatus.UNKNOWN
        val todayStart = startOfDayMs(nowMs)
        val expiryStart = startOfDayMs(expiryDateEpochMs)
        val diffDays = ((expiryStart - todayStart) / DAY_MS).toInt()
        return when {
            diffDays < 0 -> ExpiryStatus.EXPIRED
            diffDays == 0 -> ExpiryStatus.EXPIRING_TODAY
            diffDays <= leadDays.coerceIn(1, 30) -> ExpiryStatus.EXPIRING_SOON
            else -> ExpiryStatus.FRESH
        }
    }

    fun isLowStock(item: PantryItem): Boolean {
        val threshold = item.minStockThreshold ?: return false
        val qty = item.quantity ?: return false
        return qty <= threshold
    }

    fun daysUntilExpiry(expiryDateEpochMs: Long?, nowMs: Long = System.currentTimeMillis()): Int? {
        if (expiryDateEpochMs == null || expiryDateEpochMs <= 0L) return null
        return ((startOfDayMs(expiryDateEpochMs) - startOfDayMs(nowMs)) / DAY_MS).toInt()
    }

    // -------------------------------------------------------------------------
    // 6. Intelligent Meal Planner Recommendations (Never Auto-Schedules!)
    // -------------------------------------------------------------------------

    fun recommendRecipesForPlanner(
        recipes: List<Recipe>,
        pantryItems: List<PantryItem>,
        recentMealPlanItems: List<MealPlanItem>,
        leftovers: List<LeftoverItem>,
        dietaryFilter: String? = null,
        cuisineFilter: String? = null,
        maxPrepMinutes: Int? = null,
        mealCategoryFilter: String? = null,
        leadDays: Int = 3,
        nowMs: Long = System.currentTimeMillis(),
        preferredCuisines: List<String> = emptyList(),
        avoidedOrAllergenTerms: List<String> = emptyList(),
        preferredCookMinutes: Int? = null,
        preferredDietaryStyle: String? = null,
        preferredMealGoals: List<String> = emptyList(),
        selectedIngredientNames: Set<String> = emptySet(),
    ): List<SmartRecipeRecommendation> {
        val availablePantryNames = pantryItems
            .filter { (it.quantity ?: 1.0) > 0.0 }
            .map { normalizeIngredientName(it.name) }
            .toSet()

        val normalizedSelected = selectedIngredientNames
            .map { normalizeIngredientName(it) }
            .filter { it.isNotBlank() }
            .toSet()

        val normalizedAvoid = avoidedOrAllergenTerms
            .map { normalizeIngredientName(it) }
            .filter { it.isNotBlank() }
            .toSet()

        val normalizedCuisines = preferredCuisines
            .map { it.trim().lowercase(Locale.US) }
            .filter { it.isNotBlank() }
            .toSet()

        val expiringPantryNames = pantryItems
            .filter { item ->
                val st = evaluateExpiryStatus(item.expiryDateEpochMs, leadDays, nowMs)
                (item.quantity ?: 1.0) > 0.0 && (st == ExpiryStatus.EXPIRING_TODAY || st == ExpiryStatus.EXPIRING_SOON)
            }
            .map { normalizeIngredientName(it.name) }
            .toSet()

        val activeLeftoverKeywords = leftovers
            .filter { it.status == LeftoverStatus.ACTIVE.wireValue }
            .flatMap { it.dishName.lowercase(Locale.US).split(Regex("\\s+")) }
            .filter { it.length >= 4 }
            .toSet()

        val sevenDaysAgoIso = addDaysIso(todayIso(nowMs), -7)
        val recentlyScheduledRecipeIds = recentMealPlanItems
            .filter { it.dateIso >= sevenDaysAgoIso && it.recipeId.isNotBlank() }
            .map { it.recipeId }
            .toSet()

        val activeDiet = dietaryFilter?.takeIf { it.isNotBlank() }
            ?: preferredDietaryStyle?.takeIf { it.isNotBlank() && !it.equals("None", ignoreCase = true) && !it.equals("Non-Vegetarian", ignoreCase = true) && !it.equals("Other", ignoreCase = true) }

        return recipes.asSequence()
            .filter { r ->
                val matchDiet = activeDiet.isNullOrBlank() ||
                    r.dietaryLabels.any { it.equals(activeDiet, ignoreCase = true) } ||
                    r.tags.any { it.equals(activeDiet, ignoreCase = true) }
                val matchCuisine = cuisineFilter.isNullOrBlank() ||
                    r.cuisine.equals(cuisineFilter, ignoreCase = true)
                val matchPrep = maxPrepMinutes == null || r.totalMinutes <= maxPrepMinutes
                val matchCat = mealCategoryFilter.isNullOrBlank() ||
                    r.mealCategory.equals(mealCategoryFilter, ignoreCase = true)
                matchDiet && matchCuisine && matchPrep && matchCat
            }
            .map { recipe ->
                val reqIngredients = recipe.ingredients.filter { !it.optional && it.name.isNotBlank() }
                    .ifEmpty { recipe.ingredients.filter { it.name.isNotBlank() } }

                val matched = mutableListOf<String>()
                val rescued = mutableListOf<String>()
                val missing = mutableListOf<String>()
                var selectedMatches = 0
                var hasAvoided = false

                for (ing in reqIngredients) {
                    val norm = normalizeIngredientName(ing.name)
                    if (normalizedAvoid.any { av -> norm == av || norm.contains(av) || av.contains(norm) }) {
                        hasAvoided = true
                    }
                    val inPantry = availablePantryNames.any { p -> p == norm || p.contains(norm) || norm.contains(p) }
                    if (normalizedSelected.any { sel -> sel == norm || sel.contains(norm) || norm.contains(sel) }) {
                        selectedMatches++
                    }
                    if (inPantry) {
                        matched.add(ing.name)
                        if (expiringPantryNames.any { e -> e == norm || e.contains(norm) || norm.contains(e) }) {
                            rescued.add(ing.name)
                        }
                    } else {
                        missing.add(ing.name)
                    }
                }

                val matchPct = if (reqIngredients.isEmpty()) 0 else ((matched.size * 100.0) / reqIngredients.size).roundToInt()
                val recentlyScheduled = recipe.id in recentlyScheduledRecipeIds
                val usesLeftover = activeLeftoverKeywords.any { kw ->
                    recipe.title.lowercase(Locale.US).contains(kw) ||
                        recipe.ingredients.any { it.name.lowercase(Locale.US).contains(kw) }
                }

                var score = matchPct
                score += rescued.size * 25
                score += selectedMatches * 30
                if (usesLeftover) score += 20
                if (recentlyScheduled) score -= 35
                if (hasAvoided) score -= 120
                if (recipe.totalMinutes in 1..30) score += 10
                if (preferredCookMinutes != null && preferredCookMinutes > 0 && recipe.totalMinutes in 1..preferredCookMinutes) {
                    score += 15
                }
                if (recipe.cuisine.trim().lowercase(Locale.US) in normalizedCuisines) {
                    score += 15
                }
                if (preferredMealGoals.any { it.contains("Quick", ignoreCase = true) } && recipe.totalMinutes in 1..25) {
                    score += 12
                }
                if (preferredMealGoals.any { it.contains("Reduce food waste", ignoreCase = true) } && (rescued.isNotEmpty() || usesLeftover)) {
                    score += 15
                }

                val reasonParts = mutableListOf<String>()
                if (hasAvoided) reasonParts.add("Check ingredients against preferences")
                if (selectedMatches > 0) reasonParts.add("Uses $selectedMatches selected item(s)")
                if (rescued.isNotEmpty()) reasonParts.add("Uses expiring ${rescued.take(2).joinToString(", ")}")
                if (matchPct >= 50) reasonParts.add("$matchPct% pantry match")
                if (usesLeftover) reasonParts.add("Pairs with active leftovers")
                if (recentlyScheduled) reasonParts.add("Cooked recently")
                if (reasonParts.isEmpty()) reasonParts.add("${recipe.totalMinutes}m • ${recipe.cuisine.ifBlank { "Home Style" }}")

                SmartRecipeRecommendation(
                    recipe = recipe,
                    score = score,
                    pantryMatchPercent = matchPct,
                    matchedPantryIngredients = matched,
                    expiringRescuedIngredients = rescued,
                    missingIngredients = missing,
                    recentlyScheduledPenalty = recentlyScheduled,
                    reason = reasonParts.joinToString(" • "),
                )
            }
            .sortedByDescending { it.score }
            .toList()
    }

    // -------------------------------------------------------------------------
    // 7. Deterministic AI Meal Plan Proposal Helper (Used by AI Tool Registry)
    // -------------------------------------------------------------------------

    fun buildStructuredMealPlanProposal(
        startDateIso: String,
        days: Int,
        mealCategories: List<String>,
        recipes: List<Recipe>,
        pantryItems: List<PantryItem>,
        recentMeals: List<MealPlanItem>,
        leftovers: List<LeftoverItem>,
        dietaryFilter: String? = null,
        maxMinutes: Int? = null,
        budgetLimitInr: Double? = null,
        servings: Double = 4.0,
    ): List<AiMealPlanProposalSlot> {
        val safeDays = days.coerceIn(1, 7)
        val cats = mealCategories.ifEmpty { listOf("Breakfast", "Lunch", "Dinner") }
        val ranked = recommendRecipesForPlanner(
            recipes = recipes,
            pantryItems = pantryItems,
            recentMealPlanItems = recentMeals,
            leftovers = leftovers,
            dietaryFilter = dietaryFilter,
            maxPrepMinutes = maxMinutes,
        )

        val fallbackVegIdeas = listOf(
            "Breakfast" to listOf("Vegetable Poha with Peanuts", "Moong Dal Chilla", "Masala Oats Bowl", "Rava Upma", "Paneer Besan Toast", "Idli Sambar", "Aloo Paratha & Curd"),
            "Lunch" to listOf("Dal Tadka & Jeera Rice", "Rajma Chawal", "Palak Paneer & Roti", "Chole Masala Bowl", "Mixed Veg Pulao & Raita", "Kadhi Pakora & Rice", "Baingan Bharta & Phulka"),
            "Dinner" to listOf("Khichdi & Roasted Papad", "Paneer Bhurji Wraps", "Stir-Fry Tofu & Veggies", "Lentil Vegetable Soup & Toast", "Aloo Gobi & Roti", "Veg Hakka Noodles", "Dal Palak & Millet Roti"),
            "Snacks" to listOf("Roasted Makhana", "Sprouts Chaat", "Fruit & Nut Bowl", "Masala Corn Cup", "Cucumber Hummus Sticks", "Spiced Chickpeas", "Peanut Chikki"),
        ).toMap()

        val totalSlots = safeDays * cats.size
        val perSlotBudget = budgetLimitInr?.let { round2(it / max(1, totalSlots)) }

        val slots = mutableListOf<AiMealPlanProposalSlot>()
        var savedIdx = 0

        for (dayOffset in 0 until safeDays) {
            val dateIso = addDaysIso(startDateIso, dayOffset)
            val dayLbl = shortDateHeader(dateIso)
            for (cat in cats) {
                val matchingSaved = ranked.filter {
                    it.recipe.mealCategory.equals(cat, ignoreCase = true) || cat !in DefaultMealCategories.standard
                }.ifEmpty { ranked }

                val pickedSaved = if (matchingSaved.isNotEmpty() && savedIdx < matchingSaved.size) {
                    matchingSaved[savedIdx++]
                } else null

                if (pickedSaved != null) {
                    slots.add(
                        AiMealPlanProposalSlot(
                            dateIso = dateIso,
                            dayLabel = dayLbl,
                            mealCategory = cat,
                            title = pickedSaved.recipe.title,
                            isExistingFamilyRecipe = true,
                            existingRecipeId = pickedSaved.recipe.id,
                            servings = servings,
                            estimatedMinutes = pickedSaved.recipe.totalMinutes.coerceAtLeast(10),
                            estimatedCostInr = perSlotBudget ?: 180.0,
                            notes = "Family Cookbook • ${pickedSaved.reason}",
                        )
                    )
                } else {
                    val pool = fallbackVegIdeas[cat] ?: fallbackVegIdeas["Dinner"].orEmpty()
                    val ideaTitle = pool[dayOffset % pool.size]
                    val budgetNote = perSlotBudget?.let { "Est. ~${formatMoney(it)} • " }.orEmpty()
                    slots.add(
                        AiMealPlanProposalSlot(
                            dateIso = dateIso,
                            dayLabel = dayLbl,
                            mealCategory = cat,
                            title = ideaTitle,
                            isExistingFamilyRecipe = false,
                            existingRecipeId = "",
                            servings = servings,
                            estimatedMinutes = (maxMinutes ?: 25).coerceAtMost(35),
                            estimatedCostInr = perSlotBudget ?: 140.0,
                            notes = "${budgetNote}AI Meal Idea (not yet in cookbook)",
                        )
                    )
                }
            }
        }
        return slots
    }

    // -------------------------------------------------------------------------
    // 8. Idempotent Automation Event Keys & Deterministic Document IDs
    // -------------------------------------------------------------------------

    fun buildIdempotencyKey(
        familyId: String,
        eventType: AutomationEventType,
        entityId: String,
        dateBucketIso: String = todayIso(),
    ): String {
        val raw = "${familyId.trim()}|${eventType.wireValue}|${entityId.trim()}|${dateBucketIso.trim()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }.take(24)
        return "${eventType.wireValue}_${hex}"
    }

    data class PendingAlertCandidate(
        val idempotencyKey: String,
        val category: String,
        val eventType: AutomationEventType,
        val relatedEntityId: String,
        val title: String,
        val body: String,
    )

    /**
     * Evaluates pantry & leftover state against member preferences and returns deduplicated
     * alert candidates keyed by deterministic idempotencyKey so retries never create duplicates.
     */
    fun evaluateAlertCandidates(
        familyId: String,
        pantryItems: List<PantryItem>,
        leftovers: List<LeftoverItem>,
        prefs: NotificationPreference,
        nowMs: Long = System.currentTimeMillis(),
    ): List<PendingAlertCandidate> {
        val dateBucket = todayIso(nowMs)
        val out = mutableListOf<PendingAlertCandidate>()

        for (item in pantryItems) {
            val expStatus = evaluateExpiryStatus(item.expiryDateEpochMs, prefs.expiryLeadDays, nowMs)
            when (expStatus) {
                ExpiryStatus.EXPIRED -> if (prefs.notifyExpired) {
                    val key = buildIdempotencyKey(familyId, AutomationEventType.INGREDIENT_APPROACHING_EXPIRY, "${item.id}_expired", dateBucket)
                    out.add(
                        PendingAlertCandidate(
                            idempotencyKey = key,
                            category = "expired",
                            eventType = AutomationEventType.INGREDIENT_APPROACHING_EXPIRY,
                            relatedEntityId = item.id,
                            title = "Expired: ${item.name}",
                            body = "${item.name} passed its recorded expiry date (${formatShortEpochDate(item.expiryDateEpochMs)}). Inspect before use.",
                        )
                    )
                }
                ExpiryStatus.EXPIRING_TODAY -> if (prefs.notifyExpiringSoon) {
                    val key = buildIdempotencyKey(familyId, AutomationEventType.INGREDIENT_APPROACHING_EXPIRY, "${item.id}_today", dateBucket)
                    out.add(
                        PendingAlertCandidate(
                            idempotencyKey = key,
                            category = "expiring_today",
                            eventType = AutomationEventType.INGREDIENT_APPROACHING_EXPIRY,
                            relatedEntityId = item.id,
                            title = "Expiring Today: ${item.name}",
                            body = "${item.name} reaches its recorded expiry date today. Consider using it in a meal soon.",
                        )
                    )
                }
                ExpiryStatus.EXPIRING_SOON -> if (prefs.notifyExpiringSoon) {
                    val days = daysUntilExpiry(item.expiryDateEpochMs, nowMs) ?: 1
                    val key = buildIdempotencyKey(familyId, AutomationEventType.INGREDIENT_APPROACHING_EXPIRY, "${item.id}_soon", dateBucket)
                    out.add(
                        PendingAlertCandidate(
                            idempotencyKey = key,
                            category = "expiring_soon",
                            eventType = AutomationEventType.INGREDIENT_APPROACHING_EXPIRY,
                            relatedEntityId = item.id,
                            title = "Expiring Soon: ${item.name}",
                            body = "${item.name} is due in $days day(s) (${formatShortEpochDate(item.expiryDateEpochMs)}). Dates are reminders only.",
                        )
                    )
                }
                else -> Unit
            }

            if (prefs.notifyLowStock && isLowStock(item)) {
                val key = buildIdempotencyKey(familyId, AutomationEventType.INGREDIENT_BELOW_THRESHOLD, item.id, dateBucket)
                val qtyStr = RecipeEngine.formatCulinaryQuantity(item.quantity).ifBlank { "0" }
                val threshStr = RecipeEngine.formatCulinaryQuantity(item.minStockThreshold)
                out.add(
                    PendingAlertCandidate(
                        idempotencyKey = key,
                        category = "low_stock",
                        eventType = AutomationEventType.INGREDIENT_BELOW_THRESHOLD,
                        relatedEntityId = item.id,
                        title = "Low Stock: ${item.name}",
                        body = "${item.name} is at $qtyStr ${item.unit} (minimum: $threshStr ${item.unit}). Consider adding to a shopping list.",
                    )
                )
            }
        }

        for (left in leftovers.filter { it.status == LeftoverStatus.ACTIVE.wireValue }) {
            val expStatus = evaluateExpiryStatus(left.useByDateEpochMs, prefs.expiryLeadDays, nowMs)
            if (expStatus == ExpiryStatus.EXPIRED || expStatus == ExpiryStatus.EXPIRING_TODAY || expStatus == ExpiryStatus.EXPIRING_SOON) {
                val cat = when (expStatus) {
                    ExpiryStatus.EXPIRED -> "expired"
                    ExpiryStatus.EXPIRING_TODAY -> "expiring_today"
                    else -> "expiring_soon"
                }
                val key = buildIdempotencyKey(familyId, AutomationEventType.LEFTOVER_RECORDED, "${left.id}_$cat", dateBucket)
                out.add(
                    PendingAlertCandidate(
                        idempotencyKey = key,
                        category = cat,
                        eventType = AutomationEventType.INGREDIENT_APPROACHING_EXPIRY,
                        relatedEntityId = left.id,
                        title = "Leftover Reminder: ${left.dishName}",
                        body = "${left.dishName} (${left.storageMethod}) status: ${expStatus.label}. Inspect carefully before eating.",
                    )
                )
            }
        }

        return out.distinctBy { it.idempotencyKey }
    }

    private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0
}
