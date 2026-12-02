package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.RecipeEngine
import com.example.core.SmartKitchenEngine
import com.example.data.model.MealCalendarMode
import com.example.data.model.MealPlanItem
import com.example.data.model.MealPlanStatus
import com.example.data.model.MealSourceType
import com.example.data.model.Recipe
import com.example.data.model.SmartRecipeRecommendation
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NeonVioletButton
import com.example.ui.components.PastelPopCard
import com.example.ui.components.PrimaryCoralButton
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.viewmodel.SmartKitchenUiState

@Composable
fun MealPlannerSection(
    state: SmartKitchenUiState,
    onCalendarModeChange: (MealCalendarMode) -> Unit,
    onSelectDate: (String) -> Unit,
    onShiftWeek: (Int) -> Unit,
    onJumpToToday: () -> Unit,
    onAddCustomCategory: (String) -> Unit,
    onScheduleMeal: (dateIso: String, category: String, recipe: Recipe?, customTitle: String, servings: Double, notes: String) -> Unit,
    onUpdateMeal: (MealPlanItem) -> Unit,
    onDuplicateMeal: (MealPlanItem, String) -> Unit,
    onMoveMeal: (MealPlanItem, String) -> Unit,
    onReorderMeal: (MealPlanItem, Boolean) -> Unit,
    onDeleteMeal: (MealPlanItem) -> Unit,
    onGenerateShoppingProposal: () -> Unit,
    onAskAiToPlanWeek: () -> Unit,
    bottomPadding: PaddingValues,
) {
    val extended = FamilyFeastThemeTokens.extended
    val todayIso = remember { SmartKitchenEngine.todayIso() }
    val weekDates = remember(state.selectedDateIso) { SmartKitchenEngine.weekDatesIso(state.selectedDateIso) }
    val monthDates = remember(state.selectedDateIso) { SmartKitchenEngine.monthDatesIso(state.selectedDateIso) }

    var showScheduleDialog by remember { mutableStateOf(false) }
    var scheduleDefaultCategory by remember { mutableStateOf("Dinner") }
    var schedulePreselectedRecipe by remember { mutableStateOf<Recipe?>(null) }
    var editingMeal by remember { mutableStateOf<MealPlanItem?>(null) }
    var movingMeal by remember { mutableStateOf<MealPlanItem?>(null) }
    var duplicatingMeal by remember { mutableStateOf<MealPlanItem?>(null) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var showMealHistoryDialog by remember { mutableStateOf(false) }

    val selectedDayMeals = remember(state.mealPlanItems, state.selectedDateIso) {
        state.mealPlanItems
            .filter { it.dateIso == state.selectedDateIso }
            .sortedBy { it.sortOrder }
    }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = bottomPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("meal_planner_list"),
    ) {
        // Calendar Mode + Week Controls Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = SmartKitchenEngine.monthYearHeader(state.selectedDateIso),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = SmartKitchenEngine.shortDateHeader(state.selectedDateIso),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onShiftWeek(-1) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("planner_prev_week"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous week")
                            }
                            TextButton(
                                onClick = onJumpToToday,
                                modifier = Modifier.testTag("planner_today_btn"),
                            ) {
                                Text("Today", maxLines = 1, softWrap = false)
                            }
                            IconButton(
                                onClick = { onShiftWeek(1) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("planner_next_week"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next week")
                            }
                        }
                    }

                    // Daily / Weekly / Monthly Switcher
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        MealCalendarMode.entries.forEach { mode ->
                            val selected = state.calendarMode == mode
                            Surface(
                                onClick = { onCalendarModeChange(mode) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) extended.aiAccent else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (selected) extended.onAiAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("planner_mode_${mode.name.lowercase()}"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    // Weekly strip or Monthly compact calendar grid
                    when (state.calendarMode) {
                        MealCalendarMode.DAILY, MealCalendarMode.WEEKLY -> {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                weekDates.forEach { dateIso ->
                                    val isSelected = dateIso == state.selectedDateIso
                                    val isToday = dateIso == todayIso
                                    val count = state.mealPlanItems.count { it.dateIso == dateIso }
                                    val dayNum = dateIso.takeLast(2).trimStart('0').ifBlank { dateIso.takeLast(2) }
                                    Surface(
                                        onClick = { onSelectDate(dateIso) },
                                        shape = RoundedCornerShape(16.dp),
                                        color = when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            isToday -> extended.aiAccent.copy(alpha = 0.22f)
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        border = if (isToday && !isSelected) BorderStroke(1.5.dp, extended.aiAccent) else null,
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("planner_day_$dateIso"),
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                                        ) {
                                            Text(
                                                text = SmartKitchenEngine.shortDayLabel(dateIso),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = dayNum,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                            Spacer(Modifier.height(3.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (count > 0) {
                                                            if (isSelected) extended.limeAccent else extended.aiAccent
                                                        } else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                                    ),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        MealCalendarMode.MONTHLY -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                monthDates.chunked(7).forEach { weekRow ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        weekRow.forEach { dateIso ->
                                            val isSelected = dateIso == state.selectedDateIso
                                            val isToday = dateIso == todayIso
                                            val count = state.mealPlanItems.count { it.dateIso == dateIso }
                                            val dayNum = dateIso.takeLast(2).trimStart('0')
                                            Surface(
                                                onClick = { onSelectDate(dateIso) },
                                                shape = RoundedCornerShape(10.dp),
                                                color = when {
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    isToday -> extended.aiAccent.copy(alpha = 0.22f)
                                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(44.dp),
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center,
                                                ) {
                                                    Text(
                                                        text = dayNum,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                    )
                                                    if (count > 0) {
                                                        Text(
                                                            text = "•".repeat(count.coerceAtMost(3)),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (isSelected) extended.limeAccent else extended.aiAccent,
                                                            maxLines = 1,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        repeat(7 - weekRow.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Action Row: Generate Shopping List + Ask AI + History
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        PrimaryCoralButton(
                            text = "Shop Week",
                            icon = Icons.Rounded.ShoppingCart,
                            onClick = onGenerateShoppingProposal,
                            tag = "planner_generate_shopping_btn",
                            modifier = Modifier.weight(1f),
                        )
                        NeonVioletButton(
                            text = "AI Plan",
                            icon = Icons.Rounded.AutoAwesome,
                            onClick = onAskAiToPlanWeek,
                            tag = "planner_ask_ai_btn",
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            onClick = { showMealHistoryDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("planner_history_btn"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.History,
                                    contentDescription = "View meal history",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Day Header + Add Meal / Custom Category
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.calendarMode == MealCalendarMode.WEEKLY) {
                            "Meals • ${SmartKitchenEngine.shortDateHeader(state.selectedDateIso)}"
                        } else {
                            "Schedule • ${SmartKitchenEngine.shortDateHeader(state.selectedDateIso)}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${selectedDayMeals.size} meal(s) planned • ${if (state.canMutate) "Tap to edit or reorder" else "Read-only (Viewer)"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (state.canMutate) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { showAddCategoryDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("planner_add_category_btn"),
                        ) {
                            Text("+ Slot", maxLines = 1, softWrap = false)
                        }
                        PrimaryCoralButton(
                            text = "Add",
                            icon = Icons.Rounded.Add,
                            onClick = {
                                scheduleDefaultCategory = "Dinner"
                                schedulePreselectedRecipe = null
                                showScheduleDialog = true
                            },
                            tag = "planner_add_meal_btn",
                        )
                    }
                }
            }
        }

        // Meal Category Slots for Selected Day
        if (selectedDayMeals.isEmpty()) {
            item {
                EmptyStateCard(
                    emoji = "🍽️",
                    title = "No Meals Scheduled Yet",
                    subtitle = "Schedule a saved family recipe, add a custom dish, or ask the AI Chef to propose a balanced weekly plan.",
                    action = if (state.canMutate) {
                        {
                            PrimaryCoralButton(
                                text = "Schedule First Meal",
                                icon = Icons.Rounded.CalendarMonth,
                                onClick = {
                                    scheduleDefaultCategory = "Dinner"
                                    schedulePreselectedRecipe = null
                                    showScheduleDialog = true
                                },
                                tag = "planner_empty_add_btn",
                            )
                        }
                    } else null,
                )
            }
        } else {
            items(state.allMealCategories, key = { "cat_$it" }) { category ->
                val catMeals = selectedDayMeals.filter { it.mealCategory.equals(category, ignoreCase = true) }
                if (catMeals.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = category.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = extended.aiAccent,
                            maxLines = 1,
                        )
                        catMeals.forEach { meal ->
                            val idxInDay = selectedDayMeals.indexOfFirst { it.id == meal.id }
                            ScheduledMealCard(
                                meal = meal,
                                canMutate = state.canMutate,
                                canMoveUp = idxInDay > 0,
                                canMoveDown = idxInDay in 0 until selectedDayMeals.lastIndex,
                                onEdit = { editingMeal = meal },
                                onDuplicate = { duplicatingMeal = meal },
                                onMoveDate = { movingMeal = meal },
                                onMoveUp = { onReorderMeal(meal, true) },
                                onMoveDown = { onReorderMeal(meal, false) },
                                onDelete = { onDeleteMeal(meal) },
                            )
                        }
                    }
                }
            }
        }

        // Weekly Summary Strip when in WEEKLY mode
        if (state.calendarMode == MealCalendarMode.WEEKLY) {
            val otherWeekMeals = state.mealPlanItems.filter { it.dateIso in weekDates && it.dateIso != state.selectedDateIso }
            if (otherWeekMeals.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(14.dp),
                        ) {
                            Text(
                                text = "Rest of This Week (${otherWeekMeals.size} meals)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            otherWeekMeals.take(8).forEach { m ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSelectDate(m.dateIso) }
                                        .padding(vertical = 6.dp, horizontal = 6.dp),
                                ) {
                                    Text(
                                        text = SmartKitchenEngine.shortDayLabel(m.dateIso),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = extended.aiAccent,
                                        modifier = Modifier.width(40.dp),
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = "${m.mealCategory}: ${m.displayTitle}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${RecipeEngine.formatCulinaryQuantity(m.servings)} srv",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Intelligent Recipe Recommendations Carousel
        if (state.recommendations.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Smart Suggestions for Your Pantry",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.testTag("planner_recommendations_row"),
                    ) {
                        items(state.recommendations.take(6), key = { "rec_${it.recipe.id}" }) { rec ->
                            RecommendationPlannerCard(
                                rec = rec,
                                canMutate = state.canMutate,
                                onQuickSchedule = {
                                    schedulePreselectedRecipe = rec.recipe
                                    scheduleDefaultCategory = rec.recipe.mealCategory.ifBlank { "Dinner" }
                                    showScheduleDialog = true
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showScheduleDialog) {
        ScheduleMealDialog(
            dateIso = state.selectedDateIso,
            categories = state.allMealCategories,
            defaultCategory = scheduleDefaultCategory,
            recipes = state.recipes,
            initialRecipe = schedulePreselectedRecipe,
            onDismiss = { showScheduleDialog = false },
            onConfirm = { cat, recipe, customTitle, servings, notes ->
                onScheduleMeal(state.selectedDateIso, cat, recipe, customTitle, servings, notes)
                showScheduleDialog = false
            },
        )
    }

    editingMeal?.let { target ->
        EditScheduledMealDialog(
            meal = target,
            categories = state.allMealCategories,
            recipes = state.recipes,
            onDismiss = { editingMeal = null },
            onSave = { updated ->
                onUpdateMeal(updated)
                editingMeal = null
            },
        )
    }

    movingMeal?.let { target ->
        PickTargetDateDialog(
            title = "Move \"${target.displayTitle}\"",
            currentDateIso = target.dateIso,
            onDismiss = { movingMeal = null },
            onSelectDate = { destIso ->
                onMoveMeal(target, destIso)
                movingMeal = null
            },
        )
    }

    duplicatingMeal?.let { target ->
        PickTargetDateDialog(
            title = "Duplicate \"${target.displayTitle}\"",
            currentDateIso = SmartKitchenEngine.addDaysIso(target.dateIso, 1),
            onDismiss = { duplicatingMeal = null },
            onSelectDate = { destIso ->
                onDuplicateMeal(target, destIso)
                duplicatingMeal = null
            },
        )
    }

    if (showAddCategoryDialog) {
        var newCat by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCategoryDialog = false },
            title = { Text("Add Meal Category") },
            text = {
                OutlinedTextField(
                    value = newCat,
                    onValueChange = { newCat = it },
                    label = { Text("e.g., Tiffin, Brunch, Late Supper") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_category_input"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAddCustomCategory(newCat)
                        showAddCategoryDialog = false
                    },
                    enabled = newCat.isNotBlank(),
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddCategoryDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showMealHistoryDialog) {
        val historyMeals = remember(state.mealPlanItems, todayIso) {
            state.mealPlanItems.filter { it.dateIso <= todayIso || it.status == MealPlanStatus.COOKED.wireValue }
                .sortedByDescending { it.dateIso }
        }
        AlertDialog(
            onDismissRequest = { showMealHistoryDialog = false },
            title = { Text("Meal History (${historyMeals.size})") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (historyMeals.isEmpty()) {
                        Text("No past or cooked meals recorded yet.")
                    } else {
                        historyMeals.take(25).forEach { m ->
                            Column {
                                Text(
                                    text = "${SmartKitchenEngine.shortDateHeader(m.dateIso)} • ${m.mealCategory}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extended.aiAccent,
                                )
                                Text(
                                    text = "${m.displayTitle} (${RecipeEngine.formatCulinaryQuantity(m.servings)} servings)",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMealHistoryDialog = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun ScheduledMealCard(
    meal: MealPlanItem,
    canMutate: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveDate: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
) {
    val extended = FamilyFeastThemeTokens.extended
    val srcLabel = MealSourceType.fromWire(meal.sourceType).label
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("meal_card_${meal.id}"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = meal.displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = extended.aiAccent.copy(alpha = 0.18f),
                        ) {
                            Text(
                                text = srcLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = extended.aiAccent,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = extended.limeAccent.copy(alpha = 0.22f),
                        ) {
                            Text(
                                text = "${RecipeEngine.formatCulinaryQuantity(meal.servings)} servings",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
            if (meal.notes.isNotBlank()) {
                Text(
                    text = meal.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (canMutate) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("meal_edit_${meal.id}")) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit meal", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDuplicate, modifier = Modifier.testTag("meal_duplicate_${meal.id}")) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate meal", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onMoveDate, modifier = Modifier.testTag("meal_move_${meal.id}")) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Move meal to another date", modifier = Modifier.size(18.dp))
                    }
                    if (canMoveUp) {
                        IconButton(onClick = onMoveUp) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move meal up", modifier = Modifier.size(18.dp))
                        }
                    }
                    if (canMoveDown) {
                        IconButton(onClick = onMoveDown) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move meal down", modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("meal_delete_${meal.id}")) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove meal",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecommendationPlannerCard(
    rec: SmartRecipeRecommendation,
    canMutate: Boolean,
    onQuickSchedule: () -> Unit,
) {
    val extended = FamilyFeastThemeTokens.extended
    val cardBg = if (rec.expiringRescuedIngredients.isNotEmpty()) extended.honeyCard else extended.lavenderCard
    PastelPopCard(
        containerColor = cardBg,
        modifier = Modifier.width(235.dp),
    ) {
        Text(
            text = if (rec.expiringRescuedIngredients.isNotEmpty()) "RESCUE EXPIRING" else "${rec.pantryMatchPercent}% PANTRY MATCH",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = rec.recipe.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = rec.reason,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (canMutate) {
            Spacer(Modifier.height(10.dp))
            PrimaryCoralButton(
                text = "Schedule",
                onClick = onQuickSchedule,
                tag = "rec_schedule_${rec.recipe.id}",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ScheduleMealDialog(
    dateIso: String,
    categories: List<String>,
    defaultCategory: String,
    recipes: List<Recipe>,
    initialRecipe: Recipe?,
    onDismiss: () -> Unit,
    onConfirm: (category: String, recipe: Recipe?, customTitle: String, servings: Double, notes: String) -> Unit,
) {
    var selectedCategory by remember { mutableStateOf(defaultCategory) }
    var useSavedRecipe by remember { mutableStateOf(initialRecipe != null || recipes.isNotEmpty()) }
    var chosenRecipe by remember { mutableStateOf(initialRecipe ?: recipes.firstOrNull()) }
    var customTitle by remember { mutableStateOf("") }
    var servingsText by remember { mutableStateOf((initialRecipe?.servings ?: 4.0).let { RecipeEngine.formatCulinaryQuantity(it).ifBlank { "4" } }) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule Meal • ${SmartKitchenEngine.shortDateHeader(dateIso)}") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text("Meal Slot", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat, maxLines = 1, softWrap = false) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = useSavedRecipe,
                        onClick = { useSavedRecipe = true },
                        enabled = recipes.isNotEmpty(),
                        label = { Text("Saved Recipe", maxLines = 1, softWrap = false) },
                    )
                    FilterChip(
                        selected = !useSavedRecipe,
                        onClick = { useSavedRecipe = false },
                        label = { Text("Custom Meal", maxLines = 1, softWrap = false) },
                    )
                }
                if (useSavedRecipe && recipes.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(recipes.take(15), key = { it.id }) { rec ->
                            FilterChip(
                                selected = chosenRecipe?.id == rec.id,
                                onClick = {
                                    chosenRecipe = rec
                                    servingsText = RecipeEngine.formatCulinaryQuantity(rec.servings).ifBlank { "4" }
                                },
                                label = { Text(rec.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = customTitle,
                        onValueChange = { customTitle = it },
                        label = { Text("Custom meal name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("schedule_custom_title_input"),
                    )
                }
                OutlinedTextField(
                    value = servingsText,
                    onValueChange = { servingsText = it },
                    label = { Text("Servings") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Meal notes (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val srv = servingsText.toDoubleOrNull()?.coerceIn(0.5, 100.0) ?: 4.0
                    onConfirm(
                        selectedCategory,
                        if (useSavedRecipe) chosenRecipe else null,
                        customTitle,
                        srv,
                        notes,
                    )
                },
                enabled = if (useSavedRecipe) chosenRecipe != null else customTitle.isNotBlank(),
                modifier = Modifier.testTag("confirm_schedule_meal_btn"),
            ) { Text("Schedule") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun EditScheduledMealDialog(
    meal: MealPlanItem,
    categories: List<String>,
    recipes: List<Recipe>,
    onDismiss: () -> Unit,
    onSave: (MealPlanItem) -> Unit,
) {
    var category by remember { mutableStateOf(meal.mealCategory) }
    var servingsText by remember { mutableStateOf(RecipeEngine.formatCulinaryQuantity(meal.servings).ifBlank { "4" }) }
    var notes by remember { mutableStateOf(meal.notes) }
    var status by remember { mutableStateOf(meal.status) }
    var replacedRecipe by remember { mutableStateOf(recipes.firstOrNull { it.id == meal.recipeId }) }
    var customTitle by remember { mutableStateOf(meal.customTitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Meal") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text("Category", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, maxLines = 1, softWrap = false) },
                        )
                    }
                }
                if (recipes.isNotEmpty()) {
                    Text("Replace with Saved Recipe", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(recipes.take(12), key = { it.id }) { rec ->
                            FilterChip(
                                selected = replacedRecipe?.id == rec.id,
                                onClick = { replacedRecipe = rec },
                                label = { Text(rec.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }
                }
                if (replacedRecipe == null) {
                    OutlinedTextField(
                        value = customTitle,
                        onValueChange = { customTitle = it },
                        label = { Text("Meal title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedTextField(
                    value = servingsText,
                    onValueChange = { servingsText = it },
                    label = { Text("Servings") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Status", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MealPlanStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st.wireValue,
                            onClick = { status = st.wireValue },
                            label = { Text(st.label, maxLines = 1, softWrap = false) },
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val srv = servingsText.toDoubleOrNull()?.coerceIn(0.5, 100.0) ?: meal.servings
                    onSave(
                        meal.copy(
                            mealCategory = category,
                            recipeId = replacedRecipe?.id.orEmpty(),
                            recipeTitle = replacedRecipe?.title.orEmpty(),
                            customTitle = if (replacedRecipe == null) customTitle.trim() else "",
                            servings = srv,
                            status = status,
                            notes = notes.trim(),
                        )
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun PickTargetDateDialog(
    title: String,
    currentDateIso: String,
    onDismiss: () -> Unit,
    onSelectDate: (String) -> Unit,
) {
    val upcoming = remember(currentDateIso) {
        val anchor = SmartKitchenEngine.todayIso()
        (0 until 10).map { SmartKitchenEngine.addDaysIso(anchor, it) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                upcoming.forEach { iso ->
                    Surface(
                        onClick = { onSelectDate(iso) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (iso == currentDateIso) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = SmartKitchenEngine.shortDateHeader(iso),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
