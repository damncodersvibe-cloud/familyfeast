package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BedtimeOff
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CookModeEngine
import com.example.data.model.CookingSessionStatus
import com.example.data.model.CookingTimer
import com.example.data.model.CookingTimerStatus
import com.example.data.model.WakeLockStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PastelPopCard
import com.example.ui.components.StatusToastBanner
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.theme.InkTextLight
import com.example.ui.viewmodel.CookModeUiState

/**
 * Full-Screen Distraction-Free Phase 6 Cook Mode Runner.
 * Designed for wet-hands mobile usability:
 * - Large, crisp step typography & generous 56dp+ primary touch targets
 * - Step progress bar + step jumper pills (completed / skipped / current)
 * - Step duration quick-start timer button + live running multi-timer dock
 * - Screen Awake indicator + toggle, Pause Cooking, Repeat Instruction (TTS), Skip Step
 * - Instant overlay access: Ingredients & Live Scaler, Multi-Timers, Hands-Free Voice, AI Chef, Session Note
 */
@Composable
fun CookModeActiveScreen(
    uiState: CookModeUiState,
    onRequestExit: () -> Unit,
    onPreviousStep: () -> Unit,
    onNextStep: () -> Unit,
    onSkipStep: () -> Unit,
    onJumpToStep: (Int) -> Unit,
    onRepeatInstruction: () -> Unit,
    onTogglePauseCooking: () -> Unit,
    onToggleScreenAwake: () -> Unit,
    onStartStepTimer: (label: String, durationSeconds: Int, stepNumber: Int) -> Unit,
    onPauseTimer: (String) -> Unit,
    onResumeTimer: (String) -> Unit,
    onDismissCompletedAlert: (String) -> Unit,
    onOpenIngredientsOverlay: () -> Unit,
    onOpenTimersPanel: () -> Unit,
    onOpenVoicePanel: () -> Unit,
    onOpenAiAssistantPanel: () -> Unit,
    onOpenAddNoteDialog: () -> Unit,
    onClearMessages: () -> Unit,
) {
    BackHandler { onRequestExit() }

    val recipe = uiState.recipe ?: return
    val session = uiState.session
    val extended = FamilyFeastThemeTokens.extended
    val sortedSteps = remember(recipe.steps) { recipe.steps.sortedBy { it.stepNumber } }
    val mediaById = remember(uiState.recipeMedia) { uiState.recipeMedia.associateBy { it.id } }
    val heroDataUri = remember(recipe.coverImageData, uiState.recipeMedia) {
        recipe.coverImageData.ifBlank {
            uiState.recipeMedia.firstOrNull { it.mediaRole == "main" }?.dataUri
                ?: uiState.recipeMedia.firstOrNull()?.dataUri.orEmpty()
        }
    }

    val currentIndex = uiState.currentStepIndex.coerceIn(0, (sortedSteps.size - 1).coerceAtLeast(0))
    val currentStep = sortedSteps.getOrNull(currentIndex)
    val isPaused = session?.parsedStatus() == CookingSessionStatus.PAUSED
    val activeTimers = remember(uiState.timers) {
        uiState.timers.filter {
            val st = it.parsedStatus()
            st == CookingTimerStatus.RUNNING || st == CookingTimerStatus.PAUSED
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("cook_mode_active_screen"),
    ) {
        // 1. Top Control Strip
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                IconButton(
                    onClick = onRequestExit,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("cook_active_exit_button"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Exit Cook Mode")
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (isPaused) "COOK MODE • PAUSED" else "COOK MODE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isPaused) extended.honeyCard else extended.limeAccent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                    if (uiState.isOfflineSyncPending) {
                        Text(
                            text = "• Offline Saved",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // Screen Awake Status Chip & Toggle
            Surface(
                onClick = onToggleScreenAwake,
                shape = RoundedCornerShape(999.dp),
                color = if (uiState.wakeLockStatus == WakeLockStatus.ACTIVE) {
                    extended.limeAccent.copy(alpha = 0.2f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                border = BorderStroke(
                    1.dp,
                    if (uiState.wakeLockStatus == WakeLockStatus.ACTIVE) extended.limeAccent else MaterialTheme.colorScheme.outline,
                ),
                modifier = Modifier.testTag("cook_screen_awake_toggle"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = if (uiState.wakeLockStatus == WakeLockStatus.ACTIVE) {
                            Icons.Rounded.BedtimeOff
                        } else {
                            Icons.Rounded.ScreenLockPortrait
                        },
                        contentDescription = uiState.wakeLockStatus.label,
                        tint = if (uiState.wakeLockStatus == WakeLockStatus.ACTIVE) {
                            extended.limeAccent
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = when (uiState.wakeLockStatus) {
                            WakeLockStatus.ACTIVE -> "Awake"
                            WakeLockStatus.OFF -> "Sleep OK"
                            WakeLockStatus.PAUSED_BACKGROUND -> "Paused"
                            WakeLockStatus.UNAVAILABLE -> "No Lock"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        // Completed Timer Alert Banner(s)
        uiState.completedTimerAlerts.forEach { doneTimer ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = extended.honeyCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("cook_completed_timer_banner_${doneTimer.id}"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = InkTextLight)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Timer Finished: ${doneTimer.label}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = InkTextLight,
                        )
                        Text(
                            text = "Completed ${CookModeEngine.formatDurationMmSs(doneTimer.durationSeconds)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkTextLight.copy(alpha = 0.8f),
                        )
                    }
                    TextButton(onClick = { onDismissCompletedAlert(doneTimer.id) }) {
                        Text("Dismiss", color = InkTextLight, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        uiState.statusBanner?.let { banner ->
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                StatusToastBanner(message = banner, onDismiss = onClearMessages)
            }
        }

        // 2. Step Progress Indicator + Jump Strip
        if (sortedSteps.isNotEmpty()) {
            val completedCount = session?.completedStepIndices?.size ?: 0
            val progress = ((currentIndex + 1).toFloat() / sortedSteps.size.toFloat()).coerceIn(0f, 1f)
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Step ${currentIndex + 1} of ${sortedSteps.size}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("cook_active_step_counter"),
                    )
                    Text(
                        text = "$completedCount done • ${CookModeEngine.formatActiveElapsed(
                            session?.let { CookModeEngine.computeActiveElapsedMs(it, uiState.tickEpochMs) } ?: 0L
                        )}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    color = extended.limeAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp)),
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(sortedSteps) { idx, _ ->
                        val isCurrent = idx == currentIndex
                        val isDone = session?.completedStepIndices?.contains(idx) == true
                        val isSkipped = session?.skippedStepIndices?.contains(idx) == true
                        Surface(
                            onClick = { onJumpToStep(idx) },
                            shape = RoundedCornerShape(999.dp),
                            color = when {
                                isCurrent -> MaterialTheme.colorScheme.primary
                                isDone -> extended.limeAccent.copy(alpha = 0.24f)
                                isSkipped -> extended.honeyCard.copy(alpha = 0.25f)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier.testTag("cook_step_jump_${idx + 1}"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                if (isDone) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = if (isCurrent) MaterialTheme.colorScheme.onPrimary else extended.limeAccent,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCurrent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Live Running Multi-Timer Dock (Always visible when timers exist)
        if (activeTimers.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.testTag("cook_active_timers_dock"),
            ) {
                items(activeTimers, key = { it.id }) { timer ->
                    LiveTimerDockPill(
                        timer = timer,
                        nowMs = uiState.tickEpochMs,
                        onTogglePause = {
                            if (timer.parsedStatus() == CookingTimerStatus.RUNNING) {
                                onPauseTimer(timer.id)
                            } else {
                                onResumeTimer(timer.id)
                            }
                        },
                        onClickPanel = onOpenTimersPanel,
                    )
                }
            }
        }

        // 4. Main Step Instruction Card
        if (sortedSteps.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(18.dp),
            ) {
                EmptyStateCard(
                    emoji = "👨‍🍳",
                    title = "No Steps Found",
                    subtitle = "This recipe doesn't have numbered cooking steps yet. You can still use Ingredients, Timers, and AI Chef below.",
                )
            }
        } else {
            val step = currentStep!!
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Step Photo (if attached) or compact Recipe Photo on Step 1
                    val stepMedia = step.photoMediaId.takeIf { it.isNotBlank() }?.let { mediaById[it] }
                    val displayPhotoUri = stepMedia?.dataUri?.takeIf { it.isNotBlank() }
                        ?: if (currentIndex == 0) heroDataUri else ""
                    if (displayPhotoUri.isNotBlank()) {
                        item {
                            RecipePhotoBox(
                                dataUri = displayPhotoUri,
                                contentDescription = if (stepMedia != null) "Step ${step.stepNumber} photo" else recipe.title,
                                category = recipe.mealCategory,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .clip(RoundedCornerShape(18.dp)),
                            )
                        }
                    }

                    // Large Readable Step Instruction
                    item {
                        Text(
                            text = step.instruction,
                            style = MaterialTheme.typography.headlineSmall,
                            fontSize = 24.sp,
                            lineHeight = 33.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.testTag("cook_active_step_instruction"),
                        )
                    }

                    // Step Duration + One-Tap Start Step Timer
                    val durationMins = step.durationMinutes
                    if (durationMins != null && durationMins > 0) {
                        item {
                            PastelPopCard(containerColor = extended.lavenderCard) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "STEP DURATION",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkTextLight.copy(alpha = 0.72f),
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "$durationMins minute${if (durationMins == 1) "" else "s"}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = InkTextLight,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            onStartStepTimer(
                                                "Step ${step.stepNumber}",
                                                durationMins * 60,
                                                step.stepNumber,
                                            )
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = InkTextLight,
                                            contentColor = extended.lavenderCard,
                                        ),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("cook_start_step_timer_button"),
                                    ) {
                                        Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Start Timer", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }

                    // Chef's Note if present
                    if (step.note.isNotBlank()) {
                        item {
                            PastelPopCard(containerColor = extended.honeyCard) {
                                Text(
                                    text = "CHEF'S NOTE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkTextLight.copy(alpha = 0.72f),
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = step.note,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkTextLight,
                                )
                            }
                        }
                    }

                    // Quick Utility Row inside Step Card: Repeat (TTS), Pause Cooking, Skip, Add Note
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedButton(
                                onClick = onRepeatInstruction,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("cook_repeat_instruction_button"),
                            ) {
                                Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Repeat", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = onTogglePauseCooking,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("cook_pause_session_button"),
                            ) {
                                Icon(
                                    if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (isPaused) "Resume" else "Pause", maxLines = 1, softWrap = false)
                            }
                            IconButton(
                                onClick = onSkipStep,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("cook_skip_step_button"),
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "Skip step")
                            }
                            IconButton(
                                onClick = onOpenAddNoteDialog,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("cook_add_note_button"),
                            ) {
                                Icon(Icons.Rounded.NoteAdd, contentDescription = "Add cooking note")
                            }
                        }
                    }
                }
            }
        }

        // 5. Companion Tools Strip (Ingredients, Timers, Voice, AI Chef)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp),
        ) {
            CookToolChip(
                label = "Ingredients",
                icon = Icons.Rounded.FormatListBulleted,
                badgeCount = 0,
                onClick = onOpenIngredientsOverlay,
                tag = "cook_open_ingredients_button",
                modifier = Modifier.weight(1f),
            )
            CookToolChip(
                label = "Timers",
                icon = Icons.Rounded.Timer,
                badgeCount = uiState.activeTimersCount,
                onClick = onOpenTimersPanel,
                tag = "cook_open_timers_button",
                modifier = Modifier.weight(1f),
            )
            CookToolChip(
                label = "Voice",
                icon = Icons.Rounded.Mic,
                badgeCount = 0,
                highlighted = uiState.isVoiceListening,
                onClick = onOpenVoicePanel,
                tag = "cook_open_voice_button",
                modifier = Modifier.weight(1f),
            )
            CookToolChip(
                label = "AI Chef",
                icon = Icons.Rounded.AutoAwesome,
                badgeCount = 0,
                onClick = onOpenAiAssistantPanel,
                tag = "cook_open_ai_button",
                modifier = Modifier.weight(1f),
            )
        }

        // 6. Wet-Hands Primary Step Navigation Bar (Previous / Next or Finish Dish)
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            OutlinedButton(
                onClick = onPreviousStep,
                enabled = currentIndex > 0,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .weight(0.42f)
                    .height(58.dp)
                    .testTag("cook_previous_step_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Previous", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
            val isLastStep = sortedSteps.isEmpty() || currentIndex >= sortedSteps.lastIndex
            Button(
                onClick = onNextStep,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isLastStep) extended.limeAccent else MaterialTheme.colorScheme.primary,
                    contentColor = if (isLastStep) InkTextLight else MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .weight(0.58f)
                    .height(58.dp)
                    .testTag("cook_next_step_button"),
            ) {
                Text(
                    text = if (isLastStep) "Finish Dish" else "Next Step",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    if (isLastStep) Icons.Rounded.CheckCircle else Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                )
            }
        }
    }
}

@Composable
private fun LiveTimerDockPill(
    timer: CookingTimer,
    nowMs: Long,
    onTogglePause: () -> Unit,
    onClickPanel: () -> Unit,
) {
    val extended = FamilyFeastThemeTokens.extended
    val remaining = CookModeEngine.computeRemainingSeconds(timer, nowMs)
    val running = timer.parsedStatus() == CookingTimerStatus.RUNNING

    Surface(
        onClick = onClickPanel,
        shape = RoundedCornerShape(16.dp),
        color = if (running) extended.lavenderCard else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (running) extended.aiAccent else MaterialTheme.colorScheme.outline),
        modifier = Modifier.testTag("cook_timer_pill_${timer.id}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        ) {
            Column {
                Text(
                    text = timer.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (running) InkTextLight.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = CookModeEngine.formatDurationMmSs(remaining),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (running) InkTextLight else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            IconButton(
                onClick = onTogglePause,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (running) "Pause ${timer.label}" else "Resume ${timer.label}",
                    tint = if (running) InkTextLight else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun CookToolChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    badgeCount: Int,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    val extended = FamilyFeastThemeTokens.extended
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) extended.aiAccent.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (highlighted) extended.aiAccent else MaterialTheme.colorScheme.outline),
        modifier = modifier
            .height(52.dp)
            .testTag(tag),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                if (badgeCount > 0) {
                    Text(
                        text = "$badgeCount",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = extended.limeAccent,
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
