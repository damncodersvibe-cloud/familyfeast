package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.PantryItem
import com.example.data.model.FamilyMember
import com.example.data.model.KitchenNotification
import com.example.data.model.LeftoverItem
import com.example.data.model.LeftoverStatus
import com.example.data.model.MealCalendarMode
import com.example.data.model.MealPlanItem
import com.example.data.model.NotificationPreference
import com.example.data.model.PantryTransactionType
import com.example.data.model.Recipe
import com.example.data.model.ShoppingList
import com.example.data.model.ShoppingListItem
import com.example.ui.components.ErrorBanner
import com.example.ui.components.StatusToastBanner
import com.example.ui.components.WorkspaceSwitcherPill
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.viewmodel.SmartKitchenSection
import com.example.ui.viewmodel.SmartKitchenUiState
import com.example.ui.viewmodel.WorkspaceUiState

interface SmartKitchenCallbacks {
    fun onSelectSection(section: SmartKitchenSection)
    fun onClearMessages()
    fun onCalendarModeChange(mode: MealCalendarMode)
    fun onSelectDate(dateIso: String)
    fun onShiftWeek(deltaWeeks: Int)
    fun onJumpToToday()
    fun onAddCustomCategory(name: String)
    fun onScheduleMeal(dateIso: String, category: String, recipe: Recipe?, customTitle: String, servings: Double, notes: String)
    fun onUpdateMeal(item: MealPlanItem)
    fun onDuplicateMeal(item: MealPlanItem, targetDateIso: String)
    fun onMoveMeal(item: MealPlanItem, targetDateIso: String)
    fun onReorderMeal(item: MealPlanItem, moveUp: Boolean)
    fun onDeleteMeal(item: MealPlanItem)
    fun onGenerateShoppingProposal()
    fun onToggleProposalDeduction(key: String)
    fun onToggleProposalIncluded(key: String)
    fun onCommitProposalAsNewList(title: String, budget: Double?)
    fun onDismissProposal()
    fun onSelectShoppingList(listId: String)
    fun onCreateShoppingList(title: String, currency: String, budget: Double?)
    fun onUpdateShoppingListBudget(list: ShoppingList, currency: String, budget: Double?)
    fun onDeleteShoppingList(list: ShoppingList)
    fun onAddCustomShoppingItem(name: String, qty: Double?, unit: String, category: String, cost: Double?, notes: String)
    fun onUpdateShoppingItem(item: ShoppingListItem)
    fun onToggleShoppingPurchased(item: ShoppingListItem)
    fun onAssignShoppingMember(item: ShoppingListItem, member: FamilyMember?)
    fun onDeleteShoppingItem(item: ShoppingListItem)
    fun onUndoShopping()
    fun onCompleteShoppingTrip(syncToPantry: Boolean)
    fun onBuildShareShoppingText(): String
    fun onPantrySearchChange(query: String)
    fun onPantryCategoryChange(category: String?)
    fun onPantryQuickFilterChange(filter: String)
    fun onTogglePantrySortByExpiry()
    fun onSavePantryItem(item: PantryItem, isNew: Boolean)
    fun onAdjustPantryStock(item: PantryItem, delta: Double, txType: PantryTransactionType, reason: String, cost: Double?, adminOverride: Boolean)
    fun onDeletePantryItem(item: PantryItem)
    fun onSaveLeftover(item: LeftoverItem, isNew: Boolean)
    fun onMarkLeftoverStatus(item: LeftoverItem, status: LeftoverStatus)
    fun onDeleteLeftover(item: LeftoverItem)
    fun onMarkNotificationRead(notif: KitchenNotification)
    fun onSaveNotificationPreferences(pref: NotificationPreference)
    fun onAskAiPrompt(prompt: String)
}

@Composable
fun SmartKitchenHubScreen(
    workspaceState: WorkspaceUiState,
    kitchenState: SmartKitchenUiState,
    callbacks: SmartKitchenCallbacks,
    onOpenWorkspaceSwitcher: () -> Unit,
    bottomPadding: PaddingValues,
) {
    val extended = FamilyFeastThemeTokens.extended

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("smart_kitchen_hub_screen"),
    ) {
        // Top Header + Workspace Switcher
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Smart Kitchen",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Meal planner, shopping, pantry & alerts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                WorkspaceSwitcherPill(
                    activeFamily = workspaceState.activeFamily,
                    role = workspaceState.currentUserRole,
                    workspaceCount = workspaceState.families.size,
                    onClick = onOpenWorkspaceSwitcher,
                )
            }

            // Segmented Single-Line Section Pills
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(SmartKitchenSection.entries) { section ->
                    val selected = kitchenState.activeSection == section
                    val label = if (section == SmartKitchenSection.ALERTS && kitchenState.unreadAlertCount > 0) {
                        "${section.label} (${kitchenState.unreadAlertCount})"
                    } else {
                        section.label
                    }
                    Surface(
                        onClick = { callbacks.onSelectSection(section) },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) extended.aiAccent else MaterialTheme.colorScheme.surface,
                        contentColor = if (selected) extended.onAiAccent else MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) extended.aiAccent else MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("kitchen_tab_${section.name.lowercase()}"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            if (kitchenState.isLoading || kitchenState.isMutating) {
                LinearProgressIndicator(
                    color = extended.aiAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                )
            }

            ErrorBanner(
                message = kitchenState.errorMessage,
                onDismiss = callbacks::onClearMessages,
            )
            StatusToastBanner(
                message = kitchenState.statusBanner,
                onDismiss = callbacks::onClearMessages,
            )
        }

        // Active Section Content
        Box(modifier = Modifier.weight(1f)) {
            when (kitchenState.activeSection) {
                SmartKitchenSection.PLANNER -> MealPlannerSection(
                    state = kitchenState,
                    onCalendarModeChange = callbacks::onCalendarModeChange,
                    onSelectDate = callbacks::onSelectDate,
                    onShiftWeek = callbacks::onShiftWeek,
                    onJumpToToday = callbacks::onJumpToToday,
                    onAddCustomCategory = callbacks::onAddCustomCategory,
                    onScheduleMeal = callbacks::onScheduleMeal,
                    onUpdateMeal = callbacks::onUpdateMeal,
                    onDuplicateMeal = callbacks::onDuplicateMeal,
                    onMoveMeal = callbacks::onMoveMeal,
                    onReorderMeal = callbacks::onReorderMeal,
                    onDeleteMeal = callbacks::onDeleteMeal,
                    onGenerateShoppingProposal = callbacks::onGenerateShoppingProposal,
                    onAskAiToPlanWeek = {
                        callbacks.onAskAiPrompt("Plan a balanced 5-day family meal plan using our cookbook and pantry ingredients.")
                    },
                    bottomPadding = bottomPadding,
                )

                SmartKitchenSection.SHOPPING -> ShoppingSystemSection(
                    state = kitchenState,
                    onSelectList = callbacks::onSelectShoppingList,
                    onCreateList = callbacks::onCreateShoppingList,
                    onUpdateListBudget = callbacks::onUpdateShoppingListBudget,
                    onDeleteList = callbacks::onDeleteShoppingList,
                    onAddCustomItem = callbacks::onAddCustomShoppingItem,
                    onUpdateItem = callbacks::onUpdateShoppingItem,
                    onTogglePurchased = callbacks::onToggleShoppingPurchased,
                    onAssignMember = callbacks::onAssignShoppingMember,
                    onDeleteItem = callbacks::onDeleteShoppingItem,
                    onUndo = callbacks::onUndoShopping,
                    onCompleteTrip = callbacks::onCompleteShoppingTrip,
                    onBuildShareText = callbacks::onBuildShareShoppingText,
                    onPrepareFromWeek = callbacks::onGenerateShoppingProposal,
                    bottomPadding = bottomPadding,
                )

                SmartKitchenSection.PANTRY -> PantrySection(
                    state = kitchenState,
                    onSearchChange = callbacks::onPantrySearchChange,
                    onCategoryFilterChange = callbacks::onPantryCategoryChange,
                    onQuickFilterChange = callbacks::onPantryQuickFilterChange,
                    onToggleSortByExpiry = callbacks::onTogglePantrySortByExpiry,
                    onSavePantryItem = callbacks::onSavePantryItem,
                    onAdjustStock = callbacks::onAdjustPantryStock,
                    onDeletePantryItem = callbacks::onDeletePantryItem,
                    bottomPadding = bottomPadding,
                )

                SmartKitchenSection.LEFTOVERS -> LeftoversSection(
                    state = kitchenState,
                    onSaveLeftover = callbacks::onSaveLeftover,
                    onMarkStatus = callbacks::onMarkLeftoverStatus,
                    onDeleteLeftover = callbacks::onDeleteLeftover,
                    onAskAiLeftovers = {
                        callbacks.onAskAiPrompt("Suggest practical meal ideas to use our active leftovers safely.")
                    },
                    bottomPadding = bottomPadding,
                )

                SmartKitchenSection.ALERTS -> AlertsAndAutomationSection(
                    state = kitchenState,
                    onMarkNotificationRead = callbacks::onMarkNotificationRead,
                    onSaveNotificationPreferences = callbacks::onSaveNotificationPreferences,
                    bottomPadding = bottomPadding,
                )
            }
        }
    }

    // Non-destructive Pantry Deduction Review Dialog (Step 1 -> Step 2 approval before creating new shopping list)
    kitchenState.pendingDeductionProposal?.let { proposal ->
        PantryDeductionReviewDialog(
            proposal = proposal,
            onToggleDeduction = callbacks::onToggleProposalDeduction,
            onToggleIncluded = callbacks::onToggleProposalIncluded,
            onCommitNewList = callbacks::onCommitProposalAsNewList,
            onDismiss = callbacks::onDismissProposal,
        )
    }
}
