package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ai.PantryItem
import com.example.core.RecipeEngine
import com.example.core.SmartKitchenEngine
import com.example.data.model.CurrencyOption
import com.example.data.model.ExpiryStatus
import com.example.data.model.GroceryCategories
import com.example.data.model.KitchenNotification
import com.example.data.model.KitchenStorageLocations
import com.example.data.model.LeftoverItem
import com.example.data.model.LeftoverStatus
import com.example.data.model.NotificationPreference
import com.example.data.model.PantryCategories
import com.example.data.model.PantryTransactionType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.KitchenStatusBadge
import com.example.ui.components.NeonVioletButton
import com.example.ui.components.PrimaryCoralButton
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.viewmodel.SmartKitchenUiState

// =============================================================================
// 1. PANTRY INVENTORY SECTION
// =============================================================================

@Composable
fun PantrySection(
    state: SmartKitchenUiState,
    onSearchChange: (String) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onQuickFilterChange: (String) -> Unit,
    onToggleSortByExpiry: () -> Unit,
    onSavePantryItem: (PantryItem, Boolean) -> Unit,
    onAdjustStock: (item: PantryItem, delta: Double, txType: PantryTransactionType, reason: String, cost: Double?, adminOverride: Boolean) -> Unit,
    onDeletePantryItem: (PantryItem) -> Unit,
    bottomPadding: PaddingValues,
) {
    val extended = FamilyFeastThemeTokens.extended
    var showAddDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<PantryItem?>(null) }
    var adjustingItem by remember { mutableStateOf<PantryItem?>(null) }
    var showLedgerDialog by remember { mutableStateOf(false) }

    val items = state.filteredPantryItems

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
            .testTag("pantry_section_list"),
    ) {
        // Search + Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = state.pantrySearchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search pantry items, storage, category...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pantry_search_input"),
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.canMutate) {
                        PrimaryCoralButton(
                            text = "Add Stock",
                            icon = Icons.Rounded.Add,
                            onClick = { showAddDialog = true },
                            tag = "pantry_add_btn",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedButton(
                        onClick = onToggleSortByExpiry,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("pantry_sort_btn"),
                    ) {
                        Text(if (state.pantrySortByExpiry) "Sort: Expiry" else "Sort: Name", maxLines = 1, softWrap = false)
                    }
                    Surface(
                        onClick = { showLedgerDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("pantry_ledger_btn"),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(Icons.Rounded.History, contentDescription = "View pantry history")
                        }
                    }
                }

                // Quick Status Filters
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val quickOptions = listOf(
                        "all" to "All (${state.pantryItems.size})",
                        "low_stock" to "Low Stock",
                        "expiring" to "Expiring Soon",
                        "expired" to "Expired",
                    )
                    items(quickOptions) { (key, label) ->
                        FilterChip(
                            selected = state.pantryQuickFilter == key,
                            onClick = { onQuickFilterChange(key) },
                            label = { Text(label, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("pantry_filter_$key"),
                        )
                    }
                }

                // Category Chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = state.pantryCategoryFilter == null,
                            onClick = { onCategoryFilterChange(null) },
                            label = { Text("All Categories", maxLines = 1, softWrap = false) },
                        )
                    }
                    items(PantryCategories.defaults) { cat ->
                        FilterChip(
                            selected = state.pantryCategoryFilter == cat,
                            onClick = {
                                onCategoryFilterChange(if (state.pantryCategoryFilter == cat) null else cat)
                            },
                            label = { Text(cat, maxLines = 1, softWrap = false) },
                        )
                    }
                }
            }
        }

        // Food Safety Reminder Banner
        item {
            FoodSafetyReminderCard(text = SmartKitchenEngine.FOOD_SAFETY_DISCLAIMER)
        }

        if (items.isEmpty()) {
            item {
                EmptyStateCard(
                    emoji = "🥫",
                    title = "No Pantry Items Match",
                    subtitle = "Track family pantry ingredients, quantities, expiry dates, and low-stock thresholds so meal planning & shopping lists stay accurate.",
                    action = if (state.canMutate) {
                        {
                            PrimaryCoralButton(
                                text = "Add Pantry Ingredient",
                                icon = Icons.Rounded.Add,
                                onClick = { showAddDialog = true },
                                tag = "pantry_empty_add_btn",
                            )
                        }
                    } else null,
                )
            }
        } else {
            items(items, key = { it.id }) { item ->
                val expStatus = SmartKitchenEngine.evaluateExpiryStatus(
                    item.expiryDateEpochMs,
                    state.notificationPreference.expiryLeadDays,
                )
                val lowStock = SmartKitchenEngine.isLowStock(item)
                PantryItemRowCard(
                    item = item,
                    expiryStatus = expStatus,
                    isLowStock = lowStock,
                    canMutate = state.canMutate,
                    onQuickMinus = {
                        onAdjustStock(item, -1.0, PantryTransactionType.CONSUMPTION, "Quick consumption", null, false)
                    },
                    onQuickPlus = {
                        onAdjustStock(item, 1.0, PantryTransactionType.PURCHASE, "Quick restock", null, false)
                    },
                    onAdjustDetail = { adjustingItem = item },
                    onEdit = { editingItem = item },
                    onDelete = { onDeletePantryItem(item) },
                )
            }
        }
    }

    if (showAddDialog) {
        PantryItemFormDialog(
            title = "Add Pantry Item",
            currency = state.defaultCurrency,
            initial = null,
            onDismiss = { showAddDialog = false },
            onSave = { built ->
                onSavePantryItem(built, true)
                showAddDialog = false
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
                onSavePantryItem(built, false)
                editingItem = null
            },
        )
    }

    adjustingItem?.let { target ->
        AdjustPantryStockDialog(
            item = target,
            isOwner = state.isOwner,
            onDismiss = { adjustingItem = null },
            onConfirm = { delta, txType, reason, cost, overrideNeg ->
                onAdjustStock(target, delta, txType, reason, cost, overrideNeg)
                adjustingItem = null
            },
        )
    }

    if (showLedgerDialog) {
        AlertDialog(
            onDismissRequest = { showLedgerDialog = false },
            title = { Text("Pantry Audit History (${state.pantryTransactions.size})") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (state.pantryTransactions.isEmpty()) {
                        Text("No pantry stock transactions recorded yet.")
                    } else {
                        state.pantryTransactions.take(25).forEach { tx ->
                            Column {
                                Text(
                                    text = "${tx.itemName} • ${PantryTransactionType.fromWire(tx.transactionType).label}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                val deltaPrefix = if (tx.deltaQuantity >= 0) "+" else ""
                                Text(
                                    text = "$deltaPrefix${RecipeEngine.formatCulinaryQuantity(tx.deltaQuantity)} ${tx.unit} -> ${RecipeEngine.formatCulinaryQuantity(tx.resultingQuantity)} ${tx.unit}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.aiAccent,
                                )
                                if (tx.reason.isNotBlank()) {
                                    Text(tx.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLedgerDialog = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun PantryItemRowCard(
    item: PantryItem,
    expiryStatus: ExpiryStatus,
    isLowStock: Boolean,
    canMutate: Boolean,
    onQuickMinus: () -> Unit,
    onQuickPlus: () -> Unit,
    onAdjustDetail: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val extended = FamilyFeastThemeTokens.extended
    val qtyText = listOf(RecipeEngine.formatCulinaryQuantity(item.quantity).ifBlank { "0" }, item.unit)
        .filter { it.isNotBlank() }
        .joinToString(" ")

    val (expBg, expFg) = expiryBadgeColors(expiryStatus)
    val expIcon = when (expiryStatus) {
        ExpiryStatus.EXPIRED -> Icons.Rounded.WarningAmber
        ExpiryStatus.EXPIRING_TODAY, ExpiryStatus.EXPIRING_SOON -> Icons.Rounded.Schedule
        else -> Icons.Rounded.Check
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pantry_item_${item.id}"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${item.category} • ${item.storageLocation}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = qtyText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = extended.aiAccent,
                    maxLines = 1,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                KitchenStatusBadge(
                    text = if (item.expiryDateEpochMs != null) {
                        "${expiryStatus.label} (${SmartKitchenEngine.formatShortEpochDate(item.expiryDateEpochMs)})"
                    } else expiryStatus.label,
                    icon = expIcon,
                    containerColor = expBg,
                    contentColor = expFg,
                )
                if (isLowStock) {
                    KitchenStatusBadge(
                        text = "LOW STOCK",
                        icon = Icons.Rounded.WarningAmber,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }

            if (canMutate) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(onClick = onQuickMinus, modifier = Modifier.testTag("pantry_minus_${item.id}")) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Consume 1 unit")
                    }
                    IconButton(onClick = onQuickPlus, modifier = Modifier.testTag("pantry_plus_${item.id}")) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add 1 unit")
                    }
                    IconButton(onClick = onAdjustDetail, modifier = Modifier.testTag("pantry_adjust_${item.id}")) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Record stock transaction")
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit pantry item", modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete pantry item",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PantryItemFormDialog(
    title: String,
    currency: String,
    initial: PantryItem?,
    onDismiss: () -> Unit,
    onSave: (PantryItem) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var qtyText by remember { mutableStateOf(initial?.quantity?.let { RecipeEngine.formatCulinaryQuantity(it) } ?: "1") }
    var unit by remember { mutableStateOf(initial?.unit?.ifBlank { "pcs" } ?: "g") }
    var category by remember { mutableStateOf(initial?.category?.ifBlank { PantryCategories.defaults.last() } ?: PantryCategories.defaults.first()) }
    var location by remember { mutableStateOf(initial?.storageLocation?.ifBlank { "Pantry" } ?: "Pantry") }
    var thresholdText by remember { mutableStateOf(initial?.minStockThreshold?.let { RecipeEngine.formatCulinaryQuantity(it) }.orEmpty()) }
    var purchaseIso by remember { mutableStateOf(initial?.purchaseDateEpochMs?.let { SmartKitchenEngine.formatIsoDate(it) }.orEmpty()) }
    var expiryIso by remember { mutableStateOf(initial?.expiryDateEpochMs?.let { SmartKitchenEngine.formatIsoDate(it) }.orEmpty()) }
    var costText by remember { mutableStateOf(initial?.estimatedCost?.let { RecipeEngine.formatCulinaryQuantity(it) }.orEmpty()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shadowElevation = 8.dp,
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(12.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                ErrorBanner(message = validationError, onDismiss = { validationError = null })
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; validationError = null },
                    label = { Text("Ingredient name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pantry_name_input"),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it; validationError = null },
                        label = { Text("Quantity") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it; validationError = null },
                        label = { Text("Unit (g, kg, ml, pcs)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text("Storage Location", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    KitchenStorageLocations.defaults.forEach { loc ->
                        FilterChip(
                            selected = location == loc,
                            onClick = { location = loc },
                            label = { Text(loc, maxLines = 1, softWrap = false) },
                        )
                    }
                }
                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    PantryCategories.defaults.forEach { cat ->
                        FilterChip(
                            selected = category == cat || PantryCategories.matches(category, cat),
                            onClick = { category = cat },
                            label = { Text(cat, maxLines = 1, softWrap = false) },
                        )
                    }
                }
                OutlinedTextField(
                    value = purchaseIso,
                    onValueChange = { purchaseIso = it; validationError = null },
                    label = { Text("Purchase date (YYYY-MM-DD, optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = expiryIso,
                    onValueChange = { expiryIso = it; validationError = null },
                    label = { Text("Expiry date (YYYY-MM-DD, optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = thresholdText,
                        onValueChange = { thresholdText = it; validationError = null },
                        label = { Text("Low-stock alert at") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = it; validationError = null },
                        label = { Text("Cost (${CurrencyOption.fromCode(currency).symbol})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = {
                            val parsedQty = qtyText.trim().toDoubleOrNull()
                            val parsedUnit = unit.trim()
                            val parsedThreshold = thresholdText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
                            val parsedCost = costText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
                            val dateRegex = Regex("\\d{4}-\\d{2}-\\d{2}")
                            val purchaseValid = purchaseIso.isBlank() || purchaseIso.trim().matches(dateRegex)
                            val expiryValid = expiryIso.isBlank() || expiryIso.trim().matches(dateRegex)
                            when {
                                name.isBlank() -> validationError = "Enter an ingredient name."
                                parsedQty == null || parsedQty < 0.0 -> validationError = "Quantity must be 0 or greater."
                                parsedUnit.isBlank() -> validationError = "Enter a valid measurement unit."
                                thresholdText.isNotBlank() && (parsedThreshold == null || parsedThreshold < 0.0) ->
                                    validationError = "Low-stock threshold cannot be negative."
                                costText.isNotBlank() && (parsedCost == null || parsedCost < 0.0) ->
                                    validationError = "Cost cannot be negative."
                                !purchaseValid || !expiryValid ->
                                    validationError = "Use YYYY-MM-DD format for dates."
                                else -> {
                                    val purchaseMs = purchaseIso.trim().takeIf { it.isNotEmpty() }
                                        ?.let { SmartKitchenEngine.parseIsoDateToEpochMs(it) }
                                    val expMs = expiryIso.trim().takeIf { it.isNotEmpty() }
                                        ?.let { SmartKitchenEngine.parseIsoDateToEpochMs(it) }
                                    val base = initial ?: PantryItem()
                                    onSave(
                                        base.copy(
                                            name = name.trim(),
                                            quantity = parsedQty,
                                            unit = parsedUnit,
                                            category = category,
                                            storageLocation = location,
                                            purchaseDateEpochMs = purchaseMs,
                                            expiryDateEpochMs = expMs,
                                            minStockThreshold = parsedThreshold,
                                            estimatedCost = parsedCost,
                                            currency = currency,
                                            notes = notes.trim(),
                                        )
                                    )
                                }
                            }
                        },
                        enabled = name.isNotBlank(),
                        modifier = Modifier.testTag("confirm_pantry_save_btn"),
                    ) { Text("Save") }
                }
            }
        }
    }
}

@Composable
private fun AdjustPantryStockDialog(
    item: PantryItem,
    isOwner: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (delta: Double, txType: PantryTransactionType, reason: String, cost: Double?, adminOverride: Boolean) -> Unit,
) {
    var txType by remember { mutableStateOf(PantryTransactionType.CONSUMPTION) }
    var amountText by remember { mutableStateOf("1") }
    var reason by remember { mutableStateOf("") }
    var costText by remember { mutableStateOf("") }
    var adminOverride by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update Stock • ${item.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Current: ${RecipeEngine.formatCulinaryQuantity(item.quantity)} ${item.unit}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val allowed = if (isOwner) PantryTransactionType.entries else PantryTransactionType.entries.filter { it != PantryTransactionType.ADMIN_CORRECTION }
                    items(allowed) { t ->
                        FilterChip(
                            selected = txType == t,
                            onClick = {
                                txType = t
                                adminOverride = (t == PantryTransactionType.ADMIN_CORRECTION)
                            },
                            label = { Text(t.label, maxLines = 1, softWrap = false) },
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (${item.unit})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (txType == PantryTransactionType.PURCHASE) {
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = it },
                        label = { Text("Purchase cost (optional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason (e.g., Cooked Dal Tadka)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isOwner && txType == PantryTransactionType.ADMIN_CORRECTION) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Owner Negative Override", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                        Switch(checked = adminOverride, onCheckedChange = { adminOverride = it })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    val signedDelta = when (txType) {
                        PantryTransactionType.PURCHASE -> kotlin.math.abs(amt)
                        PantryTransactionType.CONSUMPTION, PantryTransactionType.SPOILAGE -> -kotlin.math.abs(amt)
                        PantryTransactionType.ADJUSTMENT, PantryTransactionType.ADMIN_CORRECTION -> amt
                    }
                    onConfirm(signedDelta, txType, reason, costText.toDoubleOrNull(), adminOverride && isOwner)
                },
                enabled = (amountText.toDoubleOrNull() ?: 0.0) != 0.0,
            ) { Text("Record") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// =============================================================================
// 2. LEFTOVERS SECTION
// =============================================================================

@Composable
fun LeftoversSection(
    state: SmartKitchenUiState,
    onSaveLeftover: (LeftoverItem, Boolean) -> Unit,
    onMarkStatus: (LeftoverItem, LeftoverStatus) -> Unit,
    onDeleteLeftover: (LeftoverItem) -> Unit,
    onAskAiLeftovers: () -> Unit,
    bottomPadding: PaddingValues,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    val activeLeftovers = remember(state.leftovers) {
        state.leftovers.filter { it.status == LeftoverStatus.ACTIVE.wireValue }
    }
    val pastLeftovers = remember(state.leftovers) {
        state.leftovers.filter { it.status != LeftoverStatus.ACTIVE.wireValue }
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
            .testTag("leftovers_section_list"),
    ) {
        item {
            FoodSafetyReminderCard(text = SmartKitchenEngine.LEFTOVER_STORAGE_GUIDANCE)
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (state.canMutate) {
                    PrimaryCoralButton(
                        text = "Log Leftover",
                        icon = Icons.Rounded.Add,
                        onClick = { showAddDialog = true },
                        tag = "leftovers_add_btn",
                        modifier = Modifier.weight(1f),
                    )
                }
                NeonVioletButton(
                    text = "AI Reuse Ideas",
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = onAskAiLeftovers,
                    tag = "leftovers_ask_ai_btn",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (activeLeftovers.isEmpty() && pastLeftovers.isEmpty()) {
            item {
                EmptyStateCard(
                    emoji = "🥡",
                    title = "No Leftovers Tracked",
                    subtitle = "Record cooked leftovers with storage method and use-by reminders to reduce household food waste.",
                )
            }
        } else {
            items(activeLeftovers, key = { it.id }) { item ->
                LeftoverCard(
                    item = item,
                    leadDays = state.notificationPreference.expiryLeadDays,
                    canMutate = state.canMutate,
                    onConsume = { onMarkStatus(item, LeftoverStatus.CONSUMED) },
                    onDiscard = { onMarkStatus(item, LeftoverStatus.DISCARDED) },
                    onDelete = { onDeleteLeftover(item) },
                )
            }
            if (pastLeftovers.isNotEmpty()) {
                item {
                    Text(
                        text = "PREVIOUS LEFTOVERS (${pastLeftovers.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(pastLeftovers.take(10), key = { it.id }) { item ->
                    LeftoverCard(
                        item = item,
                        leadDays = state.notificationPreference.expiryLeadDays,
                        canMutate = state.canMutate,
                        onConsume = null,
                        onDiscard = null,
                        onDelete = { onDeleteLeftover(item) },
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddLeftoverDialog(
            onDismiss = { showAddDialog = false },
            onSave = { built ->
                onSaveLeftover(built, true)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun LeftoverCard(
    item: LeftoverItem,
    leadDays: Int,
    canMutate: Boolean,
    onConsume: (() -> Unit)?,
    onDiscard: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    val statusEnum = LeftoverStatus.fromWire(item.status)
    val expStatus = SmartKitchenEngine.evaluateExpiryStatus(item.useByDateEpochMs, leadDays)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("leftover_card_${item.id}"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.dishName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${item.storageMethod} • ${item.quantityText.ifBlank { "${RecipeEngine.formatCulinaryQuantity(item.servingsRemaining)} srv" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = if (statusEnum == LeftoverStatus.ACTIVE) expStatus.label else statusEnum.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            if (item.useByDateEpochMs != null) {
                Text(
                    text = "Use-by reminder: ${SmartKitchenEngine.formatShortEpochDate(item.useByDateEpochMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (canMutate) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onConsume != null) {
                        OutlinedButton(onClick = onConsume, shape = RoundedCornerShape(12.dp)) {
                            Text("Consumed", maxLines = 1, softWrap = false)
                        }
                    }
                    if (onDiscard != null) {
                        OutlinedButton(onClick = onDiscard, shape = RoundedCornerShape(12.dp)) {
                            Text("Discarded", maxLines = 1, softWrap = false)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete leftover", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddLeftoverDialog(
    onDismiss: () -> Unit,
    onSave: (LeftoverItem) -> Unit,
) {
    var dishName by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("2 bowls") }
    var storage by remember { mutableStateOf("Refrigerator") }
    var useByIso by remember { mutableStateOf(SmartKitchenEngine.addDaysIso(SmartKitchenEngine.todayIso(), 2)) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Cooked Leftover") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = dishName,
                    onValueChange = { dishName = it },
                    label = { Text("Dish name (e.g., Dal Tadka)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("leftover_dish_input"),
                )
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text("Quantity / servings remaining") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Storage Method", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(KitchenStorageLocations.leftoverMethods) { m ->
                        FilterChip(
                            selected = storage == m,
                            onClick = { storage = m },
                            label = { Text(m, maxLines = 1, softWrap = false) },
                        )
                    }
                }
                OutlinedTextField(
                    value = useByIso,
                    onValueChange = { useByIso = it },
                    label = { Text("Use-by reminder (YYYY-MM-DD)") },
                    singleLine = true,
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
                    val useByMs = useByIso.trim().takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }
                        ?.let { SmartKitchenEngine.parseIsoDateToEpochMs(it) }
                    onSave(
                        LeftoverItem(
                            dishName = dishName.trim(),
                            quantityText = qtyText.trim(),
                            storageMethod = storage,
                            useByDateEpochMs = useByMs,
                            notes = notes.trim(),
                        )
                    )
                },
                enabled = dishName.isNotBlank(),
                modifier = Modifier.testTag("confirm_leftover_save_btn"),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// =============================================================================
// 3. ALERTS, NOTIFICATION PREFERENCES & AUTOMATION EVENTS SECTION
// =============================================================================

@Composable
fun AlertsAndAutomationSection(
    state: SmartKitchenUiState,
    onMarkNotificationRead: (KitchenNotification) -> Unit,
    onSaveNotificationPreferences: (NotificationPreference) -> Unit,
    bottomPadding: PaddingValues,
) {
    val extended = FamilyFeastThemeTokens.extended
    val pref = state.notificationPreference

    var leadDays by remember(pref.expiryLeadDays) { mutableIntStateOf(pref.expiryLeadDays.coerceIn(1, 30)) }
    var notifyExpiring by remember(pref.notifyExpiringSoon) { mutableStateOf(pref.notifyExpiringSoon) }
    var notifyExpired by remember(pref.notifyExpired) { mutableStateOf(pref.notifyExpired) }
    var notifyLowStock by remember(pref.notifyLowStock) { mutableStateOf(pref.notifyLowStock) }
    var notifyShopping by remember(pref.notifyShoppingUpdates) { mutableStateOf(pref.notifyShoppingUpdates) }
    var notifyMealPlan by remember(pref.notifyMealPlanReminders) { mutableStateOf(pref.notifyMealPlanReminders) }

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
            .testTag("alerts_section_list"),
    ) {
        item {
            FoodSafetyReminderCard(text = SmartKitchenEngine.FOOD_SAFETY_DISCLAIMER)
        }

        item {
            Text(
                text = "Kitchen Alerts (${state.unreadAlertCount} unread)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        if (state.notifications.isEmpty()) {
            item {
                EmptyStateCard(
                    emoji = "🔔",
                    title = "All Clear in Your Kitchen",
                    subtitle = "Expiry reminders, low-stock notices, and leftover alerts will appear here automatically without duplicates.",
                )
            }
        } else {
            items(state.notifications.take(20), key = { it.id }) { notif ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (!notif.read) extended.aiAccent else MaterialTheme.colorScheme.outline,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("alert_card_${notif.id}"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = notif.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = notif.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!notif.read) {
                            IconButton(
                                onClick = { onMarkNotificationRead(notif) },
                                modifier = Modifier.testTag("alert_mark_read_${notif.id}"),
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = "Mark alert read", tint = extended.limeAccent)
                            }
                        }
                    }
                }
            }
        }

        // Per-Member Notification Preferences Card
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
                    Text(
                        text = "Alert Preferences (Per Member)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Expiry Lead Time: $leadDays day(s)", style = MaterialTheme.typography.bodyMedium)
                        Row {
                            IconButton(onClick = { if (leadDays > 1) leadDays-- }) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease lead days")
                            }
                            IconButton(onClick = { if (leadDays < 30) leadDays++ }) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase lead days")
                            }
                        }
                    }
                    PrefToggleRow("Expiring soon alerts", notifyExpiring) { notifyExpiring = it }
                    PrefToggleRow("Expired item alerts", notifyExpired) { notifyExpired = it }
                    PrefToggleRow("Low-stock threshold alerts", notifyLowStock) { notifyLowStock = it }
                    PrefToggleRow("Shopping list updates", notifyShopping) { notifyShopping = it }
                    PrefToggleRow("Meal plan reminders", notifyMealPlan) { notifyMealPlan = it }

                    PrimaryCoralButton(
                        text = "Save Alert Preferences",
                        onClick = {
                            onSaveNotificationPreferences(
                                pref.copy(
                                    expiryLeadDays = leadDays,
                                    notifyExpiringSoon = notifyExpiring,
                                    notifyExpired = notifyExpired,
                                    notifyLowStock = notifyLowStock,
                                    notifyShoppingUpdates = notifyShopping,
                                    notifyMealPlanReminders = notifyMealPlan,
                                )
                            )
                        },
                        tag = "save_notif_prefs_btn",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Idempotent Automation Events Trace
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Text(
                        text = "Automation Event Log (${state.automationEvents.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "All events are deduplicated with SHA-256 idempotency keys and prepared for server-side scheduled workers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.automationEvents.isEmpty()) {
                        Text(
                            text = "No automation events recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        state.automationEvents.take(10).forEach { evt ->
                            Column {
                                Text(
                                    text = evt.summary.ifBlank { evt.eventType },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                )
                                Text(
                                    text = "${evt.eventType} • ${evt.deliveryStatus}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extended.aiAccent,
                                )
                                HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrefToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun FoodSafetyReminderCard(text: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("food_safety_disclaimer_card"),
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = "Food safety reminder",
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}
