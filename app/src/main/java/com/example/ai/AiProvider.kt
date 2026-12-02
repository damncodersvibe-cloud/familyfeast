package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.core.SmartKitchenEngine
import com.example.data.model.AiMealPlanProposalSlot
import com.example.data.model.RecipeDifficulty
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private const val TAG = "AiProvider"

/**
 * Explicit model & cost configuration. Never silently switches models across cost/privacy tiers.
 */
data class AiModelConfig(
    val providerId: String = "firebase_ai_logic",
    val chatModelName: String = "gemini-3.8-flash",
    val visionModelName: String = "gemini-3.8-flash",
    val fastUtilityModelName: String = "gemini-3.5-flash-lite",
    val timeoutMillis: Long = 60_000L,
    val maxOutputTokens: Int = 2048,
    val maxRetries: Int = 1,
    val maxImagesPerRequest: Int = 4,
    val maxHourlyRequestsPerUser: Int = 30,
    val maxDailyRequestsPerUser: Int = 100,
    val maxDailyVisionRequests: Int = 15,
    val inputCostPer1kTokensUsd: Double = 0.00015,
    val outputCostPer1kTokensUsd: Double = 0.00060,
) {
    fun estimateCostUsd(promptTokens: Int, completionTokens: Int): Double {
        val inCost = (promptTokens / 1000.0) * inputCostPer1kTokensUsd
        val outCost = (completionTokens / 1000.0) * outputCostPer1kTokensUsd
        return (inCost + outCost).coerceAtLeast(0.0)
    }
}

data class AiProviderRequest(
    val systemPrompt: String,
    val contextBlock: String,
    val recentMessages: List<AiMessageRecord>,
    val userPrompt: String,
    val images: List<Bitmap> = emptyList(),
    val requestType: String = "chat",
)

data class AiProviderResponse(
    val rawJson: String,
    val structured: AiStructuredTurnOutput,
    val promptTokens: Int,
    val completionTokens: Int,
    val latencyMs: Long,
    val providerId: String,
    val modelName: String,
)

class AiRateLimitExceededException(message: String) : IllegalStateException(message)
class AiInvalidOutputException(message: String) : IllegalStateException(message)

/**
 * Sliding-window per-user rate limiter enforcing hourly, daily, and vision scan budgets.
 */
class AiRateLimiter(
    private val config: AiModelConfig = AiModelConfig(),
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) {
    private val allRequestTimestamps = mutableMapOf<String, MutableList<Long>>()
    private val visionRequestTimestamps = mutableMapOf<String, MutableList<Long>>()

    @Synchronized
    fun checkAndConsume(userKey: String, isVision: Boolean): Result<Unit> {
        val now = nowProvider()
        val oneHourAgo = now - 3_600_000L
        val oneDayAgo = now - 86_400_000L

        val userHistory = allRequestTimestamps.getOrPut(userKey) { mutableListOf() }
        userHistory.removeAll { it < oneDayAgo }

        val hourlyCount = userHistory.count { it >= oneHourAgo }
        if (hourlyCount >= config.maxHourlyRequestsPerUser) {
            return Result.failure(
                AiRateLimitExceededException(
                    "Hourly AI limit reached (${config.maxHourlyRequestsPerUser}/hour). Please wait a little before sending more requests."
                )
            )
        }
        if (userHistory.size >= config.maxDailyRequestsPerUser) {
            return Result.failure(
                AiRateLimitExceededException(
                    "Daily AI limit reached (${config.maxDailyRequestsPerUser}/day). You can still edit and save recipes manually anytime."
                )
            )
        }

        if (isVision) {
            val visionHistory = visionRequestTimestamps.getOrPut(userKey) { mutableListOf() }
            visionHistory.removeAll { it < oneDayAgo }
            if (visionHistory.size >= config.maxDailyVisionRequests) {
                return Result.failure(
                    AiRateLimitExceededException(
                        "Daily photo extraction limit reached (${config.maxDailyVisionRequests}/day). Try typing or dictating your recipe instead."
                    )
                )
            }
            visionHistory.add(now)
        }

        userHistory.add(now)
        return Result.success(Unit)
    }

    @Synchronized
    fun remainingHourly(userKey: String): Int {
        val oneHourAgo = nowProvider() - 3_600_000L
        val used = allRequestTimestamps[userKey]?.count { it >= oneHourAgo } ?: 0
        return (config.maxHourlyRequestsPerUser - used).coerceAtLeast(0)
    }
}

/**
 * Replaceable AI Provider interface.
 * Track A (Android): Implemented by [FirebaseGeminiAiProvider] via Firebase AI Logic + App Check.
 * Track B (Web/Server): Replaceable with an authenticated server-side OpenAI proxy without altering
 * conversation orchestration, tool validation, or UI layers.
 */
interface AiProvider {
    val config: AiModelConfig
    suspend fun generateStructuredTurn(request: AiProviderRequest): AiProviderResponse
}

/**
 * Validates and parses raw structured JSON from any [AiProvider] into strict typed domain models.
 * Enforces safety bounds, rejects malformed JSON, and flags allergy disclaimers.
 */
object AiResponseValidator {

    private val ALLERGY_KEYWORDS = listOf(
        "allerg", "nut-free", "peanut", "gluten", "celiac", "dairy-free", "lactose",
        "shellfish", "soy", "egg-free", "sesame", "anaphylaxis", "intoleran",
    )

    fun parseAndValidate(
        rawJson: String,
        defaultProvenance: FieldProvenance = FieldProvenance.USER_PROVIDED,
        userContextText: String = "",
    ): Result<AiStructuredTurnOutput> {
        if (rawJson.isBlank()) {
            return Result.failure(AiInvalidOutputException("AI provider returned an empty response."))
        }
        return try {
            val root = JSONObject(rawJson)
            val assistantMessage = root.optString("assistantMessage", "").trim()
            if (assistantMessage.isBlank()) {
                return Result.failure(AiInvalidOutputException("Structured response missing required assistantMessage."))
            }

            val followUpQuestion = root.optString("followUpQuestion", "").trim().take(280)
            val intent = root.optString("intent", "general").trim().take(48)
            val draftStatus = AiDraftStatus.fromWire(root.optString("draftStatus"))
            val extractedRawText = root.optString("extractedRawText", "").trim().take(8000)

            val uncertainFields = parseStringList(root.optJSONArray("uncertainFields"), 40)
            val requestedTools = parseRequestedTools(root.optJSONArray("requestedTools"))
            val mealSuggestions = parseMealSuggestions(root.optJSONArray("mealSuggestions"))
            val proposedAction = root.optJSONObject("proposedAction")?.let { parseProposedAction(it) }
            val draftPatch = root.optJSONObject("recipeDraft")?.let {
                parseRecipeDraftPatch(it, draftStatus, defaultProvenance, uncertainFields, extractedRawText)
            }

            // Mandatory allergy safety check: never guarantee safety; append clear caution if omitted
            val mentionsAllergy = ALLERGY_KEYWORDS.any { kw ->
                userContextText.lowercase(Locale.US).contains(kw) ||
                    assistantMessage.lowercase(Locale.US).contains(kw)
            }
            val hasDisclaimer = assistantMessage.lowercase(Locale.US).contains("label") ||
                assistantMessage.lowercase(Locale.US).contains("cannot guarantee") ||
                assistantMessage.lowercase(Locale.US).contains("verify")
            val finalMessage = if (mentionsAllergy && !hasDisclaimer) {
                "$assistantMessage\n\nSafety note: I cannot guarantee any substitution or recipe is allergen-free—please verify all ingredient labels carefully."
            } else {
                assistantMessage
            }

            Result.success(
                AiStructuredTurnOutput(
                    assistantMessage = finalMessage.take(8000),
                    followUpQuestion = followUpQuestion,
                    intent = intent,
                    draftStatus = draftStatus,
                    recipeDraftPatch = draftPatch,
                    requestedTools = requestedTools,
                    mealSuggestions = mealSuggestions,
                    proposedAction = proposedAction,
                    uncertainFields = uncertainFields,
                    extractedRawText = extractedRawText,
                    allergyDisclaimerApplied = mentionsAllergy,
                )
            )
        } catch (e: Exception) {
            Result.failure(
                AiInvalidOutputException("Invalid structured AI response: ${e.message ?: "malformed JSON"}")
            )
        }
    }

    private fun parseStringList(arr: JSONArray?, maxItems: Int): List<String> {
        if (arr == null) return emptyList()
        return (0 until minOf(arr.length(), maxItems)).mapNotNull { idx ->
            arr.optString(idx, "").trim().takeIf { it.isNotBlank() }
        }.distinct()
    }

    private fun parseRequestedTools(arr: JSONArray?): List<AiToolCallRequest> {
        if (arr == null) return emptyList()
        return (0 until minOf(arr.length(), 6)).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val name = obj.optString("toolName", "").trim()
            if (name.isBlank()) return@mapNotNull null
            val args = mutableMapOf<String, String>()
            val argsObj = obj.optJSONObject("arguments")
            if (argsObj != null) {
                val keys = argsObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    args[k] = argsObj.optString(k, "").trim()
                }
            } else {
                val argKey = obj.optString("argKey", "").trim()
                val argVal = obj.optString("argValue", "").trim()
                if (argKey.isNotBlank()) args[argKey] = argVal
                val query = obj.optString("query", "").trim()
                if (query.isNotBlank()) args["query"] = query
                val recipeId = obj.optString("recipeId", "").trim()
                if (recipeId.isNotBlank()) args["recipeId"] = recipeId
                val ingredients = obj.optString("ingredients", "").trim()
                if (ingredients.isNotBlank()) args["ingredients"] = ingredients
                val targetServings = obj.optString("targetServings", "").trim()
                if (targetServings.isNotBlank()) args["targetServings"] = targetServings
                val maxMinutes = obj.optString("maxMinutes", "").trim()
                if (maxMinutes.isNotBlank()) args["maxMinutes"] = maxMinutes
                val dietary = obj.optString("dietary", "").trim()
                if (dietary.isNotBlank()) args["dietary"] = dietary
                val mealType = obj.optString("mealType", "").trim()
                if (mealType.isNotBlank()) args["mealType"] = mealType
                val days = obj.optString("days", "").trim()
                if (days.isNotBlank()) args["days"] = days
                val budgetInr = obj.optString("budgetInr", "").trim()
                if (budgetInr.isNotBlank()) args["budgetInr"] = budgetInr
            }
            AiToolCallRequest(toolName = name, arguments = args)
        }
    }

    private fun parseMealSuggestions(arr: JSONArray?): List<AiMealSuggestion> {
        if (arr == null) return emptyList()
        return (0 until minOf(arr.length(), 10)).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val title = obj.optString("title", "").trim()
            if (title.isBlank()) return@mapNotNull null
            val existingId = obj.optString("existingRecipeId", "").trim()
            val isExisting = obj.optBoolean("isExistingFamilyRecipe", false) && existingId.isNotBlank()
            AiMealSuggestion(
                title = title.take(120),
                description = obj.optString("description", "").trim().take(280),
                estimatedMinutes = obj.optInt("estimatedMinutes", 30).coerceIn(1, 720),
                servings = obj.optDouble("servings", 4.0).takeIf { !it.isNaN() && it > 0.0 }?.coerceAtMost(50.0) ?: 4.0,
                isExistingFamilyRecipe = isExisting,
                existingRecipeId = if (isExisting) existingId else "",
                matchedIngredients = parseStringList(obj.optJSONArray("matchedIngredients"), 15),
            )
        }
    }

    private fun parseProposedAction(obj: JSONObject): AiProposedAction? {
        val type = AiProposedActionType.fromWire(obj.optString("type")) ?: return null
        val title = obj.optString("title", type.label).trim().ifBlank { type.label }.take(120)
        val summary = obj.optString("summary", "").trim().take(300)
        val itemsArr = obj.optJSONArray("shoppingItems")
        val shoppingItems = if (itemsArr != null) {
            (0 until minOf(itemsArr.length(), 50)).mapNotNull { idx ->
                val itObj = itemsArr.optJSONObject(idx) ?: return@mapNotNull null
                val name = itObj.optString("name", "").trim()
                if (name.isBlank()) return@mapNotNull null
                val qty = if (itObj.isNull("quantity")) null else itObj.optDouble("quantity").takeIf { !it.isNaN() && it > 0.0 }
                AiShoppingProposalItem(
                    name = name.take(120),
                    quantity = qty,
                    unit = itObj.optString("unit", "").trim().take(24),
                    prepNote = itObj.optString("prepNote", "").trim().take(120),
                    sourceRecipeId = itObj.optString("sourceRecipeId", "").trim(),
                    sourceRecipeTitle = itObj.optString("sourceRecipeTitle", "").trim(),
                )
            }
        } else emptyList()

        val slotsArr = obj.optJSONArray("mealPlanSlots")
        val mealSlots = if (slotsArr != null) {
            (0 until minOf(slotsArr.length(), 28)).mapNotNull { idx ->
                val sObj = slotsArr.optJSONObject(idx) ?: return@mapNotNull null
                val slotTitle = sObj.optString("title", "").trim()
                if (slotTitle.isBlank()) return@mapNotNull null
                val dateIso = sObj.optString("dateIso", "").trim().takeIf { it.length == 10 }
                    ?: SmartKitchenEngine.addDaysIso(SmartKitchenEngine.todayIso(), idx / 3)
                val existingId = sObj.optString("existingRecipeId", "").trim()
                val isExisting = sObj.optBoolean("isExistingFamilyRecipe", false) && existingId.isNotBlank()
                AiMealPlanProposalSlot(
                    dateIso = dateIso,
                    dayLabel = SmartKitchenEngine.shortDateHeader(dateIso),
                    mealCategory = sObj.optString("mealCategory", "Dinner").trim().ifBlank { "Dinner" },
                    title = slotTitle.take(120),
                    isExistingFamilyRecipe = isExisting,
                    existingRecipeId = if (isExisting) existingId else "",
                    servings = sObj.optDouble("servings", 4.0).takeIf { !it.isNaN() && it > 0.0 }?.coerceAtMost(50.0) ?: 4.0,
                    estimatedMinutes = sObj.optInt("estimatedMinutes", 30).coerceIn(5, 360),
                    estimatedCostInr = if (sObj.isNull("estimatedCostInr")) null else sObj.optDouble("estimatedCostInr").takeIf { !it.isNaN() && it >= 0.0 },
                    notes = sObj.optString("notes", "").trim().take(200),
                )
            }
        } else emptyList()

        return AiProposedAction(
            type = type,
            title = title,
            summary = summary,
            shoppingItems = shoppingItems,
            mealPlanSlots = mealSlots,
            targetListTitle = obj.optString("targetListTitle", "").trim().take(120),
            preferenceKey = obj.optString("preferenceKey", "").trim().take(40),
            preferenceValue = obj.optString("preferenceValue", "").trim().take(120),
        )
    }

    private fun parseRecipeDraftPatch(
        obj: JSONObject,
        status: AiDraftStatus,
        defaultProvenance: FieldProvenance,
        uncertainFields: List<String>,
        extractedRawText: String,
    ): AiRecipeDraft? {
        val title = obj.optString("title", "").trim().take(120)
        val desc = obj.optString("shortDescription", "").trim().take(400)
        val cuisine = obj.optString("cuisine", "").trim().take(60)
        val category = obj.optString("mealCategory", "").trim().take(60)
        val prep = if (obj.isNull("prepMinutes")) null else obj.optInt("prepMinutes").takeIf { it in 0..2880 }
        val cook = if (obj.isNull("cookMinutes")) null else obj.optInt("cookMinutes").takeIf { it in 0..2880 }
        val servings = if (obj.isNull("servings")) null else obj.optDouble("servings").takeIf { !it.isNaN() && it > 0.0 && it <= 100.0 }
        val diff = obj.optString("difficulty", "").trim().let { raw ->
            if (raw.isBlank()) "" else RecipeDifficulty.fromWire(raw).wireValue
        }
        val ingArr = obj.optJSONArray("ingredients") ?: JSONArray()
        val ingredients = (0 until minOf(ingArr.length(), 80)).mapNotNull { idx ->
            val ingObj = ingArr.optJSONObject(idx) ?: return@mapNotNull null
            val parsed = AiIngredientDraft.fromJson(ingObj)
            if (parsed.name.isBlank()) null else parsed
        }
        val stepArr = obj.optJSONArray("steps") ?: JSONArray()
        val steps = (0 until minOf(stepArr.length(), 60)).mapNotNull { idx ->
            val stObj = stepArr.optJSONObject(idx) ?: return@mapNotNull null
            val parsed = AiStepDraft.fromJson(stObj, idx + 1)
            if (parsed.instruction.isBlank()) null else parsed
        }
        val tags = parseStringList(obj.optJSONArray("tags"), 20)
        val dietary = parseStringList(obj.optJSONArray("dietaryLabels"), 15)
        val story = obj.optString("familyStory", "").trim().take(2000)
        val sourceInfo = obj.optString("sourceInfo", "").trim().take(300)
        val missingFields = parseStringList(obj.optJSONArray("missingFields"), 25)

        val hasAnyField = title.isNotBlank() || desc.isNotBlank() || cuisine.isNotBlank() ||
            category.isNotBlank() || prep != null || cook != null || servings != null ||
            ingredients.isNotEmpty() || steps.isNotEmpty() || tags.isNotEmpty() ||
            dietary.isNotEmpty() || story.isNotBlank() || extractedRawText.isNotBlank()
        if (!hasAnyField) return null

        val provMap = mutableMapOf<String, FieldProvenance>()
        val provObj = obj.optJSONObject("fieldProvenance")
        fun resolveProv(field: String): FieldProvenance {
            val raw = provObj?.optString(field, "").orEmpty()
            return if (raw.isNotBlank()) FieldProvenance.fromWire(raw) else defaultProvenance
        }
        if (title.isNotBlank()) provMap["title"] = resolveProv("title")
        if (desc.isNotBlank()) provMap["shortDescription"] = resolveProv("shortDescription")
        if (cuisine.isNotBlank()) provMap["cuisine"] = resolveProv("cuisine")
        if (category.isNotBlank()) provMap["mealCategory"] = resolveProv("mealCategory")
        if (prep != null) provMap["prepMinutes"] = resolveProv("prepMinutes")
        if (cook != null) provMap["cookMinutes"] = resolveProv("cookMinutes")
        if (servings != null) provMap["servings"] = resolveProv("servings")
        if (diff.isNotBlank()) provMap["difficulty"] = resolveProv("difficulty")
        if (ingredients.isNotEmpty()) provMap["ingredients"] = resolveProv("ingredients")
        if (steps.isNotEmpty()) provMap["steps"] = resolveProv("steps")
        if (tags.isNotEmpty()) provMap["tags"] = resolveProv("tags")
        if (dietary.isNotEmpty()) provMap["dietaryLabels"] = resolveProv("dietaryLabels")
        if (story.isNotBlank()) provMap["familyStory"] = resolveProv("familyStory")
        if (sourceInfo.isNotBlank()) provMap["sourceInfo"] = resolveProv("sourceInfo")

        return AiRecipeDraft(
            status = status,
            title = title,
            shortDescription = desc,
            cuisine = cuisine,
            mealCategory = category,
            prepMinutes = prep,
            cookMinutes = cook,
            servings = servings,
            difficulty = diff.ifBlank { RecipeDifficulty.EASY.wireValue },
            ingredients = ingredients,
            steps = steps,
            tags = tags,
            dietaryLabels = dietary,
            familyStory = story,
            sourceInfo = sourceInfo,
            fieldProvenance = provMap,
            uncertainFields = uncertainFields,
            missingFields = missingFields,
            extractedRawText = extractedRawText,
        )
    }
}

/**
 * Live Android AI Provider backed by Firebase AI Logic (`Firebase.ai` + App Check).
 * - Zero client API keys
 * - Lazy model initialization (`by lazy`)
 * - Enforced `Schema.obj(...)` structured JSON outputs (no regex or markdown fence stripping)
 * - Multimodal vision input (text + multiple recipe/ingredient photographs)
 * - Realistic 60s timeout + cooperative CancellationException rethrow + 1 transient retry
 */
class FirebaseGeminiAiProvider(
    override val config: AiModelConfig = AiModelConfig(),
) : AiProvider {

    private val responseSchema: Schema by lazy {
        val ingredientSchema = Schema.obj(
            properties = mapOf(
                "groupName" to Schema.string("Optional section such as Marinade or Sauce"),
                "name" to Schema.string("Ingredient name"),
                "quantity" to Schema.double("Exact numeric quantity if stated or legible; null if unknown", nullable = true),
                "unit" to Schema.string("Measurement unit such as g, ml, tsp, tbsp, cup, pieces, or empty if unknown"),
                "prepNote" to Schema.string("Preparation note such as finely chopped, roasted"),
                "optional" to Schema.boolean("True if ingredient is optional"),
                "provenance" to Schema.enumeration(
                    values = listOf("user_provided", "ai_suggested", "extracted_from_image", "inferred", "confirmed_by_user"),
                    description = "Source provenance of this ingredient",
                ),
                "uncertainNote" to Schema.string("Highlight any missing quantity or unclear handwriting"),
            ),
            optionalProperties = listOf("groupName", "quantity", "unit", "prepNote", "optional", "uncertainNote"),
        )

        val stepSchema = Schema.obj(
            properties = mapOf(
                "stepNumber" to Schema.integer("1-based sequential step number"),
                "instruction" to Schema.string("Clear cooking step instruction"),
                "durationMinutes" to Schema.integer("Optional duration in minutes", nullable = true),
                "note" to Schema.string("Optional cooking tip or heat guidance"),
                "provenance" to Schema.enumeration(
                    values = listOf("user_provided", "ai_suggested", "extracted_from_image", "inferred", "confirmed_by_user"),
                    description = "Source provenance of this step",
                ),
                "uncertainNote" to Schema.string("Any uncertainty in extracted instruction"),
            ),
            optionalProperties = listOf("durationMinutes", "note", "uncertainNote"),
        )

        val recipeDraftSchema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Recipe title"),
                "shortDescription" to Schema.string("Concise appetizing description"),
                "cuisine" to Schema.string("Cuisine such as Indian, Italian, Home Style"),
                "mealCategory" to Schema.string("Meal category such as Breakfast, Lunch, Dinner, Dessert, Snacks, Festive, Drinks, Sides"),
                "prepMinutes" to Schema.integer("Prep time in minutes", nullable = true),
                "cookMinutes" to Schema.integer("Cook time in minutes", nullable = true),
                "servings" to Schema.double("Serving count", nullable = true),
                "difficulty" to Schema.enumeration(listOf("Easy", "Medium", "Hard"), "Difficulty level"),
                "ingredients" to Schema.array(ingredientSchema, "Structured ingredient list"),
                "steps" to Schema.array(stepSchema, "Sequential cooking steps"),
                "tags" to Schema.array(Schema.string(), "Recipe tags"),
                "dietaryLabels" to Schema.array(Schema.string(), "Estimated dietary labels"),
                "familyStory" to Schema.string("Family story or heirloom origin"),
                "sourceInfo" to Schema.string("Optional recipe source info"),
                "missingFields" to Schema.array(Schema.string(), "Important fields still missing"),
            ),
            optionalProperties = listOf(
                "title", "shortDescription", "cuisine", "mealCategory", "prepMinutes", "cookMinutes",
                "servings", "difficulty", "ingredients", "steps", "tags", "dietaryLabels",
                "familyStory", "sourceInfo", "missingFields",
            ),
        )

        val toolCallSchema = Schema.obj(
            properties = mapOf(
                "toolName" to Schema.enumeration(
                    values = listOf(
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
                        "generate_meal_plan_proposal",
                        "find_expiring_ingredient_recipes",
                        "suggest_leftover_recipes",
                        "identify_low_stock_items",
                        "generate_meal_plan_shopping_proposal",
                    ),
                    description = "Authorized application tool to invoke",
                ),
                "query" to Schema.string("Search keyword or dish title"),
                "recipeId" to Schema.string("Target recipe ID if known"),
                "ingredients" to Schema.string("Comma-separated ingredients"),
                "targetServings" to Schema.string("Desired serving count as number string"),
                "maxMinutes" to Schema.string("Maximum cooking time in minutes"),
                "dietary" to Schema.string("Dietary filter such as vegetarian"),
                "mealType" to Schema.string("Meal type such as breakfast, lunch, dinner"),
                "days" to Schema.string("Number of days for meal plan proposal (1-7)"),
                "budgetInr" to Schema.string("Optional budget limit in INR"),
            ),
            optionalProperties = listOf("query", "recipeId", "ingredients", "targetServings", "maxMinutes", "dietary", "mealType", "days", "budgetInr"),
        )

        val mealSuggestionSchema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Meal or recipe title"),
                "description" to Schema.string("Brief appetizing summary"),
                "estimatedMinutes" to Schema.integer("Estimated total time in minutes"),
                "servings" to Schema.double("Recommended servings"),
                "isExistingFamilyRecipe" to Schema.boolean("True ONLY if this exact recipe already exists in Saved Family Cookbook"),
                "existingRecipeId" to Schema.string("Exact recipe ID from Saved Family Cookbook if isExistingFamilyRecipe is true, else empty"),
                "matchedIngredients" to Schema.array(Schema.string(), "Matching pantry or requested ingredients"),
            ),
            optionalProperties = listOf("existingRecipeId", "matchedIngredients"),
        )

        val shoppingItemSchema = Schema.obj(
            properties = mapOf(
                "name" to Schema.string("Ingredient name"),
                "quantity" to Schema.double("Numeric quantity if known", nullable = true),
                "unit" to Schema.string("Unit such as g, ml, cup, pieces"),
                "prepNote" to Schema.string("Optional prep note"),
                "sourceRecipeTitle" to Schema.string("Source recipe title"),
            ),
            optionalProperties = listOf("quantity", "unit", "prepNote", "sourceRecipeTitle"),
        )

        val mealPlanSlotSchema = Schema.obj(
            properties = mapOf(
                "dateIso" to Schema.string("ISO date yyyy-MM-dd"),
                "mealCategory" to Schema.string("Breakfast, Lunch, Dinner, or Snacks"),
                "title" to Schema.string("Dish or recipe title"),
                "isExistingFamilyRecipe" to Schema.boolean("True ONLY if exact recipe exists in Saved Family Cookbook"),
                "existingRecipeId" to Schema.string("Exact recipe ID if existing family recipe"),
                "servings" to Schema.double("Serving count"),
                "estimatedMinutes" to Schema.integer("Estimated minutes"),
                "estimatedCostInr" to Schema.double("Estimated cost in INR", nullable = true),
                "notes" to Schema.string("Brief note"),
            ),
            optionalProperties = listOf("existingRecipeId", "estimatedCostInr", "notes"),
        )

        val proposedActionSchema = Schema.obj(
            properties = mapOf(
                "type" to Schema.enumeration(
                    values = listOf("save_recipe_draft", "publish_recipe", "add_shopping_items", "create_shopping_list", "apply_meal_plan", "save_preference"),
                    description = "Action requiring explicit user approval",
                ),
                "title" to Schema.string("Short button/card heading"),
                "summary" to Schema.string("Clear explanation of what will happen if approved"),
                "shoppingItems" to Schema.array(shoppingItemSchema, "Proposed shopping items"),
                "mealPlanSlots" to Schema.array(mealPlanSlotSchema, "Proposed meal plan schedule entries requiring user approval"),
                "targetListTitle" to Schema.string("Optional new shopping list title"),
                "preferenceKey" to Schema.string("Preference key (unitSystem, dietary, allergen) when type is save_preference"),
                "preferenceValue" to Schema.string("Preference value to save when approved"),
            ),
            optionalProperties = listOf("shoppingItems", "mealPlanSlots", "targetListTitle", "preferenceKey", "preferenceValue"),
        )

        Schema.obj(
            properties = mapOf(
                "assistantMessage" to Schema.string("Helpful, warm kitchen companion reply"),
                "followUpQuestion" to Schema.string("At most ONE concise follow-up question when collecting recipe details"),
                "intent" to Schema.enumeration(
                    values = listOf(
                        "create_recipe", "edit_draft", "photo_extract", "search",
                        "meal_suggestion", "cooking_help", "scale_recipe", "shopping", "preference", "general",
                    ),
                    description = "Detected user intent",
                ),
                "draftStatus" to Schema.enumeration(
                    values = listOf("collecting", "ready_for_review", "saved_draft", "published", "discarded"),
                    description = "Current recipe draft lifecycle state",
                ),
                "recipeDraft" to recipeDraftSchema,
                "requestedTools" to Schema.array(toolCallSchema, "Authorized read/compute tools to execute"),
                "mealSuggestions" to Schema.array(mealSuggestionSchema, "Meal suggestions distinguishing cookbook vs new ideas"),
                "proposedAction" to proposedActionSchema,
                "uncertainFields" to Schema.array(Schema.string(), "List of uncertain or illegible fields needing user verification"),
                "extractedRawText" to Schema.string("Raw legible text transcribed from attached recipe photograph(s)"),
            ),
            optionalProperties = listOf(
                "followUpQuestion", "recipeDraft", "requestedTools", "mealSuggestions",
                "proposedAction", "uncertainFields", "extractedRawText",
            ),
        )
    }

    // Lazily instantiated Firebase AI Logic model (never evaluated eagerly at startup)
    private val structuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = config.chatModelName,
            generationConfig = generationConfig {
                temperature = 0.35f
                maxOutputTokens = config.maxOutputTokens
                responseMimeType = "application/json"
                responseSchema = responseSchema
            },
        )
    }

    override suspend fun generateStructuredTurn(request: AiProviderRequest): AiProviderResponse {
        val startMs = System.currentTimeMillis()
        var lastError: Exception? = null
        val boundedImages = request.images.take(config.maxImagesPerRequest)
        val defaultProv = if (boundedImages.isNotEmpty()) {
            FieldProvenance.EXTRACTED_FROM_IMAGE
        } else {
            FieldProvenance.USER_PROVIDED
        }

        val combinedPrompt = buildString {
            appendLine(request.systemPrompt)
            appendLine()
            appendLine(request.contextBlock)
            if (request.recentMessages.isNotEmpty()) {
                appendLine()
                appendLine("=== RECENT CONVERSATION TURNS ===")
                request.recentMessages.forEach { msg ->
                    val speaker = if (msg.role == "user") "USER" else "ASSISTANT"
                    appendLine("$speaker: ${msg.content.take(1000)}")
                }
            }
            appendLine()
            appendLine("=== CURRENT TURN ===")
            appendLine(request.userPrompt)
        }

        for (attempt in 0..config.maxRetries) {
            try {
                val modelResponse = withTimeout(config.timeoutMillis) {
                    if (boundedImages.isEmpty()) {
                        structuredModel.generateContent(combinedPrompt)
                    } else {
                        structuredModel.generateContent(
                            content {
                                text(combinedPrompt)
                                boundedImages.forEach { bmp -> image(bmp) }
                            }
                        )
                    }
                }

                val rawJson = modelResponse.text.orEmpty()
                val parsed = AiResponseValidator.parseAndValidate(
                    rawJson = rawJson,
                    defaultProvenance = defaultProv,
                    userContextText = request.userPrompt,
                ).getOrThrow()

                val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                val promptTokens = modelResponse.usageMetadata?.promptTokenCount
                    ?: (combinedPrompt.length / 4).coerceAtLeast(1)
                val completionTokens = modelResponse.usageMetadata?.candidatesTokenCount
                    ?: (rawJson.length / 4).coerceAtLeast(1)

                return AiProviderResponse(
                    rawJson = rawJson,
                    structured = parsed,
                    promptTokens = promptTokens,
                    completionTokens = completionTokens,
                    latencyMs = latency,
                    providerId = config.providerId,
                    modelName = if (boundedImages.isNotEmpty()) config.visionModelName else config.chatModelName,
                )
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.e(TAG, "AI generation timed out on attempt ${attempt + 1}", e)
                    lastError = IllegalStateException("AI request timed out after ${config.timeoutMillis / 1000} seconds. Please retry.")
                } else {
                    // Always rethrow cooperative cancellation
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI Logic inference failed on attempt ${attempt + 1}", e)
                lastError = e
                if (attempt < config.maxRetries) {
                    delay(700L)
                }
            }
        }

        throw lastError ?: IllegalStateException("AI Kitchen Agent could not complete the request.")
    }
}
