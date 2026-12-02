package com.example.ai

import com.example.data.model.AiMealPlanProposalSlot
import com.example.data.model.CurrencyOption
import com.example.data.model.RecipeDifficulty
import com.example.data.model.RecipeDraftInput
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeStatus
import com.example.data.model.RecipeStep
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Tracks exact provenance for every recipe draft field, ingredient, and step.
 * Guarantees transparency between verified family facts and AI-assisted suggestions.
 */
enum class FieldProvenance(val wireValue: String, val label: String) {
    USER_PROVIDED("user_provided", "User"),
    AI_SUGGESTED("ai_suggested", "AI Suggested"),
    EXTRACTED_FROM_IMAGE("extracted_from_image", "From Photo"),
    INFERRED("inferred", "Inferred"),
    CONFIRMED_BY_USER("confirmed_by_user", "Confirmed");

    companion object {
        fun fromWire(raw: String?): FieldProvenance =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: INFERRED
    }
}

enum class AiDraftStatus(val wireValue: String, val label: String) {
    COLLECTING("collecting", "Collecting Details"),
    READY_FOR_REVIEW("ready_for_review", "Ready for Review"),
    SAVED_DRAFT("saved_draft", "Saved as Draft"),
    PUBLISHED("published", "Published"),
    DISCARDED("discarded", "Discarded");

    companion object {
        fun fromWire(raw: String?): AiDraftStatus =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: COLLECTING
    }
}

enum class AiProposedActionType(val wireValue: String, val label: String) {
    SAVE_RECIPE_DRAFT("save_recipe_draft", "Save Recipe Draft"),
    PUBLISH_RECIPE("publish_recipe", "Approve & Publish Recipe"),
    ADD_SHOPPING_ITEMS("add_shopping_items", "Add to Shopping List"),
    CREATE_SHOPPING_LIST("create_shopping_list", "Create Shopping List"),
    APPLY_MEAL_PLAN("apply_meal_plan", "Approve & Schedule Meal Plan"),
    SAVE_PREFERENCE("save_preference", "Save Kitchen Preference");

    companion object {
        fun fromWire(raw: String?): AiProposedActionType? =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class AiProposalDecision {
    PENDING,
    APPROVED,
    REJECTED,
}

data class AiIngredientDraft(
    val id: String = "ai_ing_${UUID.randomUUID().toString().take(8)}",
    val groupName: String = "",
    val name: String = "",
    val quantity: Double? = null,
    val unit: String = "",
    val prepNote: String = "",
    val optional: Boolean = false,
    val provenance: FieldProvenance = FieldProvenance.USER_PROVIDED,
    val uncertainNote: String = "",
) {
    fun toRecipeIngredient(orderIndex: Int): RecipeIngredient = RecipeIngredient(
        id = id,
        groupName = groupName.trim(),
        name = name.trim(),
        quantity = quantity?.takeIf { it > 0.0 },
        unit = unit.trim(),
        prepNote = prepNote.trim(),
        optional = optional,
        sortOrder = orderIndex,
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("groupName", groupName)
        put("name", name)
        if (quantity != null) put("quantity", quantity) else put("quantity", JSONObject.NULL)
        put("unit", unit)
        put("prepNote", prepNote)
        put("optional", optional)
        put("provenance", provenance.wireValue)
        put("uncertainNote", uncertainNote)
    }

    companion object {
        fun fromJson(obj: JSONObject): AiIngredientDraft = AiIngredientDraft(
            id = obj.optString("id").ifBlank { "ai_ing_${UUID.randomUUID().toString().take(8)}" },
            groupName = obj.optString("groupName", "").trim().take(60),
            name = obj.optString("name", "").trim().take(120),
            quantity = if (obj.isNull("quantity")) null else obj.optDouble("quantity").takeIf { !it.isNaN() && it > 0.0 && it <= 100000.0 },
            unit = obj.optString("unit", "").trim().take(24),
            prepNote = obj.optString("prepNote", "").trim().take(160),
            optional = obj.optBoolean("optional", false),
            provenance = FieldProvenance.fromWire(obj.optString("provenance")),
            uncertainNote = obj.optString("uncertainNote", "").trim().take(200),
        )
    }
}

data class AiStepDraft(
    val id: String = "ai_stp_${UUID.randomUUID().toString().take(8)}",
    val stepNumber: Int = 1,
    val instruction: String = "",
    val durationMinutes: Int? = null,
    val note: String = "",
    val provenance: FieldProvenance = FieldProvenance.USER_PROVIDED,
    val uncertainNote: String = "",
) {
    fun toRecipeStep(number: Int): RecipeStep = RecipeStep(
        id = id,
        stepNumber = number,
        instruction = instruction.trim(),
        durationMinutes = durationMinutes?.takeIf { it in 1..1440 },
        note = note.trim(),
        photoMediaId = "",
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("stepNumber", stepNumber)
        put("instruction", instruction)
        if (durationMinutes != null) put("durationMinutes", durationMinutes) else put("durationMinutes", JSONObject.NULL)
        put("note", note)
        put("provenance", provenance.wireValue)
        put("uncertainNote", uncertainNote)
    }

    companion object {
        fun fromJson(obj: JSONObject, fallbackNumber: Int): AiStepDraft = AiStepDraft(
            id = obj.optString("id").ifBlank { "ai_stp_${UUID.randomUUID().toString().take(8)}" },
            stepNumber = obj.optInt("stepNumber", fallbackNumber).coerceAtLeast(1),
            instruction = obj.optString("instruction", "").trim().take(1000),
            durationMinutes = if (obj.isNull("durationMinutes")) null else obj.optInt("durationMinutes").takeIf { it in 1..1440 },
            note = obj.optString("note", "").trim().take(300),
            provenance = FieldProvenance.fromWire(obj.optString("provenance")),
            uncertainNote = obj.optString("uncertainNote", "").trim().take(200),
        )
    }
}

/**
 * Editable structured AI recipe draft supporting field-level provenance,
 * manual-edit lock protection, uncertainty highlights, and OCR raw text review.
 */
data class AiRecipeDraft(
    val id: String = "aidraft_${UUID.randomUUID().toString().take(10)}",
    val familyId: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val linkedRecipeId: String = "",
    val status: AiDraftStatus = AiDraftStatus.COLLECTING,
    val title: String = "",
    val shortDescription: String = "",
    val cuisine: String = "",
    val mealCategory: String = "",
    val prepMinutes: Int? = null,
    val cookMinutes: Int? = null,
    val servings: Double? = null,
    val difficulty: String = RecipeDifficulty.EASY.wireValue,
    val ingredients: List<AiIngredientDraft> = emptyList(),
    val steps: List<AiStepDraft> = emptyList(),
    val tags: List<String> = emptyList(),
    val dietaryLabels: List<String> = emptyList(),
    val familyStory: String = "",
    val sourceInfo: String = "",
    val fieldProvenance: Map<String, FieldProvenance> = emptyMap(),
    val manuallyEditedFields: Set<String> = emptySet(),
    val uncertainFields: List<String> = emptyList(),
    val missingFields: List<String> = emptyList(),
    val extractedRawText: String = "",
    val attachedPhotoDataUris: List<String> = emptyList(),
) {
    fun hasContent(): Boolean =
        title.isNotBlank() || ingredients.isNotEmpty() || steps.isNotEmpty() || extractedRawText.isNotBlank()

    fun isPublishReady(): Boolean =
        title.trim().length >= 2 &&
            ingredients.any { it.name.isNotBlank() } &&
            steps.any { it.instruction.isNotBlank() }

    fun toRecipeDraftInput(contributorName: String, targetStatus: RecipeStatus): RecipeDraftInput {
        val validIngredients = ingredients.filter { it.name.isNotBlank() }.mapIndexed { idx, ing ->
            ing.toRecipeIngredient(idx)
        }
        val validSteps = steps.filter { it.instruction.isNotBlank() }.mapIndexed { idx, step ->
            step.toRecipeStep(idx + 1)
        }
        return RecipeDraftInput(
            title = title.trim().ifBlank { "Untitled Family Recipe" }.take(120),
            shortDescription = shortDescription.trim().take(400),
            cuisine = cuisine.trim().take(60),
            mealCategory = mealCategory.trim().take(60),
            prepMinutes = (prepMinutes ?: 0).coerceIn(0, 2880),
            cookMinutes = (cookMinutes ?: 0).coerceIn(0, 2880),
            servings = (servings ?: 4.0).coerceIn(0.5, 100.0),
            difficulty = RecipeDifficulty.fromWire(difficulty),
            ingredients = validIngredients,
            steps = validSteps,
            tags = tags.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20),
            dietaryLabels = dietaryLabels.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(15),
            contributorName = contributorName.ifBlank { "Family Chef" },
            familyStory = familyStory.trim().take(2000),
            sourceInfo = sourceInfo.trim().take(300),
            status = targetStatus,
            coverMediaId = "",
            coverImageData = attachedPhotoDataUris.firstOrNull().orEmpty(),
        )
    }

    fun toJsonString(): String = JSONObject().apply {
        put("title", title)
        put("shortDescription", shortDescription)
        put("cuisine", cuisine)
        put("mealCategory", mealCategory)
        if (prepMinutes != null) put("prepMinutes", prepMinutes) else put("prepMinutes", JSONObject.NULL)
        if (cookMinutes != null) put("cookMinutes", cookMinutes) else put("cookMinutes", JSONObject.NULL)
        if (servings != null) put("servings", servings) else put("servings", JSONObject.NULL)
        put("difficulty", difficulty)
        put("ingredients", JSONArray().apply { ingredients.forEach { put(it.toJson()) } })
        put("steps", JSONArray().apply { steps.forEach { put(it.toJson()) } })
        put("tags", JSONArray(tags))
        put("dietaryLabels", JSONArray(dietaryLabels))
        put("familyStory", familyStory)
        put("sourceInfo", sourceInfo)
        put("fieldProvenance", JSONObject().apply {
            fieldProvenance.forEach { (k, v) -> put(k, v.wireValue) }
        })
    }.toString()

    companion object {
        fun fromStoredJson(
            id: String,
            familyId: String,
            userId: String,
            conversationId: String,
            linkedRecipeId: String,
            status: String,
            draftJson: String,
            manuallyEditedFields: List<String>,
            uncertainFields: List<String>,
            missingFields: List<String>,
            extractedRawText: String,
        ): AiRecipeDraft {
            val obj = runCatching { JSONObject(draftJson) }.getOrDefault(JSONObject())
            val ingArr = obj.optJSONArray("ingredients") ?: JSONArray()
            val parsedIngs = (0 until ingArr.length()).mapNotNull { i ->
                ingArr.optJSONObject(i)?.let { AiIngredientDraft.fromJson(it) }
            }
            val stepArr = obj.optJSONArray("steps") ?: JSONArray()
            val parsedSteps = (0 until stepArr.length()).mapNotNull { i ->
                stepArr.optJSONObject(i)?.let { AiStepDraft.fromJson(it, i + 1) }
            }
            val tagsArr = obj.optJSONArray("tags") ?: JSONArray()
            val parsedTags = (0 until tagsArr.length()).mapNotNull { i ->
                tagsArr.optString(i).takeIf { it.isNotBlank() }
            }
            val dietArr = obj.optJSONArray("dietaryLabels") ?: JSONArray()
            val parsedDiet = (0 until dietArr.length()).mapNotNull { i ->
                dietArr.optString(i).takeIf { it.isNotBlank() }
            }
            val provObj = obj.optJSONObject("fieldProvenance") ?: JSONObject()
            val provMap = buildMap {
                val keys = provObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    put(k, FieldProvenance.fromWire(provObj.optString(k)))
                }
            }
            return AiRecipeDraft(
                id = id,
                familyId = familyId,
                userId = userId,
                conversationId = conversationId,
                linkedRecipeId = linkedRecipeId,
                status = AiDraftStatus.fromWire(status),
                title = obj.optString("title", ""),
                shortDescription = obj.optString("shortDescription", ""),
                cuisine = obj.optString("cuisine", ""),
                mealCategory = obj.optString("mealCategory", ""),
                prepMinutes = if (obj.isNull("prepMinutes")) null else obj.optInt("prepMinutes").takeIf { it in 0..2880 },
                cookMinutes = if (obj.isNull("cookMinutes")) null else obj.optInt("cookMinutes").takeIf { it in 0..2880 },
                servings = if (obj.isNull("servings")) null else obj.optDouble("servings").takeIf { !it.isNaN() && it > 0.0 },
                difficulty = obj.optString("difficulty", RecipeDifficulty.EASY.wireValue),
                ingredients = parsedIngs,
                steps = parsedSteps,
                tags = parsedTags,
                dietaryLabels = parsedDiet,
                familyStory = obj.optString("familyStory", ""),
                sourceInfo = obj.optString("sourceInfo", ""),
                fieldProvenance = provMap,
                manuallyEditedFields = manuallyEditedFields.toSet(),
                uncertainFields = uncertainFields,
                missingFields = missingFields,
                extractedRawText = extractedRawText,
            )
        }
    }
}

data class AiShoppingProposalItem(
    val name: String,
    val quantity: Double?,
    val unit: String,
    val prepNote: String = "",
    val sourceRecipeId: String = "",
    val sourceRecipeTitle: String = "",
)

data class AiProposedAction(
    val id: String = "prop_${UUID.randomUUID().toString().take(8)}",
    val type: AiProposedActionType,
    val title: String,
    val summary: String,
    val shoppingItems: List<AiShoppingProposalItem> = emptyList(),
    val mealPlanSlots: List<AiMealPlanProposalSlot> = emptyList(),
    val targetListTitle: String = "",
    val preferenceKey: String = "",
    val preferenceValue: String = "",
    val decision: AiProposalDecision = AiProposalDecision.PENDING,
)

data class AiMealSuggestion(
    val title: String,
    val description: String,
    val estimatedMinutes: Int,
    val servings: Double,
    val isExistingFamilyRecipe: Boolean,
    val existingRecipeId: String = "",
    val matchedIngredients: List<String> = emptyList(),
)

data class AiToolCallRequest(
    val toolName: String,
    val arguments: Map<String, String> = emptyMap(),
)

data class AiToolExecutionResult(
    val toolName: String,
    val success: Boolean,
    val authorized: Boolean = true,
    val summary: String,
    val structuredData: String = "",
    val matchedRecipeIds: List<String> = emptyList(),
    val mealSuggestions: List<AiMealSuggestion> = emptyList(),
    val shoppingProposals: List<AiShoppingProposalItem> = emptyList(),
    val mealPlanSlots: List<AiMealPlanProposalSlot> = emptyList(),
    val errorMessage: String? = null,
)

data class AiConversationRecord(
    val id: String = "conv_${UUID.randomUUID().toString().take(10)}",
    val familyId: String = "",
    val userId: String = "",
    val title: String = "New Kitchen Chat",
    val contextSummary: String = "",
    val activeDraftId: String = "",
    val messageCount: Int = 0,
    val provider: String = "firebase_ai_logic",
    val modelName: String = "gemini-3.8-flash",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

data class AiMessageRecord(
    val id: String = "msg_${UUID.randomUUID().toString().take(10)}",
    val familyId: String = "",
    val conversationId: String = "",
    val userId: String = "",
    val role: String = "user", // user | assistant | tool | system
    val content: String = "",
    val inputModality: String = "text", // text | voice | image | multimodal
    val toolNames: List<String> = emptyList(),
    val uncertainNotes: List<String> = emptyList(),
    val mealSuggestions: List<AiMealSuggestion> = emptyList(),
    val proposedAction: AiProposedAction? = null,
    val followUpQuestion: String = "",
    val attachedImageCount: Int = 0,
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val createdAt: Timestamp? = null,
)

data class AiUsageLogRecord(
    val id: String = "usage_${UUID.randomUUID().toString().take(10)}",
    val familyId: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val provider: String = "firebase_ai_logic",
    val modelName: String = "gemini-3.8-flash",
    val requestType: String = "chat", // chat | vision_ocr | voice_extract | tool_call | summarize
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val totalTokens: Int = 0,
    val estimatedCostUsd: Double = 0.0,
    val latencyMs: Long = 0L,
    val success: Boolean = true,
    val errorCode: String = "",
    val createdAt: Timestamp? = null,
)

data class AiActionLogRecord(
    val id: String = "act_${UUID.randomUUID().toString().take(10)}",
    val familyId: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val recipeId: String = "",
    val toolName: String = "",
    val actionStatus: String = "executed", // executed | proposed | approved | rejected | denied | failed
    val actorRole: String = "viewer",
    val summary: String = "",
    val createdAt: Timestamp? = null,
)

data class PantryItem(
    val id: String = "pantry_${UUID.randomUUID().toString().take(8)}",
    val familyId: String = "",
    val name: String = "",
    val quantity: Double? = null,
    val unit: String = "",
    val category: String = "Pantry",
    val purchaseDateEpochMs: Long? = null,
    val expiryDateEpochMs: Long? = null,
    val storageLocation: String = "Pantry",
    val estimatedCost: Double? = null,
    val currency: String = CurrencyOption.INR.code,
    val minStockThreshold: Double? = null,
    val notes: String = "",
    val adminNegativeOverride: Boolean = false,
    val updatedByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

data class AiStructuredTurnOutput(
    val assistantMessage: String,
    val followUpQuestion: String = "",
    val intent: String = "general",
    val draftStatus: AiDraftStatus = AiDraftStatus.COLLECTING,
    val recipeDraftPatch: AiRecipeDraft? = null,
    val requestedTools: List<AiToolCallRequest> = emptyList(),
    val mealSuggestions: List<AiMealSuggestion> = emptyList(),
    val proposedAction: AiProposedAction? = null,
    val uncertainFields: List<String> = emptyList(),
    val extractedRawText: String = "",
    val allergyDisclaimerApplied: Boolean = false,
)
