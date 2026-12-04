package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ROUTE_AI
import com.example.ROUTE_COLLECTIONS
import com.example.ROUTE_HOME
import com.example.ROUTE_KITCHEN
import com.example.ROUTE_MEMBERS
import com.example.ROUTE_PLANNER
import com.example.ROUTE_RECIPES
import com.example.ROUTE_SETTINGS
import com.example.ai.VoiceInputController
import com.example.ai.AiAssistantViewModel
import com.example.ai.AiIngredientDraft
import com.example.ai.AiShoppingProposalItem
import com.example.ai.PantryItem
import com.example.core.RecipeEngine
import com.example.core.RecipeFilterState
import com.example.data.model.ExtendedUserPreferences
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
import com.example.ui.screens.KitchenHomeScreen
import com.example.ui.screens.LogoutDialog
import com.example.ui.screens.MembersAndInvitesScreen
import com.example.ui.screens.PantryItemFormDialog
import com.example.ui.screens.RecipeDashboardScreen
import com.example.ui.screens.RecipeDetailScreen
import com.example.ui.screens.RecipeEditorScreen
import com.example.ui.screens.AccountManagement
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShoppingListSheet
import com.example.ui.screens.SmartKitchenCallbacks
import com.example.ui.screens.SmartKitchenHubScreen
import com.example.ui.screens.TransferOwnershipDialog
import com.example.ui.screens.WorkspaceSwitcherBottomSheet
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.theme.MotionTokens
import com.example.ui.viewmodel.CookModeViewModel
import com.example.ui.viewmodel.RecipeUiState
import com.example.ui.viewmodel.SmartKitchenSection
import com.example.ui.viewmodel.SmartKitchenViewModel
import com.example.ui.viewmodel.WorkspaceUiState
import org.json.JSONArray
import org.json.JSONObject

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
    fun saveDietaryPreferences(dietaryTags: List<String>, allergens: List<String>, extendedPrefs: ExtendedUserPreferences) {}
    fun saveExtendedPreferences(extendedPrefs: ExtendedUserPreferences) {}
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
internal fun FamilyFeastAppShell(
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
    authProviderLabel: String = if (isGuestMode) "Local Guest" else "Signed-in Account",
    isEmailVerified: Boolean = true,
    isEmailPasswordAccount: Boolean = false,
    account: AccountManagement? = null,
) {
    val context = LocalContext.current
    val aiUiState by aiViewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(aiViewModel, context) {
        aiViewModel.setVoiceLanguage(VoiceInputController.preferredLanguage(context))
    }
    val kitchenUiState by smartKitchenViewModel.uiState.collectAsStateWithLifecycle()
    val cookUiState by cookModeViewModel.uiState.collectAsStateWithLifecycle()
    val reducedMotion = FamilyFeastThemeTokens.reducedMotion

    var selectedTab by rememberSaveable { mutableStateOf(ROUTE_HOME) }
    var selectedCollectionId by remember { mutableStateOf<String?>(null) }

    // Recipe sub-screen overlay state
    var isEditingRecipe by remember { mutableStateOf(false) }
    var editingExistingRecipe by remember { mutableStateOf(false) }
    var showShoppingListSheet by remember { mutableStateOf(false) }
    var showQuickAiSheet by remember { mutableStateOf(false) }
    var showCookingHistoryDialog by remember { mutableStateOf(false) }
    var showHomeAddPantryDialog by remember { mutableStateOf(false) }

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
        uiState.extendedPreferences,
        recipeUiState.recipes,
    ) {
        smartKitchenViewModel.bindContext(
            family = uiState.activeFamily,
            userId = uiState.userId,
            userName = uiState.profile?.displayName?.ifBlank { "Family Chef" } ?: "Family Chef",
            role = uiState.currentUserRole,
            members = uiState.activeMembers,
            recipes = recipeUiState.recipes,
            dietaryTags = uiState.profile?.dietaryTags.orEmpty(),
            allergens = uiState.profile?.allergens.orEmpty(),
            extendedPreferences = uiState.extendedPreferences,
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
        selectedTab = when (selectedTab) {
            ROUTE_COLLECTIONS -> ROUTE_RECIPES
            ROUTE_MEMBERS -> ROUTE_SETTINGS
            ROUTE_AI -> ROUTE_KITCHEN
            else -> ROUTE_HOME
        }
    }

    val kitchenCallbacks = remember(smartKitchenViewModel, aiViewModel, recipeActions, cookModeViewModel) {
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
            override fun onOpenRecipe(recipe: Recipe) {
                recipeActions.selectRecipe(recipe.id)
            }
            override fun onStartCookMode(recipe: Recipe) {
                cookModeViewModel.openEntryOverview(
                    recipe = recipe,
                    media = emptyList(),
                    initialServings = recipe.servings,
                )
            }
            override fun onToggleSelectedIngredient(itemId: String) =
                smartKitchenViewModel.toggleSelectedPantryIngredient(itemId)
            override fun onClearSelectedIngredients() =
                smartKitchenViewModel.clearSelectedPantryIngredients()
        }
    }

    val recipesLabel = stringResource(R.string.nav_recipes)
    val kitchenLabel = stringResource(R.string.nav_kitchen)
    val aiLabel = stringResource(R.string.nav_ai)
    val accountLabel = stringResource(R.string.settings_account_heading)
    val homeLabel = stringResource(R.string.nav_home)
    val plannerLabel = stringResource(R.string.nav_planner)
    val collectionsLabel = stringResource(R.string.nav_collections)
    val navItems = remember(
        uiState.incomingInvitations.size, kitchenUiState.unreadAlertCount,
        recipesLabel, kitchenLabel, homeLabel, plannerLabel, accountLabel,
    ) {
        listOf(
            NavDestinationItem(ROUTE_HOME, homeLabel, Icons.Rounded.Home),
            NavDestinationItem(
                route = ROUTE_KITCHEN,
                label = kitchenLabel,
                icon = Icons.Rounded.Kitchen,
                badgeCount = kitchenUiState.unreadAlertCount,
            ),
            NavDestinationItem(ROUTE_RECIPES, recipesLabel, Icons.Rounded.RestaurantMenu),
            NavDestinationItem(ROUTE_PLANNER, plannerLabel, Icons.Rounded.CalendarMonth),
            NavDestinationItem(
                route = ROUTE_SETTINGS,
                label = accountLabel,
                icon = Icons.Rounded.AccountCircle,
                badgeCount = uiState.incomingInvitations.size,
            ),
        )
    }

    val railItems = remember(navItems, collectionsLabel, aiLabel) {
        navItems + listOf(
            NavDestinationItem(ROUTE_COLLECTIONS, collectionsLabel, Icons.Rounded.CollectionsBookmark),
            NavDestinationItem(ROUTE_AI, aiLabel, Icons.Rounded.AutoAwesome),
        )
    }

    val activePrimaryRoute = when (selectedTab) {
        ROUTE_COLLECTIONS -> ROUTE_RECIPES
        ROUTE_MEMBERS -> ROUTE_SETTINGS
        ROUTE_AI -> ROUTE_KITCHEN
        else -> selectedTab
    }

    AtmosphericHeaderBackground(
        modifier = Modifier.fillMaxSize().blur(if (showSignOutConfirm) 9.dp else 0.dp),
    ) {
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
                pantryItems = kitchenUiState.pantryItems,
                onAddMissingToShoppingList = { missingIngredients, scaledServings ->
                    val proposals = RecipeEngine.aggregateIngredientsForShopping(
                        ingredients = missingIngredients,
                        baseServings = activeSelectedRecipe.servings,
                        targetServings = scaledServings,
                    ).map { agg ->
                        AiShoppingProposalItem(
                            name = agg.name,
                            quantity = agg.quantity,
                            unit = agg.unit,
                            prepNote = agg.prepNote.ifBlank { "Missing for ${activeSelectedRecipe.title}" },
                            sourceRecipeId = activeSelectedRecipe.id,
                            sourceRecipeTitle = activeSelectedRecipe.title,
                        )
                    }
                    recipeActions.addProposedShoppingItems(proposals) {
                        showShoppingListSheet = true
                    }
                },
            )
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp
                val navBarInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val screenBottomPadding = if (useNavigationRail) {
                    PaddingValues(bottom = navBarInsetBottom + 20.dp)
                } else {
                    PaddingValues(bottom = navBarInsetBottom + 88.dp)
                }

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight(),
                        ) {
                            railItems.forEach { item ->
                                NavigationRailItem(
                                    selected = selectedTab == item.route || activePrimaryRoute == item.route,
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
                            AnimatedContent(
                                targetState = selectedTab,
                                transitionSpec = MotionTokens.screenContentTransform(reducedMotion),
                                label = "main_tab_transition",
                            ) { activeRoute ->
                                when (activeRoute) {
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
                                            KitchenHomeScreen(
                                                workspaceState = uiState,
                                                recipeState = recipeUiState,
                                                kitchenState = kitchenUiState,
                                                currentUserId = uiState.userId,
                                                onOpenWorkspaceSwitcher = { showSwitcherSheet = true },
                                                onOpenProfile = { selectedTab = ROUTE_SETTINGS },
                                                onOpenNotifications = {
                                                    smartKitchenViewModel.selectSection(SmartKitchenSection.ALERTS)
                                                    selectedTab = ROUTE_KITCHEN
                                                },
                                                onCookWithWhatYouHave = {
                                                    smartKitchenViewModel.selectSection(SmartKitchenSection.OVERVIEW)
                                                    selectedTab = ROUTE_KITCHEN
                                                },
                                                onAskAiChef = { selectedTab = ROUTE_AI },
                                                onScanIngredients = { selectedTab = ROUTE_AI },
                                                onAddIngredient = { showHomeAddPantryDialog = true },
                                                onFindRecipes = { selectedTab = ROUTE_RECIPES },
                                                onOpenShoppingList = {
                                                    smartKitchenViewModel.selectSection(SmartKitchenSection.SHOPPING)
                                                    selectedTab = ROUTE_KITCHEN
                                                },
                                                onOpenPantryFiltered = { quickFilter ->
                                                    smartKitchenViewModel.setPantryQuickFilter(quickFilter)
                                                    smartKitchenViewModel.selectSection(SmartKitchenSection.PANTRY)
                                                    selectedTab = ROUTE_KITCHEN
                                                },
                                                onOpenPlanner = { selectedTab = ROUTE_PLANNER },
                                                onRecipeClick = { recipeActions.selectRecipe(it.id) },
                                                onToggleFavorite = { recipeActions.toggleFavorite(it) },
                                                onAcceptInvitation = { workspaceActions.acceptInvitation(it) },
                                                onRejectInvitation = { workspaceActions.rejectInvitation(it) },
                                                onClearMessages = {
                                                    workspaceActions.clearMessages()
                                                    recipeActions.clearMessages()
                                                    smartKitchenViewModel.clearMessages()
                                                },
                                                resumableSession = cookUiState.resumableSnapshot?.session,
                                                onResumeCooking = resumeSavedSession,
                                                onDismissResumableSession = cookModeViewModel::dismissResumableBanner,
                                                bottomPadding = screenBottomPadding,
                                            )
                                        }
                                    }

                                    ROUTE_RECIPES -> {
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

                                    ROUTE_PLANNER -> {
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
                                                kitchenState = kitchenUiState.copy(activeSection = SmartKitchenSection.PLANNER),
                                                callbacks = kitchenCallbacks,
                                                onOpenWorkspaceSwitcher = { showSwitcherSheet = true },
                                                bottomPadding = screenBottomPadding,
                                                showStandalonePlannerHeader = true,
                                            )
                                        }
                                    }

                                    ROUTE_COLLECTIONS -> {
                                        Column(modifier = Modifier.fillMaxSize()) {
                                            SubRouteBackBar(
                                                title = "Collections",
                                                backContentDescription = "Back to Recipes",
                                                onBack = { selectedTab = ROUTE_RECIPES },
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .consumeWindowInsets(WindowInsets.statusBars),
                                            ) {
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
                                        }
                                    }

                                    ROUTE_MEMBERS -> {
                                        Column(modifier = Modifier.fillMaxSize()) {
                                            SubRouteBackBar(
                                                title = "Household & Members",
                                                backContentDescription = "Back to Account",
                                                onBack = { selectedTab = ROUTE_SETTINGS },
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .consumeWindowInsets(WindowInsets.statusBars),
                                            ) {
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
                                        }
                                    }

                                    ROUTE_AI -> {
                                        Column(modifier = Modifier.fillMaxSize()) {
                                            SubRouteBackBar(
                                                title = "AI Kitchen Assistant",
                                                backContentDescription = "Back to Smart Kitchen",
                                                onBack = { selectedTab = ROUTE_KITCHEN },
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .consumeWindowInsets(WindowInsets.statusBars),
                                            ) {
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
                                                        onVoiceLanguageChange = { tag ->
                                                            VoiceInputController.savePreferredLanguage(context, tag)
                                                            aiViewModel.setVoiceLanguage(tag)
                                                        },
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
                                                                    selectedTab = ROUTE_PLANNER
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
                                            onSaveDietaryPreferences = workspaceActions::saveDietaryPreferences,
                                            onSaveExtendedPreferences = workspaceActions::saveExtendedPreferences,
                                            notificationPreference = kitchenUiState.notificationPreference,
                                            onSaveNotificationPreference = smartKitchenViewModel::saveNotificationPreferences,
                                            onOpenHouseholdMembers = { selectedTab = ROUTE_MEMBERS },
                                            onOpenSmartKitchenPantry = {
                                                smartKitchenViewModel.selectSection(SmartKitchenSection.PANTRY)
                                                selectedTab = ROUTE_KITCHEN
                                            },
                                            onOpenSmartKitchenShopping = {
                                                smartKitchenViewModel.selectSection(SmartKitchenSection.SHOPPING)
                                                selectedTab = ROUTE_KITCHEN
                                            },
                                            authProviderLabel = authProviderLabel,
                                            isEmailVerified = isEmailVerified,
                                            isEmailPasswordAccount = isEmailPasswordAccount,
                                            account = account,
                                            onBuildExportData = {
                                                buildAccountDataExportJson(
                                                    uiState = uiState,
                                                    recipesCount = recipeUiState.recipes.size,
                                                    pantryCount = kitchenUiState.pantryItems.size,
                                                    mealPlanCount = kitchenUiState.mealPlanItems.size,
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        if (!useNavigationRail) {
                            FloatingNavPillBar(
                                items = navItems,
                                selectedRoute = activePrimaryRoute,
                                onSelect = { selectedTab = it },
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showHomeAddPantryDialog && uiState.activeFamily != null) {
        PantryItemFormDialog(
            title = "Add Pantry Ingredient",
            currency = kitchenUiState.defaultCurrency,
            initial = null,
            onDismiss = { showHomeAddPantryDialog = false },
            onSave = { item ->
                smartKitchenViewModel.savePantryItem(item, isNew = true)
                showHomeAddPantryDialog = false
            },
        )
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
        LogoutDialog(
            isGuest = isGuestMode,
            busy = uiState.isMutating,
            onConfirm = {
                showSignOutConfirm = false
                onSignOut()
            },
            onCancel = { showSignOutConfirm = false },
        )
    }
}

@Composable
private fun SubRouteBackBar(
    title: String,
    backContentDescription: String,
    onBack: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = backContentDescription,
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }
    }
}

private fun buildAccountDataExportJson(
    uiState: WorkspaceUiState,
    recipesCount: Int,
    pantryCount: Int,
    mealPlanCount: Int,
): String {
    val profile = uiState.profile
    val prefs = uiState.extendedPreferences
    val root = JSONObject()
    root.put("displayName", profile?.displayName.orEmpty())
    root.put("email", profile?.email.orEmpty())
    root.put("themeMode", profile?.themeMode ?: "system")
    root.put("unitSystem", profile?.unitSystem ?: "metric")
    root.put("dietaryTags", JSONArray(profile?.dietaryTags.orEmpty()))
    root.put("allergens", JSONArray(profile?.allergens.orEmpty()))
    root.put("dietaryStyle", prefs.dietaryStyle)
    root.put("preferredCuisines", JSONArray(prefs.preferredCuisines))
    root.put("spiceLevel", prefs.spiceLevel)
    root.put("cookingSkillLevel", prefs.cookingSkillLevel)
    root.put("preferredCookMinutes", prefs.preferredCookMinutes)
    root.put("defaultServings", prefs.defaultServings)
    root.put("activeHousehold", uiState.activeFamily?.name.orEmpty())
    root.put("recipesCount", recipesCount)
    root.put("pantryCount", pantryCount)
    root.put("mealPlanCount", mealPlanCount)
    return root.toString(2)
}
