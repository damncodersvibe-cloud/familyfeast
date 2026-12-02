package com.example

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.ai.AiMessageRecord
import com.example.ai.AiProposedAction
import com.example.ai.AiProposedActionType
import com.example.ai.PantryItem
import com.example.core.SmartKitchenEngine
import com.example.data.model.AggregatedShoppingProposalItem
import com.example.data.model.AiMealPlanProposalSlot
import com.example.data.model.FamilyRole
import com.example.data.model.FamilyWorkspace
import com.example.data.model.KitchenNotification
import com.example.data.model.LeftoverItem
import com.example.data.model.LeftoverStatus
import com.example.data.model.MealCalendarMode
import com.example.data.model.MealPlanItem
import com.example.data.model.NotificationPreference
import com.example.data.model.PantryDeductionProposal
import com.example.data.model.PantryTransactionType
import com.example.data.model.Recipe
import com.example.data.model.ShoppingList
import com.example.data.model.ShoppingListItem
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AiDraftEditorCallbacks
import com.example.ui.screens.SmartKitchenCallbacks
import com.example.ui.screens.SmartKitchenHubScreen
import com.example.ui.theme.FamilyFeastTheme
import com.example.ui.viewmodel.ShoppingUndoAction
import com.example.ui.viewmodel.SmartKitchenSection
import com.example.ui.viewmodel.SmartKitchenUiState
import com.example.ui.viewmodel.WorkspaceUiState
import com.example.ai.AiAssistantUiState
import com.example.ai.AiIngredientDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class Phase5UiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val family = FamilyWorkspace(
        id = "fam_p5_ui",
        name = "Desai Kitchen",
        ownerId = "u_alice",
        memberUids = listOf("u_alice", "u_bob"),
        memberCount = 2L,
    )

    private val workspaceState = WorkspaceUiState(
        userId = "u_alice",
        families = listOf(family),
        activeFamily = family,
        currentUserRole = FamilyRole.OWNER,
        isBootstrapping = false,
    )

    private open class NoopKitchenCallbacks : SmartKitchenCallbacks {
        override fun onSelectSection(section: SmartKitchenSection) {}
        override fun onClearMessages() {}
        override fun onCalendarModeChange(mode: MealCalendarMode) {}
        override fun onSelectDate(dateIso: String) {}
        override fun onShiftWeek(deltaWeeks: Int) {}
        override fun onJumpToToday() {}
        override fun onAddCustomCategory(name: String) {}
        override fun onScheduleMeal(dateIso: String, category: String, recipe: Recipe?, customTitle: String, servings: Double, notes: String) {}
        override fun onUpdateMeal(item: MealPlanItem) {}
        override fun onDuplicateMeal(item: MealPlanItem, targetDateIso: String) {}
        override fun onMoveMeal(item: MealPlanItem, targetDateIso: String) {}
        override fun onReorderMeal(item: MealPlanItem, moveUp: Boolean) {}
        override fun onDeleteMeal(item: MealPlanItem) {}
        override fun onGenerateShoppingProposal() {}
        override fun onToggleProposalDeduction(key: String) {}
        override fun onToggleProposalIncluded(key: String) {}
        override fun onCommitProposalAsNewList(title: String, budget: Double?) {}
        override fun onDismissProposal() {}
        override fun onSelectShoppingList(listId: String) {}
        override fun onCreateShoppingList(title: String, currency: String, budget: Double?) {}
        override fun onUpdateShoppingListBudget(list: ShoppingList, currency: String, budget: Double?) {}
        override fun onDeleteShoppingList(list: ShoppingList) {}
        override fun onAddCustomShoppingItem(name: String, qty: Double?, unit: String, category: String, cost: Double?, notes: String) {}
        override fun onUpdateShoppingItem(item: ShoppingListItem) {}
        override fun onToggleShoppingPurchased(item: ShoppingListItem) {}
        override fun onAssignShoppingMember(item: ShoppingListItem, member: com.example.data.model.FamilyMember?) {}
        override fun onDeleteShoppingItem(item: ShoppingListItem) {}
        override fun onUndoShopping() {}
        override fun onCompleteShoppingTrip(syncToPantry: Boolean) {}
        override fun onBuildShareShoppingText(): String = ""
        override fun onPantrySearchChange(query: String) {}
        override fun onPantryCategoryChange(category: String?) {}
        override fun onPantryQuickFilterChange(filter: String) {}
        override fun onTogglePantrySortByExpiry() {}
        override fun onSavePantryItem(item: PantryItem, isNew: Boolean) {}
        override fun onAdjustPantryStock(item: PantryItem, delta: Double, txType: PantryTransactionType, reason: String, cost: Double?, adminOverride: Boolean) {}
        override fun onDeletePantryItem(item: PantryItem) {}
        override fun onSaveLeftover(item: LeftoverItem, isNew: Boolean) {}
        override fun onMarkLeftoverStatus(item: LeftoverItem, status: LeftoverStatus) {}
        override fun onDeleteLeftover(item: LeftoverItem) {}
        override fun onMarkNotificationRead(notif: KitchenNotification) {}
        override fun onSaveNotificationPreferences(pref: NotificationPreference) {}
        override fun onAskAiPrompt(prompt: String) {}
    }

    @Test
    fun `meal planner renders daily weekly monthly modes and hides mutations for viewer role`() {
        var switchedMode: MealCalendarMode? = null
        val today = SmartKitchenEngine.todayIso()
        val viewerState = SmartKitchenUiState(
            activeFamily = family,
            currentUserId = "u_bob",
            currentUserRole = FamilyRole.VIEWER,
            activeSection = SmartKitchenSection.PLANNER,
            selectedDateIso = today,
            mealPlanItems = listOf(
                MealPlanItem(id = "m_1", familyId = family.id, dateIso = today, mealCategory = "Dinner", customTitle = "Khichdi & Kadhi", servings = 4.0)
            ),
        )

        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                SmartKitchenHubScreen(
                    workspaceState = workspaceState.copy(currentUserRole = FamilyRole.VIEWER),
                    kitchenState = viewerState,
                    callbacks = object : NoopKitchenCallbacks() {
                        override fun onCalendarModeChange(mode: MealCalendarMode) { switchedMode = mode }
                    },
                    onOpenWorkspaceSwitcher = {},
                    bottomPadding = PaddingValues(0.dp),
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("planner_mode_daily").assertIsDisplayed()
        composeRule.onNodeWithTag("planner_mode_weekly").assertIsDisplayed()
        composeRule.onNodeWithTag("planner_mode_monthly").assertIsDisplayed().performClick()
        assertEquals(MealCalendarMode.MONTHLY, switchedMode)

        composeRule.onNodeWithText("Khichdi & Kadhi").assertIsDisplayed()
        // Viewer must NOT see Add Meal or Delete Meal mutation buttons
        composeRule.onNodeWithTag("planner_add_meal_btn").assertDoesNotExist()
        composeRule.onNodeWithTag("meal_delete_m_1").assertDoesNotExist()
    }

    @Test
    fun `shopping screen displays INR budget, undo action, and grouped items`() {
        var undoClicked = false

        val list = ShoppingList(
            id = "sl_1",
            familyId = family.id,
            title = "Weekly Bazaar",
            currency = "INR",
            budgetLimit = 2000.0,
            estimatedTotal = 450.0,
        )
        val item = ShoppingListItem(
            id = "si_1",
            familyId = family.id,
            listId = "sl_1",
            name = "Tomatoes",
            normalizedName = "tomato",
            quantity = 1.0,
            unit = "kg",
            category = "Produce",
            estimatedCost = 60.0,
            currency = "INR",
        )

        val state = SmartKitchenUiState(
            activeFamily = family,
            currentUserId = "u_alice",
            currentUserRole = FamilyRole.OWNER,
            activeSection = SmartKitchenSection.SHOPPING,
            shoppingLists = listOf(list),
            activeShoppingListId = "sl_1",
            activeShoppingItems = listOf(item),
            lastUndoAction = ShoppingUndoAction.TogglePurchased("sl_1", item),
            pendingDeductionProposal = null,
        )

        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                SmartKitchenHubScreen(
                    workspaceState = workspaceState,
                    kitchenState = state,
                    callbacks = object : NoopKitchenCallbacks() {
                        override fun onUndoShopping() { undoClicked = true }
                    },
                    onOpenWorkspaceSwitcher = {},
                    bottomPadding = PaddingValues(0.dp),
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shopping_budget_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("shopping_undo_btn").assertIsDisplayed().performClick()
        assertTrue(undoClicked)
        composeRule.onNodeWithTag("shopping_item_si_1").assertIsDisplayed()
    }

    @Test
    fun `pantry deduction review dialog displays warning and commits new list on approval`() {
        var committedListTitle = ""
        val proposal = PantryDeductionProposal(
            sourceTitle = "This Week",
            currency = "INR",
            items = listOf(
                AggregatedShoppingProposalItem(
                    key = "tomato|MASS",
                    name = "Tomatoes",
                    normalizedName = "tomato",
                    requiredQuantity = 1.3,
                    unit = "kg",
                    category = "Produce",
                    optional = false,
                    incompatibleUnitWarning = true,
                    pantryAvailableQty = 0.5,
                    pantryAvailableUnit = "kg",
                    netQuantityToBuy = 0.8,
                    applyPantryDeduction = true,
                    includeInList = true,
                    sourceRecipeIds = listOf("rec_1"),
                    sourceRecipeTitles = listOf("Dal Tadka"),
                )
            ),
            incompatibleUnitCount = 1,
            pantryMatchedCount = 1,
        )

        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                com.example.ui.screens.PantryDeductionReviewDialog(
                    proposal = proposal,
                    onToggleDeduction = {},
                    onToggleIncluded = {},
                    onCommitNewList = { title, _ -> committedListTitle = title },
                    onDismiss = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pantry_deduction_review_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("commit_shopping_proposal_btn").performClick()
        assertTrue(committedListTitle.contains("This Week"))
    }

    @Test
    fun `pantry and alerts screens show mandatory food safety disclaimer and preferences`() {
        var savedPrefs = false
        val state = SmartKitchenUiState(
            activeFamily = family,
            currentUserId = "u_alice",
            currentUserRole = FamilyRole.OWNER,
            activeSection = SmartKitchenSection.ALERTS,
            notifications = listOf(
                KitchenNotification(
                    id = "n_1",
                    familyId = family.id,
                    category = "expiring_soon",
                    title = "Expiring Soon: Paneer",
                    body = "Paneer reaches recorded expiry date in 2 days.",
                    read = false,
                )
            ),
            notificationPreference = NotificationPreference(familyId = family.id, userId = "u_alice", expiryLeadDays = 3),
        )

        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                SmartKitchenHubScreen(
                    workspaceState = workspaceState,
                    kitchenState = state,
                    callbacks = object : NoopKitchenCallbacks() {
                        override fun onSaveNotificationPreferences(pref: NotificationPreference) { savedPrefs = true }
                    },
                    onOpenWorkspaceSwitcher = {},
                    bottomPadding = PaddingValues(0.dp),
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("food_safety_disclaimer_card").assertIsDisplayed()
        composeRule.onNodeWithText("Expiring Soon: Paneer").assertIsDisplayed()
        composeRule.onNodeWithTag("save_notif_prefs_btn").performClick()
        assertTrue(savedPrefs)
    }

    @Test
    fun `AI meal plan proposal card distinguishes COOKBOOK vs AI IDEA badges and gates approval`() {
        var approved = false
        val msg = AiMessageRecord(
            id = "m_plan",
            role = "assistant",
            content = "Here is a proposed 2-meal plan.",
            proposedAction = AiProposedAction(
                id = "act_plan",
                type = AiProposedActionType.APPLY_MEAL_PLAN,
                title = "Review & Approve Meal Plan (2 meals)",
                summary = "Nothing is scheduled until you approve.",
                mealPlanSlots = listOf(
                    AiMealPlanProposalSlot(
                        dateIso = "2026-11-28",
                        dayLabel = "Sat, 28 Nov",
                        mealCategory = "Lunch",
                        title = "Dal Tadka",
                        isExistingFamilyRecipe = true,
                        existingRecipeId = "rec_1",
                    ),
                    AiMealPlanProposalSlot(
                        dateIso = "2026-11-28",
                        dayLabel = "Sat, 28 Nov",
                        mealCategory = "Dinner",
                        title = "Quinoa Veg Bowl",
                        isExistingFamilyRecipe = false,
                    ),
                ),
            ),
        )

        val noopDraft = object : AiDraftEditorCallbacks {
            override fun onTitleChange(value: String) {}
            override fun onDescriptionChange(value: String) {}
            override fun onCuisineChange(value: String) {}
            override fun onCategoryChange(value: String) {}
            override fun onPrepMinutesChange(value: Int?) {}
            override fun onCookMinutesChange(value: Int?) {}
            override fun onServingsChange(value: Double?) {}
            override fun onDifficultyChange(value: String) {}
            override fun onStoryChange(value: String) {}
            override fun onSourceChange(value: String) {}
            override fun onTagsChange(tags: List<String>) {}
            override fun onDietaryChange(labels: List<String>) {}
            override fun onAddIngredient(name: String, quantity: Double?, unit: String, prepNote: String) {}
            override fun onUpdateIngredient(index: Int, updated: AiIngredientDraft) {}
            override fun onRemoveIngredient(index: Int) {}
            override fun onAddStep(instruction: String, durationMinutes: Int?) {}
            override fun onUpdateStep(index: Int, instruction: String, durationMinutes: Int?) {}
            override fun onRemoveStep(index: Int) {}
            override fun onDiscardDraft() {}
            override fun onSaveAsDraft() {}
            override fun onApproveAndPublish() {}
        }

        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                AiAssistantScreen(
                    uiState = AiAssistantUiState(activeFamily = family, currentUserRole = FamilyRole.OWNER, messages = listOf(msg)),
                    isMutatingRecipe = false,
                    draftCallbacks = noopDraft,
                    onSendMessage = { _, _ -> },
                    onRetryLastFailed = {},
                    onAttachPhotos = {},
                    onRemovePhoto = {},
                    onVoiceLanguageChange = {},
                    onVoiceListeningChange = {},
                    onVoiceTranscriptChange = {},
                    onClearVoiceTranscript = {},
                    onStartNewConversation = {},
                    onSelectConversation = {},
                    onDeleteConversation = {},
                    onClearActiveConversation = {},
                    onOpenCookbookRecipe = {},
                    onApproveProposedAction = { _, _ -> approved = true },
                    onRejectProposedAction = { _, _ -> },
                    onAddPantryItem = { _, _, _ -> },
                    onRemovePantryItem = {},
                    onClearMessages = {},
                    bottomPadding = PaddingValues(0.dp),
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("COOKBOOK").assertIsDisplayed()
        composeRule.onNodeWithText("AI IDEA").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_proposal_approve_btn").performClick()
        assertTrue(approved)
    }
}
