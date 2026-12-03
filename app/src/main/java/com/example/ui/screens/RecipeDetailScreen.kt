package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.PantryItem
import com.example.core.RecipeEngine
import com.example.core.SmartKitchenEngine
import com.example.data.model.CookingSession
import com.example.data.model.Recipe
import com.example.data.model.RecipeCollection
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeMedia
import com.example.data.model.RecipeStatus
import com.example.data.model.RecipeVersion
import com.example.ui.components.ErrorBanner
import com.example.ui.components.KitchenStatusBadge
import com.example.ui.components.PastelPopCard
import com.example.ui.components.PrimaryCoralButton
import com.example.ui.components.StatusToastBanner
import com.example.ui.theme.FamilyFeastThemeTokens
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RecipeDetailScreen(
    recipe: Recipe,
    familyName: String,
    media: List<RecipeMedia>,
    versions: List<RecipeVersion>,
    collections: List<RecipeCollection>,
    isFavorited: Boolean,
    canEdit: Boolean,
    canDelete: Boolean,
    isMutating: Boolean,
    errorMessage: String?,
    statusBanner: String?,
    onClearMessages: () -> Unit,
    onBack: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteConfirm: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleCollection: (RecipeCollection) -> Unit,
    onAddToShoppingList: (Double) -> Unit,
    onStartCookMode: (Double) -> Unit,
    onShareLogged: () -> Unit,
    onRestoreVersion: (RecipeVersion) -> Unit,
    resumableSessionForRecipe: CookingSession? = null,
    onResumeCookSession: (() -> Unit)? = null,
    onDismissResumableSession: (() -> Unit)? = null,
    pantryItems: List<PantryItem> = emptyList(),
    onAddMissingToShoppingList: ((List<RecipeIngredient>, Double) -> Unit)? = null,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val extended = FamilyFeastThemeTokens.extended
    var targetServings by remember(recipe.id, recipe.servings) { mutableDoubleStateOf(recipe.servings) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showCollectionSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var versionPendingRestore by remember { mutableStateOf<RecipeVersion?>(null) }

    val availablePantryNames = remember(pantryItems) {
        pantryItems
            .filter { (it.quantity ?: 1.0) > 0.0 }
            .map { SmartKitchenEngine.normalizeIngredientName(it.name) }
            .filter { it.isNotBlank() }
            .toSet()
    }
    val missingIngredients = remember(recipe.ingredients, availablePantryNames) {
        if (availablePantryNames.isEmpty()) emptyList()
        else recipe.ingredients.filter { ing ->
            if (ing.name.isBlank()) return@filter false
            val norm = SmartKitchenEngine.normalizeIngredientName(ing.name)
            availablePantryNames.none { p -> p == norm || p.contains(norm) || norm.contains(p) }
        }
    }

    val mediaById = remember(media) { media.associateBy { it.id } }
    val heroDataUri = remember(recipe.coverImageData, media) {
        media.firstOrNull { it.mediaRole == "main" }?.dataUri
            ?.takeIf { it.isNotBlank() }
            ?: recipe.coverImageData
    }
    val additionalPhotos = remember(media) { media.filter { it.mediaRole == "additional" } }

    fun shareRecipe() {
        val shareText = RecipeEngine.buildShareSummary(recipe, familyName, targetServings)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "${recipe.title} — $familyName")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share ${recipe.title}"))
        onShareLogged()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("recipe_detail_screen"),
    ) {
        // Top Action Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to recipes")
            }
            Text(
                text = recipe.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onToggleFavorite, modifier = Modifier.testTag("detail_favorite_button")) {
                Icon(
                    imageVector = if (isFavorited) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isFavorited) "Remove from favourites" else "Add to favourites",
                    tint = if (isFavorited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(onClick = { shareRecipe() }, modifier = Modifier.testTag("detail_share_button")) {
                Icon(Icons.Rounded.Share, contentDescription = "Share recipe with family")
            }
            if (canEdit) {
                IconButton(onClick = onEditClick, modifier = Modifier.testTag("detail_edit_button")) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit recipe")
                }
            }
            if (canDelete) {
                IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.testTag("detail_delete_button")) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete recipe",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val isWide = maxWidth >= 720.dp

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("recipe_detail_list"),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ErrorBanner(message = errorMessage, onDismiss = onClearMessages)
                        StatusToastBanner(message = statusBanner, onDismiss = onClearMessages)
                    }
                }

                // Hero & Overview
                item {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(230.dp)
                                    .padding(10.dp)
                                    .clip(RoundedCornerShape(20.dp)),
                            ) {
                                RecipePhotoBox(
                                    dataUri = heroDataUri,
                                    contentDescription = "${recipe.title} hero photo",
                                    category = recipe.mealCategory,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(10.dp),
                                ) {
                                    if (recipe.parsedStatus() == RecipeStatus.DRAFT) {
                                        Surface(
                                            color = extended.warningContainer,
                                            shape = RoundedCornerShape(999.dp),
                                        ) {
                                            Text(
                                                text = "DRAFT",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = extended.onWarningContainer,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = { showHistorySheet = true },
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                        shape = RoundedCornerShape(999.dp),
                                    ) {
                                        Text(
                                            text = "v${recipe.currentVersion}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }

                            if (additionalPhotos.isNotEmpty()) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                ) {
                                    items(additionalPhotos, key = { it.id }) { photo ->
                                        RecipePhotoBox(
                                            dataUri = photo.dataUri,
                                            contentDescription = "Additional photo",
                                            category = recipe.mealCategory,
                                            modifier = Modifier
                                                .size(72.dp)
                                                .clip(RoundedCornerShape(12.dp)),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                            }

                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                Text(
                                    text = recipe.title,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (recipe.shortDescription.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = recipe.shortDescription,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    MetaPill("Prep ${recipe.prepMinutes}m")
                                    MetaPill("Cook ${recipe.cookMinutes}m")
                                    MetaPill("Total ${recipe.totalMinutes}m")
                                    MetaPill(recipe.difficulty)
                                    if (recipe.cuisine.isNotBlank()) MetaPill(recipe.cuisine)
                                    if (recipe.mealCategory.isNotBlank()) MetaPill(recipe.mealCategory)
                                    MetaPill("❤️ ${recipe.favoriteCount}")
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Contributed by ${recipe.contributorName.ifBlank { "Family Chef" }}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Action Bar: Cook Mode (Published recipes), Resume Banner, Shopping List, Collections, Version History
                item {
                    val isPublished = recipe.parsedStatus() == RecipeStatus.PUBLISHED
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (resumableSessionForRecipe != null && onResumeCookSession != null && onDismissResumableSession != null) {
                            ResumeCookingSessionBanner(
                                session = resumableSessionForRecipe,
                                onResumeClick = onResumeCookSession,
                                onDismissClick = onDismissResumableSession,
                            )
                        }
                        PrimaryCoralButton(
                            text = if (isPublished) "Start Cook Mode" else "Publish to Start Cook Mode",
                            icon = Icons.Rounded.PlayArrow,
                            enabled = isPublished,
                            onClick = { onStartCookMode(targetServings) },
                            tag = "start_cook_mode_button",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (canEdit) {
                                OutlinedButton(
                                    onClick = { onAddToShoppingList(targetServings) },
                                    enabled = !isMutating && recipe.ingredients.isNotEmpty(),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("add_to_shopping_button"),
                                ) {
                                    Icon(Icons.Rounded.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Shop", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { showCollectionSheet = true },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("add_to_collection_button"),
                                ) {
                                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Collect", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            OutlinedButton(
                                onClick = { showHistorySheet = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("recipe_history_button"),
                            ) {
                                Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "History (${versions.size.coerceAtLeast(1)})",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Responsive Body: 2-pane on tablet/wide, stacked on phone
                if (isWide) {
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.weight(0.95f),
                            ) {
                                IngredientsDetailCard(
                                    recipe = recipe,
                                    targetServings = targetServings,
                                    availablePantryNames = availablePantryNames,
                                    onAddMissingToShopping = if (onAddMissingToShoppingList != null && canEdit && missingIngredients.isNotEmpty()) {
                                        { onAddMissingToShoppingList(missingIngredients, targetServings) }
                                    } else null,
                                    onServingsChange = { targetServings = it },
                                )
                            }
                            Column(
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.weight(1.05f),
                            ) {
                                InstructionsDetailCard(recipe = recipe, mediaById = mediaById)
                            }
                        }
                    }
                } else {
                    item {
                        IngredientsDetailCard(
                            recipe = recipe,
                            targetServings = targetServings,
                            availablePantryNames = availablePantryNames,
                            onAddMissingToShopping = if (onAddMissingToShoppingList != null && canEdit && missingIngredients.isNotEmpty()) {
                                { onAddMissingToShoppingList(missingIngredients, targetServings) }
                            } else null,
                            onServingsChange = { targetServings = it },
                        )
                    }
                    item {
                        InstructionsDetailCard(recipe = recipe, mediaById = mediaById)
                    }
                }

                // Tags, Dietary Labels, Family Story & Source
                if (recipe.tags.isNotEmpty() || recipe.dietaryLabels.isNotEmpty() || recipe.familyStory.isNotBlank() || recipe.sourceInfo.isNotBlank()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (recipe.familyStory.isNotBlank()) {
                                PastelPopCard(containerColor = extended.honeyCard) {
                                    Text(
                                        text = "FAMILY STORY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extended.onWarningContainer,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = recipe.familyStory,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = extended.onWarningContainer,
                                    )
                                }
                            }
                            if (recipe.dietaryLabels.isNotEmpty() || recipe.tags.isNotEmpty() || recipe.sourceInfo.isNotBlank()) {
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
                                        if (recipe.dietaryLabels.isNotEmpty()) {
                                            Text("Dietary Labels", style = MaterialTheme.typography.labelLarge)
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                recipe.dietaryLabels.forEach { MetaPill(it) }
                                            }
                                        }
                                        if (recipe.tags.isNotEmpty()) {
                                            Text("Tags", style = MaterialTheme.typography.labelLarge)
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                recipe.tags.forEach { MetaPill("#$it") }
                                            }
                                        }
                                        if (recipe.sourceInfo.isNotBlank()) {
                                            Text("Source", style = MaterialTheme.typography.labelLarge)
                                            Text(
                                                text = recipe.sourceInfo,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    // Delete Confirmation Dialog
    if (showDeleteConfirm) {
        ConfirmActionDialog(
            title = "Delete \"${recipe.title}\"?",
            body = "This removes the recipe from $familyName. This action cannot be undone.",
            confirmLabel = "Delete Recipe",
            isMutating = isMutating,
            onConfirm = {
                showDeleteConfirm = false
                onDeleteConfirm()
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }

    // Add to Collection Sheet
    if (showCollectionSheet) {
        ModalBottomSheet(onDismissRequest = { showCollectionSheet = false }) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
            ) {
                Text("Add to Collection", style = MaterialTheme.typography.titleLarge)
                if (collections.isEmpty()) {
                    Text(
                        text = "No collections yet. Create one in the Collections tab to organize recipes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    collections.forEach { col ->
                        val included = recipe.id in col.recipeIds
                        Surface(
                            onClick = { onToggleCollection(col) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp),
                            ) {
                                Text(col.emoji.ifBlank { "📖" }, fontSize = 22.sp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(col.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${col.recipeIds.size} recipes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Checkbox(
                                    checked = included,
                                    onCheckedChange = { onToggleCollection(col) },
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    // Recipe Version History Sheet
    if (showHistorySheet) {
        val formatter = remember { SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US) }
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .navigationBarsPadding()
                    .testTag("version_history_sheet"),
            ) {
                Text("Recipe History", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Immutable snapshots of changes to ingredients, quantities, instructions, photos, and notes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (versions.isEmpty()) {
                    Text(
                        text = "Version v${recipe.currentVersion} is the current revision.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.height(340.dp),
                    ) {
                        items(versions, key = { it.id }) { ver ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(14.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "v${ver.versionNumber} — ${ver.editorName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (ver.versionNumber == recipe.currentVersion) {
                                            Surface(
                                                color = extended.limeAccent,
                                                shape = RoundedCornerShape(999.dp),
                                            ) {
                                                Text(
                                                    text = "CURRENT",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = extended.onLimeAccent,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = ver.changeSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Text(
                                        text = buildString {
                                            append("${ver.snapshotIngredients.size} ingredients • ${ver.snapshotSteps.size} steps")
                                            ver.createdAt?.toDate()?.let { d ->
                                                append(" • ${formatter.format(d)}")
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (canEdit && ver.versionNumber != recipe.currentVersion) {
                                        TextButton(
                                            onClick = { versionPendingRestore = ver },
                                            modifier = Modifier.testTag("restore_version_${ver.versionNumber}"),
                                        ) {
                                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Restore v${ver.versionNumber}")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    versionPendingRestore?.let { ver ->
        ConfirmActionDialog(
            title = "Restore Version v${ver.versionNumber}?",
            body = "This restores \"${ver.snapshotTitle}\" (${ver.snapshotIngredients.size} ingredients, ${ver.snapshotSteps.size} steps) as a new revision while preserving all prior history.",
            confirmLabel = "Restore Version",
            isMutating = isMutating,
            onConfirm = {
                versionPendingRestore = null
                showHistorySheet = false
                onRestoreVersion(ver)
            },
            onDismiss = { versionPendingRestore = null },
        )
    }
}

@Composable
private fun MetaPill(text: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun IngredientsDetailCard(
    recipe: Recipe,
    targetServings: Double,
    availablePantryNames: Set<String> = emptySet(),
    onAddMissingToShopping: (() -> Unit)? = null,
    onServingsChange: (Double) -> Unit,
) {
    val extended = FamilyFeastThemeTokens.extended
    val grouped = remember(recipe.ingredients) {
        recipe.ingredients.sortedBy { it.sortOrder }.groupBy { it.groupName.trim() }
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("detail_ingredients_card"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Ingredients",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                // Interactive Servings Scaler
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = { onServingsChange((targetServings - 1.0).coerceAtLeast(0.5)) },
                        modifier = Modifier.testTag("servings_decrease_button"),
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease servings")
                    }
                    Surface(
                        color = extended.secondarySurface,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = "${RecipeEngine.formatCulinaryQuantity(targetServings)} serv",
                            style = MaterialTheme.typography.labelLarge,
                            color = extended.onSecondarySurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("servings_value_text"),
                        )
                    }
                    IconButton(
                        onClick = { onServingsChange((targetServings + 1.0).coerceAtMost(100.0)) },
                        modifier = Modifier.testTag("servings_increase_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase servings")
                    }
                }
            }

            // Quick multiplier chips
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.5 to "½x", 1.0 to "1x", 2.0 to "2x").forEach { (mult, label) ->
                    val scaled = (recipe.servings * mult).coerceIn(0.5, 100.0)
                    FilterChip(
                        selected = kotlin.math.abs(targetServings - scaled) < 0.05,
                        onClick = { onServingsChange(scaled) },
                        label = { Text(label) },
                    )
                }
            }

            if (recipe.ingredients.isEmpty()) {
                Text(
                    text = "No ingredients added yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                grouped.forEach { (groupName, items) ->
                    if (groupName.isNotBlank()) {
                        Text(
                            text = groupName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.aiAccent,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    items.forEach { ing ->
                        val scaledQty = RecipeEngine.scaleQuantity(ing.quantity, recipe.servings, targetServings)
                        val qtyStr = RecipeEngine.formatCulinaryQuantity(scaledQty)
                        val measure = listOf(qtyStr, ing.unit.trim()).filter { it.isNotBlank() }.joinToString(" ")
                        val inPantry = availablePantryNames.isNotEmpty() && ing.name.isNotBlank() && run {
                            val norm = SmartKitchenEngine.normalizeIngredientName(ing.name)
                            availablePantryNames.any { p -> p == norm || p.contains(norm) || norm.contains(p) }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "•",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = buildString {
                                        if (measure.isNotBlank()) append("$measure ")
                                        append(ing.name)
                                        if (ing.optional) append(" (optional)")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                if (ing.prepNote.isNotBlank()) {
                                    Text(
                                        text = ing.prepNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (availablePantryNames.isNotEmpty() && ing.name.isNotBlank()) {
                                KitchenStatusBadge(
                                    text = if (inPantry) "In Pantry" else "Missing",
                                    icon = if (inPantry) Icons.Rounded.CheckCircleOutline else Icons.Rounded.ShoppingCart,
                                    containerColor = if (inPantry) extended.successContainer else extended.warningContainer,
                                    contentColor = if (inPantry) extended.onSuccessContainer else extended.onWarningContainer,
                                )
                            }
                        }
                    }
                }
                if (onAddMissingToShopping != null) {
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onAddMissingToShopping,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_missing_ingredients_button"),
                    ) {
                        Icon(Icons.Rounded.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Add Missing Ingredients to Shopping List")
                    }
                }
            }
        }
    }
}

@Composable
private fun InstructionsDetailCard(
    recipe: Recipe,
    mediaById: Map<String, RecipeMedia>,
) {
    val extended = FamilyFeastThemeTokens.extended
    val sortedSteps = remember(recipe.steps) { recipe.steps.sortedBy { it.stepNumber } }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("detail_steps_card"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = "Cooking Instructions",
                style = MaterialTheme.typography.titleLarge,
            )
            if (sortedSteps.isEmpty()) {
                Text(
                    text = "No cooking steps added yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                sortedSteps.forEachIndexed { idx, step ->
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = extended.aiAccent,
                            contentColor = extended.onAiAccent,
                            modifier = Modifier.size(30.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = step.instruction,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (step.durationMinutes != null && step.durationMinutes > 0) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = extended.successContainer,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Timer,
                                            contentDescription = null,
                                            tint = extended.onSuccessContainer,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "${step.durationMinutes} min",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = extended.onSuccessContainer,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                            if (step.note.isNotBlank()) {
                                Text(
                                    text = "Tip: ${step.note}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            val stepMedia = mediaById[step.photoMediaId]
                            if (stepMedia != null && stepMedia.dataUri.isNotBlank()) {
                                RecipePhotoBox(
                                    dataUri = stepMedia.dataUri,
                                    contentDescription = "Step ${idx + 1} photo",
                                    category = "",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clip(RoundedCornerShape(14.dp)),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
