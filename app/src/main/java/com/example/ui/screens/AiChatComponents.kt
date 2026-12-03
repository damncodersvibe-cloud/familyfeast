package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiMealSuggestion
import com.example.ai.AiMessageRecord
import com.example.ai.AiProposalDecision
import com.example.ai.AiProposedAction
import com.example.ai.VoiceInputController
import com.example.core.ImageProcessor
import com.example.core.ProcessedImage
import com.example.core.RecipeEngine
import com.example.ui.components.PastelPopCard
import com.example.ui.theme.FamilyFeastThemeTokens

private val QUICK_PROMPTS = listOf(
    "Plan vegetarian meals for seven days under ₹2,000 using our cookbook and pantry" to "📅 7-Day Veg Plan",
    "Plan meals using our expiring pantry ingredients" to "⏰ Use Expiring Items",
    "Suggest recipes using our active leftovers" to "♻️ Leftover Ideas",
    "Add Mom's spicy paneer curry" to "✨ Create Recipe",
    "What quick breakfasts can I make in 15 minutes?" to "⚡ Quick Breakfasts",
    "Identify low-stock pantry items and suggest a shopping list" to "🧺 Low-Stock Check",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiWelcomeEmptyState(
    familyName: String,
    onQuickPromptClick: (String) -> Unit,
    onUploadPhotoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = FamilyFeastThemeTokens.extended
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_welcome_state"),
    ) {
        PastelPopCard(containerColor = extended.lavenderCard) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = extended.aiAccent,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "AI Kitchen Chef",
                            tint = extended.onAiAccent,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$familyName AI Chef",
                        style = MaterialTheme.typography.titleLarge,
                        color = extended.onPastelCard,
                    )
                    Text(
                        text = "Turn stories, voice notes, or handwritten cards into structured family recipes—always verified by you.",
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.onPastelCard.copy(alpha = 0.85f),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onUploadPhotoClick,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = extended.aiAccent,
                    contentColor = extended.onAiAccent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_welcome_photo_btn"),
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Scan Recipe Photo",
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Text(
            text = "Try asking",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QUICK_PROMPTS.forEachIndexed { idx, (prompt, chipLabel) ->
                Surface(
                    onClick = { onQuickPromptClick(prompt) },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.testTag("ai_quick_prompt_$idx"),
                ) {
                    Text(
                        text = chipLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiMessageBubble(
    message: AiMessageRecord,
    onOpenCookbookRecipe: (String) -> Unit,
    onApproveAction: (AiProposedAction) -> Unit,
    onRejectAction: (AiProposedAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = FamilyFeastThemeTokens.extended
    val isUser = message.role == "user"

    Column(
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_message_${message.role}"),
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (isUser) 20.dp else 6.dp,
                bottomEnd = if (isUser) 6.dp else 20.dp,
            ),
            color = if (isUser) extended.aiAccent else MaterialTheme.colorScheme.surface,
            border = if (isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(if (isUser) 0.88f else 0.96f),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(14.dp),
            ) {
                if (isUser && (message.inputModality != "text" || message.attachedImageCount > 0)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (message.inputModality == "voice") {
                            ModalityChip("Voice Dictation", extended.onAiAccent.copy(alpha = 0.16f), extended.onAiAccent)
                        }
                        if (message.attachedImageCount > 0) {
                            ModalityChip(
                                "${message.attachedImageCount} Photo${if (message.attachedImageCount > 1) "s" else ""}",
                                extended.onAiAccent.copy(alpha = 0.16f),
                                extended.onAiAccent,
                            )
                        }
                    }
                }

                if (!isUser && message.toolNames.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        message.toolNames.forEach { tool ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Build,
                                        contentDescription = null,
                                        tint = extended.aiAccent,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = tool.replace("_", " "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUser) extended.onAiAccent else MaterialTheme.colorScheme.onSurface,
                )

                // Follow-up single question highlight
                if (!isUser && message.followUpQuestion.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = extended.aiAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, extended.aiAccent.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Next question: ${message.followUpQuestion}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                // Uncertain fields warning
                if (!isUser && message.uncertainNotes.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = "Needs verification",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Uncertain: ${message.uncertainNotes.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }

                // Meal Suggestions (Clearly distinguishes Existing Cookbook vs New AI Idea)
                if (!isUser && message.mealSuggestions.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        message.mealSuggestions.forEach { suggestion ->
                            MealSuggestionCard(
                                suggestion = suggestion,
                                onOpenCookbookRecipe = onOpenCookbookRecipe,
                            )
                        }
                    }
                }

                // Explicit Human-in-the-Loop Action Approval Card
                if (!isUser && message.proposedAction != null) {
                    ProposedActionCard(
                        action = message.proposedAction,
                        onApprove = { onApproveAction(message.proposedAction) },
                        onReject = { onRejectAction(message.proposedAction) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ModalityChip(label: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(999.dp), color = bg) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun MealSuggestionCard(
    suggestion: AiMealSuggestion,
    onOpenCookbookRecipe: (String) -> Unit,
) {
    val extended = FamilyFeastThemeTokens.extended
    val isExisting = suggestion.isExistingFamilyRecipe && suggestion.existingRecipeId.isNotBlank()
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        border = BorderStroke(
            1.dp,
            if (isExisting) extended.limeAccent.copy(alpha = 0.65f) else extended.aiAccent.copy(alpha = 0.45f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isExisting) Modifier.clickable { onOpenCookbookRecipe(suggestion.existingRecipeId) }
                else Modifier
            )
            .testTag(if (isExisting) "meal_suggestion_cookbook" else "meal_suggestion_ai_new"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isExisting) extended.limeAccent else extended.aiAccent,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Icon(
                            imageVector = if (isExisting) Icons.Rounded.MenuBook else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (isExisting) extended.onLimeAccent else extended.onAiAccent,
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isExisting) "IN YOUR COOKBOOK" else "NEW AI IDEA",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isExisting) extended.onLimeAccent else extended.onAiAccent,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Icon(
                    Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "${suggestion.estimatedMinutes}m",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = suggestion.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (suggestion.description.isNotBlank()) {
                Text(
                    text = suggestion.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (suggestion.matchedIngredients.isNotEmpty()) {
                Text(
                    text = "Matches: ${suggestion.matchedIngredients.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.aiAccent,
                )
            }
        }
    }
}

@Composable
private fun ProposedActionCard(
    action: AiProposedAction,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    val extended = FamilyFeastThemeTokens.extended
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, extended.aiAccent.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_proposed_action_card"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            Text(
                text = action.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (action.summary.isNotBlank()) {
                Text(
                    text = action.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (action.shoppingItems.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    action.shoppingItems.take(8).forEach { item ->
                        val qty = RecipeEngine.formatCulinaryQuantity(item.quantity)
                        val line = listOf(qty, item.unit, item.name).filter { it.isNotBlank() }.joinToString(" ")
                        Text(
                            text = "• $line",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (action.shoppingItems.size > 8) {
                        Text(
                            text = "+ ${action.shoppingItems.size - 8} more item(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (action.mealPlanSlots.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.testTag("ai_meal_plan_proposal_slots"),
                ) {
                    action.mealPlanSlots.take(10).forEach { slot ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (slot.isExistingFamilyRecipe) extended.limeAccent else extended.aiAccent,
                            ) {
                                Text(
                                    text = if (slot.isExistingFamilyRecipe) "COOKBOOK" else "AI IDEA",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (slot.isExistingFamilyRecipe) extended.onLimeAccent else extended.onAiAccent,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                            Text(
                                text = "${slot.dayLabel} ${slot.mealCategory}: ${slot.title}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    if (action.mealPlanSlots.size > 10) {
                        Text(
                            text = "+ ${action.mealPlanSlots.size - 10} more scheduled meal(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            when (action.decision) {
                AiProposalDecision.PENDING -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedButton(
                            onClick = onReject,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("ai_proposal_reject_btn"),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reject", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = onApprove,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = extended.limeAccent,
                                contentColor = extended.onLimeAccent,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("ai_proposal_approve_btn"),
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Approve", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                AiProposalDecision.APPROVED -> {
                    Text(
                        text = "✓ Approved & applied",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = extended.limeAccent,
                    )
                }
                AiProposalDecision.REJECTED -> {
                    Text(
                        text = "✕ Declined — no changes made",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun AiComposerBar(
    inputText: String,
    onInputTextChange: (String) -> Unit,
    attachedPhotos: List<ProcessedImage>,
    onRemovePhoto: (Int) -> Unit,
    onPickPhotosClick: () -> Unit,
    isVoiceListening: Boolean,
    voiceTranscriptDraft: String,
    selectedVoiceLanguage: String,
    onVoiceLanguageChange: (String) -> Unit,
    onToggleVoiceClick: () -> Unit,
    onVoiceTranscriptChange: (String) -> Unit,
    onSendVoiceTranscript: () -> Unit,
    onDiscardVoiceTranscript: () -> Unit,
    isGenerating: Boolean,
    onSendClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = FamilyFeastThemeTokens.extended
    var showLanguageMenu by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(10.dp),
        ) {
            // Attached multi-photo thumbnail strip
            if (attachedPhotos.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(attachedPhotos) { index, img ->
                        val bmp = remember(img.thumbnailDataUri) {
                            ImageProcessor.decodeDataUriToBitmap(img.thumbnailDataUri)
                        }
                        Box(modifier = Modifier.size(64.dp)) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Attached recipe photo ${index + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                            } else {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                                }
                            }
                            Surface(
                                onClick = { onRemovePhoto(index) },
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(22.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Remove photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Live voice listening indicator + editable transcript review box
            if (isVoiceListening || voiceTranscriptDraft.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = extended.aiAccent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, extended.aiAccent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_voice_transcript_box"),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = extended.aiAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isVoiceListening) "Listening ($selectedVoiceLanguage)..." else "Review & Edit Voice Transcript",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Box {
                                IconButton(
                                    onClick = { showLanguageMenu = true },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Rounded.Language, contentDescription = "Voice language", modifier = Modifier.size(18.dp))
                                }
                                DropdownMenu(
                                    expanded = showLanguageMenu,
                                    onDismissRequest = { showLanguageMenu = false },
                                ) {
                                    VoiceInputController.SUPPORTED_LANGUAGES.forEach { lang ->
                                        DropdownMenuItem(
                                            text = { Text(lang.label) },
                                            onClick = {
                                                onVoiceLanguageChange(lang.tag)
                                                showLanguageMenu = false
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = voiceTranscriptDraft,
                            onValueChange = onVoiceTranscriptChange,
                            placeholder = { Text("Spoken recipe text appears here...") },
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (!isVoiceListening && voiceTranscriptDraft.isNotBlank()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                OutlinedButton(
                                    onClick = onDiscardVoiceTranscript,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(0.8f),
                                ) {
                                    Text("Clear", maxLines = 1, softWrap = false)
                                }
                                Button(
                                    onClick = onSendVoiceTranscript,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = extended.aiAccent,
                                        contentColor = extended.onAiAccent,
                                    ),
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .testTag("ai_send_voice_btn"),
                                ) {
                                    Text("Send Voice", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            // Main text input + photo + voice + send row
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(
                    onClick = onPickPhotosClick,
                    enabled = !isGenerating,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("ai_photo_picker_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = "Attach recipe photos",
                        tint = extended.aiAccent,
                    )
                }

                IconButton(
                    onClick = onToggleVoiceClick,
                    enabled = !isGenerating,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("ai_voice_mic_btn"),
                ) {
                    Icon(
                        imageVector = if (isVoiceListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = if (isVoiceListening) "Stop dictation" else "Dictate recipe by voice",
                        tint = if (isVoiceListening) MaterialTheme.colorScheme.primary else extended.aiAccent,
                    )
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputTextChange,
                    placeholder = {
                        Text(
                            "Ask Chef or paste a recipe...",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_chat_input"),
                )

                Surface(
                    onClick = onSendClick,
                    enabled = !isGenerating && (inputText.isNotBlank() || attachedPhotos.isNotEmpty()),
                    shape = CircleShape,
                    color = if (!isGenerating && (inputText.isNotBlank() || attachedPhotos.isNotEmpty())) {
                        extended.aiAccent
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_send_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isGenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = extended.onAiAccent,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send message",
                                tint = extended.onAiAccent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
