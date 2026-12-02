package com.example.ui.viewmodel

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AiMessageRecord
import com.example.ai.AiProvider
import com.example.ai.AiProviderRequest
import com.example.ai.FirebaseGeminiAiProvider
import com.example.core.CookModeEngine
import com.example.core.RecipeEngine
import com.example.data.model.CookAssistantMessage
import com.example.data.model.CookModeStage
import com.example.data.model.CookVoiceCommand
import com.example.data.model.CookingSession
import com.example.data.model.CookingSessionNote
import com.example.data.model.CookingSessionStatus
import com.example.data.model.CookingTimer
import com.example.data.model.CookingTimerStatus
import com.example.data.model.FamilyWorkspace
import com.example.data.model.IngredientSessionOverride
import com.example.data.model.LocalCookingSnapshot
import com.example.data.model.Recipe
import com.example.data.model.RecipeMedia
import com.example.data.model.RecipeStatus
import com.example.data.model.ScaledIngredientDisplay
import com.example.data.model.SessionTimerHistoryItem
import com.example.data.model.WakeLockStatus
import com.example.data.repository.CookingSessionRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

data class CookModeUiState(
    val isOpen: Boolean = false,
    val stage: CookModeStage = CookModeStage.ENTRY_OVERVIEW,
    val familyId: String = "",
    val userId: String = "",
    val chefName: String = "Family Chef",
    val dietaryPreferences: List<String> = emptyList(),
    val recipe: Recipe? = null,
    val recipeMedia: List<RecipeMedia> = emptyList(),
    val session: CookingSession? = null,
    val adjustedServings: Double = 4.0,
    val ingredientOverrides: Map<String, IngredientSessionOverride> = emptyMap(),
    val preparedIngredientIds: Set<String> = emptySet(),
    val unavailableIngredientIds: Set<String> = emptySet(),
    val timers: List<CookingTimer> = emptyList(),
    val timerHistory: List<SessionTimerHistoryItem> = emptyList(),
    val completedTimerAlerts: List<CookingTimer> = emptyList(),
    val tickEpochMs: Long = System.currentTimeMillis(),
    val sessionNotes: List<CookingSessionNote> = emptyList(),
    val resumableSnapshot: LocalCookingSnapshot? = null,
    val cookingHistory: List<CookingSession> = emptyList(),
    val isLoadingHistory: Boolean = false,
    val screenAwakeEnabled: Boolean = true,
    val wakeLockStatus: WakeLockStatus = WakeLockStatus.OFF,
    val soundAlertsEnabled: Boolean = true,
    val notificationPermissionGranted: Boolean = false,
    val isVoiceListening: Boolean = false,
    val voiceLanguageTag: String = "en-US",
    val micPermissionDenied: Boolean = false,
    val voiceStatusMessage: String? = null,
    val lastSpokenMessage: String? = null,
    val assistantMessages: List<CookAssistantMessage> = emptyList(),
    val isAssistantLoading: Boolean = false,
    val showExitConfirmation: Boolean = false,
    val isOfflineSyncPending: Boolean = false,
    val statusBanner: String? = null,
    val errorMessage: String? = null,
) {
    val scaledIngredients: List<ScaledIngredientDisplay>
        get() = recipe?.let {
            CookModeEngine.buildScaledIngredients(
                recipe = it,
                targetServings = adjustedServings,
                overrides = ingredientOverrides,
                preparedIds = preparedIngredientIds,
                unavailableIds = unavailableIngredientIds,
            )
        } ?: emptyList()

    val currentStepIndex: Int
        get() = session?.currentStepIndex ?: 0

    val activeTimersCount: Int
        get() = timers.count {
            val st = it.parsedStatus()
            st == CookingTimerStatus.RUNNING || st == CookingTimerStatus.PAUSED
        }
}

class CookModeViewModel(
    private val repository: CookingSessionRepository,
    private val aiProvider: AiProvider = FirebaseGeminiAiProvider(),
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    private val _uiState = MutableStateFlow(CookModeUiState())
    val uiState: StateFlow<CookModeUiState> = _uiState.asStateFlow()

    private val deviceId: String = "android_${Build.MODEL.orEmpty().replace(" ", "_")}_${UUID.randomUUID().toString().take(6)}".take(64)
    private var timerTickerJob: Job? = null
    private var lastBoundScope: String = ""

    /** Callback set by the UI to speak TTS responses aloud when available. */
    var onSpeakAloud: ((String) -> Unit)? = null

    /** Callback set by the UI to dispatch Android system chime/notification when a timer completes. */
    var onTimerCompletedSignal: ((CookingTimer, String, Boolean) -> Unit)? = null

    // =========================================================================
    // 1. WORKSPACE BINDING & INTERRUPTED SESSION RECOVERY
    // =========================================================================

    fun bindContext(
        family: FamilyWorkspace?,
        userId: String,
        chefName: String,
        dietaryPreferences: List<String> = emptyList(),
    ) {
        val famId = family?.id.orEmpty()
        val scope = "$userId|$famId"
        _uiState.update {
            it.copy(
                familyId = famId,
                userId = userId,
                chefName = chefName.ifBlank { "Family Chef" },
                dietaryPreferences = dietaryPreferences,
            )
        }
        if (famId.isBlank() || userId.isBlank()) {
            _uiState.update { it.copy(resumableSnapshot = null, cookingHistory = emptyList()) }
            lastBoundScope = ""
            return
        }
        if (scope == lastBoundScope) return
        lastBoundScope = scope

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingHistory = true) }
            val resumable = repository.loadResumableSession(userId, famId)
            val history = repository.loadCookingHistory(famId, userId)
            _uiState.update {
                it.copy(
                    resumableSnapshot = resumable,
                    cookingHistory = history,
                    isLoadingHistory = false,
                )
            }
        }
    }

    fun refreshHistory() {
        val state = _uiState.value
        if (state.familyId.isBlank() || state.userId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingHistory = true) }
            val history = repository.loadCookingHistory(state.familyId, state.userId)
            val resumable = repository.loadResumableSession(state.userId, state.familyId)
            _uiState.update {
                it.copy(
                    cookingHistory = history,
                    resumableSnapshot = resumable,
                    isLoadingHistory = false,
                )
            }
        }
    }

    // =========================================================================
    // 2. COOK MODE ENTRY & RESUME FLOW
    // =========================================================================

    fun openEntryOverview(
        recipe: Recipe,
        media: List<RecipeMedia>,
        initialServings: Double = recipe.servings,
    ) {
        if (recipe.parsedStatus() != RecipeStatus.PUBLISHED) {
            _uiState.update {
                it.copy(errorMessage = "Publish this recipe first to start Interactive Cook Mode.")
            }
            return
        }
        val safeServings = if (initialServings > 0.0) initialServings else recipe.servings.coerceAtLeast(1.0)
        _uiState.update {
            it.copy(
                isOpen = true,
                stage = CookModeStage.ENTRY_OVERVIEW,
                recipe = recipe,
                recipeMedia = media,
                session = null,
                adjustedServings = safeServings,
                ingredientOverrides = emptyMap(),
                preparedIngredientIds = emptySet(),
                unavailableIngredientIds = emptySet(),
                timers = emptyList(),
                timerHistory = emptyList(),
                completedTimerAlerts = emptyList(),
                sessionNotes = emptyList(),
                assistantMessages = emptyList(),
                showExitConfirmation = false,
                statusBanner = null,
                errorMessage = null,
            )
        }
    }

    fun adjustServings(newServings: Double) {
        val clamped = newServings.coerceIn(0.5, 50.0)
        val state = _uiState.value
        val activeSession = state.session
        if (activeSession == null) {
            _uiState.update { it.copy(adjustedServings = clamped) }
            return
        }
        val updatedSession = activeSession.copy(
            adjustedServings = clamped,
            revision = activeSession.revision + 1,
        )
        _uiState.update {
            it.copy(
                adjustedServings = clamped,
                session = updatedSession,
                statusBanner = "Scaled for ${RecipeEngine.formatCulinaryQuantity(clamped)} servings (original recipe unchanged).",
            )
        }
        persistSessionUpdate(updatedSession)
    }

    fun beginIngredientPreparation() {
        startOrTransitionSession(
            targetStage = CookModeStage.INGREDIENT_PREP,
            targetStatus = CookingSessionStatus.PREPARING,
        )
    }

    fun startCookingNow() {
        startOrTransitionSession(
            targetStage = CookModeStage.ACTIVE_COOKING,
            targetStatus = CookingSessionStatus.COOKING,
        )
    }

    private fun startOrTransitionSession(
        targetStage: CookModeStage,
        targetStatus: CookingSessionStatus,
    ) {
        val state = _uiState.value
        val recipe = state.recipe ?: return
        val existing = state.session
        val now = nowProvider()

        if (existing == null) {
            val newSession = CookingSession(
                id = "csess_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                familyId = state.familyId.ifBlank { recipe.familyId },
                recipeId = recipe.id,
                recipeTitle = recipe.title,
                recipeVersion = recipe.currentVersion.coerceAtLeast(1),
                userId = state.userId.ifBlank { "guest_local" },
                chefName = state.chefName,
                status = targetStatus.wireValue,
                currentStepIndex = 0,
                completedStepIndices = emptyList(),
                skippedStepIndices = emptyList(),
                totalSteps = recipe.steps.size,
                baseServings = recipe.servings.coerceAtLeast(1.0),
                adjustedServings = state.adjustedServings.coerceAtLeast(0.5),
                startedAtEpochMs = now,
                pausedAtEpochMs = null,
                accumulatedPauseMs = 0L,
                completedAtEpochMs = null,
                preparedIngredientIds = state.preparedIngredientIds.toList(),
                unavailableIngredientIds = state.unavailableIngredientIds.toList(),
                ingredientOverridesJson = CookModeEngine.serializeIngredientOverrides(state.ingredientOverrides),
                notesSummary = "",
                revision = 1,
                deviceId = deviceId,
            )
            _uiState.update {
                it.copy(
                    isOpen = true,
                    stage = targetStage,
                    session = newSession,
                    tickEpochMs = now,
                    statusBanner = null,
                    errorMessage = null,
                )
            }
            ensureTimerTickerRunning()
            viewModelScope.launch {
                repository.saveLocalSnapshot(newSession.userId, newSession.familyId, newSession, emptyList(), targetStage)
                val cloudRes = repository.createSession(newSession)
                val history = repository.loadCookingHistory(newSession.familyId, newSession.userId)
                _uiState.update {
                    it.copy(
                        isOfflineSyncPending = cloudRes.isFailure,
                        cookingHistory = history,
                        resumableSnapshot = LocalCookingSnapshot(newSession, it.timers, targetStage, now),
                    )
                }
            }
        } else {
            val extraPause = if (existing.parsedStatus() == CookingSessionStatus.PAUSED && existing.pausedAtEpochMs != null) {
                (now - existing.pausedAtEpochMs).coerceAtLeast(0L)
            } else 0L
            val transitioned = existing.copy(
                status = targetStatus.wireValue,
                pausedAtEpochMs = null,
                accumulatedPauseMs = existing.accumulatedPauseMs + extraPause,
                revision = existing.revision + 1,
            )
            _uiState.update {
                it.copy(
                    stage = targetStage,
                    session = transitioned,
                    tickEpochMs = now,
                )
            }
            ensureTimerTickerRunning()
            persistSessionUpdate(transitioned)
        }
    }

    fun resumeInterruptedSession(recipe: Recipe, media: List<RecipeMedia>) {
        val snap = _uiState.value.resumableSnapshot ?: return
        val session = snap.session
        val now = nowProvider()
        val (evaluatedTimers, newlyDone) = CookModeEngine.evaluateCompletedTimers(snap.timers, now)
        val overrides = CookModeEngine.parseIngredientOverrides(session.ingredientOverridesJson)

        _uiState.update {
            it.copy(
                isOpen = true,
                stage = if (session.parsedStatus() == CookingSessionStatus.PREPARING) {
                    CookModeStage.INGREDIENT_PREP
                } else {
                    CookModeStage.ACTIVE_COOKING
                },
                recipe = recipe,
                recipeMedia = media,
                session = session,
                adjustedServings = session.adjustedServings,
                ingredientOverrides = overrides,
                preparedIngredientIds = session.preparedIngredientIds.toSet(),
                unavailableIngredientIds = session.unavailableIngredientIds.toSet(),
                timers = evaluatedTimers,
                completedTimerAlerts = newlyDone,
                tickEpochMs = now,
                statusBanner = "Resumed cooking '${recipe.title}' at Step ${session.currentStepIndex + 1}.",
                errorMessage = null,
            )
        }
        ensureTimerTickerRunning()
        viewModelScope.launch {
            val notes = repository.loadNotesForSession(session.familyId, session.id)
            _uiState.update { it.copy(sessionNotes = notes) }
            newlyDone.forEach { done ->
                repository.upsertTimer(done, isNew = false)
                onTimerCompletedSignal?.invoke(done, recipe.title, done.soundEnabled && _uiState.value.soundAlertsEnabled)
            }
        }
    }

    fun dismissResumableBanner() {
        val state = _uiState.value
        val snap = state.resumableSnapshot ?: return
        val abandoned = snap.session.copy(
            status = CookingSessionStatus.ABANDONED.wireValue,
            completedAtEpochMs = nowProvider(),
            revision = snap.session.revision + 1,
        )
        _uiState.update { it.copy(resumableSnapshot = null) }
        viewModelScope.launch {
            repository.clearLocalSnapshot(abandoned.userId, abandoned.familyId)
            repository.updateSession(abandoned)
            val history = repository.loadCookingHistory(abandoned.familyId, abandoned.userId)
            _uiState.update { it.copy(cookingHistory = history) }
        }
    }

    // =========================================================================
    // 3. INGREDIENT PREPARATION MODE (SESSION-ONLY — NEVER MUTATES RECIPE)
    // =========================================================================

    fun toggleIngredientPrepared(ingredientKey: String) {
        val state = _uiState.value
        val nextPrepared = state.preparedIngredientIds.toMutableSet().apply {
            if (!add(ingredientKey)) remove(ingredientKey)
        }
        val nextUnavailable = state.unavailableIngredientIds - ingredientKey
        applyPrepState(nextPrepared, nextUnavailable, state.ingredientOverrides)
    }

    fun toggleIngredientUnavailable(ingredientKey: String) {
        val state = _uiState.value
        val nextUnavailable = state.unavailableIngredientIds.toMutableSet().apply {
            if (!add(ingredientKey)) remove(ingredientKey)
        }
        val nextPrepared = state.preparedIngredientIds - ingredientKey
        applyPrepState(nextPrepared, nextUnavailable, state.ingredientOverrides)
    }

    fun setSessionIngredientOverride(ingredientKey: String, quantity: Double?, unit: String) {
        val state = _uiState.value
        val nextOverrides = state.ingredientOverrides.toMutableMap()
        if (quantity == null && unit.isBlank()) {
            nextOverrides.remove(ingredientKey)
        } else {
            nextOverrides[ingredientKey] = IngredientSessionOverride(
                ingredientId = ingredientKey,
                quantity = quantity,
                unit = unit.trim(),
            )
        }
        applyPrepState(state.preparedIngredientIds, state.unavailableIngredientIds, nextOverrides)
        _uiState.update {
            it.copy(statusBanner = "Updated session-only amount. Original family recipe is unchanged.")
        }
    }

    fun clearSessionIngredientOverride(ingredientKey: String) {
        val state = _uiState.value
        val nextOverrides = state.ingredientOverrides - ingredientKey
        applyPrepState(state.preparedIngredientIds, state.unavailableIngredientIds, nextOverrides)
    }

    private fun applyPrepState(
        prepared: Set<String>,
        unavailable: Set<String>,
        overrides: Map<String, IngredientSessionOverride>,
    ) {
        val session = _uiState.value.session
        val updatedSession = session?.copy(
            preparedIngredientIds = prepared.toList(),
            unavailableIngredientIds = unavailable.toList(),
            ingredientOverridesJson = CookModeEngine.serializeIngredientOverrides(overrides),
            revision = session.revision + 1,
        )
        _uiState.update {
            it.copy(
                preparedIngredientIds = prepared,
                unavailableIngredientIds = unavailable,
                ingredientOverrides = overrides,
                session = updatedSession,
            )
        }
        if (updatedSession != null) {
            persistSessionUpdate(updatedSession)
        }
    }

    // =========================================================================
    // 4. STEP NAVIGATION, PAUSE, RESUME & COMPLETION
    // =========================================================================

    fun nextStep() {
        val state = _uiState.value
        val recipe = state.recipe ?: return
        val session = state.session ?: return
        val steps = recipe.steps.sortedBy { it.stepNumber }
        if (steps.isEmpty()) {
            completeCookingSession()
            return
        }
        val cur = session.currentStepIndex.coerceIn(0, steps.lastIndex)
        val nextCompleted = (session.completedStepIndices + cur).distinct().sorted()
        val nextSkipped = session.skippedStepIndices.filterNot { it == cur }

        if (cur >= steps.lastIndex) {
            val doneSession = session.copy(
                completedStepIndices = nextCompleted,
                skippedStepIndices = nextSkipped,
                revision = session.revision + 1,
            )
            _uiState.update { it.copy(session = doneSession) }
            completeCookingSession()
        } else {
            val nextIdx = cur + 1
            val updated = session.copy(
                currentStepIndex = nextIdx,
                completedStepIndices = nextCompleted,
                skippedStepIndices = nextSkipped,
                status = CookingSessionStatus.COOKING.wireValue,
                revision = session.revision + 1,
            )
            _uiState.update { it.copy(session = updated, stage = CookModeStage.ACTIVE_COOKING) }
            persistSessionUpdate(updated)
        }
    }

    fun previousStep() {
        val state = _uiState.value
        val session = state.session ?: return
        val nextIdx = (session.currentStepIndex - 1).coerceAtLeast(0)
        if (nextIdx == session.currentStepIndex) return
        val updated = session.copy(
            currentStepIndex = nextIdx,
            status = CookingSessionStatus.COOKING.wireValue,
            revision = session.revision + 1,
        )
        _uiState.update { it.copy(session = updated) }
        persistSessionUpdate(updated)
    }

    fun skipCurrentStep() {
        val state = _uiState.value
        val recipe = state.recipe ?: return
        val session = state.session ?: return
        val steps = recipe.steps.sortedBy { it.stepNumber }
        if (steps.isEmpty()) return
        val cur = session.currentStepIndex.coerceIn(0, steps.lastIndex)
        val nextSkipped = (session.skippedStepIndices + cur).distinct().sorted()
        val nextIdx = (cur + 1).coerceAtMost(steps.lastIndex)
        val updated = session.copy(
            currentStepIndex = nextIdx,
            skippedStepIndices = nextSkipped,
            revision = session.revision + 1,
        )
        _uiState.update { it.copy(session = updated, statusBanner = "Skipped Step ${cur + 1}.") }
        persistSessionUpdate(updated)
    }

    fun jumpToStep(index: Int) {
        val state = _uiState.value
        val recipe = state.recipe ?: return
        val session = state.session ?: return
        val maxIdx = (recipe.steps.size - 1).coerceAtLeast(0)
        val safeIdx = index.coerceIn(0, maxIdx)
        val updated = session.copy(
            currentStepIndex = safeIdx,
            status = CookingSessionStatus.COOKING.wireValue,
            revision = session.revision + 1,
        )
        _uiState.update { it.copy(session = updated, stage = CookModeStage.ACTIVE_COOKING) }
        persistSessionUpdate(updated)
    }

    fun togglePauseCooking() {
        val session = _uiState.value.session ?: return
        val now = nowProvider()
        val updated = if (session.parsedStatus() == CookingSessionStatus.PAUSED) {
            val pausedDelta = session.pausedAtEpochMs?.let { (now - it).coerceAtLeast(0L) } ?: 0L
            session.copy(
                status = CookingSessionStatus.COOKING.wireValue,
                pausedAtEpochMs = null,
                accumulatedPauseMs = session.accumulatedPauseMs + pausedDelta,
                revision = session.revision + 1,
            )
        } else {
            session.copy(
                status = CookingSessionStatus.PAUSED.wireValue,
                pausedAtEpochMs = now,
                revision = session.revision + 1,
            )
        }
        _uiState.update {
            it.copy(
                session = updated,
                statusBanner = if (updated.parsedStatus() == CookingSessionStatus.PAUSED) {
                    "Cooking paused. Progress saved so you can resume anytime."
                } else {
                    "Cooking resumed."
                },
            )
        }
        persistSessionUpdate(updated)
    }

    fun repeatCurrentStepInstruction(): String {
        val state = _uiState.value
        val steps = state.recipe?.steps?.sortedBy { it.stepNumber }.orEmpty()
        val step = steps.getOrNull(state.currentStepIndex)
        val spoken = if (step != null) {
            "Step ${step.stepNumber} of ${steps.size}: ${step.instruction}"
        } else {
            "This recipe has no step instructions yet."
        }
        _uiState.update { it.copy(lastSpokenMessage = spoken, statusBanner = "Reading Step ${step?.stepNumber ?: 1} aloud") }
        onSpeakAloud?.invoke(spoken)
        return spoken
    }

    fun completeCookingSession(notesSummary: String = "") {
        val state = _uiState.value
        val session = state.session ?: return
        val now = nowProvider()
        val steps = state.recipe?.steps.orEmpty()
        val allDone = if (steps.isNotEmpty()) {
            (session.completedStepIndices + session.currentStepIndex.coerceIn(0, steps.lastIndex)).distinct().sorted()
        } else {
            session.completedStepIndices
        }
        val completed = session.copy(
            status = CookingSessionStatus.COMPLETED.wireValue,
            completedStepIndices = allDone,
            completedAtEpochMs = now,
            pausedAtEpochMs = null,
            notesSummary = notesSummary.ifBlank { session.notesSummary },
            revision = session.revision + 1,
        )
        stopTimerTicker()
        _uiState.update {
            it.copy(
                stage = CookModeStage.COMPLETED,
                session = completed,
                resumableSnapshot = null,
                showExitConfirmation = false,
                statusBanner = "Dish completed and saved to Cooking History!",
            )
        }
        viewModelScope.launch {
            repository.clearLocalSnapshot(completed.userId, completed.familyId)
            repository.updateSession(completed)
            val history = repository.loadCookingHistory(completed.familyId, completed.userId)
            _uiState.update { it.copy(cookingHistory = history) }
        }
    }

    fun requestExitCookMode() {
        val state = _uiState.value
        if (state.stage == CookModeStage.ENTRY_OVERVIEW || state.stage == CookModeStage.COMPLETED || state.session == null) {
            closeCookModeWithoutAbandoning()
        } else {
            _uiState.update { it.copy(showExitConfirmation = true) }
        }
    }

    fun dismissExitConfirmation() {
        _uiState.update { it.copy(showExitConfirmation = false) }
    }

    /**
     * Leaves Cook Mode while preserving the active/paused session so the user can resume cleanly.
     */
    fun pauseAndExitCookMode() {
        val state = _uiState.value
        val session = state.session
        val now = nowProvider()
        stopTimerTicker()
        if (session != null && session.parsedStatus().isActive()) {
            val paused = if (session.parsedStatus() != CookingSessionStatus.PAUSED) {
                session.copy(
                    status = CookingSessionStatus.PAUSED.wireValue,
                    pausedAtEpochMs = now,
                    revision = session.revision + 1,
                )
            } else session
            val snap = LocalCookingSnapshot(paused, state.timers, state.stage, now)
            _uiState.update {
                it.copy(
                    isOpen = false,
                    showExitConfirmation = false,
                    session = paused,
                    resumableSnapshot = snap,
                )
            }
            viewModelScope.launch {
                repository.saveLocalSnapshot(paused.userId, paused.familyId, paused, state.timers, state.stage)
                repository.updateSession(paused)
                val history = repository.loadCookingHistory(paused.familyId, paused.userId)
                _uiState.update { it.copy(cookingHistory = history) }
            }
        } else {
            closeCookModeWithoutAbandoning()
        }
    }

    fun abandonAndExitCookMode() {
        val state = _uiState.value
        val session = state.session
        stopTimerTicker()
        _uiState.update {
            it.copy(
                isOpen = false,
                showExitConfirmation = false,
                resumableSnapshot = null,
            )
        }
        if (session != null && session.parsedStatus().isActive()) {
            val abandoned = session.copy(
                status = CookingSessionStatus.ABANDONED.wireValue,
                completedAtEpochMs = nowProvider(),
                revision = session.revision + 1,
            )
            viewModelScope.launch {
                repository.clearLocalSnapshot(abandoned.userId, abandoned.familyId)
                repository.updateSession(abandoned)
                val history = repository.loadCookingHistory(abandoned.familyId, abandoned.userId)
                _uiState.update { it.copy(cookingHistory = history) }
            }
        }
    }

    fun closeCookModeWithoutAbandoning() {
        stopTimerTicker()
        _uiState.update { it.copy(isOpen = false, showExitConfirmation = false) }
    }

    // =========================================================================
    // 5. MULTIPLE TIMESTAMP-ACCURATE TIMERS
    // =========================================================================

    fun addAndStartTimer(
        label: String,
        durationSeconds: Int,
        stepNumber: Int? = null,
    ): CookingTimer? {
        val state = _uiState.value
        val session = state.session ?: return null
        val now = nowProvider()
        val timer = CookModeEngine.createTimer(
            familyId = session.familyId,
            sessionId = session.id,
            userId = session.userId,
            label = label,
            durationSeconds = durationSeconds,
            stepNumber = stepNumber,
            soundEnabled = state.soundAlertsEnabled,
            startImmediately = true,
            nowMs = now,
        )
        val nextTimers = state.timers + timer
        val historyEntry = SessionTimerHistoryItem(
            timerId = timer.id,
            label = timer.label,
            durationSeconds = timer.durationSeconds,
            event = "started",
            occurredAtEpochMs = now,
        )
        _uiState.update {
            it.copy(
                timers = nextTimers,
                timerHistory = listOf(historyEntry) + it.timerHistory,
                tickEpochMs = now,
                statusBanner = "Started timer '${timer.label}' (${CookModeEngine.formatDurationMmSs(timer.durationSeconds)}).",
            )
        }
        ensureTimerTickerRunning()
        persistTimerChange(timer, isNew = true)
        return timer
    }

    fun pauseTimer(timerId: String) {
        val now = nowProvider()
        mutateTimer(timerId, eventName = "paused") { CookModeEngine.pauseTimer(it, now) }
    }

    fun resumeTimer(timerId: String) {
        val now = nowProvider()
        mutateTimer(timerId, eventName = "resumed") { CookModeEngine.resumeTimer(it, now) }
        ensureTimerTickerRunning()
    }

    fun resetTimer(timerId: String, autoStart: Boolean = false) {
        val now = nowProvider()
        mutateTimer(timerId, eventName = "reset") { CookModeEngine.resetTimer(it, autoStart, now) }
        if (autoStart) ensureTimerTickerRunning()
    }

    fun cancelTimer(timerId: String) {
        mutateTimer(timerId, eventName = "cancelled") { CookModeEngine.cancelTimer(it) }
    }

    fun dismissCompletedTimerAlert(timerId: String) {
        _uiState.update { state ->
            state.copy(completedTimerAlerts = state.completedTimerAlerts.filterNot { it.id == timerId })
        }
    }

    fun setSoundAlertsEnabled(enabled: Boolean) {
        _uiState.update { it.copy(soundAlertsEnabled = enabled) }
    }

    fun setNotificationPermissionGranted(granted: Boolean) {
        _uiState.update { it.copy(notificationPermissionGranted = granted) }
    }

    private fun mutateTimer(timerId: String, eventName: String, transform: (CookingTimer) -> CookingTimer) {
        val state = _uiState.value
        val target = state.timers.firstOrNull { it.id == timerId } ?: return
        val updated = transform(target)
        val now = nowProvider()
        val nextTimers = state.timers.map { if (it.id == timerId) updated else it }
        val entry = SessionTimerHistoryItem(
            timerId = updated.id,
            label = updated.label,
            durationSeconds = updated.durationSeconds,
            event = eventName,
            occurredAtEpochMs = now,
        )
        _uiState.update {
            it.copy(
                timers = nextTimers,
                timerHistory = listOf(entry) + it.timerHistory,
                tickEpochMs = now,
            )
        }
        persistTimerChange(updated, isNew = false)
    }

    fun syncTimersWithClock(nowMs: Long = nowProvider()) {
        val state = _uiState.value
        if (state.timers.isEmpty()) {
            _uiState.update { it.copy(tickEpochMs = nowMs) }
            return
        }
        val (updatedTimers, newlyCompleted) = CookModeEngine.evaluateCompletedTimers(state.timers, nowMs)
        if (newlyCompleted.isNotEmpty()) {
            val newHistory = newlyCompleted.map { done ->
                SessionTimerHistoryItem(
                    timerId = done.id,
                    label = done.label,
                    durationSeconds = done.durationSeconds,
                    event = "completed",
                    occurredAtEpochMs = nowMs,
                )
            }
            _uiState.update {
                it.copy(
                    timers = updatedTimers,
                    timerHistory = newHistory + it.timerHistory,
                    completedTimerAlerts = (it.completedTimerAlerts + newlyCompleted).distinctBy { t -> t.id },
                    tickEpochMs = nowMs,
                )
            }
            val title = state.recipe?.title ?: "your recipe"
            newlyCompleted.forEach { done ->
                persistTimerChange(done, isNew = false)
                onTimerCompletedSignal?.invoke(done, title, done.soundEnabled && state.soundAlertsEnabled)
            }
        } else {
            _uiState.update { it.copy(tickEpochMs = nowMs) }
        }
    }

    private fun ensureTimerTickerRunning() {
        if (timerTickerJob?.isActive == true) return
        timerTickerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                syncTimersWithClock()
            }
        }
    }

    private fun stopTimerTicker() {
        timerTickerJob?.cancel()
        timerTickerJob = null
    }

    // =========================================================================
    // 6. SESSION NOTES (APPEND-ONLY)
    // =========================================================================

    fun addSessionNote(noteText: String, stepNumber: Int? = null) {
        val clean = noteText.trim()
        val state = _uiState.value
        val session = state.session ?: return
        if (clean.isBlank()) return
        val note = CookingSessionNote(
            id = "cnote_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            familyId = session.familyId,
            sessionId = session.id,
            recipeId = session.recipeId,
            userId = session.userId,
            authorName = state.chefName,
            stepNumber = stepNumber,
            noteText = clean.take(1500),
        )
        val updatedSession = session.copy(
            notesSummary = if (session.notesSummary.isBlank()) clean.take(300) else "${session.notesSummary}\n• ${clean.take(300)}".take(2000),
            revision = session.revision + 1,
        )
        _uiState.update {
            it.copy(
                sessionNotes = listOf(note) + it.sessionNotes,
                session = updatedSession,
                statusBanner = "Cooking note saved to this session.",
            )
        }
        viewModelScope.launch {
            repository.addSessionNote(note)
            repository.updateSession(updatedSession)
        }
    }

    // =========================================================================
    // 7. SCREEN AWAKE & VOICE CONTROL (ALL 9 COMMANDS + GRACEFUL FALLBACKS)
    // =========================================================================

    fun toggleScreenAwake() {
        _uiState.update { it.copy(screenAwakeEnabled = !it.screenAwakeEnabled) }
    }

    fun updateWakeLockStatus(status: WakeLockStatus) {
        _uiState.update { it.copy(wakeLockStatus = status) }
    }

    fun setVoiceListening(listening: Boolean) {
        _uiState.update { it.copy(isVoiceListening = listening) }
    }

    fun setVoiceLanguage(tag: String) {
        _uiState.update { it.copy(voiceLanguageTag = tag) }
    }

    fun setMicPermissionDenied(denied: Boolean) {
        _uiState.update {
            it.copy(
                micPermissionDenied = denied,
                voiceStatusMessage = if (denied) {
                    "Microphone permission denied — use the one-tap command buttons or text input below."
                } else null,
            )
        }
    }

    fun reportVoiceError(message: String) {
        _uiState.update {
            it.copy(
                isVoiceListening = false,
                voiceStatusMessage = message,
            )
        }
    }

    fun handleVoiceTranscript(transcript: String): CookVoiceCommand {
        val command = CookModeEngine.parseVoiceCommand(transcript)
        executeVoiceCommand(command)
        return command
    }

    fun executeVoiceCommand(command: CookVoiceCommand) {
        val state = _uiState.value
        val now = nowProvider()
        when (command) {
            CookVoiceCommand.NextStep -> {
                nextStep()
                val msg = repeatCurrentStepInstruction()
                _uiState.update { it.copy(voiceStatusMessage = "Voice: Next step -> $msg") }
            }
            CookVoiceCommand.PreviousStep -> {
                previousStep()
                val msg = repeatCurrentStepInstruction()
                _uiState.update { it.copy(voiceStatusMessage = "Voice: Previous step -> $msg") }
            }
            CookVoiceCommand.RepeatStep -> {
                val msg = repeatCurrentStepInstruction()
                _uiState.update { it.copy(voiceStatusMessage = "Voice: $msg") }
            }
            is CookVoiceCommand.StartTimer -> {
                val steps = state.recipe?.steps?.sortedBy { it.stepNumber }.orEmpty()
                val currentStep = steps.getOrNull(state.currentStepIndex)
                val durationSec = command.durationSeconds
                    ?: ((currentStep?.durationMinutes ?: 5) * 60)
                val label = command.label
                    ?: if (currentStep != null) "Step ${currentStep.stepNumber}" else "Voice Timer"
                val created = addAndStartTimer(label = label, durationSeconds = durationSec, stepNumber = currentStep?.stepNumber)
                val spoken = if (created != null) {
                    "Started ${created.label} timer for ${CookModeEngine.formatDurationMmSs(created.durationSeconds)}."
                } else {
                    "Start a cooking session first to run a timer."
                }
                _uiState.update { it.copy(voiceStatusMessage = spoken, lastSpokenMessage = spoken) }
                onSpeakAloud?.invoke(spoken)
            }
            CookVoiceCommand.PauseTimer -> {
                val running = state.timers.firstOrNull { it.parsedStatus() == CookingTimerStatus.RUNNING }
                val spoken = if (running != null) {
                    pauseTimer(running.id)
                    "Paused timer ${running.label}."
                } else {
                    "No running timer to pause."
                }
                _uiState.update { it.copy(voiceStatusMessage = spoken, lastSpokenMessage = spoken) }
                onSpeakAloud?.invoke(spoken)
            }
            CookVoiceCommand.ResumeTimer -> {
                val paused = state.timers.firstOrNull { it.parsedStatus() == CookingTimerStatus.PAUSED }
                val spoken = if (paused != null) {
                    resumeTimer(paused.id)
                    "Resumed timer ${paused.label}."
                } else {
                    "No paused timer to resume."
                }
                _uiState.update { it.copy(voiceStatusMessage = spoken, lastSpokenMessage = spoken) }
                onSpeakAloud?.invoke(spoken)
            }
            CookVoiceCommand.ReadIngredients -> {
                val list = state.scaledIngredients
                val spoken = if (list.isEmpty()) {
                    "No ingredients listed for this recipe."
                } else {
                    val summary = list.take(10).joinToString(", ") {
                        "${it.adjustedQuantityText} ${it.ingredient.name}".trim()
                    }
                    "Ingredients for ${RecipeEngine.formatCulinaryQuantity(state.adjustedServings)} servings: $summary."
                }
                _uiState.update { it.copy(voiceStatusMessage = spoken, lastSpokenMessage = spoken) }
                onSpeakAloud?.invoke(spoken)
            }
            CookVoiceCommand.TimeRemaining -> {
                val running = state.timers.filter { it.parsedStatus() == CookingTimerStatus.RUNNING }
                val spoken = if (running.isEmpty()) {
                    "You have no active running timers right now."
                } else {
                    running.joinToString(". ") { t ->
                        val rem = CookModeEngine.computeRemainingSeconds(t, now)
                        "${t.label} has ${CookModeEngine.formatDurationMmSs(rem)} remaining"
                    }
                }
                _uiState.update { it.copy(voiceStatusMessage = spoken, lastSpokenMessage = spoken) }
                onSpeakAloud?.invoke(spoken)
            }
            CookVoiceCommand.ExitCookMode -> {
                requestExitCookMode()
                val spoken = "Confirm if you want to pause or exit Cook Mode."
                _uiState.update { it.copy(voiceStatusMessage = spoken, lastSpokenMessage = spoken) }
                onSpeakAloud?.invoke(spoken)
            }
            is CookVoiceCommand.AskAssistant -> {
                askCookingAssistant(command.question)
            }
        }
    }

    // =========================================================================
    // 8. LIVE AI COOKING ASSISTANT (CONCISE, STEP-AWARE, NON-MUTATING)
    // =========================================================================

    fun askCookingAssistant(question: String) {
        val cleanQuestion = question.trim()
        val state = _uiState.value
        val recipe = state.recipe ?: return
        if (cleanQuestion.isBlank()) return

        val stepNum = state.currentStepIndex + 1
        val userMsg = CookAssistantMessage(
            id = "cmsg_${UUID.randomUUID().toString().take(12)}",
            role = "user",
            content = cleanQuestion,
            stepNumber = stepNum,
            timestampEpochMs = nowProvider(),
        )
        _uiState.update {
            it.copy(
                assistantMessages = it.assistantMessages + userMsg,
                isAssistantLoading = true,
                errorMessage = null,
            )
        }

        val activeTimersSummary = state.timers
            .filter { it.parsedStatus() == CookingTimerStatus.RUNNING || it.parsedStatus() == CookingTimerStatus.PAUSED }
            .joinToString("; ") { t ->
                "${t.label}: ${CookModeEngine.formatDurationMmSs(CookModeEngine.computeRemainingSeconds(t, nowProvider()))} (${t.status})"
            }

        val contextBlock = CookModeEngine.buildCookAssistantContextBlock(
            recipe = recipe,
            currentStepIndex = state.currentStepIndex,
            scaledIngredients = state.scaledIngredients,
            adjustedServings = state.adjustedServings,
            dietaryPreferences = state.dietaryPreferences,
            activeTimersSummary = activeTimersSummary,
        )
        val recentTurns = _uiState.value.assistantMessages.takeLast(8).map { msg ->
            AiMessageRecord(
                id = msg.id,
                familyId = state.familyId,
                conversationId = state.session?.id.orEmpty(),
                userId = state.userId,
                role = msg.role,
                content = msg.content,
            )
        }

        viewModelScope.launch {
            try {
                val response = aiProvider.generateStructuredTurn(
                    AiProviderRequest(
                        systemPrompt = CookModeEngine.buildCookAssistantSystemPrompt(),
                        contextBlock = contextBlock,
                        recentMessages = recentTurns,
                        userPrompt = cleanQuestion,
                        requestType = "cooking_help",
                    )
                )
                val replyText = response.structured.assistantMessage
                val assistantMsg = CookAssistantMessage(
                    id = "cmsg_${UUID.randomUUID().toString().take(12)}",
                    role = "assistant",
                    content = replyText,
                    stepNumber = stepNum,
                    timestampEpochMs = nowProvider(),
                    isOfflineFallback = false,
                )
                _uiState.update {
                    it.copy(
                        assistantMessages = it.assistantMessages + assistantMsg,
                        isAssistantLoading = false,
                        lastSpokenMessage = replyText,
                    )
                }
            } catch (e: Exception) {
                val currentStep = recipe.steps.sortedBy { it.stepNumber }.getOrNull(state.currentStepIndex)
                val fallback = CookModeEngine.buildOfflineCookFallback(cleanQuestion, currentStep)
                val fallbackMsg = CookAssistantMessage(
                    id = "cmsg_${UUID.randomUUID().toString().take(12)}",
                    role = "assistant",
                    content = fallback,
                    stepNumber = stepNum,
                    timestampEpochMs = nowProvider(),
                    isOfflineFallback = true,
                )
                _uiState.update {
                    it.copy(
                        assistantMessages = it.assistantMessages + fallbackMsg,
                        isAssistantLoading = false,
                        statusBanner = "AI Cooking Assistant is offline; continuing Cook Mode locally.",
                    )
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusBanner = null, errorMessage = null, voiceStatusMessage = null) }
    }

    // =========================================================================
    // PERSISTENCE HELPERS
    // =========================================================================

    private fun persistSessionUpdate(updated: CookingSession) {
        val state = _uiState.value
        val snap = LocalCookingSnapshot(updated, state.timers, state.stage, nowProvider())
        _uiState.update { it.copy(resumableSnapshot = if (updated.parsedStatus().isActive()) snap else null) }
        viewModelScope.launch {
            if (updated.parsedStatus().isActive()) {
                repository.saveLocalSnapshot(updated.userId, updated.familyId, updated, state.timers, state.stage)
            } else {
                repository.clearLocalSnapshot(updated.userId, updated.familyId)
            }
            val cloudRes = repository.updateSession(updated)
            _uiState.update { it.copy(isOfflineSyncPending = cloudRes.isFailure) }
        }
    }

    private fun persistTimerChange(timer: CookingTimer, isNew: Boolean) {
        val state = _uiState.value
        val session = state.session ?: return
        viewModelScope.launch {
            if (session.parsedStatus().isActive()) {
                repository.saveLocalSnapshot(session.userId, session.familyId, session, state.timers, state.stage)
            }
            val cloudRes = repository.upsertTimer(timer, isNew = isNew)
            _uiState.update { it.copy(isOfflineSyncPending = cloudRes.isFailure) }
        }
    }

    override fun onCleared() {
        stopTimerTicker()
        super.onCleared()
    }
}

class CookModeViewModelFactory(
    private val repository: CookingSessionRepository,
    private val aiProvider: AiProvider = FirebaseGeminiAiProvider(),
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CookModeViewModel::class.java)) {
            return CookModeViewModel(repository = repository, aiProvider = aiProvider) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
