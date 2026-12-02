package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ai.PantryItem
import com.example.core.RecipeEngine
import com.example.data.model.Recipe
import com.example.data.model.RecipeMedia
import com.example.data.model.ScaledIngredientDisplay
import com.example.ui.components.PastelPopCard
import com.example.ui.components.PrimaryCoralButton
import com.example.ui.components.StatusToastBanner
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.theme.InkTextLight
import com.example.ui.viewmodel.CookModeUiState
import kotlin.math.abs

// =============================================================================
// 1. COOK MODE ENTRY SCREEN (Before Starting Cooking)
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CookModeEntryScreen(
    uiState: CookModeUiState,
    onAdjustServings: (Double) -> Unit,
    onStartCooking: () -> Unit,
    onPrepareIngredientsFirst: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val recipe = uiState.recipe ?: return
    val extended = FamilyFeastThemeTokens.extended
    val scaled = uiState.scaledIngredients
    val totalMinutes = (recipe.totalMinutes).takeIf { it > 0 } ?: (recipe.prepMinutes + recipe.cookMinutes)
    val heroDataUri = remember(recipe.coverImageData, uiState.recipeMedia) {
        recipe.coverImageData.ifBlank {
            uiState.recipeMedia.firstOrNull { it.mediaRole == "main" }?.dataUri
                ?: uiState.recipeMedia.firstOrNull()?.dataUri.orEmpty()
        }
    }
    val prepRequirements = remember(recipe.ingredients, recipe.steps) {
        buildList {
            val prepNotes = recipe.ingredients
                .mapNotNull { ing -> ing.prepNote.trim().takeIf { it.isNotBlank() }?.let { "${ing.name}: $it" } }
            addAll(prepNotes.take(6))
            if (recipe.prepMinutes > 0) add("Estimated prep time: ${recipe.prepMinutes} min")
            val timedSteps = recipe.steps.count { (it.durationMinutes ?: 0) > 0 }
            if (timedSteps > 0) add("$timedSteps step(s) include built-in timers")
        }
    }
    val hasApproximate = scaled.any { it.isApproximate }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("cook_entry_screen"),
    ) {
        // Top Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("cook_entry_back_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to recipe")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "READY TO COOK",
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.limeAccent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f),
        ) {
            // Recipe Hero Photo + Metadata
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        RecipePhotoBox(
                            dataUri = heroDataUri,
                            contentDescription = recipe.title,
                            category = recipe.mealCategory,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)),
                        )
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = recipe.title,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            if (recipe.shortDescription.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = recipe.shortDescription,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CookMetaPill(
                                    icon = Icons.Rounded.Schedule,
                                    text = if (totalMinutes > 0) "$totalMinutes min total" else "Flexible time",
                                )
                                CookMetaPill(
                                    text = recipe.difficulty.ifBlank { "Easy" },
                                )
                                CookMetaPill(
                                    text = "${recipe.steps.size} steps",
                                )
                                CookMetaPill(
                                    text = "Original: ${RecipeEngine.formatCulinaryQuantity(recipe.servings)} servings",
                                )
                            }
                        }
                    }
                }
            }

            // Serving Scaler Card (Original vs Adjusted kept separate)
            item {
                ServingAdjustmentCard(
                    baseServings = recipe.servings,
                    adjustedServings = uiState.adjustedServings,
                    hasApproximateWarning = hasApproximate,
                    onAdjustServings = onAdjustServings,
                )
            }

            // Preparation Requirements
            if (prepRequirements.isNotEmpty()) {
                item {
                    PastelPopCard(containerColor = extended.honeyCard) {
                        Text(
                            text = "PREPARATION REQUIREMENTS",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkTextLight.copy(alpha = 0.72f),
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(8.dp))
                        prepRequirements.forEach { req ->
                            Text(
                                text = "• $req",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkTextLight,
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            }

            // Scaled Ingredients Preview
            item {
                Text(
                    text = "Ingredients (${scaled.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            items(scaled, key = { it.ingredient.id.ifBlank { it.ingredient.name } }) { item ->
                CookIngredientPreviewRow(item = item, isScaled = abs(uiState.adjustedServings - recipe.servings) > 0.01)
            }
        }

        // Wet-Hands-Friendly Entry Action Footer (Two Required Options)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Button(
                    onClick = onStartCooking,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("cook_entry_start_cooking_button"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Start Cooking",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                OutlinedButton(
                    onClick = onPrepareIngredientsFirst,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("cook_entry_prepare_ingredients_button"),
                ) {
                    Icon(Icons.Rounded.Checklist, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Prepare Ingredients First",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

// =============================================================================
// 2. INGREDIENT PREPARATION MODE (Mise en Place — Session-Only Changes)
// =============================================================================

@Composable
fun IngredientPrepScreen(
    uiState: CookModeUiState,
    pantryItems: List<PantryItem>,
    canEditPantry: Boolean,
    onTogglePrepared: (String) -> Unit,
    onToggleUnavailable: (String) -> Unit,
    onUpdateSessionOverride: (String, Double?, String) -> Unit,
    onClearSessionOverride: (String) -> Unit,
    onAdjustServings: (Double) -> Unit,
    onRecordPantryConsumption: (List<Pair<PantryItem, Double>>) -> Unit,
    onStartCooking: () -> Unit,
    onReturnToRecipe: () -> Unit,
    onClearMessages: () -> Unit,
) {
    BackHandler { onReturnToRecipe() }
    val recipe = uiState.recipe ?: return
    val extended = FamilyFeastThemeTokens.extended
    val scaled = uiState.scaledIngredients
    val preparedCount = scaled.count { it.isPrepared }
    val unavailableCount = scaled.count { it.isUnavailable }
    val progress = if (scaled.isEmpty()) 1f else preparedCount.toFloat() / scaled.size.toFloat()

    var editingItem by remember { mutableStateOf<ScaledIngredientDisplay?>(null) }
    var showPantryOptInDialog by remember { mutableStateOf(false) }

    // Match recipe ingredients to pantry items ONLY for optional user-triggered consumption
    val matchedPantryPairs = remember(scaled, pantryItems) {
        scaled.mapNotNull { disp ->
            if (disp.isUnavailable) return@mapNotNull null
            val targetName = disp.ingredient.name.trim().lowercase()
            val match = pantryItems.firstOrNull { p ->
                val pn = p.name.trim().lowercase()
                pn == targetName || pn.contains(targetName) || targetName.contains(pn)
            }
            val qty = disp.adjustedQuantity
            if (match != null && qty != null && qty > 0.0 && RecipeEngine.canCombineUnits(match.unit, disp.adjustedUnit)) {
                match to qty
            } else null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ingredient_prep_screen"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            IconButton(
                onClick = onReturnToRecipe,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("prep_return_to_recipe_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Return to recipe")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "INGREDIENT PREPARATION",
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.aiAccent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(
                onClick = onReturnToRecipe,
                modifier = Modifier.testTag("prep_return_text_button"),
            ) {
                Text("Recipe", maxLines = 1, softWrap = false)
            }
        }

        uiState.statusBanner?.let { msg ->
            Box(modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
                StatusToastBanner(message = msg, onDismiss = onClearMessages)
            }
        }

        // Progress Bar + Guardrail Note
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "$preparedCount of ${scaled.size} ingredients prepped",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("prep_progress_label"),
                )
                if (unavailableCount > 0) {
                    Text(
                        text = "$unavailableCount unavailable",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = extended.limeAccent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp)),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Adjustments here apply only to this cooking session. Your saved family recipe and pantry stock remain untouched unless you choose otherwise.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            item {
                ServingAdjustmentCard(
                    baseServings = recipe.servings,
                    adjustedServings = uiState.adjustedServings,
                    hasApproximateWarning = scaled.any { it.isApproximate },
                    onAdjustServings = onAdjustServings,
                )
            }

            items(scaled, key = { it.ingredient.id.ifBlank { it.ingredient.name } }) { item ->
                val ingKey = item.ingredient.id.ifBlank { item.ingredient.name }
                IngredientPrepCard(
                    item = item,
                    isScaled = abs(uiState.adjustedServings - recipe.servings) > 0.01,
                    onTogglePrepared = { onTogglePrepared(ingKey) },
                    onToggleUnavailable = { onToggleUnavailable(ingKey) },
                    onEditSessionQuantity = { editingItem = item },
                    onResetOverride = { onClearSessionOverride(ingKey) },
                )
            }

            if (canEditPantry && matchedPantryPairs.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(14.dp),
                        ) {
                            Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = extended.aiAccent)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Optional Pantry Stock Update",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${matchedPantryPairs.size} ingredient(s) match your pantry with compatible units. Pantry is never auto-deducted.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            OutlinedButton(
                                onClick = { showPantryOptInDialog = true },
                                modifier = Modifier.testTag("prep_opt_in_pantry_button"),
                            ) {
                                Text("Record", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        // Bottom CTA
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                OutlinedButton(
                    onClick = onReturnToRecipe,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .weight(0.4f)
                        .height(56.dp),
                ) {
                    Text("Back", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = onStartCooking,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .weight(0.6f)
                        .height(56.dp)
                        .testTag("prep_proceed_to_cook_button"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Start Cooking", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
        }
    }

    editingItem?.let { target ->
        val ingKey = target.ingredient.id.ifBlank { target.ingredient.name }
        SessionIngredientOverrideDialog(
            item = target,
            onSave = { qty, unit ->
                onUpdateSessionOverride(ingKey, qty, unit)
                editingItem = null
            },
            onDismiss = { editingItem = null },
        )
    }

    if (showPantryOptInDialog) {
        OptInPantryConsumptionDialog(
            matchedPairs = matchedPantryPairs,
            onConfirm = {
                onRecordPantryConsumption(matchedPantryPairs)
                showPantryOptInDialog = false
            },
            onDismiss = { showPantryOptInDialog = false },
        )
    }
}

// =============================================================================
// REUSABLE SUB-COMPONENTS FOR ENTRY & PREP
// =============================================================================

@Composable
fun ServingAdjustmentCard(
    baseServings: Double,
    adjustedServings: Double,
    hasApproximateWarning: Boolean,
    onAdjustServings: (Double) -> Unit,
) {
    val extended = FamilyFeastThemeTokens.extended
    val isModified = abs(adjustedServings - baseServings) > 0.01
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cook_serving_scaler_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Serving Size",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Original: ${RecipeEngine.formatCulinaryQuantity(baseServings)} • Cooking: ${RecipeEngine.formatCulinaryQuantity(adjustedServings)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isModified) extended.limeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("cook_serving_comparison_text"),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        IconButton(
                            onClick = { onAdjustServings((adjustedServings - 1.0).coerceAtLeast(1.0)) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("cook_servings_decrease"),
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease servings")
                        }
                    }
                    Text(
                        text = RecipeEngine.formatCulinaryQuantity(adjustedServings),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .padding(horizontal = 6.dp)
                            .testTag("cook_servings_value"),
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        IconButton(
                            onClick = { onAdjustServings((adjustedServings + 1.0).coerceAtMost(50.0)) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("cook_servings_increase"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase servings")
                        }
                    }
                }
            }
            if (isModified) {
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Session-only scaling; original recipe stays at ${RecipeEngine.formatCulinaryQuantity(baseServings)}.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { onAdjustServings(baseServings) },
                        modifier = Modifier.testTag("cook_servings_reset"),
                    ) {
                        Text("Reset", maxLines = 1, softWrap = false)
                    }
                }
            }
            if (hasApproximateWarning) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = extended.honeyCard.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, extended.honeyCard),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(10.dp),
                    ) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = extended.honeyCard,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Some seasonings, leaveners, or unmeasured items scale approximately — taste and adjust as you cook.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.testTag("cook_scaling_approx_warning"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CookMetaPill(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CookIngredientPreviewRow(
    item: ScaledIngredientDisplay,
    isScaled: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.ingredient.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (item.ingredient.prepNote.isNotBlank()) {
                        Text(
                            text = item.ingredient.prepNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = item.adjustedQuantityText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (isScaled && item.originalQuantityText != item.adjustedQuantityText) {
                        Text(
                            text = "Orig: ${item.originalQuantityText}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (item.isApproximate) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.approximationWarning,
                    style = MaterialTheme.typography.labelSmall,
                    color = FamilyFeastThemeTokens.extended.honeyCard,
                )
            }
        }
    }
}

@Composable
private fun IngredientPrepCard(
    item: ScaledIngredientDisplay,
    isScaled: Boolean,
    onTogglePrepared: () -> Unit,
    onToggleUnavailable: () -> Unit,
    onEditSessionQuantity: () -> Unit,
    onResetOverride: () -> Unit,
) {
    val extended = FamilyFeastThemeTokens.extended
    val ingKey = item.ingredient.id.ifBlank { item.ingredient.name }
    val borderColor = when {
        item.isUnavailable -> MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
        item.isPrepared -> extended.limeAccent.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.outline
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("prep_ingredient_card_$ingKey"),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = item.isPrepared,
                    onCheckedChange = { onTogglePrepared() },
                    modifier = Modifier.testTag("prep_check_$ingKey"),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.ingredient.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        textDecoration = when {
                            item.isPrepared || item.isUnavailable -> TextDecoration.LineThrough
                            else -> TextDecoration.None
                        },
                        color = if (item.isUnavailable) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                    if (item.ingredient.prepNote.isNotBlank()) {
                        Text(
                            text = "Prep: ${item.ingredient.prepNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Session: ${item.adjustedQuantityText}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (isScaled || item.hasSessionOverride) {
                            Text(
                                text = "(Original: ${item.originalQuantityText})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onEditSessionQuantity,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("prep_edit_qty_$ingKey"),
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Adjust session quantity")
                }
            }

            if (item.isApproximate) {
                Text(
                    text = item.approximationWarning,
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.honeyCard,
                    modifier = Modifier.padding(start = 12.dp, bottom = 6.dp),
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 12.dp),
            ) {
                OutlinedButton(
                    onClick = onToggleUnavailable,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("prep_unavailable_$ingKey"),
                ) {
                    Icon(
                        if (item.isUnavailable) Icons.Rounded.CheckCircle else Icons.Rounded.RemoveCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (item.isUnavailable) "Mark Available" else "Unavailable",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (item.hasSessionOverride) {
                    TextButton(
                        onClick = onResetOverride,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset Qty", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionIngredientOverrideDialog(
    item: ScaledIngredientDisplay,
    onSave: (Double?, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var qtyText by remember(item) { mutableStateOf(item.adjustedQuantity?.toString().orEmpty()) }
    var unitText by remember(item) { mutableStateOf(item.adjustedUnit) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(20.dp),
            ) {
                Text(
                    text = "Session Quantity: ${item.ingredient.name}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Original recipe specifies ${item.originalQuantityText}. Changes apply only to this cooking session.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text("Session Quantity") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prep_override_qty_input"),
                )
                OutlinedTextField(
                    value = unitText,
                    onValueChange = { unitText = it },
                    label = { Text("Unit") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prep_override_unit_input"),
                )
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(qtyText.trim().toDoubleOrNull(), unitText.trim()) },
                        modifier = Modifier.testTag("prep_override_save_button"),
                    ) {
                        Text("Apply to Session")
                    }
                }
            }
        }
    }
}

@Composable
private fun OptInPantryConsumptionDialog(
    matchedPairs: List<Pair<PantryItem, Double>>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 500.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(20.dp),
            ) {
                Text(
                    text = "Record Pantry Consumption?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Only compatible-unit pantry items are listed below. Nothing is deducted until you tap Confirm.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    items(matchedPairs, key = { it.first.id }) { (pantry, qty) ->
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(pantry.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "-${RecipeEngine.formatCulinaryQuantity(qty)} ${pantry.unit}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(onClick = onDismiss) { Text("Keep Pantry Unchanged") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier.testTag("pantry_opt_in_confirm_button"),
                    ) {
                        Text("Confirm Deduction")
                    }
                }
            }
        }
    }
}
