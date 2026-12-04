package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.PantryItem
import com.example.core.RecipeEngine
import com.example.core.SmartKitchenEngine
import com.example.data.model.ExpiryStatus
import com.example.data.model.FamilyMember
import com.example.data.model.KitchenNotification
import com.example.data.model.LeftoverItem
import com.example.data.model.LeftoverStatus
import com.example.data.model.MealCalendarMode
import com.example.data.model.MealPlanItem
import com.example.data.model.NotificationPreference
import com.example.data.model.PantryCategories
import com.example.data.model.PantryTransactionType
import com.example.data.model.Recipe
import com.example.data.model.ShoppingList
import com.example.data.model.ShoppingListItem
import com.example.data.model.SmartRecipeRecommendation
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.KitchenSectionHeader
import com.example.ui.components.KitchenStatusBadge
import com.example.ui.components.NeonVioletButton
import com.example.ui.components.PrimaryCoralButton
import com.example.ui.components.StatusToastBanner
import com.example.ui.components.WorkspaceSwitcherPill
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.theme.MotionTokens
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
    fun onOpenRecipe(recipe: Recipe) {}
    fun onStartCookMode(recipe: Recipe) {}
    fun onToggleSelectedIngredient(itemId: String) {}
    fun onClearSelectedIngredients() {}
}

@Composable
fun SmartKitchenHubScreen(
    workspaceState: WorkspaceUiState,
    kitchenState: SmartKitchenUiState,
    callbacks: SmartKitchenCallbacks,
    onOpenWorkspaceSwitcher: () -> Unit,
    bottomPadding: PaddingValues,
    showStandalonePlannerHeader: Boolean = false,
) {
    val reducedMotion = FamilyFeastThemeTokens.reducedMotion

    if (!showStandalonePlannerHeader && kitchenState.activeSection != SmartKitchenSection.OVERVIEW) {
        BackHandler { callbacks.onSelectSection(SmartKitchenSection.OVERVIEW) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("smart_kitchen_hub_screen"),
    ) {
        // Clean Header
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (!showStandalonePlannerHeader && kitchenState.activeSection != SmartKitchenSection.OVERVIEW) {
                    IconButton(
                        onClick = { callbacks.onSelectSection(SmartKitchenSection.OVERVIEW) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("kitchen_back_to_overview"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Smart Kitchen",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            showStandalonePlannerHeader -> "Meal Planner"
                            kitchenState.activeSection == SmartKitchenSection.OVERVIEW -> stringResource(R.string.kitchen_hub_title)
                            else -> kitchenState.activeSection.label
                        },
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            showStandalonePlannerHeader -> "Plan meals, scale servings & build grocery lists"
                            kitchenState.activeSection == SmartKitchenSection.OVERVIEW ->
                                stringResource(R.string.kitchen_hub_subtitle)
                            kitchenState.activeSection == SmartKitchenSection.PANTRY ->
                                "Track stock, categories, storage & expiry reminders"
                            kitchenState.activeSection == SmartKitchenSection.SHOPPING ->
                                "Categorized lists, budgets & pantry sync"
                            kitchenState.activeSection == SmartKitchenSection.LEFTOVERS ->
                                "Reduce waste with tracked cooked dishes"
                            kitchenState.activeSection == SmartKitchenSection.ALERTS ->
                                "Expiry & low-stock reminders"
                            else -> "Weekly schedule & grocery proposals"
                        },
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

            if (kitchenState.isLoading || kitchenState.isMutating) {
                LinearProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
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

        Box(modifier = Modifier.weight(1f)) {
            AnimatedContent(
                targetState = kitchenState.activeSection,
                transitionSpec = MotionTokens.screenContentTransform(reducedMotion),
                label = "smartKitchenSection",
            ) { section ->
                when (section) {
                    SmartKitchenSection.OVERVIEW -> SmartKitchenOverviewContent(
                        state = kitchenState,
                        callbacks = callbacks,
                        bottomPadding = bottomPadding,
                    )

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
    }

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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartKitchenOverviewContent(
    state: SmartKitchenUiState,
    callbacks: SmartKitchenCallbacks,
    bottomPadding: PaddingValues,
) {
    val extended = FamilyFeastThemeTokens.extended
    val leadDays = state.notificationPreference.expiryLeadDays
    var previewSearch by remember { mutableStateOf("") }
    var previewCategory by remember { mutableStateOf<String?>(null) }
    var showQuickAddDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<PantryItem?>(null) }
    var showCookWithIngredientsDialog by remember { mutableStateOf(false) }

    val availableItems = remember(state.pantryItems) {
        state.pantryItems.filter { (it.quantity ?: 0.0) > 0.0 }
    }
    val expiringSoonCount = remember(state.pantryItems, leadDays) {
        state.pantryItems.count { item ->
            val st = SmartKitchenEngine.evaluateExpiryStatus(item.expiryDateEpochMs, leadDays)
            st == ExpiryStatus.EXPIRING_TODAY || st == ExpiryStatus.EXPIRING_SOON || st == ExpiryStatus.EXPIRED
        }
    }
    val lowStockCount = remember(state.pantryItems) {
        state.pantryItems.count { SmartKitchenEngine.isLowStock(it) }
    }

    val previewItems = remember(state.pantryItems, previewSearch, previewCategory) {
        val q = previewSearch.trim().lowercase()
        state.pantryItems.filter { item ->
            val matchQ = q.isBlank() || item.name.lowercase().contains(q)
            val matchCat = previewCategory.isNullOrBlank() ||
                PantryCategories.matches(item.category, previewCategory!!)
            matchQ && matchCat
        }.take(5)
    }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 4.dp,
            bottom = bottomPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("smart_kitchen_overview_list"),
    ) {
        // B. Primary Intelligent Cooking Action
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = extended.secondarySurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp),
                ) {
                    Text(
                        text = "Cook with what you have",
                        style = MaterialTheme.typography.headlineMedium,
                        color = extended.onSecondarySurface,
                    )
                    Text(
                        text = if (state.selectedIngredientIds.isNotEmpty()) {
                            "Matching ${state.selectedIngredientIds.size} selected ingredient(s) against your cookbook."
                        } else {
                            "Select pantry ingredients, apply dietary preferences, and cook right away."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        PrimaryCoralButton(
                            text = if (availableItems.isEmpty()) "Add Ingredients" else "Pick Ingredients",
                            icon = if (availableItems.isEmpty()) Icons.Rounded.Add else Icons.Rounded.Kitchen,
                            onClick = {
                                if (availableItems.isEmpty() && state.canMutate) {
                                    showQuickAddDialog = true
                                } else {
                                    showCookWithIngredientsDialog = true
                                }
                            },
                            tag = "cook_with_what_you_have_btn",
                            modifier = Modifier.weight(1f),
                        )
                        NeonVioletButton(
                            text = "Ask AI Chef",
                            icon = Icons.Rounded.AutoAwesome,
                            onClick = {
                                val names = state.pantryItems
                                    .filter { it.id in state.selectedIngredientIds }
                                    .ifEmpty { availableItems.take(8) }
                                    .joinToString(", ") { it.name }
                                val prompt = if (names.isNotBlank()) {
                                    "What can I cook using these available ingredients: $names?"
                                } else {
                                    "Suggest practical family meal ideas I can cook today."
                                }
                                callbacks.onAskAiPrompt(prompt)
                            },
                            tag = "kitchen_ask_ai_btn",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // C. Kitchen Inventory Summary (navigable to filtered pantry)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KitchenSectionHeader(
                    title = "Inventory Summary",
                    actionLabel = "View All",
                    onAction = {
                        callbacks.onPantryQuickFilterChange("all")
                        callbacks.onSelectSection(SmartKitchenSection.PANTRY)
                    },
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    KitchenSummaryStatCard(
                        value = availableItems.size.toString(),
                        label = "Available",
                        icon = Icons.Rounded.Inventory2,
                        tint = extended.success,
                        onClick = {
                            callbacks.onPantryQuickFilterChange("all")
                            callbacks.onSelectSection(SmartKitchenSection.PANTRY)
                        },
                        tag = "kitchen_summary_available",
                        modifier = Modifier.weight(1f),
                    )
                    KitchenSummaryStatCard(
                        value = expiringSoonCount.toString(),
                        label = "Expiring Soon",
                        icon = Icons.Rounded.Schedule,
                        tint = if (expiringSoonCount > 0) extended.warning else extended.success,
                        onClick = {
                            callbacks.onPantryQuickFilterChange("expiring")
                            callbacks.onSelectSection(SmartKitchenSection.PANTRY)
                        },
                        tag = "kitchen_summary_expiring",
                        modifier = Modifier.weight(1f),
                    )
                    KitchenSummaryStatCard(
                        value = lowStockCount.toString(),
                        label = "Low Stock",
                        icon = Icons.Rounded.WarningAmber,
                        tint = if (lowStockCount > 0) MaterialTheme.colorScheme.error else extended.success,
                        onClick = {
                            callbacks.onPantryQuickFilterChange("low_stock")
                            callbacks.onSelectSection(SmartKitchenSection.PANTRY)
                        },
                        tag = "kitchen_summary_low_stock",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // D. Available Ingredients Preview
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KitchenSectionHeader(
                    title = "Available Ingredients",
                    actionLabel = if (state.pantryItems.size > 5) "View All (${state.pantryItems.size})" else "Manage",
                    onAction = { callbacks.onSelectSection(SmartKitchenSection.PANTRY) },
                )

                if (state.pantryItems.isEmpty()) {
                    EmptyStateCard(
                        emoji = "🥬",
                        title = "Your Pantry Is Empty",
                        subtitle = "Add ingredients you have on hand to get recipe matches and expiry reminders.",
                        action = if (state.canMutate) {
                            {
                                PrimaryCoralButton(
                                    text = "Add Ingredient",
                                    icon = Icons.Rounded.Add,
                                    onClick = { showQuickAddDialog = true },
                                    tag = "kitchen_empty_add_ingredient_btn",
                                )
                            }
                        } else null,
                    )
                } else {
                    OutlinedTextField(
                        value = previewSearch,
                        onValueChange = { previewSearch = it },
                        placeholder = { Text("Search available ingredients...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = previewCategory == null,
                                onClick = { previewCategory = null },
                                label = { Text("All", maxLines = 1, softWrap = false) },
                            )
                        }
                        items(PantryCategories.defaults) { cat ->
                            FilterChip(
                                selected = previewCategory == cat,
                                onClick = { previewCategory = if (previewCategory == cat) null else cat },
                                label = { Text(cat, maxLines = 1, softWrap = false) },
                            )
                        }
                    }

                    if (previewItems.isEmpty()) {
                        Text(
                            text = "No ingredients match this filter.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            previewItems.forEach { item ->
                                val expStatus = SmartKitchenEngine.evaluateExpiryStatus(item.expiryDateEpochMs, leadDays)
                                val lowStock = SmartKitchenEngine.isLowStock(item)
                                val qtyText = listOf(
                                    RecipeEngine.formatCulinaryQuantity(item.quantity).ifBlank { "0" },
                                    item.unit,
                                ).filter { it.isNotBlank() }.joinToString(" ")

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(14.dp),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "$qtyText • ${item.category}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                if (item.expiryDateEpochMs != null) {
                                                    val (bg, fg) = expiryBadgeColors(expStatus)
                                                    KitchenStatusBadge(
                                                        text = SmartKitchenEngine.formatShortEpochDate(item.expiryDateEpochMs),
                                                        icon = Icons.Rounded.Schedule,
                                                        containerColor = bg,
                                                        contentColor = fg,
                                                    )
                                                }
                                                if (lowStock) {
                                                    KitchenStatusBadge(
                                                        text = "Low Stock",
                                                        icon = Icons.Rounded.WarningAmber,
                                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                                    )
                                                }
                                            }
                                        }
                                        if (state.canMutate) {
                                            IconButton(
                                                onClick = { editingItem = item },
                                                modifier = Modifier.minimumInteractiveComponentSize(),
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Edit,
                                                    contentDescription = "Edit ${item.name}",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            IconButton(
                                                onClick = { callbacks.onDeletePantryItem(item) },
                                                modifier = Modifier.minimumInteractiveComponentSize(),
                                            ) {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Remove ${item.name}",
                                                    tint = MaterialTheme.colorScheme.error,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (state.canMutate) {
                            OutlinedButton(
                                onClick = { showQuickAddDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Item", maxLines = 1, softWrap = false)
                            }
                        }
                        OutlinedButton(
                            onClick = { callbacks.onSelectSection(SmartKitchenSection.PANTRY) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                        ) {
                            Text("View All (${state.pantryItems.size})", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // E. Recommended Recipes Based on Inventory & Preferences
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KitchenSectionHeader(
                    title = "Recommended Recipes",
                    subtitle = "Matched to your pantry and dietary preferences",
                )
                if (state.recommendations.isEmpty()) {
                    EmptyStateCard(
                        emoji = "🍽️",
                        title = "No Cookbook Matches Yet",
                        subtitle = "Add family recipes or adjust filters to see ingredient-matched cooking suggestions.",
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.recommendations.take(5).forEach { rec ->
                            SmartKitchenRecommendationCard(
                                rec = rec,
                                onOpenRecipe = { callbacks.onOpenRecipe(rec.recipe) },
                                onStartCooking = { callbacks.onStartCookMode(rec.recipe) },
                            )
                        }
                    }
                }
            }
        }

        // F. Secondary Actions (Clean grouped list)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KitchenSectionHeader(title = "More Kitchen Tools")
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        KitchenToolRow(
                            icon = Icons.Rounded.Inventory2,
                            title = "Manage Pantry",
                            subtitle = "${state.pantryItems.size} item(s) • Categories, storage & history",
                            onClick = { callbacks.onSelectSection(SmartKitchenSection.PANTRY) },
                            tag = "kitchen_tab_pantry",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        KitchenToolRow(
                            icon = Icons.Rounded.ShoppingCart,
                            title = "Shopping Lists",
                            subtitle = state.activeShoppingList?.title ?: "Organize groceries & sync with pantry",
                            onClick = { callbacks.onSelectSection(SmartKitchenSection.SHOPPING) },
                            tag = "kitchen_tab_shopping",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        KitchenToolRow(
                            icon = Icons.Rounded.CameraAlt,
                            title = "Scan Ingredients or Recipe",
                            subtitle = "Use AI Chef photo recognition with review before saving",
                            onClick = {
                                callbacks.onAskAiPrompt("Help me extract ingredients from a photo.")
                            },
                            tag = "kitchen_tool_scan",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        KitchenToolRow(
                            icon = Icons.Rounded.SwapHoriz,
                            title = "Ingredient Substitutions",
                            subtitle = "Ask AI Chef for practical cooking swaps",
                            onClick = {
                                callbacks.onAskAiPrompt("Suggest practical ingredient substitutions for what I have in my pantry.")
                            },
                            tag = "kitchen_tool_substitutions",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        KitchenToolRow(
                            icon = Icons.Rounded.Restaurant,
                            title = "Leftovers & Food Waste",
                            subtitle = "${state.leftovers.count { it.status == LeftoverStatus.ACTIVE.wireValue }} active leftover(s)",
                            onClick = { callbacks.onSelectSection(SmartKitchenSection.LEFTOVERS) },
                            tag = "kitchen_tab_leftovers",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        KitchenToolRow(
                            icon = Icons.Rounded.Notifications,
                            title = "Kitchen Alerts & Reminders",
                            subtitle = if (state.unreadAlertCount > 0) "${state.unreadAlertCount} unread alert(s)" else "All caught up",
                            onClick = { callbacks.onSelectSection(SmartKitchenSection.ALERTS) },
                            tag = "kitchen_tab_alerts",
                        )
                    }
                }
            }
        }
    }

    if (showQuickAddDialog) {
        PantryItemFormDialog(
            title = "Add Pantry Ingredient",
            currency = state.defaultCurrency,
            initial = null,
            onDismiss = { showQuickAddDialog = false },
            onSave = { built ->
                callbacks.onSavePantryItem(built, true)
                showQuickAddDialog = false
            },
        )
    }

    editingItem?.let { target ->
        PantryItemFormDialog(
            title = "Edit ${target.name}",
            currency = target.currency.ifBlank { state.defaultCurrency },
            initial = target,
            onDismiss = { editingItem = null },
            onSave = { built ->
                callbacks.onSavePantryItem(built, false)
                editingItem = null
            },
        )
    }

    if (showCookWithIngredientsDialog) {
        CookWithIngredientsSheet(
            pantryItems = availableItems,
            selectedIds = state.selectedIngredientIds,
            onToggleIngredient = callbacks::onToggleSelectedIngredient,
            onClear = callbacks::onClearSelectedIngredients,
            onDismiss = { showCookWithIngredientsDialog = false },
        )
    }
}

@Composable
private fun KitchenSummaryStatCard(
    value: String,
    label: String,
    icon: ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.testTag(tag),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SmartKitchenRecommendationCard(
    rec: SmartRecipeRecommendation,
    onOpenRecipe: () -> Unit,
    onStartCooking: () -> Unit,
) {
    val extended = FamilyFeastThemeTokens.extended
    val recipe = rec.recipe
    val totalReq = (rec.matchedPantryIngredients.size + rec.missingIngredients.size).coerceAtLeast(1)

    Surface(
        onClick = onOpenRecipe,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("kitchen_rec_card_${recipe.id}"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RecipePhotoBox(
                    dataUri = recipe.coverImageData,
                    contentDescription = "${recipe.title} photograph",
                    category = recipe.mealCategory,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = recipe.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${recipe.totalMinutes} min • ${rec.matchedPantryIngredients.size}/$totalReq available • ${rec.pantryMatchPercent}% match",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (rec.missingIngredients.isNotEmpty()) {
                        Text(
                            text = "Missing: ${rec.missingIngredients.take(3).joinToString(", ")}${if (rec.missingIngredients.size > 3) " +${rec.missingIngredients.size - 3}" else ""}",
                            style = MaterialTheme.typography.labelMedium,
                            color = extended.warning,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        KitchenStatusBadge(
                            text = "All ingredients ready",
                            icon = Icons.Rounded.CheckCircleOutline,
                            containerColor = extended.successContainer,
                            contentColor = extended.onSuccessContainer,
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = onOpenRecipe,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                ) {
                    Text("View Recipe", maxLines = 1, softWrap = false)
                }
                PrimaryCoralButton(
                    text = "Start Cooking",
                    icon = Icons.Rounded.PlayArrow,
                    onClick = onStartCooking,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun KitchenToolRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(tag),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(FamilyFeastThemeTokens.extended.secondarySurface),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CookWithIngredientsSheet(
    pantryItems: List<PantryItem>,
    selectedIds: Set<String>,
    onToggleIngredient: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Available Ingredients") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Pick ingredients you want to prioritize in today's recipes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (pantryItems.isEmpty()) {
                    Text("No available pantry ingredients recorded yet.")
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pantryItems.take(24).forEach { item ->
                            val selected = item.id in selectedIds
                            FilterChip(
                                selected = selected,
                                onClick = { onToggleIngredient(item.id) },
                                label = { Text(item.name, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Show Matches") }
        },
        dismissButton = {
            if (selectedIds.isNotEmpty()) {
                TextButton(onClick = onClear) { Text("Clear") }
            } else {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
    )
}

@Composable
internal fun expiryBadgeColors(status: ExpiryStatus): Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> {
    val extended = FamilyFeastThemeTokens.extended
    return when (status) {
        ExpiryStatus.EXPIRED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        ExpiryStatus.EXPIRING_TODAY, ExpiryStatus.EXPIRING_SOON -> extended.warningContainer to extended.onWarningContainer
        ExpiryStatus.FRESH -> extended.successContainer to extended.onSuccessContainer
        ExpiryStatus.UNKNOWN -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
}
