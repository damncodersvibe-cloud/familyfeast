package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.RecipeEngine
import com.example.core.SmartKitchenEngine
import com.example.data.model.CurrencyOption
import com.example.data.model.FamilyMember
import com.example.data.model.GroceryCategories
import com.example.data.model.PantryDeductionProposal
import com.example.data.model.ShoppingList
import com.example.data.model.ShoppingListItem
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PrimaryCoralButton
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.viewmodel.SmartKitchenUiState

@Composable
fun ShoppingSystemSection(
    state: SmartKitchenUiState,
    onSelectList: (String) -> Unit,
    onCreateList: (title: String, currency: String, budgetLimit: Double?) -> Unit,
    onUpdateListBudget: (ShoppingList, String, Double?) -> Unit,
    onDeleteList: (ShoppingList) -> Unit,
    onAddCustomItem: (name: String, qty: Double?, unit: String, category: String, cost: Double?, notes: String) -> Unit,
    onUpdateItem: (ShoppingListItem) -> Unit,
    onTogglePurchased: (ShoppingListItem) -> Unit,
    onAssignMember: (ShoppingListItem, FamilyMember?) -> Unit,
    onDeleteItem: (ShoppingListItem) -> Unit,
    onUndo: () -> Unit,
    onCompleteTrip: (syncToPantry: Boolean) -> Unit,
    onBuildShareText: () -> String,
    onPrepareFromWeek: () -> Unit,
    bottomPadding: PaddingValues,
) {
    val context = LocalContext.current
    val extended = FamilyFeastThemeTokens.extended
    val activeList = state.activeShoppingList
    val currency = activeList?.currency ?: state.defaultCurrency

    var showNewListDialog by remember { mutableStateOf(false) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showAddItemDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ShoppingListItem?>(null) }
    var assigningItem by remember { mutableStateOf<ShoppingListItem?>(null) }
    var showCompleteTripDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }

    val groupedItems = remember(state.activeShoppingItems) {
        state.activeShoppingItems
            .sortedWith(compareBy<ShoppingListItem> { it.purchased }.thenBy { it.category }.thenBy { it.name.lowercase() })
            .groupBy { it.category.ifBlank { "Pantry" } }
    }
    val estimatedTotal = remember(state.activeShoppingItems) {
        state.activeShoppingItems.mapNotNull { it.estimatedCost }.sum()
    }
    val purchasedCount = remember(state.activeShoppingItems) {
        state.activeShoppingItems.count { it.purchased }
    }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = bottomPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shopping_system_list"),
    ) {
        // Multi-list selector bar
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(state.shoppingLists, key = { it.id }) { list ->
                        val selected = list.id == activeList?.id
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectList(list.id) },
                            label = {
                                Text(
                                    text = list.title,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            modifier = Modifier.testTag("shopping_list_chip_${list.id}"),
                        )
                    }
                }
                if (state.canMutate) {
                    OutlinedButton(
                        onClick = { showNewListDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("shopping_new_list_btn"),
                    ) {
                        Text("+ List", maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        // Undo Banner
        if (state.lastUndoAction != null && state.canMutate) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = extended.aiAccent.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, extended.aiAccent),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "Shopping list updated",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                        TextButton(
                            onClick = onUndo,
                            modifier = Modifier.testTag("shopping_undo_btn"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Undo", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // Budget, Currency & Quick Actions Card
        if (activeList != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeList.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "$purchasedCount / ${state.activeShoppingItems.size} checked • Est. ${SmartKitchenEngine.formatMoney(estimatedTotal, currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        val shareBody = onBuildShareText()
                                        if (shareBody.isNotBlank()) {
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, activeList.title)
                                                putExtra(Intent.EXTRA_TEXT, shareBody)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Share Shopping List"))
                                        }
                                    },
                                    modifier = Modifier.testTag("shopping_share_btn"),
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Share shopping list")
                                }
                                IconButton(
                                    onClick = { showHistoryDialog = true },
                                    modifier = Modifier.testTag("shopping_history_btn"),
                                ) {
                                    Icon(Icons.Rounded.History, contentDescription = "Shopping history")
                                }
                            }
                        }

                        // Budget progress bar (INR ₹ default, configurable)
                        val budget = activeList.budgetLimit
                        if (budget != null && budget > 0.0) {
                            val ratio = (estimatedTotal / budget).toFloat().coerceIn(0f, 1f)
                            val overBudget = estimatedTotal > budget
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = if (overBudget) "Over Budget" else "Budget (${activeList.currency})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (overBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "${SmartKitchenEngine.formatMoney(estimatedTotal, currency)} / ${SmartKitchenEngine.formatMoney(budget, currency)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (overBudget) MaterialTheme.colorScheme.error else extended.limeAccent,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    color = if (overBudget) MaterialTheme.colorScheme.error else extended.limeAccent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp),
                                )
                            }
                        }

                        if (state.canMutate) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                PrimaryCoralButton(
                                    text = "Add Item",
                                    icon = Icons.Rounded.Add,
                                    onClick = { showAddItemDialog = true },
                                    tag = "shopping_add_item_btn",
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedButton(
                                    onClick = { showBudgetDialog = true },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("shopping_budget_btn"),
                                ) {
                                    Text("Budget (${CurrencyOption.fromCode(currency).symbol})", maxLines = 1, softWrap = false)
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                OutlinedButton(
                                    onClick = onPrepareFromWeek,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("shopping_from_week_btn"),
                                ) {
                                    Text("From Meal Plan", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { showCompleteTripDialog = true },
                                    enabled = purchasedCount > 0,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("shopping_complete_trip_btn"),
                                ) {
                                    Icon(Icons.Rounded.ShoppingBag, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Complete ($purchasedCount)", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Empty State or Grouped Shopping Items
        if (activeList == null || state.activeShoppingItems.isEmpty()) {
            item {
                EmptyStateCard(
                    emoji = "🛒",
                    title = if (activeList == null) "Create Your First Shopping List" else "This Shopping List Is Empty",
                    subtitle = "Generate a smart unit-aggregated list from your Meal Planner with non-destructive pantry comparison, or add items manually.",
                    action = if (state.canMutate) {
                        {
                            PrimaryCoralButton(
                                text = if (activeList == null) "Create Shopping List" else "Add First Item",
                                icon = Icons.Rounded.Add,
                                onClick = {
                                    if (activeList == null) showNewListDialog = true else showAddItemDialog = true
                                },
                                tag = "shopping_empty_cta_btn",
                            )
                        }
                    } else null,
                )
            }
        } else {
            groupedItems.forEach { (category, items) ->
                item(key = "header_$category") {
                    Text(
                        text = "${category.uppercase()} (${items.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = extended.aiAccent,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                items(items, key = { it.id }) { item ->
                    ShoppingItemCard(
                        item = item,
                        currency = currency,
                        canMutate = state.canMutate,
                        onTogglePurchased = { onTogglePurchased(item) },
                        onEdit = { editingItem = item },
                        onAssign = { assigningItem = item },
                        onDelete = { onDeleteItem(item) },
                    )
                }
            }
        }
    }

    if (showNewListDialog) {
        NewShoppingListDialog(
            defaultCurrency = state.defaultCurrency,
            onDismiss = { showNewListDialog = false },
            onCreate = { title, curr, budget ->
                onCreateList(title, curr, budget)
                showNewListDialog = false
            },
        )
    }

    if (showBudgetDialog && activeList != null) {
        BudgetCurrencyDialog(
            list = activeList,
            onDismiss = { showBudgetDialog = false },
            onSave = { curr, budget ->
                onUpdateListBudget(activeList, curr, budget)
                showBudgetDialog = false
            },
            onDeleteList = {
                onDeleteList(activeList)
                showBudgetDialog = false
            },
        )
    }

    if (showAddItemDialog) {
        ShoppingItemFormDialog(
            title = "Add Shopping Item",
            currency = currency,
            initial = null,
            onDismiss = { showAddItemDialog = false },
            onSave = { name, qty, unit, cat, cost, notes ->
                onAddCustomItem(name, qty, unit, cat, cost, notes)
                showAddItemDialog = false
            },
        )
    }

    editingItem?.let { target ->
        ShoppingItemFormDialog(
            title = "Edit Shopping Item",
            currency = currency,
            initial = target,
            onDismiss = { editingItem = null },
            onSave = { name, qty, unit, cat, cost, notes ->
                onUpdateItem(
                    target.copy(
                        name = name.trim(),
                        normalizedName = SmartKitchenEngine.normalizeIngredientName(name),
                        quantity = qty,
                        unit = unit.trim(),
                        category = cat,
                        estimatedCost = cost,
                        notes = notes.trim(),
                    )
                )
                editingItem = null
            },
        )
    }

    assigningItem?.let { target ->
        AlertDialog(
            onDismissRequest = { assigningItem = null },
            title = { Text("Assign \"${target.name}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = {
                            onAssignMember(target, null)
                            assigningItem = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Unassigned", modifier = Modifier.padding(12.dp))
                    }
                    state.familyMembers.forEach { member ->
                        Surface(
                            onClick = {
                                onAssignMember(target, member)
                                assigningItem = null
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (target.assignedToUid == member.userId) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "${member.displayName} (${com.example.data.model.FamilyRole.fromWire(member.role).label})",
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { assigningItem = null }) { Text("Close") } },
        )
    }

    if (showCompleteTripDialog) {
        var syncToPantry by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showCompleteTripDialog = false },
            title = { Text("Complete Shopping Trip") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Record $purchasedCount purchased item(s) to family shopping history. No payments or external orders are placed.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Also add purchased items to Pantry", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Opt-in only—your pantry is never modified automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = syncToPantry,
                            onCheckedChange = { syncToPantry = it },
                            modifier = Modifier.testTag("complete_trip_sync_pantry_switch"),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCompleteTrip(syncToPantry)
                        showCompleteTripDialog = false
                    },
                    modifier = Modifier.testTag("confirm_complete_trip_btn"),
                ) { Text("Record Trip") }
            },
            dismissButton = {
                TextButton(onClick = { showCompleteTripDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            title = { Text("Shopping History (${state.shoppingHistory.size})") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (state.shoppingHistory.isEmpty()) {
                        Text("No completed shopping trips recorded yet.")
                    } else {
                        state.shoppingHistory.take(20).forEach { entry ->
                            Column {
                                Text(
                                    text = entry.listTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${entry.summary} • Est. ${SmartKitchenEngine.formatMoney(entry.totalEstimatedCost, entry.currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showHistoryDialog = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun ShoppingItemCard(
    item: ShoppingListItem,
    currency: String,
    canMutate: Boolean,
    onTogglePurchased: () -> Unit,
    onEdit: () -> Unit,
    onAssign: () -> Unit,
    onDelete: () -> Unit,
) {
    val extended = FamilyFeastThemeTokens.extended
    val qtyLabel = listOf(RecipeEngine.formatCulinaryQuantity(item.quantity), item.unit)
        .filter { it.isNotBlank() }
        .joinToString(" ")

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (item.purchased) 0.65f else 1f),
        border = BorderStroke(
            1.dp,
            if (item.incompatibleUnitWarning) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shopping_item_${item.id}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = canMutate) { onTogglePurchased() }
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Icon(
                imageVector = if (item.purchased) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = if (item.purchased) "Purchased" else "Mark purchased",
                tint = if (item.purchased) extended.limeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (qtyLabel.isNotBlank()) "$qtyLabel ${item.name}" else item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (item.purchased) TextDecoration.LineThrough else TextDecoration.None,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val metaParts = buildList {
                    if (item.estimatedCost != null) add(SmartKitchenEngine.formatMoney(item.estimatedCost, currency))
                    if (item.assignedToName.isNotBlank()) add("Assigned: ${item.assignedToName}")
                    if (item.deductedFromPantry && item.pantryAvailableQty != null) {
                        add("Pantry checked (${RecipeEngine.formatCulinaryQuantity(item.pantryAvailableQty)} ${item.pantryAvailableUnit})")
                    }
                    if (item.sourceRecipeTitles.isNotEmpty()) {
                        add("For: ${item.sourceRecipeTitles.take(2).joinToString(", ")}")
                    }
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (item.incompatibleUnitWarning) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 3.dp),
                    ) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = "Incompatible units warning",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Units kept separate—verify quantity",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (canMutate) {
                IconButton(onClick = onAssign, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.PersonOutline, contentDescription = "Assign member", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit item", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(40.dp).testTag("shopping_delete_${item.id}")) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete item",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun PantryDeductionReviewDialog(
    proposal: PantryDeductionProposal,
    onToggleDeduction: (String) -> Unit,
    onToggleIncluded: (String) -> Unit,
    onCommitNewList: (title: String, budget: Double?) -> Unit,
    onDismiss: () -> Unit,
) {
    var listTitle by remember(proposal.sourceTitle) { mutableStateOf("Groceries • ${proposal.sourceTitle}") }
    var budgetText by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp)
                .heightIn(max = 620.dp)
                .testTag("pantry_deduction_review_sheet"),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            ) {
                Text(
                    text = "Review Shopping Proposal",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = proposal.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }

                OutlinedTextField(
                    value = listTitle,
                    onValueChange = { listTitle = it },
                    label = { Text("New shopping list name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { budgetText = it },
                    label = { Text("Optional budget (${CurrencyOption.fromCode(proposal.currency).symbol})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                ) {
                    items(proposal.items, key = { it.key }) { item ->
                        val effectiveQty = if (item.applyPantryDeduction) item.netQuantityToBuy else item.requiredQuantity
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Checkbox(
                                        checked = item.includeInList,
                                        onCheckedChange = { onToggleIncluded(item.key) },
                                        modifier = Modifier.testTag("proposal_include_${item.normalizedName}"),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${RecipeEngine.formatCulinaryQuantity(effectiveQty)} ${item.unit} ${item.name}".trim(),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        if (item.pantryAvailableQty != null) {
                                            Text(
                                                text = "Need ${RecipeEngine.formatCulinaryQuantity(item.requiredQuantity)} ${item.unit} • Pantry has ${RecipeEngine.formatCulinaryQuantity(item.pantryAvailableQty)} ${item.pantryAvailableUnit}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (item.incompatibleUnitWarning) {
                                            Text(
                                                text = "Incompatible units kept separate—verify quantity",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.tertiary,
                                            )
                                        }
                                    }
                                }
                                if (item.pantryAvailableQty != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, top = 4.dp),
                                    ) {
                                        Text("Pantry deduction", style = MaterialTheme.typography.labelSmall)
                                        FilterChip(
                                            selected = item.applyPantryDeduction,
                                            onClick = { onToggleDeduction(item.key) },
                                            label = {
                                                Text(
                                                    text = if (item.applyPantryDeduction) "Deducted" else "Buy full qty",
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            },
                                            modifier = Modifier.testTag("proposal_deduct_${item.normalizedName}"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", maxLines = 1, softWrap = false)
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = { onCommitNewList(listTitle, budgetText.toDoubleOrNull()) },
                        modifier = Modifier.testTag("commit_shopping_proposal_btn"),
                    ) {
                        Text("Create New List", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun NewShoppingListDialog(
    defaultCurrency: String,
    onDismiss: () -> Unit,
    onCreate: (title: String, currency: String, budget: Double?) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf(defaultCurrency) }
    var budgetText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Shopping List") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("List name (e.g., Weekend Bazaar)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_shopping_list_title_input"),
                )
                Text("Currency (INR ₹ default)", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CurrencyOption.entries.forEach { opt ->
                        FilterChip(
                            selected = currency == opt.code,
                            onClick = { currency = opt.code },
                            label = { Text("${opt.symbol} ${opt.code}", maxLines = 1, softWrap = false) },
                        )
                    }
                }
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { budgetText = it },
                    label = { Text("Budget limit (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(title, currency, budgetText.toDoubleOrNull()) },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("confirm_new_shopping_list_btn"),
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun BudgetCurrencyDialog(
    list: ShoppingList,
    onDismiss: () -> Unit,
    onSave: (currency: String, budget: Double?) -> Unit,
    onDeleteList: () -> Unit,
) {
    var currency by remember { mutableStateOf(list.currency) }
    var budgetText by remember { mutableStateOf(list.budgetLimit?.let { RecipeEngine.formatCulinaryQuantity(it) }.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Budget & Currency") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CurrencyOption.entries.forEach { opt ->
                        FilterChip(
                            selected = currency == opt.code,
                            onClick = { currency = opt.code },
                            label = { Text("${opt.symbol} ${opt.code}", maxLines = 1, softWrap = false) },
                        )
                    }
                }
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { budgetText = it },
                    label = { Text("Budget limit (${CurrencyOption.fromCode(currency).symbol})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = onDeleteList) {
                    Text("Delete This Shopping List", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(currency, budgetText.toDoubleOrNull()) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ShoppingItemFormDialog(
    title: String,
    currency: String,
    initial: ShoppingListItem?,
    onDismiss: () -> Unit,
    onSave: (name: String, qty: Double?, unit: String, category: String, cost: Double?, notes: String) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var qtyText by remember { mutableStateOf(initial?.quantity?.let { RecipeEngine.formatCulinaryQuantity(it) }.orEmpty()) }
    var unit by remember { mutableStateOf(initial?.unit.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category?.ifBlank { "Produce" } ?: "Produce") }
    var costText by remember { mutableStateOf(initial?.estimatedCost?.let { RecipeEngine.formatCulinaryQuantity(it) }.orEmpty()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Item name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shopping_item_name_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("Qty") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Unit (g, kg, pcs)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GroceryCategories.defaults) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, maxLines = 1, softWrap = false) },
                        )
                    }
                }
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it },
                    label = { Text("Estimated cost (${CurrencyOption.fromCode(currency).symbol})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(name, qtyText.toDoubleOrNull(), unit, category, costText.toDoubleOrNull(), notes)
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_shopping_item_btn"),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
