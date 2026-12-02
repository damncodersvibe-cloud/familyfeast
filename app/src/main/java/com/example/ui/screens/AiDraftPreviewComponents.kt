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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiIngredientDraft
import com.example.ai.AiRecipeDraft
import com.example.ai.FieldProvenance
import com.example.data.model.RecipeDifficulty
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NeonVioletButton
import com.example.ui.components.PrimaryCoralButton
import com.example.ui.theme.FamilyFeastThemeTokens

interface AiDraftEditorCallbacks {
    fun onTitleChange(value: String)
    fun onDescriptionChange(value: String)
    fun onCuisineChange(value: String)
    fun onCategoryChange(value: String)
    fun onPrepMinutesChange(value: Int?)
    fun onCookMinutesChange(value: Int?)
    fun onServingsChange(value: Double?)
    fun onDifficultyChange(value: String)
    fun onStoryChange(value: String)
    fun onSourceChange(value: String)
    fun onTagsChange(tags: List<String>)
    fun onDietaryChange(labels: List<String>)
    fun onAddIngredient(name: String, quantity: Double?, unit: String, prepNote: String)
    fun onUpdateIngredient(index: Int, updated: AiIngredientDraft)
    fun onRemoveIngredient(index: Int)
    fun onAddStep(instruction: String, durationMinutes: Int?)
    fun onUpdateStep(index: Int, instruction: String, durationMinutes: Int?)
    fun onRemoveStep(index: Int)
    fun onDiscardDraft()
    fun onSaveAsDraft()
    fun onApproveAndPublish()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiLiveDraftPanel(
    draft: AiRecipeDraft?,
    canEdit: Boolean,
    isMutating: Boolean,
    callbacks: AiDraftEditorCallbacks,
    modifier: Modifier = Modifier,
) {
    val extended = FamilyFeastThemeTokens.extended

    if (draft == null || !draft.hasContent()) {
        EmptyStateCard(
            emoji = "📝",
            title = "Live Recipe Draft",
            subtitle = "Tell the AI Chef about a family dish, dictate ingredients by voice, or upload recipe card photos. Every field appears here live for you to edit before saving.",
            modifier = modifier.testTag("ai_draft_empty_state"),
        )
        return
    }

    var showRawOcr by remember(draft.id) { mutableStateOf(false) }
    var newIngName by remember(draft.id) { mutableStateOf("") }
    var newIngQty by remember(draft.id) { mutableStateOf("") }
    var newIngUnit by remember(draft.id) { mutableStateOf("") }
    var newStepText by remember(draft.id) { mutableStateOf("") }
    var newTagInput by remember(draft.id) { mutableStateOf("") }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.aiAccent.copy(alpha = 0.45f)),
        modifier = modifier.testTag("ai_live_draft_panel"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            // Header row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = extended.aiAccent,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live Recipe Preview",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${draft.status.label} • ${draft.manuallyEditedFields.size} manual lock(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (canEdit) {
                    IconButton(
                        onClick = callbacks::onDiscardDraft,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_draft_discard_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Discard draft",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            if (!canEdit) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Viewer role is read-only. Ask an Owner or Editor to save recipes to this family kitchen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            // Uncertain fields / Handwriting OCR verification banner
            if (draft.uncertainFields.isNotEmpty() || draft.extractedRawText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_draft_uncertainty_card"),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Needs review",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Review Needed (${draft.uncertainFields.size} uncertain)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            if (draft.extractedRawText.isNotBlank()) {
                                TextButton(
                                    onClick = { showRawOcr = !showRawOcr },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (showRawOcr) "Hide OCR" else "Raw OCR")
                                }
                            }
                        }
                        if (draft.uncertainFields.isNotEmpty()) {
                            Text(
                                text = draft.uncertainFields.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                        if (showRawOcr && draft.extractedRawText.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = draft.extractedRawText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Title + Provenance
            FieldHeaderWithProvenance(
                label = "Recipe Name",
                provenance = draft.fieldProvenance["title"],
                isLocked = "title" in draft.manuallyEditedFields,
            )
            OutlinedTextField(
                value = draft.title,
                onValueChange = callbacks::onTitleChange,
                enabled = canEdit,
                placeholder = { Text("e.g., Grandma's Spicy Paneer") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_draft_title_input"),
            )

            // Description
            FieldHeaderWithProvenance(
                label = "Short Description",
                provenance = draft.fieldProvenance["shortDescription"],
                isLocked = "shortDescription" in draft.manuallyEditedFields,
            )
            OutlinedTextField(
                value = draft.shortDescription,
                onValueChange = callbacks::onDescriptionChange,
                enabled = canEdit,
                placeholder = { Text("A quick summary of the dish") },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_draft_desc_input"),
            )

            // Cuisine & Meal Category
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    FieldHeaderWithProvenance(
                        label = "Cuisine",
                        provenance = draft.fieldProvenance["cuisine"],
                        isLocked = "cuisine" in draft.manuallyEditedFields,
                    )
                    OutlinedTextField(
                        value = draft.cuisine,
                        onValueChange = callbacks::onCuisineChange,
                        enabled = canEdit,
                        placeholder = { Text("Indian, Italian...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    FieldHeaderWithProvenance(
                        label = "Category",
                        provenance = draft.fieldProvenance["mealCategory"],
                        isLocked = "mealCategory" in draft.manuallyEditedFields,
                    )
                    OutlinedTextField(
                        value = draft.mealCategory,
                        onValueChange = callbacks::onCategoryChange,
                        enabled = canEdit,
                        placeholder = { Text("Dinner, Dessert...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Prep, Cook, Servings
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = draft.prepMinutes?.toString().orEmpty(),
                    onValueChange = { callbacks.onPrepMinutesChange(it.filter(Char::isDigit).toIntOrNull()) },
                    enabled = canEdit,
                    label = { Text("Prep", maxLines = 1, softWrap = false) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = draft.cookMinutes?.toString().orEmpty(),
                    onValueChange = { callbacks.onCookMinutesChange(it.filter(Char::isDigit).toIntOrNull()) },
                    enabled = canEdit,
                    label = { Text("Cook", maxLines = 1, softWrap = false) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = draft.servings?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }.orEmpty(),
                    onValueChange = { callbacks.onServingsChange(it.toDoubleOrNull()) },
                    enabled = canEdit,
                    label = { Text("Serves", maxLines = 1, softWrap = false) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_draft_servings_input"),
                )
            }

            // Difficulty selector
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RecipeDifficulty.entries.forEach { diff ->
                    FilterChip(
                        selected = draft.difficulty.equals(diff.wireValue, ignoreCase = true),
                        onClick = { if (canEdit) callbacks.onDifficultyChange(diff.wireValue) },
                        label = { Text(diff.wireValue) },
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Ingredients
            FieldHeaderWithProvenance(
                label = "Ingredients (${draft.ingredients.size})",
                provenance = draft.fieldProvenance["ingredients"],
                isLocked = "ingredients" in draft.manuallyEditedFields,
            )
            draft.ingredients.forEachIndexed { idx, ing ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val qtyStr = ing.quantity?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "?"
                            Text(
                                text = "$qtyStr ${ing.unit} ${ing.name}".trim(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            ProvenanceBadge(ing.provenance)
                            if (canEdit) {
                                IconButton(
                                    onClick = { callbacks.onRemoveIngredient(idx) },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Remove ingredient",
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                        if (ing.prepNote.isNotBlank()) {
                            Text(
                                text = ing.prepNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (ing.quantity == null || ing.uncertainNote.isNotBlank()) {
                            Text(
                                text = ing.uncertainNote.ifBlank { "Quantity not yet confirmed — edit or tell AI" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                }
            }

            if (canEdit) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = newIngName,
                        onValueChange = { newIngName = it },
                        placeholder = { Text("Add ingredient name", maxLines = 1, softWrap = false) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedTextField(
                            value = newIngQty,
                            onValueChange = { newIngQty = it },
                            placeholder = { Text("Qty", maxLines = 1, softWrap = false) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = newIngUnit,
                            onValueChange = { newIngUnit = it },
                            placeholder = { Text("Unit", maxLines = 1, softWrap = false) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                if (newIngName.isNotBlank()) {
                                    callbacks.onAddIngredient(newIngName, newIngQty.toDoubleOrNull(), newIngUnit, "")
                                    newIngName = ""
                                    newIngQty = ""
                                    newIngUnit = ""
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("ai_draft_add_ing_btn"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add ingredient", tint = extended.aiAccent)
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Cooking Steps
            FieldHeaderWithProvenance(
                label = "Cooking Steps (${draft.steps.size})",
                provenance = draft.fieldProvenance["steps"],
                isLocked = "steps" in draft.manuallyEditedFields,
            )
            draft.steps.forEachIndexed { idx, step ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.padding(10.dp),
                    ) {
                        Text(
                            text = "${idx + 1}.",
                            style = MaterialTheme.typography.titleSmall,
                            color = extended.aiAccent,
                            modifier = Modifier.width(24.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = step.instruction,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 4.dp),
                            ) {
                                ProvenanceBadge(step.provenance)
                                step.durationMinutes?.let { mins ->
                                    Text(
                                        text = "${mins}m",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        if (canEdit) {
                            IconButton(
                                onClick = { callbacks.onRemoveStep(idx) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove step", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            if (canEdit) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = newStepText,
                        onValueChange = { newStepText = it },
                        placeholder = { Text("Add cooking step...") },
                        maxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            if (newStepText.isNotBlank()) {
                                callbacks.onAddStep(newStepText, null)
                                newStepText = ""
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_draft_add_step_btn"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add step", tint = extended.aiAccent)
                    }
                }
            }

            // Tags & Family Story
            if (draft.tags.isNotEmpty() || canEdit) {
                FieldHeaderWithProvenance(
                    label = "Tags & Dietary",
                    provenance = draft.fieldProvenance["tags"],
                    isLocked = "tags" in draft.manuallyEditedFields,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    draft.dietaryLabels.forEach { diet ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = extended.limeAccent.copy(alpha = 0.22f),
                        ) {
                            Text(
                                text = diet,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    draft.tags.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                if (canEdit) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = newTagInput,
                            onValueChange = { newTagInput = it },
                            placeholder = { Text("Add tag (e.g., Festive)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = {
                                val clean = newTagInput.trim()
                                if (clean.isNotBlank()) {
                                    callbacks.onTagsChange((draft.tags + clean).distinct())
                                    newTagInput = ""
                                }
                            },
                        ) {
                            Text("Add")
                        }
                    }
                }
            }

            // Family Story & Source Info
            FieldHeaderWithProvenance(
                label = "Family Story / Source",
                provenance = draft.fieldProvenance["familyStory"],
                isLocked = "familyStory" in draft.manuallyEditedFields,
            )
            OutlinedTextField(
                value = draft.familyStory,
                onValueChange = callbacks::onStoryChange,
                enabled = canEdit,
                placeholder = { Text("Who shared this recipe or special memories...") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            // Explicit Save & Publish Approval Buttons
            if (canEdit) {
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    NeonVioletButton(
                        text = "Save Draft",
                        onClick = callbacks::onSaveAsDraft,
                        isLoading = isMutating,
                        icon = Icons.Rounded.Save,
                        tag = "ai_draft_save_draft_btn",
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryCoralButton(
                        text = "Publish",
                        onClick = callbacks::onApproveAndPublish,
                        enabled = draft.isPublishReady(),
                        isLoading = isMutating,
                        icon = Icons.Rounded.CheckCircle,
                        tag = "ai_draft_publish_btn",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun FieldHeaderWithProvenance(
    label: String,
    provenance: FieldProvenance?,
    isLocked: Boolean,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (isLocked) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = FamilyFeastThemeTokens.extended.limeAccent.copy(alpha = 0.25f),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Manually edited and locked",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(11.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "Edited",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        if (provenance != null) {
            ProvenanceBadge(provenance)
        }
    }
}

@Composable
fun ProvenanceBadge(provenance: FieldProvenance) {
    val extended = FamilyFeastThemeTokens.extended
    val (bg, fg) = when (provenance) {
        FieldProvenance.USER_PROVIDED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        FieldProvenance.CONFIRMED_BY_USER -> extended.limeAccent to extended.onLimeAccent
        FieldProvenance.EXTRACTED_FROM_IMAGE -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        FieldProvenance.AI_SUGGESTED -> extended.aiAccent.copy(alpha = 0.24f) to MaterialTheme.colorScheme.onSurface
        FieldProvenance.INFERRED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
    ) {
        Text(
            text = provenance.label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
