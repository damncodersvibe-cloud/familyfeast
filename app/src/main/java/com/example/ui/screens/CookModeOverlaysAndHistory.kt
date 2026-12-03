package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ai.PantryItem
import com.example.ai.VoiceInputController
import com.example.core.CookModeEngine
import com.example.core.CookScreenAwakeEffect
import com.example.core.CookSpeechSynthesizer
import com.example.core.CookTimerNotifier
import com.example.core.RecipeEngine
import com.example.data.model.CookAssistantMessage
import com.example.data.model.CookModeStage
import com.example.data.model.CookVoiceCommand
import com.example.data.model.CookingSession
import com.example.data.model.CookingSessionStatus
import com.example.data.model.CookingTimer
import com.example.data.model.CookingTimerStatus
import com.example.data.model.Recipe
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PastelPopCard
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.viewmodel.CookModeUiState
import com.example.ui.viewmodel.CookModeViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// =============================================================================
// 1. MASTER COOK MODE FLOW ROUTER (Wires Hardware Effects + Overlays)
// =============================================================================

@Composable
fun CookModeFlowScreen(
    viewModel: CookModeViewModel,
    uiState: CookModeUiState,
    pantryItems: List<PantryItem>,
    canEditPantry: Boolean,
    onRecordPantryConsumption: (List<Pair<PantryItem, Double>>) -> Unit,
    onCloseFlow: () -> Unit,
) {
    val context = LocalContext.current

    // Keep screen awake cleanly during Ingredient Prep & Active Cooking (released on background)
    val shouldKeepAwake = uiState.screenAwakeEnabled &&
        (uiState.stage == CookModeStage.ACTIVE_COOKING || uiState.stage == CookModeStage.INGREDIENT_PREP)
    CookScreenAwakeEffect(
        enabled = shouldKeepAwake,
        onStatusChanged = viewModel::updateWakeLockStatus,
    )

    // Lifecycle-safe TextToSpeech & Timer Notification wiring
    val synthesizer = remember(context) { CookSpeechSynthesizer(context) }
    val voiceController = remember(context) {
        VoiceInputController(
            context = context,
            onPartialResult = { partial -> viewModel.reportVoiceError("Hearing: \"$partial\"") },
            onFinalResult = { finalText -> viewModel.handleVoiceTranscript(finalText) },
            onListeningChanged = { listening -> viewModel.setVoiceListening(listening) },
            onError = { err -> viewModel.reportVoiceError(err) },
        )
    }

    LaunchedEffect(context) {
        viewModel.setNotificationPermissionGranted(CookTimerNotifier.hasNotificationPermission(context))
    }

    DisposableEffect(viewModel, synthesizer, voiceController) {
        viewModel.onSpeakAloud = { text -> synthesizer.speak(text) }
        viewModel.onTimerCompletedSignal = { timer, recipeTitle, sound ->
            CookTimerNotifier.notifyTimerCompleted(
                context = context,
                timerId = timer.id,
                label = timer.label,
                recipeTitle = recipeTitle,
                soundEnabled = sound,
            )
        }
        onDispose {
            viewModel.onSpeakAloud = null
            viewModel.onTimerCompletedSignal = null
            voiceController.destroy()
            synthesizer.shutdown()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setMicPermissionDenied(false)
            voiceController.startListening(uiState.voiceLanguageTag)
        } else {
            viewModel.setMicPermissionDenied(true)
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.setNotificationPermissionGranted(granted)
    }

    var showIngredientsDialog by remember { mutableStateOf(false) }
    var showTimersDialog by remember { mutableStateOf(false) }
    var showVoiceDialog by remember { mutableStateOf(false) }
    var showAiDialog by remember { mutableStateOf(false) }
    var showAddNoteDialog by remember { mutableStateOf(false) }

    when (uiState.stage) {
        CookModeStage.ENTRY_OVERVIEW -> {
            CookModeEntryScreen(
                uiState = uiState,
                onAdjustServings = viewModel::adjustServings,
                onStartCooking = viewModel::startCookingNow,
                onPrepareIngredientsFirst = viewModel::beginIngredientPreparation,
                onBack = {
                    viewModel.closeCookModeWithoutAbandoning()
                    onCloseFlow()
                },
            )
        }

        CookModeStage.INGREDIENT_PREP -> {
            IngredientPrepScreen(
                uiState = uiState,
                pantryItems = pantryItems,
                canEditPantry = canEditPantry,
                onTogglePrepared = viewModel::toggleIngredientPrepared,
                onToggleUnavailable = viewModel::toggleIngredientUnavailable,
                onUpdateSessionOverride = viewModel::setSessionIngredientOverride,
                onClearSessionOverride = viewModel::clearSessionIngredientOverride,
                onAdjustServings = viewModel::adjustServings,
                onRecordPantryConsumption = onRecordPantryConsumption,
                onStartCooking = viewModel::startCookingNow,
                onReturnToRecipe = { viewModel.requestExitCookMode() },
                onClearMessages = viewModel::clearMessages,
            )
        }

        CookModeStage.ACTIVE_COOKING -> {
            CookModeActiveScreen(
                uiState = uiState,
                onRequestExit = viewModel::requestExitCookMode,
                onPreviousStep = viewModel::previousStep,
                onNextStep = viewModel::nextStep,
                onSkipStep = viewModel::skipCurrentStep,
                onJumpToStep = viewModel::jumpToStep,
                onRepeatInstruction = { viewModel.repeatCurrentStepInstruction() },
                onTogglePauseCooking = viewModel::togglePauseCooking,
                onToggleScreenAwake = viewModel::toggleScreenAwake,
                onStartStepTimer = { label, sec, stepNum ->
                    viewModel.addAndStartTimer(label, sec, stepNum)
                },
                onPauseTimer = viewModel::pauseTimer,
                onResumeTimer = viewModel::resumeTimer,
                onDismissCompletedAlert = viewModel::dismissCompletedTimerAlert,
                onOpenIngredientsOverlay = { showIngredientsDialog = true },
                onOpenTimersPanel = { showTimersDialog = true },
                onOpenVoicePanel = { showVoiceDialog = true },
                onOpenAiAssistantPanel = { showAiDialog = true },
                onOpenAddNoteDialog = { showAddNoteDialog = true },
                onClearMessages = viewModel::clearMessages,
            )
        }

        CookModeStage.COMPLETED -> {
            CookingCompletedScreen(
                uiState = uiState,
                onSaveFinalNote = { note -> viewModel.addSessionNote(note, stepNumber = null) },
                onDone = {
                    viewModel.closeCookModeWithoutAbandoning()
                    onCloseFlow()
                },
            )
        }
    }

    // Accidental Exit Confirmation Dialog
    if (uiState.showExitConfirmation) {
        CookExitConfirmationDialog(
            activeTimersCount = uiState.activeTimersCount,
            onPauseAndSave = {
                viewModel.pauseAndExitCookMode()
                onCloseFlow()
            },
            onAbandonSession = {
                viewModel.abandonAndExitCookMode()
                onCloseFlow()
            },
            onKeepCooking = viewModel::dismissExitConfirmation,
        )
    }

    // Ingredients & Live Scaler Overlay
    if (showIngredientsDialog && uiState.recipe != null) {
        CookIngredientsOverlayDialog(
            uiState = uiState,
            onAdjustServings = viewModel::adjustServings,
            onTogglePrepared = viewModel::toggleIngredientPrepared,
            onDismiss = { showIngredientsDialog = false },
        )
    }

    // Multiple Concurrent Timers Panel
    if (showTimersDialog) {
        CookTimersPanelDialog(
            uiState = uiState,
            onAddTimer = { label, sec ->
                viewModel.addAndStartTimer(
                    label = label,
                    durationSeconds = sec,
                    stepNumber = uiState.currentStepIndex + 1,
                )
            },
            onPauseTimer = viewModel::pauseTimer,
            onResumeTimer = viewModel::resumeTimer,
            onResetTimer = { id -> viewModel.resetTimer(id, autoStart = false) },
            onCancelTimer = viewModel::cancelTimer,
            onToggleSound = viewModel::setSoundAlertsEnabled,
            onRequestNotificationPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onDismiss = { showTimersDialog = false },
        )
    }

    // Hands-Free Voice Control Panel (All 9 Commands + Mic Fallback)
    if (showVoiceDialog) {
        CookVoiceControlDialog(
            uiState = uiState,
            speechAvailable = voiceController.isAvailable(),
            onToggleMicListening = {
                if (uiState.isVoiceListening) {
                    voiceController.stopListening()
                } else if (CookTimerNotifier.hasMicPermission(context)) {
                    viewModel.setMicPermissionDenied(false)
                    voiceController.startListening(uiState.voiceLanguageTag)
                } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onExecuteCommand = { cmd -> viewModel.executeVoiceCommand(cmd) },
            onSubmitTextCommand = { text -> viewModel.handleVoiceTranscript(text) },
            onDismiss = {
                voiceController.stopListening()
                showVoiceDialog = false
            },
        )
    }

    // Live AI Cooking Assistant Panel
    if (showAiDialog) {
        CookAiAssistantDialog(
            uiState = uiState,
            onAskQuestion = viewModel::askCookingAssistant,
            onSpeakReply = { text -> synthesizer.speak(text) },
            onDismiss = { showAiDialog = false },
        )
    }

    // Add Step Note Dialog
    if (showAddNoteDialog) {
        AddCookingNoteDialog(
            stepNumber = uiState.currentStepIndex + 1,
            onSave = { text ->
                viewModel.addSessionNote(text, stepNumber = uiState.currentStepIndex + 1)
                showAddNoteDialog = false
            },
            onDismiss = { showAddNoteDialog = false },
        )
    }
}

// =============================================================================
// 2. EXIT CONFIRMATION DIALOG (Accidental Exit Guard)
// =============================================================================

@Composable
private fun CookExitConfirmationDialog(
    activeTimersCount: Int,
    onPauseAndSave: () -> Unit,
    onAbandonSession: () -> Unit,
    onKeepCooking: () -> Unit,
) {
    Dialog(
        onDismissRequest = onKeepCooking,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
                .testTag("cook_exit_confirm_dialog"),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(20.dp),
            ) {
                Text(
                    text = "Leave Cook Mode?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = buildString {
                        append("You can pause and save your exact step & timers to resume later, or end this session now.")
                        if (activeTimersCount > 0) {
                            append(" ($activeTimersCount active timer(s) are tracked by timestamp.)")
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = onPauseAndSave,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("cook_exit_pause_save_button"),
                ) {
                    Text("Pause & Save for Later", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onKeepCooking,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cook_exit_keep_cooking_button"),
                ) {
                    Text("Keep Cooking")
                }
                TextButton(
                    onClick = onAbandonSession,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cook_exit_abandon_button"),
                ) {
                    Text("End Session Without Finishing", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

// =============================================================================
// 3. LIVE INGREDIENTS + SERVING SCALER OVERLAY
// =============================================================================

@Composable
private fun CookIngredientsOverlayDialog(
    uiState: CookModeUiState,
    onAdjustServings: (Double) -> Unit,
    onTogglePrepared: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val recipe = uiState.recipe ?: return
    val scaled = uiState.scaledIngredients
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 540.dp)
                .testTag("cook_ingredients_overlay_dialog"),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(18.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Ingredients & Scaling", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close ingredients")
                    }
                }
                ServingAdjustmentCard(
                    baseServings = recipe.servings,
                    adjustedServings = uiState.adjustedServings,
                    hasApproximateWarning = scaled.any { it.isApproximate },
                    onAdjustServings = onAdjustServings,
                )
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    items(scaled, key = { it.ingredient.id.ifBlank { it.ingredient.name } }) { item ->
                        val ingKey = item.ingredient.id.ifBlank { item.ingredient.name }
                        Surface(
                            onClick = { onTogglePrepared(ingKey) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.ingredient.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (item.ingredient.prepNote.isNotBlank()) {
                                        Text(
                                            text = item.ingredient.prepNote,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (item.isApproximate) {
                                        Text(
                                            text = item.approximationWarning,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = FamilyFeastThemeTokens.extended.honeyCard,
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = item.adjustedQuantityText,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (item.originalQuantityText != item.adjustedQuantityText) {
                                        Text(
                                            text = "Orig: ${item.originalQuantityText}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// 4. MULTIPLE CONCURRENT TIMERS PANEL (Timestamp-Accurate + History)
// =============================================================================

@Composable
private fun CookTimersPanelDialog(
    uiState: CookModeUiState,
    onAddTimer: (label: String, durationSeconds: Int) -> Unit,
    onPauseTimer: (String) -> Unit,
    onResumeTimer: (String) -> Unit,
    onResetTimer: (String) -> Unit,
    onCancelTimer: (String) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onDismiss: () -> Unit,
) {
    var labelInput by remember { mutableStateOf("") }
    var minutesInput by remember { mutableStateOf("5") }
    var secondsInput by remember { mutableStateOf("0") }
    val extended = FamilyFeastThemeTokens.extended

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 540.dp)
                .testTag("cook_timers_panel_dialog"),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(18.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Cooking Timers", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close timers")
                    }
                }

                // Sound & Notification Capability Notice (honest about OS restrictions)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    if (uiState.soundAlertsEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text("Chime Alert", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            }
                            Switch(
                                checked = uiState.soundAlertsEnabled,
                                onCheckedChange = onToggleSound,
                                modifier = Modifier.testTag("cook_timer_sound_switch"),
                            )
                        }
                        if (!uiState.notificationPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "System notifications off. In-app alerts still work; grant permission for OS notifications.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onRequestNotificationPermission) {
                                    Text("Enable")
                                }
                            }
                        } else {
                            Text(
                                text = "Timers use persisted wall-clock timestamps so countdowns stay accurate after backgrounding. OS battery modes may still delay background notifications.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Create New Timer Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = labelInput,
                        onValueChange = { labelInput = it },
                        label = { Text("Label") },
                        placeholder = { Text("Simmer sauce") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("cook_timer_label_input"),
                    )
                    OutlinedTextField(
                        value = minutesInput,
                        onValueChange = { minutesInput = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Min") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.55f)
                            .testTag("cook_timer_min_input"),
                    )
                    OutlinedTextField(
                        value = secondsInput,
                        onValueChange = { secondsInput = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Sec") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.55f)
                            .testTag("cook_timer_sec_input"),
                    )
                }
                Button(
                    onClick = {
                        val mins = minutesInput.toIntOrNull() ?: 0
                        val secs = secondsInput.toIntOrNull() ?: 0
                        val total = (mins * 60 + secs).coerceAtLeast(1)
                        onAddTimer(labelInput.ifBlank { "Kitchen Timer" }, total)
                        labelInput = ""
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cook_add_timer_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Start Concurrent Timer", fontWeight = FontWeight.Bold)
                }

                // Active & Completed Timers + Session Timer History
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    if (uiState.timers.isEmpty()) {
                        item {
                            Text(
                                text = "No timers started in this session yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(uiState.timers, key = { it.id }) { timer ->
                            val status = timer.parsedStatus()
                            val rem = CookModeEngine.computeRemainingSeconds(timer, uiState.tickEpochMs)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = BorderStroke(
                                    1.dp,
                                    if (status == CookingTimerStatus.COMPLETED) extended.honeyCard else MaterialTheme.colorScheme.outline,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cook_timer_card_${timer.id}"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(12.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = timer.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "${CookModeEngine.formatDurationMmSs(rem)} • ${status.label}",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (status == CookingTimerStatus.COMPLETED) extended.honeyCard else MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    if (status == CookingTimerStatus.RUNNING) {
                                        IconButton(onClick = { onPauseTimer(timer.id) }) {
                                            Icon(Icons.Rounded.Pause, contentDescription = "Pause timer")
                                        }
                                    } else if (status == CookingTimerStatus.PAUSED) {
                                        IconButton(onClick = { onResumeTimer(timer.id) }) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume timer")
                                        }
                                    }
                                    IconButton(onClick = { onResetTimer(timer.id) }) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = "Reset timer")
                                    }
                                    if (status != CookingTimerStatus.CANCELLED) {
                                        IconButton(onClick = { onCancelTimer(timer.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Cancel timer")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.timerHistory.isNotEmpty()) {
                        item {
                            Text(
                                text = "Session Timer History",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        items(uiState.timerHistory.take(8)) { h ->
                            val timeStr = remember(h.occurredAtEpochMs) {
                                SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(h.occurredAtEpochMs))
                            }
                            Text(
                                text = "$timeStr • ${h.label}: ${h.event} (${CookModeEngine.formatDurationMmSs(h.durationSeconds)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// 5. HANDS-FREE VOICE CONTROL PANEL (All 9 Commands + Mic Permission Fallback)
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CookVoiceControlDialog(
    uiState: CookModeUiState,
    speechAvailable: Boolean,
    onToggleMicListening: () -> Unit,
    onExecuteCommand: (CookVoiceCommand) -> Unit,
    onSubmitTextCommand: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var manualCommandText by remember { mutableStateOf("") }
    val extended = FamilyFeastThemeTokens.extended

    val quickCommands: List<Pair<String, CookVoiceCommand>> = remember {
        listOf(
            "Next step" to CookVoiceCommand.NextStep,
            "Previous step" to CookVoiceCommand.PreviousStep,
            "Repeat step" to CookVoiceCommand.RepeatStep,
            "Start timer" to CookVoiceCommand.StartTimer(),
            "Pause timer" to CookVoiceCommand.PauseTimer,
            "Resume timer" to CookVoiceCommand.ResumeTimer,
            "Read ingredients" to CookVoiceCommand.ReadIngredients,
            "How much time remains" to CookVoiceCommand.TimeRemaining,
            "Exit cook mode" to CookVoiceCommand.ExitCookMode,
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 540.dp)
                .testTag("cook_voice_panel_dialog"),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(18.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Hands-Free Voice Control", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close voice panel")
                    }
                }

                // Microphone Action Button or Honest Unavailable Fallback
                Button(
                    onClick = onToggleMicListening,
                    enabled = speechAvailable,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.isVoiceListening) MaterialTheme.colorScheme.error else extended.aiAccent,
                        contentColor = if (uiState.isVoiceListening) MaterialTheme.colorScheme.onError else extended.onAiAccent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("cook_voice_mic_button"),
                ) {
                    Icon(
                        if (uiState.isVoiceListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            !speechAvailable -> "Speech Service Unavailable — Use Controls Below"
                            uiState.isVoiceListening -> "Stop Listening..."
                            else -> "Tap & Speak Command"
                        },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (uiState.micPermissionDenied || !speechAvailable) {
                    Text(
                        text = if (uiState.micPermissionDenied) {
                            "Microphone permission was denied. Cook Mode remains 100% usable with the command buttons or typed commands below."
                        } else {
                            "Device speech recognition is not available here. Tap any command button or type a command below."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.honeyCard,
                        modifier = Modifier.testTag("cook_voice_fallback_notice"),
                    )
                }

                uiState.voiceStatusMessage?.let { status ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier
                                .padding(10.dp)
                                .testTag("cook_voice_status_text"),
                        )
                    }
                }

                // All 9 Supported Voice Commands as One-Tap Buttons
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    item {
                        Text(
                            text = "Supported Voice Commands (tap to run directly):",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            quickCommands.forEach { (label, cmd) ->
                                OutlinedButton(
                                    onClick = { onExecuteCommand(cmd) },
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("cook_voice_cmd_${label.lowercase(Locale.US).replace(" ", "_")}"),
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }

                // Typed Voice Command / Natural Phrase Input
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = manualCommandText,
                        onValueChange = { manualCommandText = it },
                        placeholder = { Text("e.g. start timer for 8 minutes") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cook_voice_text_input"),
                    )
                    IconButton(
                        onClick = {
                            if (manualCommandText.isNotBlank()) {
                                onSubmitTextCommand(manualCommandText)
                                manualCommandText = ""
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("cook_voice_text_submit"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Run command")
                    }
                }
            }
        }
    }
}

// =============================================================================
// 6. AI COOKING ASSISTANT PANEL (Step-Aware, Concise, Food-Safety Honest)
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CookAiAssistantDialog(
    uiState: CookModeUiState,
    onAskQuestion: (String) -> Unit,
    onSpeakReply: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var questionInput by remember { mutableStateOf("") }
    val extended = FamilyFeastThemeTokens.extended
    val quickPrompts = remember {
        listOf(
            "What can I substitute here?",
            "How do I know this step is done?",
            "My sauce looks too thick",
            "How should I adjust heat?",
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .testTag("cook_ai_assistant_dialog"),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(18.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = extended.aiAccent)
                        Column {
                            Text("AI Cooking Assistant", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Step ${uiState.currentStepIndex + 1} context • Never edits original recipe",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close AI Chef")
                    }
                }

                // Quick kitchen prompts
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    quickPrompts.forEach { prompt ->
                        OutlinedButton(
                            onClick = { onAskQuestion(prompt) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(prompt, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                        }
                    }
                }

                // Conversation thread
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    if (uiState.assistantMessages.isEmpty()) {
                        item {
                            Text(
                                text = "Ask about substitutions, doneness cues, heat adjustments, or fixing texture — answers stay concise for the kitchen.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(uiState.assistantMessages, key = { it.id }) { msg ->
                            CookAiBubble(message = msg, onSpeak = { onSpeakReply(msg.content) })
                        }
                    }
                    if (uiState.isAssistantLoading) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(vertical = 4.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("Thinking with Step ${uiState.currentStepIndex + 1} context...", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = questionInput,
                        onValueChange = { questionInput = it },
                        placeholder = { Text("Ask a quick cooking question...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cook_ai_question_input"),
                    )
                    IconButton(
                        onClick = {
                            if (questionInput.isNotBlank() && !uiState.isAssistantLoading) {
                                onAskQuestion(questionInput)
                                questionInput = ""
                            }
                        },
                        enabled = !uiState.isAssistantLoading,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("cook_ai_send_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send question")
                    }
                }
            }
        }
    }
}

@Composable
private fun CookAiBubble(
    message: CookAssistantMessage,
    onSpeak: () -> Unit,
) {
    val isUser = message.role == "user"
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isUser) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (isUser) "You" else if (message.isOfflineFallback) "Offline Kitchen Guide" else "AI Chef",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (!isUser) {
                    IconButton(onClick = onSpeak, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = "Read answer aloud", modifier = Modifier.size(16.dp))
                    }
                }
            }
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

// =============================================================================
// 7. ADD COOKING NOTE DIALOG
// =============================================================================

@Composable
private fun AddCookingNoteDialog(
    stepNumber: Int,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var noteText by remember { mutableStateOf("") }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(20.dp),
            ) {
                Text("Step $stepNumber Cooking Note", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("What worked well or what you adjusted") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cook_note_input"),
                )
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(noteText) },
                        enabled = noteText.isNotBlank(),
                        modifier = Modifier.testTag("cook_note_save_button"),
                    ) {
                        Text("Save Note")
                    }
                }
            }
        }
    }
}

// =============================================================================
// 8. COOKING COMPLETED SUMMARY SCREEN
// =============================================================================

@Composable
fun CookingCompletedScreen(
    uiState: CookModeUiState,
    onSaveFinalNote: (String) -> Unit,
    onDone: () -> Unit,
) {
    BackHandler { onDone() }
    val session = uiState.session
    val extended = FamilyFeastThemeTokens.extended
    var reflectionNote by remember { mutableStateOf("") }
    var noteSaved by remember { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag("cook_completed_screen"),
    ) {
        Spacer(Modifier.height(16.dp))
        Icon(
            Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = extended.limeAccent,
            modifier = Modifier.size(72.dp),
        )
        Text(
            text = "Dish Complete!",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = session?.recipeTitle ?: uiState.recipe?.title.orEmpty(),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (session != null) {
            PastelPopCard(containerColor = extended.limeCard) {
                val elapsed = CookModeEngine.formatActiveElapsed(
                    CookModeEngine.computeActiveElapsedMs(session)
                )
                Text(
                    text = "SESSION SUMMARY",
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.onSuccessContainer,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "• Active cooking time: $elapsed",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extended.onSuccessContainer,
                )
                Text(
                    text = "• Servings cooked: ${RecipeEngine.formatCulinaryQuantity(session.adjustedServings)} (original: ${RecipeEngine.formatCulinaryQuantity(session.baseServings)})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extended.onSuccessContainer,
                )
                Text(
                    text = "• Steps completed: ${session.completedStepIndices.size} of ${session.totalSteps}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extended.onSuccessContainer,
                )
                Text(
                    text = "• Saved to Family Cooking History without altering the original recipe.",
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.onSuccessContainer,
                )
            }
        }

        OutlinedTextField(
            value = reflectionNote,
            onValueChange = {
                reflectionNote = it
                noteSaved = false
            },
            label = { Text("Optional post-cook note (taste, timing, tweaks)") },
            minLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("cook_completed_note_input"),
        )
        if (reflectionNote.isNotBlank() && !noteSaved) {
            OutlinedButton(
                onClick = {
                    onSaveFinalNote(reflectionNote)
                    noteSaved = true
                },
                modifier = Modifier.testTag("cook_completed_save_note_button"),
            ) {
                Text("Save Reflection Note")
            }
        }

        Spacer(Modifier.weight(1f))
        Button(
            onClick = onDone,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("cook_completed_done_button"),
        ) {
            Text("Done & Return to Cookbook", fontWeight = FontWeight.Bold)
        }
    }
}

// =============================================================================
// 9. RESUME COOKING BANNER & COOKING HISTORY SHEET / PANEL
// =============================================================================

@Composable
fun ResumeCookingSessionBanner(
    session: CookingSession,
    onResumeClick: () -> Unit,
    onDismissClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = FamilyFeastThemeTokens.extended
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = extended.lavenderCard,
        border = BorderStroke(1.dp, extended.aiAccent),
        modifier = modifier
            .fillMaxWidth()
            .testTag("resume_cooking_banner"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "IN-PROGRESS COOKING SESSION",
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.onSecondarySurface,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = session.recipeTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = extended.onSecondarySurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Step ${session.currentStepIndex + 1} of ${session.totalSteps.coerceAtLeast(1)} • ${RecipeEngine.formatCulinaryQuantity(session.adjustedServings)} servings",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(
                onClick = onResumeClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.testTag("resume_cooking_action_button"),
            ) {
                Text("Resume", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
            IconButton(
                onClick = onDismissClick,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("resume_cooking_dismiss_button"),
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Dismiss saved session", tint = extended.onSecondarySurface)
            }
        }
    }
}

@Composable
fun CookingHistoryDialog(
    sessions: List<CookingSession>,
    recipesById: Map<String, Recipe>,
    onOpenRecipe: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = FamilyFeastThemeTokens.extended
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .testTag("cooking_history_dialog"),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(18.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = extended.limeAccent)
                        Text("Cooking History", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close history")
                    }
                }

                if (sessions.isEmpty()) {
                    EmptyStateCard(
                        emoji = "🍳",
                        title = "No Cooking Sessions Yet",
                        subtitle = "Start Cook Mode on any published family recipe to log your cooking times, servings, and notes here.",
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        items(sessions, key = { it.id }) { sess ->
                            val status = sess.parsedStatus()
                            val elapsed = CookModeEngine.formatActiveElapsed(CookModeEngine.computeActiveElapsedMs(sess))
                            val dateStr = if (sess.startedAtEpochMs > 0L) dateFmt.format(Date(sess.startedAtEpochMs)) else "Recent"
                            val recipeExists = recipesById.containsKey(sess.recipeId)

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("history_session_card_${sess.id}"),
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(14.dp),
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = sess.recipeTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (status == CookingSessionStatus.COMPLETED) {
                                                extended.limeAccent.copy(alpha = 0.22f)
                                            } else {
                                                extended.honeyCard.copy(alpha = 0.22f)
                                            },
                                        ) {
                                            Text(
                                                text = status.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = "$dateStr • ${sess.chefName.ifBlank { "Family Chef" }} • $elapsed • ${RecipeEngine.formatCulinaryQuantity(sess.adjustedServings)} servings",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "Steps completed: ${sess.completedStepIndices.size}/${sess.totalSteps}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (sess.notesSummary.isNotBlank()) {
                                        Text(
                                            text = "Notes: ${sess.notesSummary}",
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (recipeExists) {
                                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                            TextButton(
                                                onClick = {
                                                    onDismiss()
                                                    onOpenRecipe(sess.recipeId)
                                                },
                                            ) {
                                                Text("Open Recipe")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
