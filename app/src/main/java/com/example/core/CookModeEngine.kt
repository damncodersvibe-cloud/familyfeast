package com.example.core

import com.example.data.model.CookVoiceCommand
import com.example.data.model.CookingSession
import com.example.data.model.CookingSessionStatus
import com.example.data.model.CookingTimer
import com.example.data.model.CookingTimerStatus
import com.example.data.model.IngredientSessionOverride
import com.example.data.model.Recipe
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeStep
import com.example.data.model.ScaledIngredientDisplay
import org.json.JSONObject
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

/**
 * Pure deterministic Phase 6 Cooking Mode engine:
 * - Timestamp-based timer lifecycle (accurate across backgrounding & tab suspension)
 * - Serving scaler with separate original vs adjusted display + nonlinear/ambiguous warnings
 * - Session-only ingredient override JSON codec (never mutates original recipe)
 * - Hands-free voice command parser (all 9 commands + AI Chef fallback)
 * - Multi-device anti-stale session merge guard
 * - Concise, food-safety-honest AI Cooking Assistant prompt builder
 */
object CookModeEngine {

    private val AMBIGUOUS_UNITS = setOf(
        "to taste", "pinch", "dash", "handful", "as needed", "as required", "splash", "drizzle", "sprinkle",
    )

    private val NONLINEAR_INGREDIENT_KEYWORDS = listOf(
        "salt", "baking powder", "baking soda", "yeast", "chili", "chilli", "cayenne",
        "red pepper", "black pepper", "garam masala", "masala", "spice", "cumin", "turmeric",
        "garlic", "ginger", "oil", "ghee", "butter", "extract", "essence", "vinegar", "lemon juice",
    )

    // =========================================================================
    // 1. TIMESTAMP-BASED COOKING TIMERS
    // =========================================================================

    fun createTimer(
        familyId: String,
        sessionId: String,
        userId: String,
        label: String,
        durationSeconds: Int,
        stepNumber: Int? = null,
        soundEnabled: Boolean = true,
        startImmediately: Boolean = true,
        nowMs: Long = System.currentTimeMillis(),
    ): CookingTimer {
        val safeDuration = durationSeconds.coerceIn(1, 86_400)
        val cleanLabel = label.trim().ifBlank {
            if (stepNumber != null) "Step $stepNumber Timer" else "Kitchen Timer"
        }.take(120)
        return CookingTimer(
            id = "ctmr_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            familyId = familyId,
            sessionId = sessionId,
            userId = userId,
            label = cleanLabel,
            stepNumber = stepNumber,
            durationSeconds = safeDuration,
            remainingSecondsAtPause = safeDuration,
            startedAtEpochMs = if (startImmediately) nowMs else null,
            targetEndEpochMs = if (startImmediately) nowMs + safeDuration * 1000L else null,
            status = if (startImmediately) CookingTimerStatus.RUNNING.wireValue else CookingTimerStatus.PAUSED.wireValue,
            soundEnabled = soundEnabled,
            notifiedAtEpochMs = null,
        )
    }

    /**
     * Computes exact remaining seconds from persisted wall-clock timestamp `targetEndEpochMs`.
     * Resilient to app backgrounding, Doze, or UI recomposition pauses.
     */
    fun computeRemainingSeconds(timer: CookingTimer, nowMs: Long = System.currentTimeMillis()): Int {
        return when (timer.parsedStatus()) {
            CookingTimerStatus.RUNNING -> {
                val target = timer.targetEndEpochMs
                if (target == null) {
                    timer.remainingSecondsAtPause.coerceAtLeast(0)
                } else {
                    val remainingMs = target - nowMs
                    if (remainingMs <= 0L) 0 else ceil(remainingMs / 1000.0).toInt()
                }
            }
            CookingTimerStatus.PAUSED -> timer.remainingSecondsAtPause.coerceAtLeast(0)
            CookingTimerStatus.COMPLETED, CookingTimerStatus.CANCELLED -> 0
        }
    }

    fun pauseTimer(timer: CookingTimer, nowMs: Long = System.currentTimeMillis()): CookingTimer {
        if (timer.parsedStatus() != CookingTimerStatus.RUNNING) return timer
        val remaining = computeRemainingSeconds(timer, nowMs)
        return if (remaining <= 0) {
            timer.copy(
                status = CookingTimerStatus.COMPLETED.wireValue,
                remainingSecondsAtPause = 0,
                targetEndEpochMs = null,
                notifiedAtEpochMs = timer.notifiedAtEpochMs ?: nowMs,
            )
        } else {
            timer.copy(
                status = CookingTimerStatus.PAUSED.wireValue,
                remainingSecondsAtPause = remaining,
                targetEndEpochMs = null,
            )
        }
    }

    fun resumeTimer(timer: CookingTimer, nowMs: Long = System.currentTimeMillis()): CookingTimer {
        if (timer.parsedStatus() != CookingTimerStatus.PAUSED) return timer
        val remaining = timer.remainingSecondsAtPause.coerceAtLeast(1)
        return timer.copy(
            status = CookingTimerStatus.RUNNING.wireValue,
            startedAtEpochMs = timer.startedAtEpochMs ?: nowMs,
            targetEndEpochMs = nowMs + remaining * 1000L,
            notifiedAtEpochMs = null,
        )
    }

    fun resetTimer(
        timer: CookingTimer,
        autoStart: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
    ): CookingTimer {
        val safeDuration = timer.durationSeconds.coerceIn(1, 86_400)
        return timer.copy(
            status = if (autoStart) CookingTimerStatus.RUNNING.wireValue else CookingTimerStatus.PAUSED.wireValue,
            remainingSecondsAtPause = safeDuration,
            startedAtEpochMs = if (autoStart) nowMs else null,
            targetEndEpochMs = if (autoStart) nowMs + safeDuration * 1000L else null,
            notifiedAtEpochMs = null,
        )
    }

    fun cancelTimer(timer: CookingTimer): CookingTimer = timer.copy(
        status = CookingTimerStatus.CANCELLED.wireValue,
        remainingSecondsAtPause = 0,
        targetEndEpochMs = null,
    )

    /**
     * Checks all running timers against current wall-clock time.
     * Returns updated timer list + list of timers that just completed on this tick.
     */
    fun evaluateCompletedTimers(
        timers: List<CookingTimer>,
        nowMs: Long = System.currentTimeMillis(),
    ): Pair<List<CookingTimer>, List<CookingTimer>> {
        val newlyCompleted = mutableListOf<CookingTimer>()
        val updated = timers.map { timer ->
            if (timer.parsedStatus() == CookingTimerStatus.RUNNING && computeRemainingSeconds(timer, nowMs) <= 0) {
                val done = timer.copy(
                    status = CookingTimerStatus.COMPLETED.wireValue,
                    remainingSecondsAtPause = 0,
                    targetEndEpochMs = null,
                    notifiedAtEpochMs = timer.notifiedAtEpochMs ?: nowMs,
                )
                newlyCompleted.add(done)
                done
            } else {
                timer
            }
        }
        return updated to newlyCompleted
    }

    fun formatDurationMmSs(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun computeActiveElapsedMs(session: CookingSession, nowMs: Long = System.currentTimeMillis()): Long {
        if (session.startedAtEpochMs <= 0L) return 0L
        val endPoint = when (session.parsedStatus()) {
            CookingSessionStatus.COMPLETED, CookingSessionStatus.ABANDONED -> session.completedAtEpochMs ?: nowMs
            CookingSessionStatus.PAUSED -> session.pausedAtEpochMs ?: nowMs
            else -> nowMs
        }
        return max(0L, endPoint - session.startedAtEpochMs - session.accumulatedPauseMs)
    }

    fun formatActiveElapsed(elapsedMs: Long): String {
        val totalSec = (elapsedMs / 1000L).toInt().coerceAtLeast(0)
        val hours = totalSec / 3600
        val mins = (totalSec % 3600) / 60
        return when {
            hours > 0 -> "${hours}h ${mins}m"
            mins > 0 -> "${mins}m"
            else -> "<1m"
        }
    }

    // =========================================================================
    // 2. SERVING ADJUSTMENT & SESSION-ONLY INGREDIENT OVERRIDES
    // =========================================================================

    fun parseIngredientOverrides(json: String): Map<String, IngredientSessionOverride> {
        if (json.isBlank() || json == "{}") return emptyMap()
        return runCatching {
            val root = JSONObject(json)
            val result = linkedMapOf<String, IngredientSessionOverride>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val obj = root.optJSONObject(id) ?: continue
                val qty = if (obj.isNull("quantity")) null else obj.optDouble("quantity").takeIf { !it.isNaN() && it > 0.0 }
                result[id] = IngredientSessionOverride(
                    ingredientId = id,
                    quantity = qty,
                    unit = obj.optString("unit", "").trim(),
                    note = obj.optString("note", "").trim(),
                )
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun serializeIngredientOverrides(overrides: Map<String, IngredientSessionOverride>): String {
        val root = JSONObject()
        overrides.values.forEach { ov ->
            val obj = JSONObject()
            obj.put("quantity", ov.quantity ?: JSONObject.NULL)
            obj.put("unit", ov.unit.trim().take(24))
            if (ov.note.isNotBlank()) obj.put("note", ov.note.trim().take(160))
            root.put(ov.ingredientId, obj)
        }
        return root.toString()
    }

    fun buildScaledIngredients(
        recipe: Recipe,
        targetServings: Double,
        overrides: Map<String, IngredientSessionOverride>,
        preparedIds: Set<String>,
        unavailableIds: Set<String>,
    ): List<ScaledIngredientDisplay> {
        val safeBase = if (recipe.servings > 0.0) recipe.servings else 1.0
        val safeTarget = if (targetServings > 0.0) targetServings else safeBase
        val ratio = safeTarget / safeBase
        val isScaled = abs(ratio - 1.0) > 0.01

        return recipe.ingredients.sortedBy { it.sortOrder }.map { ing ->
            val key = ing.id.ifBlank { ing.name }
            val originalQtyStr = formatQuantityWithUnit(ing.quantity, ing.unit)
            val override = overrides[key]

            val adjustedQty: Double?
            val adjustedUnit: String
            if (override != null) {
                adjustedQty = override.quantity
                adjustedUnit = override.unit.ifBlank { ing.unit }
            } else {
                adjustedQty = RecipeEngine.scaleQuantity(ing.quantity, safeBase, safeTarget)
                adjustedUnit = ing.unit
            }
            val adjustedQtyStr = formatQuantityWithUnit(adjustedQty, adjustedUnit)

            val normUnit = adjustedUnit.trim().lowercase(Locale.US)
            val normName = ing.name.trim().lowercase(Locale.US)
            val ambiguousUnit = ing.quantity == null || AMBIGUOUS_UNITS.any { normUnit.contains(it) }
            val nonlinearScaling = isScaled && (ratio >= 1.75 || ratio <= 0.6) &&
                NONLINEAR_INGREDIENT_KEYWORDS.any { normName.contains(it) }

            val warning = when {
                override != null -> ""
                isScaled && ambiguousUnit ->
                    "Approximate — '${ing.unit.ifBlank { "unmeasured" }}' cannot be scaled linearly; season to taste."
                nonlinearScaling ->
                    "Approximate — seasonings, leaveners, and fats often scale nonlinearly; start lower and taste."
                else -> ""
            }

            ScaledIngredientDisplay(
                ingredient = ing,
                originalQuantityText = originalQtyStr,
                adjustedQuantity = adjustedQty,
                adjustedUnit = adjustedUnit,
                adjustedQuantityText = adjustedQtyStr,
                hasSessionOverride = override != null,
                isPrepared = key in preparedIds,
                isUnavailable = key in unavailableIds,
                isApproximate = warning.isNotBlank(),
                approximationWarning = warning,
            )
        }
    }

    fun formatQuantityWithUnit(quantity: Double?, unit: String): String {
        val qtyPart = RecipeEngine.formatCulinaryQuantity(quantity)
        val unitPart = unit.trim()
        return when {
            qtyPart.isNotBlank() && unitPart.isNotBlank() -> "$qtyPart $unitPart"
            qtyPart.isNotBlank() -> qtyPart
            unitPart.isNotBlank() -> unitPart
            else -> "As needed"
        }
    }

    // =========================================================================
    // 3. HANDS-FREE VOICE COMMAND PARSER (ALL 9 COMMANDS)
    // =========================================================================

    fun parseVoiceCommand(rawTranscript: String): CookVoiceCommand {
        val text = rawTranscript.trim()
        val lower = text.lowercase(Locale.US)

        if (lower.isBlank()) return CookVoiceCommand.RepeatStep

        // 1. Exit Cook Mode
        if (
            lower.contains("exit cook") || lower.contains("stop cooking") ||
            lower.contains("leave cook") || lower.contains("close cook") ||
            lower == "exit" || lower == "quit cook mode"
        ) {
            return CookVoiceCommand.ExitCookMode
        }

        // 2. Time remaining query
        if (
            lower.contains("how much time") || lower.contains("time remain") ||
            lower.contains("time left") || lower.contains("timer status") ||
            lower.contains("check timer")
        ) {
            return CookVoiceCommand.TimeRemaining
        }

        // 3. Pause timer
        if (lower.contains("pause timer") || lower.contains("stop timer") || lower == "pause the timer") {
            return CookVoiceCommand.PauseTimer
        }

        // 4. Resume timer
        if (lower.contains("resume timer") || lower.contains("continue timer") || lower.contains("restart timer")) {
            return CookVoiceCommand.ResumeTimer
        }

        // 5. Start timer (with optional duration parsing e.g. "start timer for 10 minutes", "set timer 30 seconds")
        if (
            lower.contains("start timer") || lower.contains("start a timer") ||
            lower.contains("set timer") || lower.contains("set a timer") ||
            lower.startsWith("timer for")
        ) {
            val seconds = parseDurationSecondsFromSpeech(lower)
            val label = extractTimerLabelFromSpeech(text)
            return CookVoiceCommand.StartTimer(durationSeconds = seconds, label = label)
        }

        // 6. Read ingredients
        if (
            lower.contains("read ingredient") || lower.contains("what ingredient") ||
            lower.contains("list ingredient") || lower == "ingredients"
        ) {
            return CookVoiceCommand.ReadIngredients
        }

        // 7. Next step
        if (
            lower.contains("next step") || lower == "next" ||
            lower.contains("continue step") || lower.contains("go forward") ||
            lower.contains("move on")
        ) {
            return CookVoiceCommand.NextStep
        }

        // 8. Previous step
        if (
            lower.contains("previous step") || lower.contains("last step") ||
            lower.contains("go back") || lower == "previous" || lower == "back"
        ) {
            return CookVoiceCommand.PreviousStep
        }

        // 9. Repeat step
        if (
            lower.contains("repeat") || lower.contains("read again") ||
            lower.contains("say again") || lower.contains("current step")
        ) {
            return CookVoiceCommand.RepeatStep
        }

        // Fallback: route conversational kitchen questions to the AI Cooking Assistant
        return CookVoiceCommand.AskAssistant(question = text)
    }

    internal fun parseDurationSecondsFromSpeech(lower: String): Int? {
        var totalSeconds = 0
        var matched = false

        val hourRegex = Regex("(\\d+)\\s*(hour|hours|hr|hrs)")
        hourRegex.find(lower)?.let {
            totalSeconds += (it.groupValues[1].toIntOrNull() ?: 0) * 3600
            matched = true
        }
        val minRegex = Regex("(\\d+)\\s*(minute|minutes|min|mins)")
        minRegex.find(lower)?.let {
            totalSeconds += (it.groupValues[1].toIntOrNull() ?: 0) * 60
            matched = true
        }
        val secRegex = Regex("(\\d+)\\s*(second|seconds|sec|secs)")
        secRegex.find(lower)?.let {
            totalSeconds += (it.groupValues[1].toIntOrNull() ?: 0)
            matched = true
        }

        if (!matched) {
            val bareNum = Regex("(?:for|timer)\\s+(\\d+)").find(lower)?.groupValues?.get(1)?.toIntOrNull()
            if (bareNum != null && bareNum > 0) {
                totalSeconds = bareNum * 60
                matched = true
            }
        }
        return if (matched && totalSeconds > 0) totalSeconds.coerceAtMost(86_400) else null
    }

    private fun extractTimerLabelFromSpeech(text: String): String? {
        val calledRegex = Regex("(?:called|named|for)\\s+([a-zA-Z ]{3,32})$", RegexOption.IGNORE_CASE)
        val candidate = calledRegex.find(text)?.groupValues?.get(1)?.trim().orEmpty()
        if (candidate.isBlank()) return null
        val lower = candidate.lowercase(Locale.US)
        if (lower.contains("minute") || lower.contains("second") || lower.contains("hour")) return null
        return candidate.replaceFirstChar { it.titlecase(Locale.US) }
    }

    // =========================================================================
    // 4. ANTI-STALE MULTI-DEVICE SESSION CONFLICT GUARD
    // =========================================================================

    /**
     * Prevents an older device snapshot from overwriting newer cooking progress.
     */
    fun shouldAcceptRemoteSession(local: CookingSession?, remote: CookingSession): Boolean {
        if (local == null) return true
        if (local.id != remote.id) return remote.startedAtEpochMs >= local.startedAtEpochMs
        if (remote.revision > local.revision) return true
        if (remote.revision < local.revision) return false
        val remoteUpdated = remote.updatedAt?.toDate()?.time ?: remote.completedAtEpochMs ?: remote.startedAtEpochMs
        val localUpdated = local.updatedAt?.toDate()?.time ?: local.completedAtEpochMs ?: local.startedAtEpochMs
        return remoteUpdated >= localUpdated
    }

    // =========================================================================
    // 5. AI COOKING ASSISTANT CONTEXT & SAFETY GUARDRAILS
    // =========================================================================

    fun buildCookAssistantSystemPrompt(): String = """
        You are the Family Feast Live Cooking Assistant helping a home cook who is actively in the kitchen with busy or wet hands.
        STRICT RULES:
        1. Be concise, practical, and scannable (2-4 short sentences or 3 crisp bullets max).
        2. Ground every answer in the active recipe, current step, and scaled ingredient list below.
        3. NEVER fabricate food-safety temperatures, doneness guarantees, or medical/allergen guarantees. If asked about safe internal meat/poultry/seafood temperatures or allergen safety, advise checking a calibrated food thermometer against official food-safety guidelines (such as USDA/FSIS) and verifying ingredient labels.
        4. NEVER claim you edited or saved changes to the original family recipe; remind the user that substitutions apply only to this cooking session.
        5. Keep tone warm, calm, and encouraging. Return JSON matching the required schema with intent="cooking_help" and no requestedTools or proposedAction unless explicitly asked.
    """.trimIndent()

    fun buildCookAssistantContextBlock(
        recipe: Recipe,
        currentStepIndex: Int,
        scaledIngredients: List<ScaledIngredientDisplay>,
        adjustedServings: Double,
        dietaryPreferences: List<String>,
        activeTimersSummary: String,
    ): String = buildString {
        val steps = recipe.steps.sortedBy { it.stepNumber }
        val step: RecipeStep? = steps.getOrNull(currentStepIndex)
        appendLine("=== ACTIVE COOKING SESSION CONTEXT ===")
        appendLine("Recipe: ${recipe.title} (${recipe.cuisine.ifBlank { "Home Style" }}, ${recipe.difficulty})")
        appendLine("Servings: Original ${RecipeEngine.formatCulinaryQuantity(recipe.servings)} -> Currently Cooking ${RecipeEngine.formatCulinaryQuantity(adjustedServings)}")
        if (dietaryPreferences.isNotEmpty() || recipe.dietaryLabels.isNotEmpty()) {
            val prefs = (dietaryPreferences + recipe.dietaryLabels).distinct()
            appendLine("Dietary / Allergy Context: ${prefs.joinToString(", ")}")
        }
        appendLine("Progress: Step ${(currentStepIndex + 1).coerceAtMost(steps.size.coerceAtLeast(1))} of ${steps.size}")
        if (step != null) {
            appendLine("Current Step Instruction: ${step.instruction}")
            if (step.durationMinutes != null) appendLine("Step Duration: ${step.durationMinutes} minutes")
            if (step.note.isNotBlank()) appendLine("Step Note: ${step.note}")
        }
        if (activeTimersSummary.isNotBlank()) {
            appendLine("Active Timers: $activeTimersSummary")
        }
        appendLine("Scaled Ingredients (session view — original recipe is immutable):")
        scaledIngredients.take(30).forEach { item ->
            val flags = buildList {
                if (item.isUnavailable) add("UNAVAILABLE")
                if (item.isPrepared) add("PREPARED")
                if (item.isApproximate) add("APPROXIMATE")
            }.joinToString(", ")
            val flagText = if (flags.isNotBlank()) " [$flags]" else ""
            appendLine("- ${item.adjustedQuantityText} ${item.ingredient.name} ${item.ingredient.prepNote}$flagText".trim())
        }
    }

    fun buildOfflineCookFallback(question: String, step: RecipeStep?): String {
        val lower = question.lowercase(Locale.US)
        val foodSafetyCue = lower.contains("temperature") || lower.contains("safe") ||
            lower.contains("raw") || lower.contains("chicken") || lower.contains("pork") ||
            lower.contains("beef") || lower.contains("allerg")
        return buildString {
            append("I'm currently offline and can't reach the live AI Cooking Assistant. ")
            if (foodSafetyCue) {
                append("For food safety or allergens, please use a calibrated thermometer with official guidelines (e.g., USDA/FSIS) and check all package labels directly. ")
            } else if (step != null) {
                append("Stay on Step ${step.stepNumber}: keep heat moderate, taste as you go, and continue manually whenever you're ready. ")
            }
            append("All timers, checklist items, and step controls continue working offline.")
        }
    }
}
