package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ai.AiAssistantUiState
import com.example.ai.AiConversationRecord
import com.example.ai.AiProposedAction
import com.example.ai.PantryItem
import com.example.ai.VoiceInputController
import com.example.core.ImageProcessor
import com.example.core.ProcessedImage
import com.example.ui.components.ErrorBanner
import com.example.ui.components.StatusToastBanner
import com.example.ui.theme.FamilyFeastThemeTokens
import kotlinx.coroutines.launch

@Composable
fun AiAssistantScreen(
    uiState: AiAssistantUiState,
    isMutatingRecipe: Boolean,
    draftCallbacks: AiDraftEditorCallbacks,
    onSendMessage: (text: String, modality: String) -> Unit,
    onRetryLastFailed: () -> Unit,
    onAttachPhotos: (List<ProcessedImage>) -> Unit,
    onRemovePhoto: (Int) -> Unit,
    onVoiceLanguageChange: (String) -> Unit,
    onVoiceListeningChange: (Boolean) -> Unit,
    onVoiceTranscriptChange: (String) -> Unit,
    onClearVoiceTranscript: () -> Unit,
    onStartNewConversation: () -> Unit,
    onSelectConversation: (String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onClearActiveConversation: () -> Unit,
    onOpenCookbookRecipe: (String) -> Unit,
    onApproveProposedAction: (messageId: String, AiProposedAction) -> Unit,
    onRejectProposedAction: (messageId: String, AiProposedAction) -> Unit,
    onAddPantryItem: (name: String, qty: Double?, unit: String) -> Unit,
    onRemovePantryItem: (PantryItem) -> Unit,
    onClearMessages: () -> Unit,
    bottomPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extended = FamilyFeastThemeTokens.extended

    var inputText by remember { mutableStateOf("") }
    var mobileTab by remember { mutableStateOf("chat") } // "chat" | "draft"
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showPantryDialog by remember { mutableStateOf(false) }
    var voiceNotice by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    // Zero-permission Android Photo Picker (up to 4 recipe photos per turn)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4),
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val processed = uris.mapNotNull { uri ->
                    ImageProcessor.processPickedImage(context, uri).getOrNull()
                }
                if (processed.isNotEmpty()) {
                    onAttachPhotos(processed)
                } else {
                    voiceNotice = "Selected photo(s) could not be processed. Please choose JPEG, PNG, or WebP images under 10 MB."
                }
            }
        }
    }

    // Voice SpeechRecognizer controller
    val voiceController = remember(context) {
        VoiceInputController(
            context = context,
            onPartialResult = { partial -> onVoiceTranscriptChange(partial) },
            onFinalResult = { finalText -> onVoiceTranscriptChange(finalText) },
            onListeningChanged = { listening -> onVoiceListeningChange(listening) },
            onError = { err -> voiceNotice = err },
        )
    }
    DisposableEffect(voiceController) {
        onDispose { voiceController.destroy() }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            voiceNotice = null
            voiceController.startListening(uiState.selectedVoiceLanguage)
        } else {
            voiceNotice = "Microphone permission denied. You can still type or paste your recipe below."
        }
    }

    fun selectVoiceLanguage(tag: String) {
        if (tag == uiState.selectedVoiceLanguage) return
        if (uiState.isVoiceListening) voiceController.stopListening()
        onVoiceLanguageChange(tag)
    }

    fun toggleVoiceInput() {
        if (uiState.isVoiceListening) {
            voiceController.stopListening()
            return
        }
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            voiceNotice = null
            voiceController.startListening(uiState.selectedVoiceLanguage)
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun launchPhotoPicker() {
        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val familyName = uiState.activeFamily?.name ?: "Family Kitchen"
    val hasDraftContent = uiState.activeDraft?.hasContent() == true

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = bottomPadding.calculateBottomPadding()),
    ) {
        // Top AI Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 6.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AI Kitchen Chef",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$familyName • ${uiState.remainingHourlyQuota}/30 hr • ${uiState.totalSessionTokens} tok",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { showPantryDialog = true },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("ai_pantry_btn"),
                ) {
                    Icon(Icons.Rounded.Inventory2, contentDescription = "Family pantry", tint = extended.limeAccent, modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { showHistoryDialog = true },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("ai_history_btn"),
                ) {
                    Icon(Icons.Rounded.History, contentDescription = "Conversation history", modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = onStartNewConversation,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("ai_new_chat_btn"),
                ) {
                    Icon(Icons.Rounded.AddComment, contentDescription = "New conversation", tint = extended.aiAccent, modifier = Modifier.size(20.dp))
                }
                if (uiState.messages.isNotEmpty()) {
                    IconButton(
                        onClick = onClearActiveConversation,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("ai_clear_chat_btn"),
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear conversation", modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // Banners + Retry Recovery
        ErrorBanner(
            message = uiState.errorMessage ?: voiceNotice,
            onDismiss = {
                voiceNotice = null
                onClearMessages()
            },
            modifier = Modifier.padding(bottom = 6.dp),
        )
        if (uiState.lastFailedTurn != null) {
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
            ) {
                TextButton(
                    onClick = onRetryLastFailed,
                    modifier = Modifier.testTag("ai_retry_button"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Retry Last Message")
                }
            }
        }
        StatusToastBanner(
            message = uiState.statusBanner,
            onDismiss = onClearMessages,
            modifier = Modifier.padding(bottom = 6.dp),
        )

        // Adaptive Layout: Split-panel on Tablet/Desktop (>= 720dp), Tabbed Chat/Draft on Mobile
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isSplitLayout = maxWidth >= 720.dp

            if (isSplitLayout) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Column(modifier = Modifier.weight(0.55f).fillMaxHeight()) {
                        AiChatMessageList(
                            uiState = uiState,
                            familyName = familyName,
                            listState = listState,
                            onQuickPromptClick = { prompt -> onSendMessage(prompt, "text") },
                            onUploadPhotoClick = ::launchPhotoPicker,
                            onOpenCookbookRecipe = onOpenCookbookRecipe,
                            onApproveProposedAction = onApproveProposedAction,
                            onRejectProposedAction = onRejectProposedAction,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.height(8.dp))
                        AiComposerBar(
                            inputText = inputText,
                            onInputTextChange = { inputText = it },
                            attachedPhotos = uiState.attachedPhotos,
                            onRemovePhoto = onRemovePhoto,
                            onPickPhotosClick = ::launchPhotoPicker,
                            isVoiceListening = uiState.isVoiceListening,
                            voiceTranscriptDraft = uiState.voiceTranscriptDraft,
                            selectedVoiceLanguage = uiState.selectedVoiceLanguage,
                            onVoiceLanguageChange = ::selectVoiceLanguage,
                            onToggleVoiceClick = ::toggleVoiceInput,
                            onVoiceTranscriptChange = onVoiceTranscriptChange,
                            onSendVoiceTranscript = {
                                val transcript = uiState.voiceTranscriptDraft.trim()
                                if (transcript.isNotBlank()) onSendMessage(transcript, "voice")
                            },
                            onDiscardVoiceTranscript = onClearVoiceTranscript,
                            isGenerating = uiState.isGenerating,
                            onSendClick = {
                                val toSend = inputText
                                inputText = ""
                                onSendMessage(toSend, "text")
                            },
                        )
                    }

                    AiLiveDraftPanel(
                        draft = uiState.activeDraft,
                        canEdit = uiState.canMutateRecipes,
                        isMutating = isMutatingRecipe,
                        callbacks = draftCallbacks,
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight(),
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Sleek segmented dark pill switcher (Chat | Live Draft)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(4.dp),
                        ) {
                            val chatSelected = mobileTab == "chat"
                            Surface(
                                onClick = { mobileTab = "chat" },
                                shape = RoundedCornerShape(999.dp),
                                color = if (chatSelected) extended.aiAccent else androidx.compose.ui.graphics.Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("ai_tab_chat"),
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                    Text(
                                        text = "Chat (${uiState.messages.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (chatSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (chatSelected) extended.onAiAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            val draftSelected = mobileTab == "draft"
                            Surface(
                                onClick = { mobileTab = "draft" },
                                shape = RoundedCornerShape(999.dp),
                                color = if (draftSelected) extended.aiAccent else androidx.compose.ui.graphics.Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("ai_tab_draft"),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                ) {
                                    Text(
                                        text = if (hasDraftContent) "Live Draft" else "Recipe Draft",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (draftSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (draftSelected) extended.onAiAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (hasDraftContent) {
                                        Spacer(Modifier.width(6.dp))
                                        Surface(
                                            shape = CircleShape,
                                            color = if (draftSelected) extended.limeAccent else extended.aiAccent,
                                            modifier = Modifier.size(8.dp),
                                        ) {}
                                    }
                                }
                            }
                        }
                    }

                    if (mobileTab == "draft") {
                        AiLiveDraftPanel(
                            draft = uiState.activeDraft,
                            canEdit = uiState.canMutateRecipes,
                            isMutating = isMutatingRecipe,
                            callbacks = draftCallbacks,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                    } else {
                        if (hasDraftContent) {
                            Surface(
                                onClick = { mobileTab = "draft" },
                                shape = RoundedCornerShape(14.dp),
                                color = extended.aiAccent.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, extended.aiAccent.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .testTag("ai_draft_pill_banner"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = extended.aiAccent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Draft ready: ${uiState.activeDraft?.title?.ifBlank { "Untitled" }} (${uiState.activeDraft?.ingredients?.size ?: 0} ing, ${uiState.activeDraft?.steps?.size ?: 0} steps)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "Edit →",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = extended.aiAccent,
                                    )
                                }
                            }
                        }

                        AiChatMessageList(
                            uiState = uiState,
                            familyName = familyName,
                            listState = listState,
                            onQuickPromptClick = { prompt -> onSendMessage(prompt, "text") },
                            onUploadPhotoClick = ::launchPhotoPicker,
                            onOpenCookbookRecipe = onOpenCookbookRecipe,
                            onApproveProposedAction = onApproveProposedAction,
                            onRejectProposedAction = onRejectProposedAction,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.height(8.dp))
                        AiComposerBar(
                            inputText = inputText,
                            onInputTextChange = { inputText = it },
                            attachedPhotos = uiState.attachedPhotos,
                            onRemovePhoto = onRemovePhoto,
                            onPickPhotosClick = ::launchPhotoPicker,
                            isVoiceListening = uiState.isVoiceListening,
                            voiceTranscriptDraft = uiState.voiceTranscriptDraft,
                            selectedVoiceLanguage = uiState.selectedVoiceLanguage,
                            onVoiceLanguageChange = ::selectVoiceLanguage,
                            onToggleVoiceClick = ::toggleVoiceInput,
                            onVoiceTranscriptChange = onVoiceTranscriptChange,
                            onSendVoiceTranscript = {
                                val transcript = uiState.voiceTranscriptDraft.trim()
                                if (transcript.isNotBlank()) onSendMessage(transcript, "voice")
                            },
                            onDiscardVoiceTranscript = onClearVoiceTranscript,
                            isGenerating = uiState.isGenerating,
                            onSendClick = {
                                val toSend = inputText
                                inputText = ""
                                onSendMessage(toSend, "text")
                            },
                        )
                    }
                }
            }
        }
    }

    if (showHistoryDialog) {
        AiConversationHistoryDialog(
            conversations = uiState.conversations,
            activeId = uiState.activeConversation?.id,
            onSelect = { id ->
                onSelectConversation(id)
                showHistoryDialog = false
            },
            onDelete = onDeleteConversation,
            onDismiss = { showHistoryDialog = false },
        )
    }

    if (showPantryDialog) {
        PantryInventoryDialog(
            familyName = familyName,
            items = uiState.pantryItems,
            canEdit = uiState.canMutateRecipes,
            onAddItem = onAddPantryItem,
            onRemoveItem = onRemovePantryItem,
            onAskPantryMeals = {
                showPantryDialog = false
                onSendMessage("Suggest meals I can make using our current pantry items and saved family recipes.", "text")
            },
            onDismiss = { showPantryDialog = false },
        )
    }
}

@Composable
private fun AiChatMessageList(
    uiState: AiAssistantUiState,
    familyName: String,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onQuickPromptClick: (String) -> Unit,
    onUploadPhotoClick: () -> Unit,
    onOpenCookbookRecipe: (String) -> Unit,
    onApproveProposedAction: (String, AiProposedAction) -> Unit,
    onRejectProposedAction: (String, AiProposedAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        if (uiState.messages.isEmpty()) {
            item {
                AiWelcomeEmptyState(
                    familyName = familyName,
                    onQuickPromptClick = onQuickPromptClick,
                    onUploadPhotoClick = onUploadPhotoClick,
                )
            }
        } else {
            items(uiState.messages, key = { it.id }) { msg ->
                AiMessageBubble(
                    message = msg,
                    onOpenCookbookRecipe = onOpenCookbookRecipe,
                    onApproveAction = { action -> onApproveProposedAction(msg.id, action) },
                    onRejectAction = { action -> onRejectProposedAction(msg.id, action) },
                )
            }
        }
        if (uiState.isGenerating) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.testTag("ai_thinking_indicator"),
                ) {
                    Text(
                        text = "AI Kitchen Chef is thinking...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantQuickSheet(
    uiState: AiAssistantUiState,
    onSendMessage: (String) -> Unit,
    onExpandFullScreen: () -> Unit,
    onOpenCookbookRecipe: (String) -> Unit,
    onApproveProposedAction: (String, AiProposedAction) -> Unit,
    onRejectProposedAction: (String, AiProposedAction) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var quickInput by remember { mutableStateOf("") }
    val familyName = uiState.activeFamily?.name ?: "Family Kitchen"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .testTag("ai_quick_bottom_sheet"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = FamilyFeastThemeTokens.extended.aiAccent,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "AI Chef",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        onDismiss()
                        onExpandFullScreen()
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("ai_sheet_expand_btn"),
                ) {
                    Icon(Icons.Rounded.OpenInFull, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Expand", maxLines = 1, softWrap = false)
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 340.dp),
            ) {
                if (uiState.messages.isEmpty()) {
                    item {
                        AiWelcomeEmptyState(
                            familyName = familyName,
                            onQuickPromptClick = { onSendMessage(it) },
                            onUploadPhotoClick = {
                                onDismiss()
                                onExpandFullScreen()
                            },
                        )
                    }
                } else {
                    items(uiState.messages.takeLast(6), key = { it.id }) { msg ->
                        AiMessageBubble(
                            message = msg,
                            onOpenCookbookRecipe = { id ->
                                onDismiss()
                                onOpenCookbookRecipe(id)
                            },
                            onApproveAction = { onApproveProposedAction(msg.id, it) },
                            onRejectAction = { onRejectProposedAction(msg.id, it) },
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = quickInput,
                    onValueChange = { quickInput = it },
                    placeholder = {
                        Text(
                            "Ask AI Chef...",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_quick_input"),
                )
                Button(
                    onClick = {
                        if (quickInput.isNotBlank()) {
                            onSendMessage(quickInput)
                            quickInput = ""
                        }
                    },
                    enabled = !uiState.isGenerating && quickInput.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier.testTag("ai_quick_send_btn"),
                ) {
                    Text(if (uiState.isGenerating) "..." else "Ask", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun AiConversationHistoryDialog(
    conversations: List<AiConversationRecord>,
    activeId: String?,
    onSelect: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Conversation History") },
        text = {
            if (conversations.isEmpty()) {
                Text("No saved kitchen conversations in this family workspace yet.")
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 320.dp),
                ) {
                    items(conversations, key = { it.id }) { conv ->
                        val isActive = conv.id == activeId
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isActive) FamilyFeastThemeTokens.extended.aiAccent.copy(alpha = 0.18f)
                            else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(conv.id) },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = conv.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${conv.messageCount} messages • ${conv.modelName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onDelete(conv.id) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete conversation",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun PantryInventoryDialog(
    familyName: String,
    items: List<PantryItem>,
    canEdit: Boolean,
    onAddItem: (name: String, qty: Double?, unit: String) -> Unit,
    onRemoveItem: (PantryItem) -> Unit,
    onAskPantryMeals: () -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$familyName Pantry (${items.size})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (canEdit) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = { Text("Ingredient (e.g. Paneer)", maxLines = 1, softWrap = false) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = qty,
                            onValueChange = { qty = it },
                            placeholder = { Text("Qty", maxLines = 1, softWrap = false) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = unit,
                            onValueChange = { unit = it },
                            placeholder = { Text("Unit", maxLines = 1, softWrap = false) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                onAddItem(name, qty.toDoubleOrNull(), unit)
                                name = ""
                                qty = ""
                                unit = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add to Pantry", maxLines = 1, softWrap = false)
                    }
                    HorizontalDivider()
                }
                if (items.isEmpty()) {
                    Text(
                        text = "No pantry ingredients logged yet. Add what you have on hand so AI Chef can match recipes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.heightIn(max = 220.dp),
                    ) {
                        items(items, key = { it.id }) { item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                val qtyText = item.quantity?.let { "${it.toString().removeSuffix(".0")} ${item.unit}".trim() }.orEmpty()
                                Text(
                                    text = if (qtyText.isNotBlank()) "${item.name} ($qtyText)" else item.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                if (canEdit) {
                                    IconButton(
                                        onClick = { onRemoveItem(item) },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove item", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (items.isNotEmpty()) {
                Button(onClick = onAskPantryMeals) { Text("Suggest Meals") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
