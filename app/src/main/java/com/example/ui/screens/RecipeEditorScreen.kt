package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ImageProcessor
import com.example.data.model.PendingMediaUpload
import com.example.data.model.Recipe
import com.example.data.model.RecipeCatalog
import com.example.data.model.RecipeDifficulty
import com.example.data.model.RecipeDraftInput
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeMedia
import com.example.data.model.RecipeStatus
import com.example.data.model.RecipeStep
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PrimaryCoralButton
import com.example.ui.theme.FamilyFeastThemeTokens
import kotlinx.coroutines.launch
import java.util.UUID

private data class EditableIngredientRow(
    val id: String = "ing_${UUID.randomUUID().toString().take(12)}",
    val groupName: String = "",
    val name: String = "",
    val quantityText: String = "",
    val unit: String = "g",
    val prepNote: String = "",
    val optional: Boolean = false,
)

private data class EditableStepRow(
    val id: String = "stp_${UUID.randomUUID().toString().take(12)}",
    val instruction: String = "",
    val durationText: String = "",
    val note: String = "",
    val photoMediaId: String = "",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecipeEditorScreen(
    existingRecipe: Recipe?,
    existingMedia: List<RecipeMedia>,
    defaultContributorName: String,
    isMutating: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onSave: (
        input: RecipeDraftInput,
        pendingMedia: List<PendingMediaUpload>,
        removedMediaIds: List<String>,
    ) -> Unit,
    onCancel: () -> Unit,
) {
    BackHandler { onCancel() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extended = FamilyFeastThemeTokens.extended

    var title by remember(existingRecipe?.id) { mutableStateOf(existingRecipe?.title.orEmpty()) }
    var shortDescription by remember(existingRecipe?.id) { mutableStateOf(existingRecipe?.shortDescription.orEmpty()) }
    var cuisine by remember(existingRecipe?.id) { mutableStateOf(existingRecipe?.cuisine.orEmpty().ifBlank { "Home Style" }) }
    var mealCategory by remember(existingRecipe?.id) { mutableStateOf(existingRecipe?.mealCategory.orEmpty().ifBlank { "Dinner" }) }
    var prepMinutesText by remember(existingRecipe?.id) { mutableStateOf(existingRecipe?.prepMinutes?.takeIf { it > 0 }?.toString().orEmpty()) }
    var cookMinutesText by remember(existingRecipe?.id) { mutableStateOf(existingRecipe?.cookMinutes?.takeIf { it > 0 }?.toString().orEmpty()) }
    var servingsText by remember(existingRecipe?.id) {
        val s = existingRecipe?.servings ?: 4.0
        mutableStateOf(if (s % 1.0 == 0.0) s.toInt().toString() else s.toString())
    }
    var difficulty by remember(existingRecipe?.id) {
        mutableStateOf(existingRecipe?.parsedDifficulty() ?: RecipeDifficulty.EASY)
    }
    var contributorName by remember(existingRecipe?.id) {
        mutableStateOf(existingRecipe?.contributorName?.ifBlank { defaultContributorName } ?: defaultContributorName)
    }
    var familyStory by remember(existingRecipe?.id) { mutableStateOf(existingRecipe?.familyStory.orEmpty()) }
    var sourceInfo by remember(existingRecipe?.id) { mutableStateOf(existingRecipe?.sourceInfo.orEmpty()) }

    val tags = remember(existingRecipe?.id) {
        mutableStateListOf<String>().apply { addAll(existingRecipe?.tags.orEmpty()) }
    }
    var newTagInput by remember { mutableStateOf("") }

    val dietaryLabels = remember(existingRecipe?.id) {
        mutableStateListOf<String>().apply { addAll(existingRecipe?.dietaryLabels.orEmpty()) }
    }

    // Media management state (main, additional, step photos)
    var coverMediaId by remember(existingRecipe?.id) { mutableStateOf(existingRecipe?.coverMediaId.orEmpty()) }
    var coverImageData by remember(existingRecipe?.id) { mutableStateOf(existingRecipe?.coverImageData.orEmpty()) }
    val mediaList = remember(existingRecipe?.id, existingMedia) {
        mutableStateListOf<PendingMediaUpload>().apply {
            existingMedia.forEach { m ->
                add(
                    PendingMediaUpload(
                        mediaId = m.id,
                        mediaRole = m.mediaRole,
                        mimeType = m.mimeType,
                        sizeBytes = m.sizeBytes,
                        dataUri = m.dataUri,
                        caption = m.caption,
                        sortOrder = m.sortOrder,
                        isExisting = true,
                    )
                )
            }
        }
    }
    val removedMediaIds = remember(existingRecipe?.id) { mutableStateListOf<String>() }
    var isProcessingImage by remember { mutableStateOf(false) }
    var localValidationError by remember { mutableStateOf<String?>(null) }
    var pendingStepPhotoIndex by remember { mutableStateOf<Int?>(null) }

    // Ingredients state
    val ingredients = remember(existingRecipe?.id) {
        mutableStateListOf<EditableIngredientRow>().apply {
            val initial = existingRecipe?.ingredients.orEmpty()
            if (initial.isEmpty()) {
                add(EditableIngredientRow())
            } else {
                initial.sortedBy { it.sortOrder }.forEach { ing ->
                    add(
                        EditableIngredientRow(
                            id = ing.id.ifBlank { "ing_${UUID.randomUUID().toString().take(12)}" },
                            groupName = ing.groupName,
                            name = ing.name,
                            quantityText = ing.quantity?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }.orEmpty(),
                            unit = ing.unit.ifBlank { "g" },
                            prepNote = ing.prepNote,
                            optional = ing.optional,
                        )
                    )
                }
            }
        }
    }

    // Steps state
    val steps = remember(existingRecipe?.id) {
        mutableStateListOf<EditableStepRow>().apply {
            val initial = existingRecipe?.steps.orEmpty()
            if (initial.isEmpty()) {
                add(EditableStepRow())
            } else {
                initial.sortedBy { it.stepNumber }.forEach { st ->
                    add(
                        EditableStepRow(
                            id = st.id.ifBlank { "stp_${UUID.randomUUID().toString().take(12)}" },
                            instruction = st.instruction,
                            durationText = st.durationMinutes?.toString().orEmpty(),
                            note = st.note,
                            photoMediaId = st.photoMediaId,
                        )
                    )
                }
            }
        }
    }

    // Zero-permission Android Photo Pickers (Google Play Policy compliant)
    val mainPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessingImage = true
            localValidationError = null
            ImageProcessor.processPickedImage(context, uri)
                .onSuccess { processed ->
                    // Mark prior main photo for deletion if replacing
                    mediaList.filter { it.mediaRole == "main" }.forEach { old ->
                        if (old.isExisting) removedMediaIds.add(old.mediaId)
                    }
                    mediaList.removeAll { it.mediaRole == "main" }
                    val newId = "med_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                    mediaList.add(
                        0,
                        PendingMediaUpload(
                            mediaId = newId,
                            mediaRole = "main",
                            mimeType = processed.mimeType,
                            sizeBytes = processed.sizeBytes,
                            dataUri = processed.dataUri,
                            sortOrder = 0,
                            isExisting = false,
                        )
                    )
                    coverMediaId = newId
                    coverImageData = processed.thumbnailDataUri
                }
                .onFailure { err ->
                    localValidationError = err.message ?: "Failed to process selected image."
                }
            isProcessingImage = false
        }
    }

    val additionalPhotosPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessingImage = true
            localValidationError = null
            uris.forEach { uri ->
                ImageProcessor.processPickedImage(context, uri)
                    .onSuccess { processed ->
                        val newId = "med_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                        mediaList.add(
                            PendingMediaUpload(
                                mediaId = newId,
                                mediaRole = "additional",
                                mimeType = processed.mimeType,
                                sizeBytes = processed.sizeBytes,
                                dataUri = processed.dataUri,
                                sortOrder = mediaList.size + 1,
                                isExisting = false,
                            )
                        )
                    }
                    .onFailure { err ->
                        localValidationError = err.message ?: "One of the selected photos could not be processed."
                    }
            }
            isProcessingImage = false
        }
    }

    val stepPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val stepIdx = pendingStepPhotoIndex
        pendingStepPhotoIndex = null
        if (uri == null || stepIdx == null || stepIdx !in steps.indices) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessingImage = true
            localValidationError = null
            ImageProcessor.processPickedImage(context, uri, maxDimension = 800, maxOutputBytes = 200_000)
                .onSuccess { processed ->
                    val oldId = steps[stepIdx].photoMediaId
                    if (oldId.isNotBlank()) {
                        mediaList.firstOrNull { it.mediaId == oldId }?.let { old ->
                            if (old.isExisting) removedMediaIds.add(old.mediaId)
                        }
                        mediaList.removeAll { it.mediaId == oldId }
                    }
                    val newId = "med_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                    mediaList.add(
                        PendingMediaUpload(
                            mediaId = newId,
                            mediaRole = "step",
                            mimeType = processed.mimeType,
                            sizeBytes = processed.sizeBytes,
                            dataUri = processed.dataUri,
                            sortOrder = 50 + stepIdx,
                            isExisting = false,
                        )
                    )
                    steps[stepIdx] = steps[stepIdx].copy(photoMediaId = newId)
                }
                .onFailure { err ->
                    localValidationError = err.message ?: "Failed to attach step photo."
                }
            isProcessingImage = false
        }
    }

    fun triggerSave(targetStatus: RecipeStatus) {
        val trimmedTitle = title.trim()
        if (trimmedTitle.length < 2) {
            localValidationError = "Please enter a recipe name (at least 2 characters)."
            return
        }
        val mappedIngredients = ingredients
            .filter { it.name.isNotBlank() }
            .mapIndexed { idx, row ->
                RecipeIngredient(
                    id = row.id,
                    groupName = row.groupName.trim(),
                    name = row.name.trim(),
                    quantity = row.quantityText.trim().toDoubleOrNull()?.takeIf { it > 0.0 },
                    unit = row.unit.trim(),
                    prepNote = row.prepNote.trim(),
                    optional = row.optional,
                    sortOrder = idx,
                )
            }
        val mappedSteps = steps
            .filter { it.instruction.isNotBlank() }
            .mapIndexed { idx, row ->
                RecipeStep(
                    id = row.id,
                    stepNumber = idx + 1,
                    instruction = row.instruction.trim(),
                    durationMinutes = row.durationText.trim().toIntOrNull()?.takeIf { it > 0 },
                    note = row.note.trim(),
                    photoMediaId = row.photoMediaId,
                )
            }

        if (targetStatus == RecipeStatus.PUBLISHED && mappedIngredients.isEmpty()) {
            localValidationError = "Add at least 1 ingredient to publish, or tap Save Draft to finish later."
            return
        }
        if (targetStatus == RecipeStatus.PUBLISHED && mappedSteps.isEmpty()) {
            localValidationError = "Add at least 1 cooking step to publish, or tap Save Draft to finish later."
            return
        }

        localValidationError = null
        val prep = prepMinutesText.trim().toIntOrNull()?.coerceIn(0, 2880) ?: 0
        val cook = cookMinutesText.trim().toIntOrNull()?.coerceIn(0, 2880) ?: 0
        val servings = servingsText.trim().toDoubleOrNull()?.coerceIn(0.5, 100.0) ?: 4.0

        onSave(
            RecipeDraftInput(
                title = trimmedTitle,
                shortDescription = shortDescription.trim(),
                cuisine = cuisine.trim(),
                mealCategory = mealCategory.trim(),
                prepMinutes = prep,
                cookMinutes = cook,
                servings = servings,
                difficulty = difficulty,
                ingredients = mappedIngredients,
                steps = mappedSteps,
                tags = tags.toList(),
                dietaryLabels = dietaryLabels.toList(),
                contributorName = contributorName.trim().ifBlank { defaultContributorName },
                familyStory = familyStory.trim(),
                sourceInfo = sourceInfo.trim(),
                status = targetStatus,
                coverMediaId = coverMediaId,
                coverImageData = coverImageData,
            ),
            mediaList.toList(),
            removedMediaIds.toList(),
        )
    }

    val prepInt = prepMinutesText.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
    val cookInt = cookMinutesText.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
    val totalInt = prepInt + cookInt
    val additionalPhotos = mediaList.filter { it.mediaRole == "additional" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("recipe_editor_screen"),
    ) {
        // Clean Top Editor Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            IconButton(onClick = onCancel, modifier = Modifier.testTag("editor_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = if (existingRecipe == null) "New Recipe" else "Edit Recipe",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .weight(1f)
                .testTag("recipe_editor_list"),
        ) {
            item {
                ErrorBanner(
                    message = localValidationError ?: errorMessage,
                    onDismiss = {
                        localValidationError = null
                        onClearError()
                    },
                )
            }

            // 1. Photo Management Section
            item {
                EditorSectionCard(title = "Photographs") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(18.dp)),
                    ) {
                        RecipePhotoBox(
                            dataUri = coverImageData,
                            contentDescription = "Main recipe photograph preview",
                            category = mealCategory,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (isProcessingImage) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                CircularProgressIndicator(color = extended.aiAccent)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                mainPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isProcessingImage,
                            modifier = Modifier.testTag("pick_main_photo_button"),
                        ) {
                            Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (coverImageData.isBlank()) "Add Main Photo" else "Replace Main",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (coverImageData.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    mediaList.filter { it.mediaRole == "main" }.forEach { old ->
                                        if (old.isExisting) removedMediaIds.add(old.mediaId)
                                    }
                                    mediaList.removeAll { it.mediaRole == "main" }
                                    coverMediaId = ""
                                    coverImageData = ""
                                },
                                modifier = Modifier.testTag("remove_main_photo_button"),
                            ) {
                                Text("Remove", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Additional Photos (${additionalPhotos.size})",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                additionalPhotosPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isProcessingImage,
                            modifier = Modifier.testTag("pick_additional_photos_button"),
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Photos")
                        }
                    }

                    if (additionalPhotos.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(additionalPhotos, key = { it.mediaId }) { photo ->
                                Box(modifier = Modifier.size(86.dp)) {
                                    RecipePhotoBox(
                                        dataUri = photo.dataUri,
                                        contentDescription = "Additional recipe photo",
                                        category = mealCategory,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(14.dp)),
                                    )
                                    Surface(
                                        onClick = {
                                            if (photo.isExisting) removedMediaIds.add(photo.mediaId)
                                            mediaList.removeAll { it.mediaId == photo.mediaId }
                                        },
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.7f),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(26.dp),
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
                }
            }

            // 2. Core Recipe Details
            item {
                EditorSectionCard(title = "Recipe Details") {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Recipe Name *") },
                        placeholder = { Text("e.g. Grandma's Sunday Butter Chicken") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recipe_title_input"),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = shortDescription,
                        onValueChange = { shortDescription = it },
                        label = { Text("Short Description (optional)") },
                        placeholder = { Text("A quick overview of flavours and aroma...") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recipe_description_input"),
                    )
                    Spacer(Modifier.height(12.dp))

                    Text("Meal Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(RecipeCatalog.mealCategories) { cat ->
                            FilterChip(
                                selected = mealCategory == cat,
                                onClick = { mealCategory = cat },
                                label = { Text("${categoryEmoji(cat)} $cat") },
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Cuisine", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(RecipeCatalog.cuisines) { c ->
                            FilterChip(
                                selected = cuisine == c,
                                onClick = { cuisine = c },
                                label = { Text(c) },
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = prepMinutesText,
                            onValueChange = { prepMinutesText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Prep (m)", maxLines = 1, softWrap = false) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("recipe_prep_input"),
                        )
                        OutlinedTextField(
                            value = cookMinutesText,
                            onValueChange = { cookMinutesText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Cook (m)", maxLines = 1, softWrap = false) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("recipe_cook_input"),
                        )
                        OutlinedTextField(
                            value = servingsText,
                            onValueChange = { servingsText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Serves", maxLines = 1, softWrap = false) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("recipe_servings_input"),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Auto-calculated Total Time: $totalInt min",
                        style = MaterialTheme.typography.labelMedium,
                        color = extended.aiAccent,
                        fontWeight = FontWeight.Bold,
                    )

                    Spacer(Modifier.height(12.dp))
                    Text("Difficulty", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RecipeDifficulty.entries.forEach { diff ->
                            FilterChip(
                                selected = difficulty == diff,
                                onClick = { difficulty = diff },
                                label = { Text(diff.label) },
                            )
                        }
                    }
                }
            }

            // 3. Structured Ingredient Management
            item {
                EditorSectionCard(title = "Ingredients (${ingredients.size})") {
                    Text(
                        text = "Enter structured numeric quantities and measurement units so servings scale accurately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    ingredients.forEachIndexed { index, row ->
                        IngredientEditorItem(
                            index = index,
                            total = ingredients.size,
                            row = row,
                            onChange = { ingredients[index] = it },
                            onMoveUp = {
                                if (index > 0) {
                                    val moved = ingredients.removeAt(index)
                                    ingredients.add(index - 1, moved)
                                }
                            },
                            onMoveDown = {
                                if (index < ingredients.lastIndex) {
                                    val moved = ingredients.removeAt(index)
                                    ingredients.add(index + 1, moved)
                                }
                            },
                            onRemove = {
                                if (ingredients.size > 1) ingredients.removeAt(index)
                                else ingredients[0] = EditableIngredientRow()
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    OutlinedButton(
                        onClick = { ingredients.add(EditableIngredientRow()) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_ingredient_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add Ingredient")
                    }
                }
            }

            // 4. Interactive Cooking Instructions
            item {
                EditorSectionCard(title = "Cooking Instructions (${steps.size})") {
                    steps.forEachIndexed { index, row ->
                        val attachedMedia = mediaList.firstOrNull { it.mediaId == row.photoMediaId }
                        StepEditorItem(
                            index = index,
                            total = steps.size,
                            row = row,
                            attachedPhotoUri = attachedMedia?.dataUri.orEmpty(),
                            onChange = { steps[index] = it },
                            onPickPhoto = {
                                pendingStepPhotoIndex = index
                                stepPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onRemovePhoto = {
                                val oldId = row.photoMediaId
                                if (oldId.isNotBlank()) {
                                    mediaList.firstOrNull { it.mediaId == oldId }?.let { old ->
                                        if (old.isExisting) removedMediaIds.add(old.mediaId)
                                    }
                                    mediaList.removeAll { it.mediaId == oldId }
                                }
                                steps[index] = row.copy(photoMediaId = "")
                            },
                            onMoveUp = {
                                if (index > 0) {
                                    val moved = steps.removeAt(index)
                                    steps.add(index - 1, moved)
                                }
                            },
                            onMoveDown = {
                                if (index < steps.lastIndex) {
                                    val moved = steps.removeAt(index)
                                    steps.add(index + 1, moved)
                                }
                            },
                            onRemove = {
                                if (steps.size > 1) steps.removeAt(index)
                                else steps[0] = EditableStepRow()
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    OutlinedButton(
                        onClick = { steps.add(EditableStepRow()) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_step_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add Cooking Step")
                    }
                }
            }

            // 5. Dietary Labels, Tags, Family Story & Source
            item {
                EditorSectionCard(title = "Story, Tags & Dietary Labels") {
                    Text("Dietary Labels", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RecipeCatalog.dietaryLabels.forEach { label ->
                            val selected = label in dietaryLabels
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (selected) dietaryLabels.remove(label) else dietaryLabels.add(label)
                                },
                                label = { Text(label) },
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = newTagInput,
                            onValueChange = { newTagInput = it },
                            label = { Text("Add Tag (e.g. weeknight, heirloom)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = {
                                val cleaned = newTagInput.trim().removePrefix("#")
                                if (cleaned.isNotBlank() && cleaned !in tags && tags.size < 20) {
                                    tags.add(cleaned)
                                    newTagInput = ""
                                }
                            },
                        ) {
                            Text("Add")
                        }
                    }
                    if (tags.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            tags.forEach { tag ->
                                InputChip(
                                    selected = true,
                                    onClick = { tags.remove(tag) },
                                    label = { Text("#$tag") },
                                    trailingIcon = {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove tag $tag", modifier = Modifier.size(16.dp))
                                    },
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = contributorName,
                        onValueChange = { contributorName = it },
                        label = { Text("Contributor") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = familyStory,
                        onValueChange = { familyStory = it },
                        label = { Text("Family Story (optional)") },
                        placeholder = { Text("Share memories or traditions behind this dish...") },
                        minLines = 2,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recipe_story_input"),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = sourceInfo,
                        onValueChange = { sourceInfo = it },
                        label = { Text("Source Info (optional)") },
                        placeholder = { Text("e.g. Aunt Meera's handwritten notebook, p. 14") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }

        // Sticky Bottom Action Bar (prevents cramped top bar wrapping)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                OutlinedButton(
                    onClick = { triggerSave(RecipeStatus.DRAFT) },
                    enabled = !isMutating && !isProcessingImage,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_draft_button"),
                ) {
                    Text("Save Draft", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
                PrimaryCoralButton(
                    text = "Publish Recipe",
                    isLoading = isMutating,
                    enabled = !isProcessingImage,
                    onClick = { triggerSave(RecipeStatus.PUBLISHED) },
                    tag = "publish_recipe_button",
                    modifier = Modifier.weight(1.25f),
                )
            }
        }
    }
}

@Composable
private fun EditorSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun IngredientEditorItem(
    index: Int,
    total: Int,
    row: EditableIngredientRow,
    onChange: (EditableIngredientRow) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    var showUnitMenu by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Ingredient #${index + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onMoveUp, enabled = index > 0) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move ingredient up", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onMoveDown, enabled = index < total - 1) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move ingredient down", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove ingredient",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            OutlinedTextField(
                value = row.name,
                onValueChange = { onChange(row.copy(name = it)) },
                label = { Text("Ingredient Name") },
                placeholder = { Text("e.g. Basmati Rice") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ingredient_name_$index"),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = row.quantityText,
                    onValueChange = { txt -> onChange(row.copy(quantityText = txt.filter { it.isDigit() || it == '.' })) },
                    label = { Text("Qty") },
                    placeholder = { Text("250") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ingredient_qty_$index"),
                )
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { showUnitMenu = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                    ) {
                        Text(row.unit.ifBlank { "Unit" })
                    }
                    DropdownMenu(
                        expanded = showUnitMenu,
                        onDismissRequest = { showUnitMenu = false },
                    ) {
                        RecipeCatalog.standardUnits.forEach { unit ->
                            DropdownMenuItem(
                                text = { Text(unit) },
                                onClick = {
                                    showUnitMenu = false
                                    onChange(row.copy(unit = unit))
                                },
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = row.prepNote,
                    onValueChange = { onChange(row.copy(prepNote = it)) },
                    label = { Text("Prep Note (e.g. finely chopped)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = row.groupName,
                    onValueChange = { onChange(row.copy(groupName = it)) },
                    label = { Text("Group") },
                    placeholder = { Text("Sauce") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(0.75f),
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = row.optional,
                    onCheckedChange = { onChange(row.copy(optional = it)) },
                )
                Text("Mark as optional ingredient", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun StepEditorItem(
    index: Int,
    total: Int,
    row: EditableStepRow,
    attachedPhotoUri: String,
    onChange: (EditableStepRow) -> Unit,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Step ${index + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onMoveUp, enabled = index > 0) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move step up", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onMoveDown, enabled = index < total - 1) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move step down", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete step",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            OutlinedTextField(
                value = row.instruction,
                onValueChange = { onChange(row.copy(instruction = it)) },
                label = { Text("Instruction") },
                placeholder = { Text("Describe what to do in this step...") },
                minLines = 2,
                maxLines = 5,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("step_instruction_$index"),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = row.durationText,
                    onValueChange = { txt -> onChange(row.copy(durationText = txt.filter { it.isDigit() })) },
                    label = { Text("Timer (min)") },
                    placeholder = { Text("10") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(0.55f),
                )
                OutlinedTextField(
                    value = row.note,
                    onValueChange = { onChange(row.copy(note = it)) },
                    label = { Text("Cooking Tip / Note") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onPickPhoto) {
                    Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (attachedPhotoUri.isBlank()) "Attach Step Photo" else "Change Photo")
                }
                if (attachedPhotoUri.isNotBlank()) {
                    RecipePhotoBox(
                        dataUri = attachedPhotoUri,
                        contentDescription = "Step ${index + 1} photo preview",
                        category = "",
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                    TextButton(onClick = onRemovePhoto) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
