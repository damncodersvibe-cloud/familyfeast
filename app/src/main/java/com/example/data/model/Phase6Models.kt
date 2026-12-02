package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject

enum class CookingSessionStatus(val wireValue: String, val label: String) {
    PREPARING("preparing", "Preparing"),
    COOKING("cooking", "Cooking"),
    PAUSED("paused", "Paused"),
    COMPLETED("completed", "Completed"),
    ABANDONED("abandoned", "Exited Early");

    fun isActive(): Boolean = this == PREPARING || this == COOKING || this == PAUSED

    companion object {
        fun fromWire(raw: String?): CookingSessionStatus =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: COOKING
    }
}

enum class CookingTimerStatus(val wireValue: String, val label: String) {
    RUNNING("running", "Running"),
    PAUSED("paused", "Paused"),
    COMPLETED("completed", "Done"),
    CANCELLED("cancelled", "Cancelled");

    companion object {
        fun fromWire(raw: String?): CookingTimerStatus =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: PAUSED
    }
}

enum class CookModeStage {
    ENTRY_OVERVIEW,
    INGREDIENT_PREP,
    ACTIVE_COOKING,
    COMPLETED,
}

enum class WakeLockStatus(val label: String, val detail: String) {
    ACTIVE("Screen Awake On", "Display will stay lit while Cook Mode is open in the foreground."),
    OFF("Screen Awake Off", "Device display follows normal system sleep timeout."),
    PAUSED_BACKGROUND("Paused in Background", "Wake lock released while app is backgrounded; resumes automatically on return."),
    UNAVAILABLE("Awake Unavailable", "Keep-screen-on is not supported in this window context."),
}

/**
 * Session-only override for an ingredient quantity or unit during Ingredient Preparation Mode.
 * Strictly isolated to the active cooking session and NEVER mutates the original family recipe.
 */
data class IngredientSessionOverride(
    val ingredientId: String,
    val quantity: Double?,
    val unit: String,
    val note: String = "",
)

/**
 * Presentation model for a recipe ingredient during Cook Mode & Ingredient Prep.
 * Always shows original recipe amount separately from session-adjusted amount and flags
 * approximate/nonlinear scaling clearly.
 */
data class ScaledIngredientDisplay(
    val ingredient: RecipeIngredient,
    val originalQuantityText: String,
    val adjustedQuantity: Double?,
    val adjustedUnit: String,
    val adjustedQuantityText: String,
    val hasSessionOverride: Boolean,
    val isPrepared: Boolean,
    val isUnavailable: Boolean,
    val isApproximate: Boolean,
    val approximationWarning: String,
)

@Keep
@IgnoreExtraProperties
data class CookingSession(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val recipeId: String = "",
    val recipeTitle: String = "",
    val recipeVersion: Int = 1,
    val userId: String = "",
    val chefName: String = "",
    val status: String = CookingSessionStatus.COOKING.wireValue,
    val currentStepIndex: Int = 0,
    val completedStepIndices: List<Int> = emptyList(),
    val skippedStepIndices: List<Int> = emptyList(),
    val totalSteps: Int = 0,
    val baseServings: Double = 4.0,
    val adjustedServings: Double = 4.0,
    val startedAtEpochMs: Long = 0L,
    val pausedAtEpochMs: Long? = null,
    val accumulatedPauseMs: Long = 0L,
    val completedAtEpochMs: Long? = null,
    val preparedIngredientIds: List<String> = emptyList(),
    val unavailableIngredientIds: List<String> = emptyList(),
    val ingredientOverridesJson: String = "{}",
    val notesSummary: String = "",
    val revision: Int = 1,
    val deviceId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedStatus(): CookingSessionStatus = CookingSessionStatus.fromWire(status)

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("id", id)
        put("familyId", familyId)
        put("recipeId", recipeId)
        put("recipeTitle", recipeTitle)
        put("recipeVersion", recipeVersion)
        put("userId", userId)
        put("chefName", chefName)
        put("status", status)
        put("currentStepIndex", currentStepIndex)
        put("completedStepIndices", JSONArray(completedStepIndices))
        put("skippedStepIndices", JSONArray(skippedStepIndices))
        put("totalSteps", totalSteps)
        put("baseServings", baseServings)
        put("adjustedServings", adjustedServings)
        put("startedAtEpochMs", startedAtEpochMs)
        put("pausedAtEpochMs", pausedAtEpochMs ?: JSONObject.NULL)
        put("accumulatedPauseMs", accumulatedPauseMs)
        put("completedAtEpochMs", completedAtEpochMs ?: JSONObject.NULL)
        put("preparedIngredientIds", JSONArray(preparedIngredientIds))
        put("unavailableIngredientIds", JSONArray(unavailableIngredientIds))
        put("ingredientOverridesJson", ingredientOverridesJson)
        put("notesSummary", notesSummary)
        put("revision", revision)
        put("deviceId", deviceId)
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): CookingSession {
            fun intList(key: String): List<Int> {
                val arr = obj.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).mapNotNull { idx -> arr.optInt(idx, -1).takeIf { it >= 0 } }
            }

            fun stringList(key: String): List<String> {
                val arr = obj.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).mapNotNull { idx -> arr.optString(idx, "").takeIf { it.isNotBlank() } }
            }

            return CookingSession(
                id = obj.optString("id", ""),
                familyId = obj.optString("familyId", ""),
                recipeId = obj.optString("recipeId", ""),
                recipeTitle = obj.optString("recipeTitle", ""),
                recipeVersion = obj.optInt("recipeVersion", 1).coerceAtLeast(1),
                userId = obj.optString("userId", ""),
                chefName = obj.optString("chefName", ""),
                status = obj.optString("status", CookingSessionStatus.COOKING.wireValue),
                currentStepIndex = obj.optInt("currentStepIndex", 0).coerceAtLeast(0),
                completedStepIndices = intList("completedStepIndices"),
                skippedStepIndices = intList("skippedStepIndices"),
                totalSteps = obj.optInt("totalSteps", 0).coerceAtLeast(0),
                baseServings = obj.optDouble("baseServings", 4.0).takeIf { !it.isNaN() && it > 0.0 } ?: 4.0,
                adjustedServings = obj.optDouble("adjustedServings", 4.0).takeIf { !it.isNaN() && it > 0.0 } ?: 4.0,
                startedAtEpochMs = obj.optLong("startedAtEpochMs", 0L),
                pausedAtEpochMs = if (obj.isNull("pausedAtEpochMs")) null else obj.optLong("pausedAtEpochMs"),
                accumulatedPauseMs = obj.optLong("accumulatedPauseMs", 0L).coerceAtLeast(0L),
                completedAtEpochMs = if (obj.isNull("completedAtEpochMs")) null else obj.optLong("completedAtEpochMs"),
                preparedIngredientIds = stringList("preparedIngredientIds"),
                unavailableIngredientIds = stringList("unavailableIngredientIds"),
                ingredientOverridesJson = obj.optString("ingredientOverridesJson", "{}"),
                notesSummary = obj.optString("notesSummary", ""),
                revision = obj.optInt("revision", 1).coerceAtLeast(1),
                deviceId = obj.optString("deviceId", ""),
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CookingTimer(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val sessionId: String = "",
    val userId: String = "",
    val label: String = "",
    val stepNumber: Int? = null,
    val durationSeconds: Int = 60,
    val remainingSecondsAtPause: Int = 60,
    val startedAtEpochMs: Long? = null,
    val targetEndEpochMs: Long? = null,
    val status: String = CookingTimerStatus.PAUSED.wireValue,
    val soundEnabled: Boolean = true,
    val notifiedAtEpochMs: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedStatus(): CookingTimerStatus = CookingTimerStatus.fromWire(status)

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("id", id)
        put("familyId", familyId)
        put("sessionId", sessionId)
        put("userId", userId)
        put("label", label)
        put("stepNumber", stepNumber ?: JSONObject.NULL)
        put("durationSeconds", durationSeconds)
        put("remainingSecondsAtPause", remainingSecondsAtPause)
        put("startedAtEpochMs", startedAtEpochMs ?: JSONObject.NULL)
        put("targetEndEpochMs", targetEndEpochMs ?: JSONObject.NULL)
        put("status", status)
        put("soundEnabled", soundEnabled)
        put("notifiedAtEpochMs", notifiedAtEpochMs ?: JSONObject.NULL)
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): CookingTimer = CookingTimer(
            id = obj.optString("id", ""),
            familyId = obj.optString("familyId", ""),
            sessionId = obj.optString("sessionId", ""),
            userId = obj.optString("userId", ""),
            label = obj.optString("label", "Timer"),
            stepNumber = if (obj.isNull("stepNumber")) null else obj.optInt("stepNumber"),
            durationSeconds = obj.optInt("durationSeconds", 60).coerceAtLeast(1),
            remainingSecondsAtPause = obj.optInt("remainingSecondsAtPause", 0).coerceAtLeast(0),
            startedAtEpochMs = if (obj.isNull("startedAtEpochMs")) null else obj.optLong("startedAtEpochMs"),
            targetEndEpochMs = if (obj.isNull("targetEndEpochMs")) null else obj.optLong("targetEndEpochMs"),
            status = obj.optString("status", CookingTimerStatus.PAUSED.wireValue),
            soundEnabled = obj.optBoolean("soundEnabled", true),
            notifiedAtEpochMs = if (obj.isNull("notifiedAtEpochMs")) null else obj.optLong("notifiedAtEpochMs"),
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CookingSessionNote(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val sessionId: String = "",
    val recipeId: String = "",
    val userId: String = "",
    val authorName: String = "",
    val stepNumber: Int? = null,
    val noteText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class SessionTimerHistoryItem(
    val timerId: String,
    val label: String,
    val durationSeconds: Int,
    val event: String, // "started" | "paused" | "resumed" | "completed" | "reset" | "cancelled"
    val occurredAtEpochMs: Long,
)

data class CookAssistantMessage(
    val id: String,
    val role: String, // "user" | "assistant" | "system"
    val content: String,
    val stepNumber: Int?,
    val timestampEpochMs: Long = System.currentTimeMillis(),
    val isOfflineFallback: Boolean = false,
)

/**
 * Persisted local recovery snapshot combining active session, active/paused timers, and timer history.
 */
data class LocalCookingSnapshot(
    val session: CookingSession,
    val timers: List<CookingTimer>,
    val stage: CookModeStage = CookModeStage.ACTIVE_COOKING,
    val savedAtEpochMs: Long = System.currentTimeMillis(),
) {
    fun toJsonString(): String = JSONObject().apply {
        put("session", session.toJsonObject())
        put("timers", JSONArray().apply { timers.forEach { put(it.toJsonObject()) } })
        put("stage", stage.name)
        put("savedAtEpochMs", savedAtEpochMs)
    }.toString()

    companion object {
        fun fromJsonString(raw: String): LocalCookingSnapshot? = runCatching {
            if (raw.isBlank()) return null
            val obj = JSONObject(raw)
            val sessObj = obj.optJSONObject("session") ?: return null
            val timersArr = obj.optJSONArray("timers") ?: JSONArray()
            val timers = (0 until timersArr.length()).mapNotNull { idx ->
                timersArr.optJSONObject(idx)?.let { CookingTimer.fromJsonObject(it) }
            }
            val stageName = obj.optString("stage", CookModeStage.ACTIVE_COOKING.name)
            val stage = CookModeStage.entries.firstOrNull { it.name == stageName } ?: CookModeStage.ACTIVE_COOKING
            LocalCookingSnapshot(
                session = CookingSession.fromJsonObject(sessObj),
                timers = timers,
                stage = stage,
                savedAtEpochMs = obj.optLong("savedAtEpochMs", System.currentTimeMillis()),
            )
        }.getOrNull()
    }
}

/**
 * Hands-free voice commands supported in Phase 6 Cook Mode.
 */
sealed class CookVoiceCommand(val displayLabel: String) {
    data object NextStep : CookVoiceCommand("Next step")
    data object PreviousStep : CookVoiceCommand("Previous step")
    data object RepeatStep : CookVoiceCommand("Repeat step")
    data class StartTimer(val durationSeconds: Int? = null, val label: String? = null) : CookVoiceCommand("Start timer")
    data object PauseTimer : CookVoiceCommand("Pause timer")
    data object ResumeTimer : CookVoiceCommand("Resume timer")
    data object ReadIngredients : CookVoiceCommand("Read ingredients")
    data object TimeRemaining : CookVoiceCommand("How much time remains")
    data object ExitCookMode : CookVoiceCommand("Exit cook mode")
    data class AskAssistant(val question: String) : CookVoiceCommand("Ask AI Chef")
}
