package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ROUTE_AI
import com.example.ROUTE_COLLECTIONS
import com.example.ROUTE_HOME
import com.example.ROUTE_KITCHEN
import com.example.ROUTE_MEMBERS
import com.example.ROUTE_SETTINGS
import com.example.ai.AiAssistantViewModel
import com.example.ai.AiIngredientDraft
import com.example.ai.AiShoppingProposalItem
import com.example.ai.PantryItem
import com.example.core.RecipeFilterState
import com.example.data.model.FamilyInvitation
import com.example.data.model.FamilyMember
import com.example.data.model.FamilyRole
import com.example.data.model.KitchenNotification
import com.example.data.model.LeftoverItem
import com.example.data.model.LeftoverStatus
import com.example.data.model.MealCalendarMode
import com.example.data.model.MealPlanItem
import com.example.data.model.NotificationPreference
import com.example.data.model.PantryTransactionType
import com.example.data.model.PendingMediaUpload
import com.example.data.model.Recipe
import com.example.data.model.RecipeCollection
import com.example.data.model.RecipeDraftInput
import com.example.data.model.RecipeSortOption
import com.example.data.model.RecipeStatus
import com.example.data.model.RecipeVersion
import com.example.data.model.ShoppingItem
import com.example.data.model.ShoppingList
import com.example.data.model.ShoppingListItem
import com.example.ui.components.AtmosphericHeaderBackground
import com.example.ui.components.FloatingNavPillBar
import com.example.ui.components.NavDestinationItem
import com.example.ui.screens.AiAssistantQuickSheet
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AiDraftEditorCallbacks
import com.example.ui.screens.CollectionsScreen
import com.example.ui.screens.ConfirmActionDialog
import com.example.ui.screens.CookModeFlowScreen
import com.example.ui.screens.CookingHistoryDialog
import com.example.ui.screens.FamilyFormDialog
import com.example.ui.screens.FamilyOnboardingScreen
import com.example.ui.screens.InviteMemberDialog
import com.example.ui.screens.JoinByCodeDialog
import com.example.ui.screens.MembersAndInvitesScreen
import com.example.ui.screens.RecipeDashboardScreen
import com.example.ui.screens.RecipeDetailScreen
import com.example.ui.screens.RecipeEditorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShoppingListSheet
import com.example.ui.screens.SmartKitchenCallbacks
import com.example.ui.screens.SmartKitchenHubScreen
import com.example.ui.screens.TransferOwnershipDialog
import com.example.ui.screens.WorkspaceSwitcherBottomSheet
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.viewmodel.CookModeViewModel
import com.example.ui.viewmodel.RecipeUiState
import com.example.ui.viewmodel.SmartKitchenSection
import com.example.ui.viewmodel.SmartKitchenViewModel
import com.example.ui.viewmodel.WorkspaceUiState

interface WorkspaceShellActions {
    fun switchWorkspace(familyId: String)
    fun createFamily(name: String, description: String, avatarEmoji: String, accentColor: String, onSuccess: () -> Unit)
    fun editActiveFamily(name: String, description: String, avatarEmoji: String, accentColor: String, onSuccess: () -> Unit)
    fun createInvitation(inviteeEmail: String, role: FamilyRole, onCreated: (FamilyInvitation) -> Unit)
    fun revokeInvitation(invitation: FamilyInvitation)
    fun lookupInvitationCode(code: String)
    fun clearLookedUpInvitation()
    fun acceptInvitation(invitation: FamilyInvitation, onJoined: () -> Unit = {})
    fun rejectInvitation(invitation: FamilyInvitation)
    fun changeMemberRole(member: FamilyMember, newRole: FamilyRole)
    fun removeMember(member: FamilyMember)
    fun leaveActiveWorkspace()
    fun transferOwnership(newOwner: FamilyMember)
    fun deleteSoleOwnerWorkspace()
    fun savePreferences(displayName: String, unitSystem: String, themeMode: String)
    fun clearMessages()
}

interface RecipeShellActions {
    fun selectRecipe(recipeId: String?)
    fun updateFilter(transform: (RecipeFilterState) -> RecipeFilterState)
    fun resetFilters()
    fun setSortOption(option: RecipeSortOption)
    fun toggleViewMode()
    fun loadMoreRecipes()
    fun saveRecipe(
        existingRecipe: Recipe?,
        input: RecipeDraftInput,
        pendingMedia: List<PendingMediaUpload>,
        removedMediaIds: List<String>,
        onSaved: (String) -> Unit,
    )
    fun deleteRecipe(recipe: Recipe)
    fun restoreVersion(recipe: Recipe, version: RecipeVersion)
    fun toggleFavorite(recipe: Recipe)
    fun createCollection(name: String, description: String, emoji: String, accentColor: String)
    fun updateCollection(collection: RecipeCollection, name: String, description: String, emoji: String, accentColor: String)
    fun deleteCollection(collection: RecipeCollection)
    fun toggleRecipeInCollection(collection: RecipeCollection, recipeId: String)
    fun reorderCollectionRecipe(collection: RecipeCollection, fromIndex: Int, toIndex: Int)
    fun addIngredientsToShoppingList(recipe: Recipe, targetServings: Double, onAdded: () -> Unit)
    fun addProposedShoppingItems(items: List<AiShoppingProposalItem>, onAdded: () -> Unit)
    fun toggleShoppingItem(item: ShoppingItem)
    fun deleteShoppingItem(item: ShoppingItem)
    fun clearCheckedShoppingItems()
    fun logRecipeShared(recipe: Recipe)
    fun clearMessages()
}

@Composable
fun FamilyFeastAppShell(
    uiState: WorkspaceUiState,
    recipeUiState: RecipeUiState,
    aiViewModel: AiAssistantViewModel,
    smartKitchenViewModel: SmartKitchenViewModel,
    cookModeViewModel: CookModeViewModel,
    workspaceActions: WorkspaceShellActions,
    recipeActions: RecipeShellActions,
    isGuestMode: Boolean,
    isSigningIn: Boolean,
    onSignInWithGoogle: (() -> Unit)?,
    onSignOut: () -> Unit,
) {
    val aiUiState by aiViewModel.uiState.collectAsStateWithLifecycle()
    val kitchenUiState by smartKitchenViewModel.uiState.collectAsStateWithLifecycle()
    val cookUiState by cookModeViewModel.uiState.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(ROUTE_HOME) }
    var selectedCollectionId by remember { mutableStateOf<String?>(null) }

    // Recipe sub-screen overlay state
    var isEditingRecipe by remember { mutableStateOf(false) }
    var editingExistingRecipe by remember { mutableStateOf(false) }
    var showShoppingListSheet by remember { mutableStateOf(false) }
    var showQuickAiSheet by remember { mutableStateOf(false) }
    var showCookingHistoryDialog by remember { mutableStateOf(false) }

    // Workspace modal states
    var showSwitcherSheet by remember { mutableStateOf(false) }
    var showCreateFamilyDialog by remember { mutableStateOf(false) }
    var showEditFamilyDialog by remember { mutableStateOf(false) }
    var showInviteDialog by remember { mutableStateOf(false) }
    var newlyCreatedInvite by remember { mutableStateOf<FamilyInvitation?>(null) }
    var showJoinByCodeDialog by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var memberPendingRemoval by remember { mutableStateOf<FamilyMember?>(null) }
    var showLeaveConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.activeFamily?.id) {
        isEditingRecipe = false
        editingExistingRecipe = false
        selectedCollectionId = null
        showShoppingListSheet = false
        showQuickAiSheet = false
        showCookingHistoryDialog = false
    }

    // Bind Phase 6 CookModeViewModel to active family, user, and dietary preferences
    LaunchedEffect(uiState.activeFamily, uiState.userId, uiState.profile) {
        cookModeViewModel.bindContext(
            family = uiState.activeFamily,
            userId = uiState.userId,
            chefName = uiState.profile?.displayName?.ifBlank { "Family Chef" } ?: "Family Chef",
            dietaryPreferences = (uiState.profile?.dietaryTags.orEmpty() + uiState.profile?.allergens.orEmpty()).distinct(),
        )
    }

    // Keep AI context tightly synchronized with active family, profile, role, recipes & collections
    LaunchedEffect(
        uiState.activeFamily,
        uiState.profile,
        uiState.currentUserRole,
        recipeUiState.recipes,
        recipeUiState.collections,
    ) {
        aiViewModel.bindWorkspace(
            family = uiState.activeFamily,
            profile = uiState.profile,
            role = uiState.currentUserRole,
            recipes = recipeUiState.recipes,
            collections = recipeUiState.collections,
        )
    }

    // Keep Smart Kitchen Hub synchronized with active family, members, role & cookbook recipes
    LaunchedEffect(
        uiState.activeFamily,
        uiState.userId,
        uiState.profile,
        uiState.currentUserRole,
        uiState.activeMembers,
        recipeUiState.recipes,
    ) {
        smartKitchenViewModel.bindContext(
            family = uiState.activeFamily,
            userId = uiState.userId,
            userName = uiState.profile?.displayName?.ifBlank { "Family Chef" } ?: "Family Chef",
            role = uiState.currentUserRole,
            members = uiState.activeMembers,
            recipes = recipeUiState.recipes,
        )
    }

    // Feed live Phase 5 Pantry, Meal Plan, Leftovers & Shopping Lists into the AI Kitchen Agent
    LaunchedEffect(
        kitchenUiState.pantryItems,
        kitchenUiState.mealPlanItems,
        kitchenUiState.leftovers,
        kitchenUiState.shoppingLists,
        kitchenUiState.defaultCurrency,
    ) {
        aiViewModel.bindSmartKitchenContext(
            pantryItems = kitchenUiState.pantryItems,
            mealPlanItems = kitchenUiState.mealPlanItems,
            leftoverItems = kitchenUiState.leftovers,
            shoppingLists = kitchenUiState.shoppingLists,
            defaultCurrency = kitchenUiState.defaultCurrency,
        )
    }

    val persistAiRecipe: (RecipeDraftInput, (String) -> Unit) -> Unit = { draftInput, onSaved ->
        recipeActions.saveRecipe(
            existingRecipe = null,
            input = draftInput,
            pendingMedia = emptyList(),
            removedMediaIds = emptyList(),
            onSaved = onSaved,
        )
    }

    val applyAiPreference: (String, String) -> Unit = { key, value ->
        val prof = uiState.profile
        val curName = prof?.displayName?.ifBlank { "Family Chef" } ?: "Family Chef"
        val curUnits = prof?.unitSystem?.ifBlank { "metric" } ?: "metric"
        val curTheme = prof?.themeMode?.ifBlank { "dark" } ?: "dark"
        val nextUnits = if (key.equals("unitSystem", ignoreCase = true) && value.lowercase() in setOf("metric", "imperial")) {
            value.lowercase()
        } else curUnits
        workspaceActions.savePreferences(curName, nextUnits, curTheme)
    }

    val draftCallbacks = remember(aiViewModel, recipeActions) {
        object : AiDraftEditorCallbacks {
            override fun onTitleChange(value: String) = aiViewModel.updateDraftTitle(value)
            override fun onDescriptionChange(value: String) = aiViewModel.updateDraftDescription(value)
            override fun onCuisineChange(value: String) = aiViewModel.updateDraftCuisine(value)
            override fun onCategoryChange(value: String) = aiViewModel.updateDraftCategory(value)
            override fun onPrepMinutesChange(value: Int?) = aiViewModel.updateDraftPrepMinutes(value)
            override fun onCookMinutesChange(value: Int?) = aiViewModel.updateDraftCookMinutes(value)
            override fun onServingsChange(value: Double?) = aiViewModel.updateDraftServings(value)
            override fun onDifficultyChange(value: String) = aiViewModel.updateDraftDifficulty(value)
            override fun onStoryChange(value: String) = aiViewModel.updateDraftStory(value)
            override fun onSourceChange(value: String) = aiViewModel.updateDraftSource(value)
            override fun onTagsChange(tags: List<String>) = aiViewModel.updateDraftTags(tags)
            override fun onDietaryChange(labels: List<String>) = aiViewModel.updateDraftDietary(labels)
            override fun onAddIngredient(name: String, quantity: Double?, unit: String, prepNote: String) =
                aiViewModel.addDraftIngredient(name, quantity, unit, prepNote)
            override fun onUpdateIngredient(index: Int, updated: AiIngredientDraft) =
                aiViewModel.updateDraftIngredient(index, updated)
            override fun onRemoveIngredient(index: Int) = aiViewModel.removeDraftIngredient(index)
            override fun onAddStep(instruction: String, durationMinutes: Int?) =
                aiViewModel.addDraftStep(instruction, durationMinutes)
            override fun onUpdateStep(index: Int, instruction: String, durationMinutes: Int?) =
                aiViewModel.updateDraftStep(index, instruction, durationMinutes)
            override fun onRemoveStep(index: Int) = aiViewModel.removeDraftStep(index)
            override fun onDiscardDraft() = aiViewModel.discardActiveDraft()
            override fun onSaveAsDraft() = aiViewModel.saveActiveDraftToCookbook(RecipeStatus.DRAFT, persistAiRecipe)
            override fun onApproveAndPublish() = aiViewModel.saveActiveDraftToCookbook(RecipeStatus.PUBLISHED, persistAiRecipe)
        }
    }

    val activeSelectedRecipe = recipeUiState.selectedRecipe
    val showingFullScreenOverlay = cookUiState.isOpen || isEditingRecipe || activeSelectedRecipe != null

    val resumeSavedSession: () -> Unit = {
        val snap = cookUiState.resumableSnapshot
        val targetRecipe = snap?.let { s ->
            recipeUiState.recipes.firstOrNull { it.id == s.session.recipeId }
        }
        if (targetRecipe != null) {
            val media = if (recipeUiState.selectedRecipe?.id == targetRecipe.id) {
                recipeUiState.selectedRecipeMedia
            } else emptyList()
            cookModeViewModel.resumeInterruptedSession(targetRecipe, media)
        }
    }

    BackHandler(enabled = !showingFullScreenOverlay && selectedTab != ROUTE_HOME) {
        selectedTab = ROUTE_HOME
    }

    val kitchenCallbacks = remember(smartKitchenViewModel, aiViewModel) {
        object : SmartKitchenCallbacks {
            override fun onSelectSection(section: SmartKitchenSection) = smartKitchenViewModel.selectSection(section)
            override fun onClearMessages() = smartKitchenViewModel.clearMessages()
            override fun onCalendarModeChange(mode: MealCalendarMode) = smartKitchenViewModel.setCalendarMode(mode)
            override fun onSelectDate(dateIso: String) = smartKitchenViewModel.selectDate(dateIso)
            override fun onShiftWeek(deltaWeeks: Int) = smartKitchenViewModel.shiftWeek(deltaWeeks)
            override fun onJumpToToday() = smartKitchenViewModel.jumpToToday()
            override fun onAddCustomCategory(name: String) = smartKitchenViewModel.addCustomMealCategory(name)
            override fun onScheduleMeal(dateIso: String, category: String, recipe: Recipe?, customTitle: String, servings: Double, notes: String) =
                smartKitchenViewModel.scheduleMeal(dateIso, category, recipe, customTitle, servings, notes)
            override fun onUpdateMeal(item: MealPlanItem) = smartKitchenViewModel.updateMealItem(item)
            override fun onDuplicateMeal(item: MealPlanItem, targetDateIso: String) = smartKitchenViewModel.duplicateMealItem(item, targetDateIso)
            override fun onMoveMeal(item: MealPlanItem, targetDateIso: String) = smartKitchenViewModel.moveMealItemToDate(item, targetDateIso)
            override fun onReorderMeal(item: MealPlanItem, moveUp: Boolean) = smartKitchenViewModel.reorderMealWithinDay(item, moveUp)
            override fun onDeleteMeal(item: MealPlanItem) = smartKitchenViewModel.deleteMealItem(item)
            override fun onGenerateShoppingProposal() = smartKitchenViewModel.prepareShoppingProposalFromCurrentWeek()
            override fun onToggleProposalDeduction(key: String) = smartKitchenViewModel.toggleProposalItemDeduction(key)
            override fun onToggleProposalIncluded(key: String) = smartKitchenViewModel.toggleProposalItemIncluded(key)
            override fun onCommitProposalAsNewList(title: String, budget: Double?) = smartKitchenViewModel.commitShoppingProposalAsNewList(title, budget)
            override fun onDismissProposal() = smartKitchenViewModel.dismissDeductionProposal()
            override fun onSelectShoppingList(listId: String) = smartKitchenViewModel.selectShoppingList(listId)
            override fun onCreateShoppingList(title: String, currency: String, budget: Double?) = smartKitchenViewModel.createShoppingList(title, currency, budget)
            override fun onUpdateShoppingListBudget(list: ShoppingList, currency: String, budget: Double?) = smartKitchenViewModel.updateShoppingListBudget(list, currency, budget)
            override fun onDeleteShoppingList(list: ShoppingList) = smartKitchenViewModel.deleteShoppingList(list)
            override fun onAddCustomShoppingItem(name: String, qty: Double?, unit: String, category: String, cost: Double?, notes: String) =
                smartKitchenViewModel.addCustomShoppingItem(name, qty, unit, category, cost, notes)
            override fun onUpdateShoppingItem(item: ShoppingListItem) = smartKitchenViewModel.updateShoppingItem(item)
            override fun onToggleShoppingPurchased(item: ShoppingListItem) = smartKitchenViewModel.toggleShoppingItemPurchased(item)
            override fun onAssignShoppingMember(item: ShoppingListItem, member: FamilyMember?) = smartKitchenViewModel.assignShoppingItemToMember(item, member)
            override fun onDeleteShoppingItem(item: ShoppingListItem) = smartKitchenViewModel.deleteShoppingItem(item)
            override fun onUndoShopping() = smartKitchenViewModel.undoLastShoppingAction()
            override fun onCompleteShoppingTrip(syncToPantry: Boolean) = smartKitchenViewModel.completeShoppingTrip(syncToPantry)
            override fun onBuildShareShoppingText(): String = smartKitchenViewModel.buildShareShoppingListText()
            override fun onPantrySearchChange(query: String) = smartKitchenViewModel.setPantrySearch(query)
            override fun onPantryCategoryChange(category: String?) = smartKitchenViewModel.setPantryCategoryFilter(category)
            override fun onPantryQuickFilterChange(filter: String) = smartKitchenViewModel.setPantryQuickFilter(filter)
            override fun onTogglePantrySortByExpiry() = smartKitchenViewModel.togglePantrySortByExpiry()
            override fun onSavePantryItem(item: PantryItem, isNew: Boolean) = smartKitchenViewModel.savePantryItem(item, isNew)
            override fun onAdjustPantryStock(item: PantryItem, delta: Double, txType: PantryTransactionType, reason: String, cost: Double?, adminOverride: Boolean) =
                smartKitchenViewModel.adjustPantryItemStock(item, delta, txType, reason, cost, adminOverride)
            override fun onDeletePantryItem(item: PantryItem) = smartKitchenViewModel.deletePantryItem(item)
            override fun onSaveLeftover(item: LeftoverItem, isNew: Boolean) = smartKitchenViewModel.saveLeftover(item, isNew)
            override fun onMarkLeftoverStatus(item: LeftoverItem, status: LeftoverStatus) = smartKitchenViewModel.markLeftoverStatus(item, status)
            override fun onDeleteLeftover(item: LeftoverItem) = smartKitchenViewModel.deleteLeftover(item)
            override fun onMarkNotificationRead(notif: KitchenNotification) = smartKitchenViewModel.markNotificationRead(notif)
            override fun onSaveNotificationPreferences(pref: NotificationPreference) = smartKitchenViewModel.saveNotificationPreferences(pref)
            override fun onAskAiPrompt(prompt: String) {
                selectedTab = ROUTE_AI
                aiViewModel.sendMessage(prompt, "text")
            }
        }
    }

    val navItems = remember(uiState.incomingInvitations.size, kitchenUiState.unreadAlertCount) {
        listOf(
            NavDestinationItem(ROUTE_HOME, "Recipes", Icons.Rounded.RestaurantMenu),
            NavDestinationItem(
                route = ROUTE_KITCHEN,
                label = "Kitchen",
                icon = Icons.Rounded.Kitchen,
                badgeCount = kitchenUiState.unreadAlertCount,
            ),
            NavDestinationItem(ROUTE_AI, "AI Chef", Icons.Rounded.AutoAwesome),
            NavDestinationItem(
                route = ROUTE_MEMBERS,
                label = "Family",
                icon = Icons.Rounded.Groups,
                badgeCount = uiState.incomingInvitations.size,
            ),
            NavDestinationItem(ROUTE_SETTINGS, "Settings", Icons.Rounded.Settings),
        )
    }

    val railItems = remember(navItems) {
        listOf(
            navItems[0],
            navItems[1],
            navItems[2],
            NavDestinationItem(ROUTE_COLLECTIONS, "Collections", Icons.Rounded.CollectionsBookmark),
            navItems[3],
            navItems[4],
        )
    }

    AtmosphericHeaderBackground(modifier = Modifier.fillMaxSize()) {
        if (uiState.isBootstrapping) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                CircularProgressIndicator(color = FamilyFeastThemeTokens.extended.aiAccent)
            }
        } else if (cookUiState.isOpen) {
            CookModeFlowScreen(
                viewModel = cookModeViewModel,
                uiState = cookUiState,
                pantryItems = kitchenUiState.pantryItems,
                canEditPantry = kitchenUiState.canMutate,
                onRecordPantryConsumption = { pairs ->
                    val title = cookUiState.recipe?.title ?: "Cook Mode"
                    pairs.forEach { (pantryItem, qty) ->
                        smartKitchenViewModel.adjustPantryItemStock(
                            item = pantryItem,
                            delta = -qty,
                            txType = PantryTransactionType.CONSUMPTION,
                            reason = "Cooked $title (explicit user opt-in)",
                            estimatedCost = null,
                            isAdminOverride = false,
                        )
                    }
                },
                onCloseFlow = { cookModeViewModel.refreshHistory() },
            )
        } else if (isEditingRecipe) {
            val targetRecipe = if (editingExistingRecipe) activeSelectedRecipe else null
            val targetMedia = if (editingExistingRecipe) recipeUiState.selectedRecipeMedia else emptyList()
            RecipeEditorScreen(
                existingRecipe = targetRecipe,
                existingMedia = targetMedia,
                defaultContributorName = uiState.profile?.displayName?.ifBlank { "Family Chef" } ?: "Family Chef",
                isMutating = recipeUiState.isMutating,
                errorMessage = recipeUiState.errorMessage,
                onClearError = recipeActions::clearMessages,
                onSave = { input, pendingMedia, removedIds ->
                    recipeActions.saveRecipe(
                        existingRecipe = targetRecipe,
                        input = input,
                        pendingMedia = pendingMedia,
                        removedMediaIds = removedIds,
                        onSaved = { savedId ->
                            isEditingRecipe = false
                            editingExistingRecipe = false
                            recipeActions.selectRecipe(savedId)
                        },
                    )
                },
                onCancel = {
                    isEditingRecipe = false
                    editingExistingRecipe = false
                },
            )
        } else if (activeSelectedRecipe != null) {
            val myFavIds = remember(recipeUiState.favorites, uiState.userId) {
                recipeUiState.myFavoriteRecipeIds(uiState.userId)
            }
            val resumableForThisRecipe = cookUiState.resumableSnapshot?.session
                ?.takeIf { it.recipeId == activeSelectedRecipe.id }
            RecipeDetailScreen(
                recipe = activeSelectedRecipe,
                familyName = uiState.activeFamily?.name ?: "Family Kitchen",
                media = recipeUiState.selectedRecipeMedia,
                versions = recipeUiState.selectedRecipeVersions,
                collections = recipeUiState.collections,
                isFavorited = activeSelectedRecipe.id in myFavIds,
                canEdit = recipeUiState.canEditRecipes,
                canDelete = recipeUiState.canDeleteRecipe(activeSelectedRecipe, uiState.userId),
                isMutating = recipeUiState.isMutating,
                errorMessage = recipeUiState.errorMessage,
                statusBanner = recipeUiState.statusBanner,
                onClearMessages = recipeActions::clearMessages,
                onBack = { recipeActions.selectRecipe(null) },
                onEditClick = {
                    editingExistingRecipe = true
                    isEditingRecipe = true
                },
                onDeleteConfirm = { recipeActions.deleteRecipe(activeSelectedRecipe) },
                onToggleFavorite = { recipeActions.toggleFavorite(activeSelectedRecipe) },
                onToggleCollection = { col ->
                    recipeActions.toggleRecipeInCollection(col, activeSelectedRecipe.id)
                },
                onAddToShoppingList = { scaledServings ->
                    recipeActions.addIngredientsToShoppingList(activeSelectedRecipe, scaledServings) {
                        showShoppingListSheet = true
                    }
                },
                onStartCookMode = { scaledServings ->
                    cookModeViewModel.openEntryOverview(
                        recipe = activeSelectedRecipe,
                        media = recipeUiState.selectedRecipeMedia,
                        initialServings = scaledServings,
                    )
                },
                onShareLogged = { recipeActions.logRecipeShared(activeSelectedRecipe) },
                onRestoreVersion = { ver -> recipeActions.restoreVersion(activeSelectedRecipe, ver) },
                resumableSessionForRecipe = resumableForThisRecipe,
                onResumeCookSession = {
                    cookModeViewModel.resumeInterruptedSession(
                        recipe = activeSelectedRecipe,
                        media = recipeUiState.selectedRecipeMedia,
                    )
                },
                onDismissResumableSession = cookModeViewModel::dismissResumableBanner,
            )
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp
                val navBarInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val showingQuickAiFab = uiState.activeFamily != null &&
                    (selectedTab == ROUTE_HOME || selectedTab == ROUTE_COLLECTIONS)
                val screenBottomPadding = when {
                    useNavigationRail -> PaddingValues(bottom = navBarInsetBottom + 20.dp)
                    showingQuickAiFab -> PaddingValues(bottom = navBarInsetBottom + 150.dp)
                    else -> PaddingValues(bottom = navBarInsetBottom + 92.dp)
                }

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            modifier = Modifier.fillMaxHeight(),
                        ) {
                            railItems.forEach { item ->
                                NavigationRailItem(
                                    selected = selectedTab == item.route,
                                    onClick = { selectedTab = item.route },
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = {
                                        Text(
                                            text = item.label,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                )
                            }
                        }
                    }

                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 920.dp)
                                .fillMaxSize(),
                        ) {
                            when (selectedTab) {
                                ROUTE_HOME -> {
                                    if (uiState.families.isEmpty()) {
                                        FamilyOnboardingScreen(
                                            uiState = uiState,
                                            onCreateFamilyClick = { showCreateFamilyDialog = true },
                                            onJoinByCodeClick = {
                                                workspaceActions.clearLookedUpInvitation()
                                                showJoinByCodeDialog = true
                                            },
                                            onAcceptInvitation = { workspaceActions.acceptInvitation(it) },
                                            onRejectInvitation = { workspaceActions.rejectInvitation(it) },
                                            onClearMessages = workspaceActions::clearMessages,
                                            bottomPadding = screenBottomPadding,
                                        )
                                    } else {
                                        RecipeDashboardScreen(
                                            workspaceState = uiState,
                                            recipeState = recipeUiState,
                                            currentUserId = uiState.userId,
                                            onOpenWorkspaceSwitcher = { showSwitcherSheet = true },
                                            onOpenShoppingList = {
                                                smartKitchenViewModel.selectSection(SmartKitchenSection.SHOPPING)
                                                selectedTab = ROUTE_KITCHEN
                                            },
                                            onAddRecipeClick = {
                                                editingExistingRecipe = false
                                                isEditingRecipe = true
                                            },
                                            onRecipeClick = { recipeActions.selectRecipe(it.id) },
                                            onToggleFavorite = { recipeActions.toggleFavorite(it) },
                                            onOpenCollection = { col ->
                                                selectedCollectionId = col.id
                                                selectedTab = ROUTE_COLLECTIONS
                                            },
                                            onOpenCollectionsTab = { selectedTab = ROUTE_COLLECTIONS },
                                            onUpdateFilter = recipeActions::updateFilter,
                                            onResetFilters = recipeActions::resetFilters,
                                            onSortChange = recipeActions::setSortOption,
                                            onToggleViewMode = recipeActions::toggleViewMode,
                                            onLoadMore = recipeActions::loadMoreRecipes,
                                            onAcceptInvitation = { workspaceActions.acceptInvitation(it) },
                                            onRejectInvitation = { workspaceActions.rejectInvitation(it) },
                                            onClearMessages = {
                                                workspaceActions.clearMessages()
                                                recipeActions.clearMessages()
                                            },
                                            bottomPadding = screenBottomPadding,
                                            resumableSession = cookUiState.resumableSnapshot?.session,
                                            onResumeCooking = resumeSavedSession,
                                            onDismissResumableSession = cookModeViewModel::dismissResumableBanner,
                                            onOpenCookingHistory = {
                                                cookModeViewModel.refreshHistory()
                                                showCookingHistoryDialog = true
                                            },
                                        )
                                    }
                                }

                                ROUTE_KITCHEN -> {
                                    if (uiState.families.isEmpty()) {
                                        FamilyOnboardingScreen(
                                            uiState = uiState,
                                            onCreateFamilyClick = { showCreateFamilyDialog = true },
                                            onJoinByCodeClick = {
                                                workspaceActions.clearLookedUpInvitation()
                                                showJoinByCodeDialog = true
                                            },
                                            onAcceptInvitation = { workspaceActions.acceptInvitation(it) },
                                            onRejectInvitation = { workspaceActions.rejectInvitation(it) },
                                            onClearMessages = workspaceActions::clearMessages,
                                            bottomPadding = screenBottomPadding,
                                        )
                                    } else {
                                        SmartKitchenHubScreen(
                                            workspaceState = uiState,
                                            kitchenState = kitchenUiState,
                                            callbacks = kitchenCallbacks,
                                            onOpenWorkspaceSwitcher = { showSwitcherSheet = true },
                                            bottomPadding = screenBottomPadding,
                                        )
                                    }
                                }

                                ROUTE_COLLECTIONS -> {
                                    if (uiState.families.isEmpty()) {
                                        FamilyOnboardingScreen(
                                            uiState = uiState,
                                            onCreateFamilyClick = { showCreateFamilyDialog = true },
                                            onJoinByCodeClick = {
                                                workspaceActions.clearLookedUpInvitation()
                                                showJoinByCodeDialog = true
                                            },
                                            onAcceptInvitation = { workspaceActions.acceptInvitation(it) },
                                            onRejectInvitation = { workspaceActions.rejectInvitation(it) },
                                            onClearMessages = workspaceActions::clearMessages,
                                            bottomPadding = screenBottomPadding,
                                        )
                                    } else {
                                        CollectionsScreen(
                                            workspaceState = uiState,
                                            recipeState = recipeUiState,
                                            currentUserId = uiState.userId,
                                            selectedCollectionId = selectedCollectionId,
                                            onSelectCollection = { selectedCollectionId = it },
                                            onOpenWorkspaceSwitcher = { showSwitcherSheet = true },
                                            onRecipeClick = { recipeActions.selectRecipe(it.id) },
                                            onToggleFavorite = { recipeActions.toggleFavorite(it) },
                                            onCreateCollection = recipeActions::createCollection,
                                            onUpdateCollection = recipeActions::updateCollection,
                                            onDeleteCollection = recipeActions::deleteCollection,
                                            onToggleRecipeInCollection = recipeActions::toggleRecipeInCollection,
                                            onReorderCollectionRecipe = recipeActions::reorderCollectionRecipe,
                                            onClearMessages = recipeActions::clearMessages,
                                            bottomPadding = screenBottomPadding,
                                        )
                                    }
                                }

                                ROUTE_MEMBERS -> {
                                    MembersAndInvitesScreen(
                                        uiState = uiState,
                                        onOpenWorkspaceSwitcher = { showSwitcherSheet = true },
                                        onEditFamilyClick = { showEditFamilyDialog = true },
                                        onInviteMemberClick = {
                                            if (isGuestMode) {
                                                workspaceActions.createInvitation("", FamilyRole.EDITOR) {}
                                            } else {
                                                newlyCreatedInvite = null
                                                showInviteDialog = true
                                            }
                                        },
                                        onJoinByCodeClick = {
                                            if (isGuestMode) {
                                                workspaceActions.lookupInvitationCode("")
                                            } else {
                                                workspaceActions.clearLookedUpInvitation()
                                                showJoinByCodeDialog = true
                                            }
                                        },
                                        onChangeRole = workspaceActions::changeMemberRole,
                                        onRequestRemoveMember = { memberPendingRemoval = it },
                                        onRequestTransferOwnership = { showTransferDialog = true },
                                        onRequestLeaveWorkspace = { showLeaveConfirm = true },
                                        onRequestDeleteWorkspace = { showDeleteConfirm = true },
                                        onRevokeInvitation = workspaceActions::revokeInvitation,
                                        onAcceptInvitation = { workspaceActions.acceptInvitation(it) },
                                        onRejectInvitation = workspaceActions::rejectInvitation,
                                        onClearMessages = workspaceActions::clearMessages,
                                        bottomPadding = screenBottomPadding,
                                    )
                                }

                                ROUTE_AI -> {
                                    if (uiState.families.isEmpty()) {
                                        FamilyOnboardingScreen(
                                            uiState = uiState,
                                            onCreateFamilyClick = { showCreateFamilyDialog = true },
                                            onJoinByCodeClick = {
                                                workspaceActions.clearLookedUpInvitation()
                                                showJoinByCodeDialog = true
                                            },
                                            onAcceptInvitation = { workspaceActions.acceptInvitation(it) },
                                            onRejectInvitation = { workspaceActions.rejectInvitation(it) },
                                            onClearMessages = workspaceActions::clearMessages,
                                            bottomPadding = screenBottomPadding,
                                        )
                                    } else {
                                        AiAssistantScreen(
                                            uiState = aiUiState,
                                            isMutatingRecipe = recipeUiState.isMutating,
                                            draftCallbacks = draftCallbacks,
                                            onSendMessage = { text, modality -> aiViewModel.sendMessage(text, modality) },
                                            onRetryLastFailed = aiViewModel::retryLastFailedTurn,
                                            onAttachPhotos = aiViewModel::attachPhotos,
                                            onRemovePhoto = aiViewModel::removeAttachedPhoto,
                                            onVoiceLanguageChange = aiViewModel::setVoiceLanguage,
                                            onVoiceListeningChange = aiViewModel::updateVoiceListening,
                                            onVoiceTranscriptChange = aiViewModel::updateVoiceTranscriptDraft,
                                            onClearVoiceTranscript = aiViewModel::clearVoiceTranscriptDraft,
                                            onStartNewConversation = aiViewModel::startNewConversation,
                                            onSelectConversation = aiViewModel::selectConversation,
                                            onDeleteConversation = aiViewModel::deleteConversation,
                                            onClearActiveConversation = aiViewModel::clearActiveConversation,
                                            onOpenCookbookRecipe = { recId -> recipeActions.selectRecipe(recId) },
                                            onApproveProposedAction = { msgId, action ->
                                                aiViewModel.approveProposedAction(
                                                    messageId = msgId,
                                                    action = action,
                                                    onPersistRecipe = persistAiRecipe,
                                                    onAddShoppingItems = { items, onDone ->
                                                        recipeActions.addProposedShoppingItems(items) {
                                                            onDone()
                                                            showShoppingListSheet = true
                                                        }
                                                    },
                                                    onSavePreference = applyAiPreference,
                                                    onApplyMealPlan = { slots, onDone ->
                                                        smartKitchenViewModel.applyApprovedAiMealPlan(slots)
                                                        onDone()
                                                        smartKitchenViewModel.selectSection(SmartKitchenSection.PLANNER)
                                                        selectedTab = ROUTE_KITCHEN
                                                    },
                                                )
                                            },
                                            onRejectProposedAction = aiViewModel::rejectProposedAction,
                                            onAddPantryItem = { name, qty, unit -> aiViewModel.addPantryItem(name, qty, unit) },
                                            onRemovePantryItem = aiViewModel::removePantryItem,
                                            onClearMessages = aiViewModel::clearMessages,
                                            bottomPadding = screenBottomPadding,
                                        )
                                    }
                                }

                                ROUTE_SETTINGS -> {
                                    SettingsScreen(
                                        uiState = uiState,
                                        onSavePreferences = workspaceActions::savePreferences,
                                        onOpenWorkspaceSwitcher = { showSwitcherSheet = true },
                                        onSignOutClick = { showSignOutConfirm = true },
                                        onClearMessages = workspaceActions::clearMessages,
                                        bottomPadding = screenBottomPadding,
                                        isGuestMode = isGuestMode,
                                        isSigningIn = isSigningIn,
                                        onSignInWithGoogleClick = onSignInWithGoogle,
                                    )
                                }
                            }
                        }

                        // Sleek compact circular AI Quick Trigger on Recipes & Collections tabs (never obscures cards)
                        if (showingQuickAiFab) {
                            val extended = FamilyFeastThemeTokens.extended
                            Surface(
                                onClick = { showQuickAiSheet = true },
                                shape = CircleShape,
                                color = extended.aiAccent,
                                contentColor = extended.onAiAccent,
                                shadowElevation = 10.dp,
                                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.28f)),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .navigationBarsPadding()
                                    .padding(
                                        end = 18.dp,
                                        bottom = if (useNavigationRail) 20.dp else 88.dp,
                                    )
                                    .size(54.dp)
                                    .testTag("floating_ai_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = "Open AI Kitchen Assistant",
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }

                        if (!useNavigationRail) {
                            FloatingNavPillBar(
                                items = navItems,
                                selectedRoute = selectedTab,
                                onSelect = { selectedTab = it },
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showQuickAiSheet && uiState.activeFamily != null) {
        AiAssistantQuickSheet(
            uiState = aiUiState,
            onSendMessage = { prompt -> aiViewModel.sendMessage(prompt, "text") },
            onExpandFullScreen = { selectedTab = ROUTE_AI },
            onOpenCookbookRecipe = { recId -> recipeActions.selectRecipe(recId) },
            onApproveProposedAction = { msgId, action ->
                aiViewModel.approveProposedAction(
                    messageId = msgId,
                    action = action,
                    onPersistRecipe = persistAiRecipe,
                    onAddShoppingItems = { items, onDone ->
                        recipeActions.addProposedShoppingItems(items) {
                            onDone()
                            showShoppingListSheet = true
                        }
                    },
                    onSavePreference = applyAiPreference,
                    onApplyMealPlan = { slots, onDone ->
                        smartKitchenViewModel.applyApprovedAiMealPlan(slots)
                        onDone()
                        showQuickAiSheet = false
                        smartKitchenViewModel.selectSection(SmartKitchenSection.PLANNER)
                        selectedTab = ROUTE_KITCHEN
                    },
                )
            },
            onRejectProposedAction = aiViewModel::rejectProposedAction,
            onDismiss = { showQuickAiSheet = false },
        )
    }

    if (showShoppingListSheet && uiState.activeFamily != null) {
        ShoppingListSheet(
            familyName = uiState.activeFamily.name,
            items = recipeUiState.shoppingItems,
            canEdit = recipeUiState.canEditRecipes,
            onToggleItem = recipeActions::toggleShoppingItem,
            onDeleteItem = recipeActions::deleteShoppingItem,
            onClearChecked = recipeActions::clearCheckedShoppingItems,
            onDismiss = { showShoppingListSheet = false },
        )
    }

    if (showSwitcherSheet) {
        WorkspaceSwitcherBottomSheet(
            families = uiState.families,
            activeFamilyId = uiState.activeFamily?.id,
            currentUserId = uiState.userId,
            onSelectFamily = workspaceActions::switchWorkspace,
            onCreateFamilyClick = { showCreateFamilyDialog = true },
            onJoinByCodeClick = {
                if (isGuestMode) {
                    showSwitcherSheet = false
                    workspaceActions.lookupInvitationCode("")
                } else {
                    workspaceActions.clearLookedUpInvitation()
                    showJoinByCodeDialog = true
                }
            },
            onDismiss = { showSwitcherSheet = false },
        )
    }

    if (showCreateFamilyDialog) {
        FamilyFormDialog(
            title = "Create Family Kitchen",
            confirmLabel = "Create Kitchen",
            isMutating = uiState.isMutating,
            onDismiss = { showCreateFamilyDialog = false },
            onSubmit = { name, desc, emoji, accent ->
                workspaceActions.createFamily(name, desc, emoji, accent) {
                    showCreateFamilyDialog = false
                }
            },
        )
    }

    if (showEditFamilyDialog && uiState.activeFamily != null) {
        val fam = uiState.activeFamily
        FamilyFormDialog(
            title = "Edit Family Details",
            confirmLabel = "Save Changes",
            initialName = fam.name,
            initialDescription = fam.description,
            initialEmoji = fam.avatarEmoji,
            initialAccent = fam.accentColor,
            isMutating = uiState.isMutating,
            onDismiss = { showEditFamilyDialog = false },
            onSubmit = { name, desc, emoji, accent ->
                workspaceActions.editActiveFamily(name, desc, emoji, accent) {
                    showEditFamilyDialog = false
                }
            },
        )
    }

    if (showInviteDialog && uiState.activeFamily != null) {
        InviteMemberDialog(
            familyName = uiState.activeFamily.name,
            isMutating = uiState.isMutating,
            createdInvite = newlyCreatedInvite,
            onCreateInvite = { email, role ->
                workspaceActions.createInvitation(email, role) { created ->
                    newlyCreatedInvite = created
                }
            },
            onDismiss = {
                newlyCreatedInvite = null
                showInviteDialog = false
            },
        )
    }

    if (showJoinByCodeDialog) {
        JoinByCodeDialog(
            lookedUpInvitation = uiState.lookedUpInvitation,
            isMutating = uiState.isMutating,
            onLookupCode = workspaceActions::lookupInvitationCode,
            onAccept = { invite ->
                workspaceActions.acceptInvitation(invite) {
                    showJoinByCodeDialog = false
                }
            },
            onReject = { invite ->
                workspaceActions.rejectInvitation(invite)
                showJoinByCodeDialog = false
            },
            onDismiss = {
                workspaceActions.clearLookedUpInvitation()
                showJoinByCodeDialog = false
            },
        )
    }

    if (showTransferDialog) {
        val candidates = uiState.activeMembers.filter { it.userId != uiState.userId }
        TransferOwnershipDialog(
            candidates = candidates,
            isMutating = uiState.isMutating,
            onConfirmTransfer = { newOwner ->
                workspaceActions.transferOwnership(newOwner)
                showTransferDialog = false
            },
            onDismiss = { showTransferDialog = false },
        )
    }

    memberPendingRemoval?.let { target ->
        ConfirmActionDialog(
            title = "Remove ${target.displayName}?",
            body = "They will immediately lose access to ${uiState.activeFamily?.name ?: "this family"} until invited again.",
            confirmLabel = "Remove Member",
            isMutating = uiState.isMutating,
            onConfirm = {
                workspaceActions.removeMember(target)
                memberPendingRemoval = null
            },
            onDismiss = { memberPendingRemoval = null },
        )
    }

    if (showLeaveConfirm && uiState.activeFamily != null) {
        ConfirmActionDialog(
            title = "Leave ${uiState.activeFamily.name}?",
            body = "You will no longer have access to this workspace unless an Owner invites you again.",
            confirmLabel = "Leave Workspace",
            isMutating = uiState.isMutating,
            onConfirm = {
                workspaceActions.leaveActiveWorkspace()
                showLeaveConfirm = false
            },
            onDismiss = { showLeaveConfirm = false },
        )
    }

    if (showDeleteConfirm && uiState.activeFamily != null) {
        ConfirmActionDialog(
            title = "Delete ${uiState.activeFamily.name}?",
            body = "This permanently removes this solo workspace. This action cannot be undone.",
            confirmLabel = "Delete Forever",
            isMutating = uiState.isMutating,
            onConfirm = {
                workspaceActions.deleteSoleOwnerWorkspace()
                showDeleteConfirm = false
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }

    if (showCookingHistoryDialog) {
        val recipesById = remember(recipeUiState.recipes) {
            recipeUiState.recipes.associateBy { it.id }
        }
        CookingHistoryDialog(
            sessions = cookUiState.cookingHistory,
            recipesById = recipesById,
            onOpenRecipe = { recipeId ->
                showCookingHistoryDialog = false
                recipeActions.selectRecipe(recipeId)
            },
            onDismiss = { showCookingHistoryDialog = false },
        )
    }

    if (showSignOutConfirm) {
        ConfirmActionDialog(
            title = if (isGuestMode) "Exit Guest Mode?" else "Sign Out of Family Feast?",
            body = if (isGuestMode) {
                "Returning to the login screen will end this temporary local guest session."
            } else {
                "Your family workspaces remain safely synced to your Google account when you sign back in."
            },
            confirmLabel = if (isGuestMode) "Exit Guest Mode" else "Sign Out",
            isMutating = uiState.isMutating,
            onConfirm = {
                showSignOutConfirm = false
                onSignOut()
            },
            onDismiss = { showSignOutConfirm = false },
        )
    }
}
