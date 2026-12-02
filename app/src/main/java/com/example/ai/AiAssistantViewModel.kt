package com.example.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.ImageProcessor
import com.example.core.ProcessedImage
import com.example.data.model.AiMealPlanProposalSlot
import com.example.data.model.CurrencyOption
import com.example.data.model.FamilyRole
import com.example.data.model.FamilyWorkspace
import com.example.data.model.LeftoverItem
import com.example.data.model.MealPlanItem
import com.example.data.model.Recipe
import com.example.data.model.RecipeCollection
import com.example.data.model.RecipeDraftInput
import com.example.data.model.RecipeStatus
import com.example.data.model.ShoppingList
import com.example.data.model.UserProfile
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class PendingAiTurn(
    val text: String,
    val modality: String,
    val attachedImages: List<ProcessedImage>,
)

data class AiAssistantUiState(
    val activeFamily: FamilyWorkspace? = null,
    val currentUserRole: FamilyRole = FamilyRole.VIEWER,
    val isLoadingHistory: Boolean = false,
    val isGenerating: Boolean = false,
    val conversations: List<AiConversationRecord> = emptyList(),
    val activeConversation: AiConversationRecord? = null,
    val messages: List<AiMessageRecord> = emptyList(),
    val activeDraft: AiRecipeDraft? = null,
    val attachedPhotos: List<ProcessedImage> = emptyList(),
    val pantryItems: List<PantryItem> = emptyList(),
    val recentActionLogs: List<AiActionLogRecord> = emptyList(),
    val voiceTranscriptDraft: String = "",
    val selectedVoiceLanguage: String = "en-US",
    val isVoiceListening: Boolean = false,
    val lastFailedTurn: PendingAiTurn? = null,
    val sessionPromptTokens: Int = 0,
    val sessionCompletionTokens: Int = 0,
    val sessionRequests: Int = 0,
    val remainingHourlyQuota: Int = 30,
    val errorMessage: String? = null,
    val statusBanner: String? = null,
) {
    val canMutateRecipes: Boolean
        get() = currentUserRole == FamilyRole.OWNER || currentUserRole == FamilyRole.EDITOR

    val totalSessionTokens: Int
        get() = sessionPromptTokens + sessionCompletionTokens
}

/**
 * Production orchestrator for the Family Feast AI Kitchen Agent.
 *
 * Coordinates:
 * - Replaceable [AiProvider] (defaults to live [FirebaseGeminiAiProvider] via Firebase AI Logic)
 * - Strict active-family context isolation & role-based tool validation ([AiToolRegistry])
 * - Rolling conversation summarization ([AiContextBuilder])
 * - Multi-photo vision extraction & voice transcript review
 * - Live editable recipe draft with manual-edit lock protection
 * - Explicit human-in-the-loop approval / rejection gates for every write action
 * - Per-user rate limiting, token accounting, usage logging, and error retry recovery
 */
class AiAssistantViewModel(
    val currentUserId: String,
    private val repository: AiRepository,
    private val provider: AiProvider = FirebaseGeminiAiProvider(),
    private val rateLimiter: AiRateLimiter = AiRateLimiter(provider.config),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AiAssistantUiState(remainingHourlyQuota = provider.config.maxHourlyRequestsPerUser)
    )
    val uiState: StateFlow<AiAssistantUiState> = _uiState.asStateFlow()

    private var boundProfile: UserProfile? = null
    private var boundRecipes: List<Recipe> = emptyList()
    private var boundCollections: List<RecipeCollection> = emptyList()
    private var boundMealPlanItems: List<MealPlanItem> = emptyList()
    private var boundLeftoverItems: List<LeftoverItem> = emptyList()
    private var boundShoppingLists: List<ShoppingList> = emptyList()
    private var boundDefaultCurrency: String = CurrencyOption.INR.code

    // -------------------------------------------------------------------------
    // Workspace Context Binding (Zero Cross-Family Bleed)
    // -------------------------------------------------------------------------
    fun bindSmartKitchenContext(
        pantryItems: List<PantryItem>,
        mealPlanItems: List<MealPlanItem>,
        leftoverItems: List<LeftoverItem>,
        shoppingLists: List<ShoppingList>,
        defaultCurrency: String = CurrencyOption.INR.code,
    ) {
        boundMealPlanItems = mealPlanItems
        boundLeftoverItems = leftoverItems
        boundShoppingLists = shoppingLists
        boundDefaultCurrency = defaultCurrency
        if (pantryItems.isNotEmpty()) {
            _uiState.update { it.copy(pantryItems = pantryItems) }
        }
    }

    fun bindWorkspace(
        family: FamilyWorkspace?,
        profile: UserProfile?,
        role: FamilyRole,
        recipes: List<Recipe>,
        collections: List<RecipeCollection>,
    ) {
        val prevFamilyId = _uiState.value.activeFamily?.id
        boundProfile = profile
        boundRecipes = recipes
        boundCollections = collections

        if (prevFamilyId == family?.id) {
            _uiState.update {
                it.copy(
                    activeFamily = family,
                    currentUserRole = role,
                    remainingHourlyQuota = rateLimiter.remainingHourly(rateLimitKey(family?.id)),
                )
            }
            return
        }

        // Family switched or cleared: IMMEDIATELY wipe prior family conversations, messages, draft & pantry!
        _uiState.update {
            AiAssistantUiState(
                activeFamily = family,
                currentUserRole = role,
                isLoadingHistory = family != null,
                selectedVoiceLanguage = it.selectedVoiceLanguage,
                remainingHourlyQuota = rateLimiter.remainingHourly(rateLimitKey(family?.id)),
            )
        }

        if (family != null) {
            loadWorkspaceAiData(family.id)
        }
    }

    private fun rateLimitKey(familyId: String?): String = "${currentUserId}_${familyId.orEmpty()}"

    private fun loadWorkspaceAiData(familyId: String) {
        viewModelScope.launch {
            val conversations = repository.loadConversations(familyId, currentUserId)
            val pantry = repository.loadPantryItems(familyId)
            val firstConv = conversations.firstOrNull()
            val messages = if (firstConv != null) {
                repository.loadMessages(familyId, currentUserId, firstConv.id)
            } else {
                emptyList()
            }
            val draft = if (firstConv != null && firstConv.activeDraftId.isNotBlank()) {
                repository.loadDraft(familyId, currentUserId, firstConv.activeDraftId)
            } else {
                null
            }

            // Guard against rapid workspace switching completing out-of-order
            if (_uiState.value.activeFamily?.id != familyId) return@launch

            _uiState.update {
                it.copy(
                    isLoadingHistory = false,
                    conversations = conversations,
                    activeConversation = firstConv,
                    messages = messages,
                    activeDraft = draft,
                    pantryItems = pantry,
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // Conversation Lifecycle (New / Select / Clear / Delete)
    // -------------------------------------------------------------------------
    fun startNewConversation() {
        _uiState.update {
            it.copy(
                activeConversation = null,
                messages = emptyList(),
                activeDraft = null,
                attachedPhotos = emptyList(),
                voiceTranscriptDraft = "",
                lastFailedTurn = null,
                errorMessage = null,
                statusBanner = "Started a fresh kitchen conversation",
            )
        }
    }

    fun selectConversation(conversationId: String) {
        val familyId = _uiState.value.activeFamily?.id ?: return
        val target = _uiState.value.conversations.firstOrNull { it.id == conversationId } ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingHistory = true, errorMessage = null) }
            val msgs = repository.loadMessages(familyId, currentUserId, target.id)
            val draft = if (target.activeDraftId.isNotBlank()) {
                repository.loadDraft(familyId, currentUserId, target.activeDraftId)
            } else null
            if (_uiState.value.activeFamily?.id != familyId) return@launch
            _uiState.update {
                it.copy(
                    isLoadingHistory = false,
                    activeConversation = target,
                    messages = msgs,
                    activeDraft = draft,
                    attachedPhotos = emptyList(),
                    lastFailedTurn = null,
                )
            }
        }
    }

    fun deleteConversation(conversationId: String) {
        val familyId = _uiState.value.activeFamily?.id ?: return
        viewModelScope.launch {
            repository.deleteConversation(familyId, currentUserId, conversationId)
            val remaining = _uiState.value.conversations.filterNot { it.id == conversationId }
            val deletedActive = _uiState.value.activeConversation?.id == conversationId
            _uiState.update { state ->
                state.copy(
                    conversations = remaining,
                    activeConversation = if (deletedActive) null else state.activeConversation,
                    messages = if (deletedActive) emptyList() else state.messages,
                    activeDraft = if (deletedActive) null else state.activeDraft,
                    statusBanner = "Conversation deleted",
                )
            }
        }
    }

    fun clearActiveConversation() {
        val current = _uiState.value.activeConversation
        if (current != null) {
            deleteConversation(current.id)
        } else {
            startNewConversation()
        }
    }

    // -------------------------------------------------------------------------
    // Multimodal Inputs (Photos, Voice, Pantry)
    // -------------------------------------------------------------------------
    fun attachPhotos(newPhotos: List<ProcessedImage>) {
        if (newPhotos.isEmpty()) return
        val maxImgs = provider.config.maxImagesPerRequest
        _uiState.update { state ->
            val combined = (state.attachedPhotos + newPhotos).take(maxImgs)
            state.copy(
                attachedPhotos = combined,
                statusBanner = "Attached ${combined.size} photo(s) for recipe extraction",
                errorMessage = null,
            )
        }
    }

    fun removeAttachedPhoto(index: Int) {
        _uiState.update { state ->
            if (index !in state.attachedPhotos.indices) state
            else state.copy(attachedPhotos = state.attachedPhotos.toMutableList().apply { removeAt(index) })
        }
    }

    fun setVoiceLanguage(languageTag: String) {
        _uiState.update { it.copy(selectedVoiceLanguage = languageTag) }
    }

    fun updateVoiceListening(listening: Boolean) {
        _uiState.update { it.copy(isVoiceListening = listening) }
    }

    fun updateVoiceTranscriptDraft(transcript: String) {
        _uiState.update { it.copy(voiceTranscriptDraft = transcript) }
    }

    fun clearVoiceTranscriptDraft() {
        _uiState.update { it.copy(voiceTranscriptDraft = "") }
    }

    fun addPantryItem(name: String, quantity: Double?, unit: String, category: String = "Pantry") {
        val familyId = _uiState.value.activeFamily?.id ?: return
        if (!_uiState.value.canMutateRecipes) {
            _uiState.update { it.copy(errorMessage = "Viewer accounts cannot edit pantry inventory.") }
            return
        }
        viewModelScope.launch {
            repository.addPantryItem(familyId, currentUserId, name, quantity, unit, category)
                .onSuccess { item ->
                    _uiState.update { state ->
                        state.copy(
                            pantryItems = listOf(item) + state.pantryItems,
                            statusBanner = "Added ${item.name} to pantry",
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Could not add pantry item.") }
                }
        }
    }

    fun removePantryItem(item: PantryItem) {
        val familyId = _uiState.value.activeFamily?.id ?: return
        if (!_uiState.value.canMutateRecipes) return
        viewModelScope.launch {
            repository.removePantryItem(familyId, item.id).onSuccess {
                _uiState.update { state ->
                    state.copy(pantryItems = state.pantryItems.filterNot { it.id == item.id })
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Core AI Turn Orchestration (Text + Voice + Multi-Photo + Tools)
    // -------------------------------------------------------------------------
    fun sendMessage(
        rawText: String,
        modality: String = "text",
        overrideImages: List<ProcessedImage>? = null,
    ) {
        val state = _uiState.value
        val family = state.activeFamily ?: run {
            _uiState.update { it.copy(errorMessage = "Select or create a family kitchen first.") }
            return
        }
        val photos = overrideImages ?: state.attachedPhotos
        val cleanText = rawText.trim()
        if (cleanText.isBlank() && photos.isEmpty()) return
        if (state.isGenerating) return

        val effectivePrompt = cleanText.ifBlank {
            "Extract the complete recipe from the attached photo(s), highlighting any unclear handwriting without guessing."
        }
        val effectiveModality = when {
            photos.isNotEmpty() && cleanText.isNotBlank() -> "multimodal"
            photos.isNotEmpty() -> "image"
            modality == "voice" -> "voice"
            else -> "text"
        }

        // Rate limit check before hitting AI provider
        val rlKey = rateLimitKey(family.id)
        rateLimiter.checkAndConsume(rlKey, isVision = photos.isNotEmpty()).onFailure { err ->
            _uiState.update {
                it.copy(
                    errorMessage = err.message ?: "Rate limit reached.",
                    remainingHourlyQuota = rateLimiter.remainingHourly(rlKey),
                )
            }
            return
        }

        val pendingTurn = PendingAiTurn(effectivePrompt, effectiveModality, photos)

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    attachedPhotos = emptyList(),
                    voiceTranscriptDraft = "",
                    lastFailedTurn = null,
                    errorMessage = null,
                    remainingHourlyQuota = rateLimiter.remainingHourly(rlKey),
                )
            }

            // Ensure conversation exists
            val conversation = state.activeConversation ?: repository.createConversation(
                familyId = family.id,
                userId = currentUserId,
                title = effectivePrompt.take(48),
                provider = provider.config.providerId,
                modelName = provider.config.chatModelName,
            )

            val userMsg = AiMessageRecord(
                id = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                familyId = family.id,
                conversationId = conversation.id,
                userId = currentUserId,
                role = "user",
                content = effectivePrompt,
                inputModality = effectiveModality,
                attachedImageCount = photos.size,
                createdAt = Timestamp.now(),
            )

            val messagesWithUser = _uiState.value.messages + userMsg
            _uiState.update { current ->
                val updatedList = if (current.conversations.any { it.id == conversation.id }) {
                    current.conversations
                } else {
                    listOf(conversation) + current.conversations
                }
                current.copy(
                    activeConversation = conversation,
                    conversations = updatedList,
                    messages = messagesWithUser,
                )
            }
            repository.saveMessage(userMsg)

            val authContext = AiContextBuilder.buildAuthorizedContext(
                family = family,
                profile = boundProfile,
                userId = currentUserId,
                role = state.currentUserRole,
                recipes = boundRecipes,
                collections = boundCollections,
                pantryItems = _uiState.value.pantryItems,
                mealPlanItems = boundMealPlanItems,
                leftoverItems = boundLeftoverItems,
                shoppingLists = boundShoppingLists,
                defaultCurrency = boundDefaultCurrency,
            )

            val (rollingSummary, recentWindow) = AiContextBuilder.buildWindowedHistory(
                messages = messagesWithUser.dropLast(1),
                existingSummary = conversation.contextSummary,
            )

            val bitmaps = photos.mapNotNull { ImageProcessor.decodeDataUriToBitmap(it.dataUri) }
            val requestType = when {
                bitmaps.isNotEmpty() -> "vision_ocr"
                effectiveModality == "voice" -> "voice_extract"
                else -> "chat"
            }

            try {
                val systemPrompt = AiPromptManager.buildSystemPrompt(authContext)
                val contextBlock = AiPromptManager.buildContextBlock(
                    context = authContext,
                    activeDraft = _uiState.value.activeDraft,
                    rollingSummary = rollingSummary,
                )
                val wrappedPrompt = AiPromptManager.wrapUserTurnPrompt(
                    userText = effectivePrompt,
                    modality = effectiveModality,
                    attachedImageCount = bitmaps.size,
                )

                val firstResponse = provider.generateStructuredTurn(
                    AiProviderRequest(
                        systemPrompt = systemPrompt,
                        contextBlock = contextBlock,
                        recentMessages = recentWindow,
                        userPrompt = wrappedPrompt,
                        images = bitmaps,
                        requestType = requestType,
                    )
                )

                var totalPromptTokens = firstResponse.promptTokens
                var totalCompletionTokens = firstResponse.completionTokens
                var totalLatency = firstResponse.latencyMs
                val structured = firstResponse.structured

                // Execute all requested authorized tools with RBAC + family scoping + audit logs
                val executedToolOutputs = mutableListOf<AiToolExecutionOutput>()
                val toolNamesUsed = mutableListOf<String>()
                val toolMealSuggestions = mutableListOf<AiMealSuggestion>()
                val toolShoppingProposals = mutableListOf<AiShoppingProposalItem>()
                val toolMealPlanSlots = mutableListOf<AiMealPlanProposalSlot>()
                val toolNotes = mutableListOf<String>()

                for (toolReq in structured.requestedTools.take(4)) {
                    val out = AiToolRegistry.executeTool(
                        request = toolReq,
                        context = authContext,
                        conversationId = conversation.id,
                        activeDraft = _uiState.value.activeDraft,
                        userExplicitlyApproved = false,
                    )
                    executedToolOutputs.add(out)
                    toolNamesUsed.add(toolReq.toolName)
                    repository.logAction(out.actionLog)
                    if (out.result.mealSuggestions.isNotEmpty()) {
                        toolMealSuggestions.addAll(out.result.mealSuggestions)
                    }
                    if (out.result.shoppingProposals.isNotEmpty()) {
                        toolShoppingProposals.addAll(out.result.shoppingProposals)
                    }
                    if (out.result.mealPlanSlots.isNotEmpty()) {
                        toolMealPlanSlots.addAll(out.result.mealPlanSlots)
                    }
                    if (!out.result.authorized && !out.result.errorMessage.isNullOrBlank()) {
                        toolNotes.add(out.result.errorMessage)
                    } else if (out.result.structuredData.isNotBlank() && toolReq.toolName in setOf(
                            "scale_recipe_servings",
                            "suggest_ingredient_substitutions",
                            "read_pantry_inventory",
                            "retrieve_family_food_preferences",
                            "find_expiring_ingredient_recipes",
                            "suggest_leftover_recipes",
                            "identify_low_stock_items",
                        )
                    ) {
                        toolNotes.add(out.result.structuredData)
                    }
                }

                // Merge structured recipe draft patch while STRICTLY preserving user manual edits
                var updatedDraft = _uiState.value.activeDraft
                val incomingPatch = structured.recipeDraftPatch
                if (incomingPatch != null) {
                    if (authContext.userRole == FamilyRole.OWNER || authContext.userRole == FamilyRole.EDITOR) {
                        val photoUris = photos.map { it.dataUri }
                        val patchWithPhotos = incomingPatch.copy(
                            attachedPhotoDataUris = (incomingPatch.attachedPhotoDataUris + photoUris).distinct().take(4),
                        )
                        updatedDraft = AiToolRegistry.mergeDraftPreservingManualEdits(
                            existing = updatedDraft,
                            patch = patchWithPhotos,
                            familyId = family.id,
                            userId = currentUserId,
                            conversationId = conversation.id,
                        )
                        repository.upsertDraft(updatedDraft, canWriteDrafts = true)
                    } else {
                        toolNotes.add("Viewer accounts cannot create or save recipe drafts in ${family.name}.")
                    }
                }

                // Combine tool-verified cookbook suggestions + AI suggestions (never fabricating existingRecipeId)
                val validRecipeIds = authContext.recipes.map { it.id }.toSet()
                val sanitizedAiSuggestions = structured.mealSuggestions.map { s ->
                    if (s.isExistingFamilyRecipe && s.existingRecipeId in validRecipeIds) {
                        s
                    } else {
                        s.copy(isExistingFamilyRecipe = false, existingRecipeId = "")
                    }
                }
                val combinedSuggestions = (toolMealSuggestions + sanitizedAiSuggestions)
                    .distinctBy { "${it.isExistingFamilyRecipe}|${it.title.lowercase()}" }
                    .take(8)

                // Build proposed action card (always requires explicit user approval before mutating!)
                val effectiveProposedAction: AiProposedAction? = when {
                    toolMealPlanSlots.isNotEmpty() && _uiState.value.canMutateRecipes -> AiProposedAction(
                        type = AiProposedActionType.APPLY_MEAL_PLAN,
                        title = "Review & Approve Meal Plan (${toolMealPlanSlots.size} meals)",
                        summary = "Review saved cookbook recipes vs new AI meal ideas below. Nothing is scheduled until you tap Approve.",
                        mealPlanSlots = toolMealPlanSlots,
                    )
                    toolShoppingProposals.isNotEmpty() && _uiState.value.canMutateRecipes -> AiProposedAction(
                        type = AiProposedActionType.ADD_SHOPPING_ITEMS,
                        title = "Add ${toolShoppingProposals.size} items to Shopping List",
                        summary = "Review and approve adding these scaled ingredients to ${family.name}'s shopping list.",
                        shoppingItems = toolShoppingProposals,
                    )
                    structured.proposedAction != null -> {
                        val prop = structured.proposedAction
                        if ((prop.type == AiProposedActionType.SAVE_RECIPE_DRAFT ||
                                prop.type == AiProposedActionType.PUBLISH_RECIPE ||
                                prop.type == AiProposedActionType.ADD_SHOPPING_ITEMS ||
                                prop.type == AiProposedActionType.CREATE_SHOPPING_LIST ||
                                prop.type == AiProposedActionType.APPLY_MEAL_PLAN) &&
                            !_uiState.value.canMutateRecipes
                        ) {
                            null
                        } else {
                            prop
                        }
                    }
                    else -> null
                }

                // Append deterministic tool output details when useful (e.g. scaled quantities / pantry list)
                val finalAssistantText = buildString {
                    append(structured.assistantMessage)
                    if (toolNotes.isNotEmpty()) {
                        appendLine()
                        appendLine()
                        toolNotes.distinct().forEach { appendLine(it) }
                    }
                }.trim()

                val assistantMsg = AiMessageRecord(
                    id = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                    familyId = family.id,
                    conversationId = conversation.id,
                    userId = currentUserId,
                    role = "assistant",
                    content = finalAssistantText,
                    inputModality = "text",
                    toolNames = toolNamesUsed.distinct(),
                    uncertainNotes = structured.uncertainFields,
                    mealSuggestions = combinedSuggestions,
                    proposedAction = effectiveProposedAction,
                    followUpQuestion = structured.followUpQuestion,
                    promptTokens = totalPromptTokens,
                    completionTokens = totalCompletionTokens,
                    createdAt = Timestamp.now(),
                )

                repository.saveMessage(assistantMsg)

                val updatedConv = conversation.copy(
                    title = if (conversation.messageCount == 0 && updatedDraft?.title?.isNotBlank() == true) {
                        updatedDraft.title.take(80)
                    } else {
                        conversation.title
                    },
                    contextSummary = rollingSummary,
                    activeDraftId = updatedDraft?.id ?: conversation.activeDraftId,
                    messageCount = messagesWithUser.size + 1,
                    provider = firstResponse.providerId,
                    modelName = firstResponse.modelName,
                    updatedAt = Timestamp.now(),
                )
                repository.updateConversation(updatedConv)

                val usageLog = AiUsageLogRecord(
                    id = "usg_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                    familyId = family.id,
                    userId = currentUserId,
                    conversationId = conversation.id,
                    provider = firstResponse.providerId,
                    modelName = firstResponse.modelName,
                    requestType = requestType,
                    promptTokens = totalPromptTokens,
                    completionTokens = totalCompletionTokens,
                    totalTokens = totalPromptTokens + totalCompletionTokens,
                    estimatedCostUsd = provider.config.estimateCostUsd(totalPromptTokens, totalCompletionTokens),
                    latencyMs = totalLatency,
                    success = true,
                    errorCode = "",
                )
                repository.logUsage(usageLog)

                // Guard against workspace switch mid-request
                if (_uiState.value.activeFamily?.id != family.id) return@launch

                _uiState.update { current ->
                    current.copy(
                        isGenerating = false,
                        activeConversation = updatedConv,
                        conversations = current.conversations.map {
                            if (it.id == updatedConv.id) updatedConv else it
                        },
                        messages = current.messages + assistantMsg,
                        activeDraft = updatedDraft,
                        recentActionLogs = (executedToolOutputs.map { it.actionLog } + current.recentActionLogs).take(30),
                        sessionPromptTokens = current.sessionPromptTokens + totalPromptTokens,
                        sessionCompletionTokens = current.sessionCompletionTokens + totalCompletionTokens,
                        sessionRequests = current.sessionRequests + 1,
                        remainingHourlyQuota = rateLimiter.remainingHourly(rlKey),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val friendly = when (e) {
                    is AiInvalidOutputException -> "The AI returned an incomplete structure. Tap Retry to try again."
                    is AiRateLimitExceededException -> e.message ?: "Rate limit reached."
                    else -> e.message?.takeIf { it.isNotBlank() }
                        ?: "AI Kitchen Agent could not respond right now. Your conversation is saved—tap Retry."
                }
                repository.logUsage(
                    AiUsageLogRecord(
                        id = "usg_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                        familyId = family.id,
                        userId = currentUserId,
                        conversationId = conversation.id,
                        provider = provider.config.providerId,
                        modelName = provider.config.chatModelName,
                        requestType = requestType,
                        success = false,
                        errorCode = e.javaClass.simpleName.take(80),
                    )
                )
                if (_uiState.value.activeFamily?.id != family.id) return@launch
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        lastFailedTurn = pendingTurn,
                        errorMessage = friendly,
                    )
                }
            } finally {
                bitmaps.forEach { runCatching { it.recycle() } }
            }
        }
    }

    fun retryLastFailedTurn() {
        val pending = _uiState.value.lastFailedTurn ?: return
        sendMessage(
            rawText = pending.text,
            modality = pending.modality,
            overrideImages = pending.attachedImages,
        )
    }

    // -------------------------------------------------------------------------
    // Dynamic Editable Recipe Draft Mutations (Locks Manually Edited Fields)
    // -------------------------------------------------------------------------
    private fun mutateDraft(fieldKey: String, transform: (AiRecipeDraft) -> AiRecipeDraft) {
        val state = _uiState.value
        val family = state.activeFamily ?: return
        if (!state.canMutateRecipes) {
            _uiState.update { it.copy(errorMessage = "Viewer accounts cannot edit recipe drafts.") }
            return
        }
        val base = state.activeDraft ?: AiRecipeDraft(
            familyId = family.id,
            userId = currentUserId,
            conversationId = state.activeConversation?.id.orEmpty(),
            status = AiDraftStatus.COLLECTING,
        )
        val transformed = transform(base)
        val updated = transformed.copy(
            manuallyEditedFields = transformed.manuallyEditedFields + fieldKey,
            fieldProvenance = transformed.fieldProvenance + (fieldKey to FieldProvenance.CONFIRMED_BY_USER),
            uncertainFields = transformed.uncertainFields.filterNot { it.equals(fieldKey, ignoreCase = true) },
        )
        _uiState.update { it.copy(activeDraft = updated) }
        viewModelScope.launch {
            repository.upsertDraft(updated, canWriteDrafts = true)
        }
    }

    fun updateDraftTitle(value: String) = mutateDraft("title") { it.copy(title = value.take(120)) }
    fun updateDraftDescription(value: String) = mutateDraft("shortDescription") { it.copy(shortDescription = value.take(400)) }
    fun updateDraftCuisine(value: String) = mutateDraft("cuisine") { it.copy(cuisine = value.take(60)) }
    fun updateDraftCategory(value: String) = mutateDraft("mealCategory") { it.copy(mealCategory = value.take(60)) }
    fun updateDraftPrepMinutes(value: Int?) = mutateDraft("prepMinutes") { it.copy(prepMinutes = value?.coerceIn(0, 2880)) }
    fun updateDraftCookMinutes(value: Int?) = mutateDraft("cookMinutes") { it.copy(cookMinutes = value?.coerceIn(0, 2880)) }
    fun updateDraftServings(value: Double?) = mutateDraft("servings") { it.copy(servings = value?.coerceIn(0.5, 100.0)) }
    fun updateDraftDifficulty(value: String) = mutateDraft("difficulty") { it.copy(difficulty = value) }
    fun updateDraftStory(value: String) = mutateDraft("familyStory") { it.copy(familyStory = value.take(2000)) }
    fun updateDraftSource(value: String) = mutateDraft("sourceInfo") { it.copy(sourceInfo = value.take(300)) }
    fun updateDraftTags(tags: List<String>) = mutateDraft("tags") { it.copy(tags = tags.take(20)) }
    fun updateDraftDietary(labels: List<String>) = mutateDraft("dietaryLabels") { it.copy(dietaryLabels = labels.take(15)) }

    fun addDraftIngredient(name: String, quantity: Double?, unit: String, prepNote: String = "") {
        val clean = name.trim()
        if (clean.isBlank()) return
        mutateDraft("ingredients") { draft ->
            val newIng = AiIngredientDraft(
                name = clean.take(120),
                quantity = quantity?.takeIf { it > 0.0 },
                unit = unit.trim().take(24),
                prepNote = prepNote.trim().take(160),
                provenance = FieldProvenance.CONFIRMED_BY_USER,
            )
            draft.copy(ingredients = draft.ingredients + newIng)
        }
    }

    fun updateDraftIngredient(index: Int, updatedIng: AiIngredientDraft) {
        mutateDraft("ingredients") { draft ->
            if (index !in draft.ingredients.indices) draft
            else {
                val list = draft.ingredients.toMutableList()
                list[index] = updatedIng.copy(
                    provenance = FieldProvenance.CONFIRMED_BY_USER,
                    uncertainNote = "",
                )
                draft.copy(ingredients = list)
            }
        }
    }

    fun removeDraftIngredient(index: Int) {
        mutateDraft("ingredients") { draft ->
            if (index !in draft.ingredients.indices) draft
            else draft.copy(ingredients = draft.ingredients.toMutableList().apply { removeAt(index) })
        }
    }

    fun addDraftStep(instruction: String, durationMinutes: Int? = null) {
        val clean = instruction.trim()
        if (clean.isBlank()) return
        mutateDraft("steps") { draft ->
            val newStep = AiStepDraft(
                stepNumber = draft.steps.size + 1,
                instruction = clean.take(1000),
                durationMinutes = durationMinutes?.takeIf { it in 1..1440 },
                provenance = FieldProvenance.CONFIRMED_BY_USER,
            )
            draft.copy(steps = draft.steps + newStep)
        }
    }

    fun updateDraftStep(index: Int, instruction: String, durationMinutes: Int? = null) {
        mutateDraft("steps") { draft ->
            if (index !in draft.steps.indices) draft
            else {
                val list = draft.steps.toMutableList()
                list[index] = list[index].copy(
                    instruction = instruction.take(1000),
                    durationMinutes = durationMinutes?.takeIf { it in 1..1440 },
                    provenance = FieldProvenance.CONFIRMED_BY_USER,
                    uncertainNote = "",
                )
                draft.copy(steps = list)
            }
        }
    }

    fun removeDraftStep(index: Int) {
        mutateDraft("steps") { draft ->
            if (index !in draft.steps.indices) draft
            else {
                val list = draft.steps.toMutableList().apply { removeAt(index) }
                    .mapIndexed { i, step -> step.copy(stepNumber = i + 1) }
                draft.copy(steps = list)
            }
        }
    }

    fun discardActiveDraft() {
        val draft = _uiState.value.activeDraft ?: return
        val discarded = draft.copy(status = AiDraftStatus.DISCARDED)
        _uiState.update { it.copy(activeDraft = null, statusBanner = "Discarded recipe draft") }
        viewModelScope.launch {
            repository.upsertDraft(discarded, canWriteDrafts = _uiState.value.canMutateRecipes)
        }
    }

    // -------------------------------------------------------------------------
    // Explicit Human-in-the-Loop Action Approval & Rejection Gates
    // -------------------------------------------------------------------------
    fun saveActiveDraftToCookbook(
        targetStatus: RecipeStatus,
        onPersistRecipe: (RecipeDraftInput, (String) -> Unit) -> Unit,
    ) {
        val state = _uiState.value
        val family = state.activeFamily ?: return
        val draft = state.activeDraft ?: return
        if (!state.canMutateRecipes) {
            _uiState.update { it.copy(errorMessage = "Viewer accounts cannot save or publish recipes.") }
            return
        }
        if (draft.title.trim().length < 2) {
            _uiState.update { it.copy(errorMessage = "Give your recipe a title (at least 2 characters) before saving.") }
            return
        }
        if (targetStatus == RecipeStatus.PUBLISHED && !draft.isPublishReady()) {
            _uiState.update {
                it.copy(errorMessage = "Add at least 1 ingredient and 1 cooking step before publishing, or Save as Draft.")
            }
            return
        }

        val contributor = boundProfile?.displayName?.ifBlank { "Family Chef" } ?: "Family Chef"
        val recipeInput = draft.toRecipeDraftInput(contributorName = contributor, targetStatus = targetStatus)

        onPersistRecipe(recipeInput) { savedRecipeId ->
            val nextAiStatus = if (targetStatus == RecipeStatus.PUBLISHED) {
                AiDraftStatus.PUBLISHED
            } else {
                AiDraftStatus.SAVED_DRAFT
            }
            val updatedDraft = draft.copy(status = nextAiStatus, linkedRecipeId = savedRecipeId)
            _uiState.update {
                it.copy(
                    activeDraft = updatedDraft,
                    statusBanner = if (targetStatus == RecipeStatus.PUBLISHED) {
                        "Published \"${recipeInput.title}\" to ${family.name}'s cookbook!"
                    } else {
                        "Saved \"${recipeInput.title}\" as a draft in ${family.name}."
                    },
                )
            }
            viewModelScope.launch {
                repository.upsertDraft(updatedDraft, canWriteDrafts = true)
                repository.logAction(
                    AiActionLogRecord(
                        familyId = family.id,
                        userId = currentUserId,
                        conversationId = state.activeConversation?.id.orEmpty(),
                        recipeId = savedRecipeId,
                        toolName = if (targetStatus == RecipeStatus.PUBLISHED) "publish_recipe" else "save_recipe_draft",
                        actionStatus = "approved",
                        actorRole = state.currentUserRole.wireValue,
                        summary = "User explicitly approved ${targetStatus.label}: \"${recipeInput.title}\"",
                    )
                )
            }
        }
    }

    fun approveProposedAction(
        messageId: String,
        action: AiProposedAction,
        onPersistRecipe: (RecipeDraftInput, (String) -> Unit) -> Unit,
        onAddShoppingItems: (List<AiShoppingProposalItem>, () -> Unit) -> Unit,
        onSavePreference: (key: String, value: String) -> Unit,
        onApplyMealPlan: (List<AiMealPlanProposalSlot>, () -> Unit) -> Unit = { _, done -> done() },
    ) {
        val state = _uiState.value
        val family = state.activeFamily ?: return

        when (action.type) {
            AiProposedActionType.SAVE_RECIPE_DRAFT -> {
                saveActiveDraftToCookbook(RecipeStatus.DRAFT, onPersistRecipe)
                markProposalDecision(messageId, AiProposalDecision.APPROVED)
            }
            AiProposedActionType.PUBLISH_RECIPE -> {
                saveActiveDraftToCookbook(RecipeStatus.PUBLISHED, onPersistRecipe)
                markProposalDecision(messageId, AiProposalDecision.APPROVED)
            }
            AiProposedActionType.ADD_SHOPPING_ITEMS,
            AiProposedActionType.CREATE_SHOPPING_LIST -> {
                if (!state.canMutateRecipes) {
                    _uiState.update { it.copy(errorMessage = "Viewer accounts cannot add shopping items.") }
                    return
                }
                if (action.shoppingItems.isEmpty()) return
                onAddShoppingItems(action.shoppingItems) {
                    markProposalDecision(messageId, AiProposalDecision.APPROVED)
                    _uiState.update {
                        it.copy(statusBanner = "Approved & added ${action.shoppingItems.size} item(s) to shopping list")
                    }
                    viewModelScope.launch {
                        repository.logAction(
                            AiActionLogRecord(
                                familyId = family.id,
                                userId = currentUserId,
                                conversationId = state.activeConversation?.id.orEmpty(),
                                toolName = "add_approved_shopping_items",
                                actionStatus = "approved",
                                actorRole = state.currentUserRole.wireValue,
                                summary = "User approved adding ${action.shoppingItems.size} shopping items.",
                            )
                        )
                    }
                }
            }
            AiProposedActionType.APPLY_MEAL_PLAN -> {
                if (!state.canMutateRecipes) {
                    _uiState.update { it.copy(errorMessage = "Viewer accounts cannot schedule meal plans.") }
                    return
                }
                if (action.mealPlanSlots.isEmpty()) return
                onApplyMealPlan(action.mealPlanSlots) {
                    markProposalDecision(messageId, AiProposalDecision.APPROVED)
                    _uiState.update {
                        it.copy(statusBanner = "Approved & scheduled ${action.mealPlanSlots.size} meal(s) into planner!")
                    }
                    viewModelScope.launch {
                        repository.logAction(
                            AiActionLogRecord(
                                familyId = family.id,
                                userId = currentUserId,
                                conversationId = state.activeConversation?.id.orEmpty(),
                                toolName = "generate_meal_plan_proposal",
                                actionStatus = "approved",
                                actorRole = state.currentUserRole.wireValue,
                                summary = "User approved scheduling ${action.mealPlanSlots.size} AI-proposed meal(s).",
                            )
                        )
                    }
                }
            }
            AiProposedActionType.SAVE_PREFERENCE -> {
                onSavePreference(action.preferenceKey, action.preferenceValue)
                markProposalDecision(messageId, AiProposalDecision.APPROVED)
                _uiState.update {
                    it.copy(statusBanner = "Saved kitchen preference: ${action.preferenceValue}")
                }
                viewModelScope.launch {
                    repository.logAction(
                        AiActionLogRecord(
                            familyId = family.id,
                            userId = currentUserId,
                            conversationId = state.activeConversation?.id.orEmpty(),
                            toolName = "save_preference",
                            actionStatus = "approved",
                            actorRole = state.currentUserRole.wireValue,
                            summary = "User approved saving preference ${action.preferenceKey}=${action.preferenceValue}",
                        )
                    )
                }
            }
        }
    }

    fun rejectProposedAction(messageId: String, action: AiProposedAction) {
        val state = _uiState.value
        val family = state.activeFamily ?: return
        markProposalDecision(messageId, AiProposalDecision.REJECTED)
        _uiState.update { it.copy(statusBanner = "Declined \"${action.title}\" — no changes made") }
        viewModelScope.launch {
            repository.logAction(
                AiActionLogRecord(
                    familyId = family.id,
                    userId = currentUserId,
                    conversationId = state.activeConversation?.id.orEmpty(),
                    toolName = action.type.wireValue,
                    actionStatus = "rejected",
                    actorRole = state.currentUserRole.wireValue,
                    summary = "User rejected proposed action: ${action.title}",
                )
            )
        }
    }

    private fun markProposalDecision(messageId: String, decision: AiProposalDecision) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { msg ->
                    if (msg.id == messageId && msg.proposedAction != null) {
                        msg.copy(proposedAction = msg.proposedAction.copy(decision = decision))
                    } else msg
                }
            )
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, statusBanner = null) }
    }

    class Factory(
        private val uid: String,
        private val repository: AiRepository,
        private val provider: AiProvider = FirebaseGeminiAiProvider(),
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AiAssistantViewModel(uid, repository, provider) as T
        }
    }
}
