package com.example.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.RecipeEngine
import com.example.data.model.Recipe
import com.example.data.model.RecipeCatalog
import com.example.data.model.RecipeCollection
import com.example.data.model.RecipeMedia
import com.example.data.model.ShoppingItem
import com.example.ui.components.AccentColorPicker
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.NeonVioletButton
import com.example.ui.components.PastelPopCard
import com.example.ui.components.PrimaryCoralButton
import com.example.ui.components.StatusToastBanner
import com.example.ui.components.WorkspaceSwitcherPill
import com.example.ui.components.parseAccentHex
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.viewmodel.RecipeUiState
import com.example.ui.viewmodel.WorkspaceUiState
import kotlinx.coroutines.delay
import java.util.Locale

// =============================================================================
// 1. COLLECTIONS & FAVOURITES SCREEN
// =============================================================================
@Composable
fun CollectionsScreen(
    workspaceState: WorkspaceUiState,
    recipeState: RecipeUiState,
    currentUserId: String,
    selectedCollectionId: String?,
    onSelectCollection: (String?) -> Unit,
    onOpenWorkspaceSwitcher: () -> Unit,
    onRecipeClick: (Recipe) -> Unit,
    onToggleFavorite: (Recipe) -> Unit,
    onCreateCollection: (name: String, desc: String, emoji: String, accent: String) -> Unit,
    onUpdateCollection: (RecipeCollection, String, String, String, String) -> Unit,
    onDeleteCollection: (RecipeCollection) -> Unit,
    onToggleRecipeInCollection: (RecipeCollection, String) -> Unit,
    onReorderCollectionRecipe: (RecipeCollection, Int, Int) -> Unit,
    onClearMessages: () -> Unit,
    bottomPadding: PaddingValues,
) {
    val extended = FamilyFeastThemeTokens.extended
    val myFavoriteIds = remember(recipeState.favorites, currentUserId) {
        recipeState.myFavoriteRecipeIds(currentUserId)
    }
    val favoriteRecipes = remember(recipeState.recipes, myFavoriteIds) {
        recipeState.recipes.filter { it.id in myFavoriteIds }
    }
    val selectedCollection = remember(recipeState.collections, selectedCollectionId) {
        recipeState.collections.firstOrNull { it.id == selectedCollectionId }
    }

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingCollection by remember { mutableStateOf<RecipeCollection?>(null) }
    var deletingCollection by remember { mutableStateOf<RecipeCollection?>(null) }
    var showAddRecipePicker by remember { mutableStateOf(false) }

    if (selectedCollection != null) {
        BackHandler { onSelectCollection(null) }
        val recipesById = remember(recipeState.recipes) { recipeState.recipes.associateBy { it.id } }
        val orderedRecipes = remember(selectedCollection.recipeIds, recipesById) {
            selectedCollection.recipeIds.mapNotNull { recipesById[it] }
        }

        LazyColumn(
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 10.dp,
                bottom = bottomPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .testTag("collection_detail_screen"),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    IconButton(onClick = { onSelectCollection(null) }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to collections")
                    }
                    Text(
                        text = "${selectedCollection.emoji} ${selectedCollection.name}",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (recipeState.canEditRecipes) {
                        IconButton(onClick = { editingCollection = selectedCollection }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit collection")
                        }
                        IconButton(onClick = { deletingCollection = selectedCollection }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete collection", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            if (selectedCollection.description.isNotBlank()) {
                item {
                    Text(
                        text = selectedCollection.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (recipeState.canEditRecipes) {
                item {
                    PrimaryCoralButton(
                        text = "Add / Remove Recipes",
                        icon = Icons.Rounded.Add,
                        onClick = { showAddRecipePicker = true },
                        tag = "collection_manage_recipes_button",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (orderedRecipes.isEmpty()) {
                item {
                    EmptyStateCard(
                        emoji = selectedCollection.emoji.ifBlank { "📖" },
                        title = "Collection is Empty",
                        subtitle = "Add family recipes here and reorder them however you like.",
                    )
                }
            } else {
                itemsIndexed(orderedRecipes, key = { _, r -> "col_rec_${r.id}" }) { idx, recipe ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        RecipeListCard(
                            recipe = recipe,
                            isFavorited = recipe.id in myFavoriteIds,
                            onClick = { onRecipeClick(recipe) },
                            onToggleFavorite = { onToggleFavorite(recipe) },
                        )
                        if (recipeState.canEditRecipes) {
                            Row(
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                TextButton(
                                    onClick = { onReorderCollectionRecipe(selectedCollection, idx, idx - 1) },
                                    enabled = idx > 0,
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(2.dp))
                                    Text("Up")
                                }
                                TextButton(
                                    onClick = { onReorderCollectionRecipe(selectedCollection, idx, idx + 1) },
                                    enabled = idx < orderedRecipes.lastIndex,
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(2.dp))
                                    Text("Down")
                                }
                                TextButton(
                                    onClick = { onToggleRecipeInCollection(selectedCollection, recipe.id) },
                                ) {
                                    Text("Remove", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showAddRecipePicker) {
            AlertDialog(
                onDismissRequest = { showAddRecipePicker = false },
                title = { Text("Manage Collection Recipes") },
                text = {
                    if (recipeState.recipes.isEmpty()) {
                        Text("Create a recipe first to add it to this collection.")
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.height(300.dp),
                        ) {
                            items(recipeState.recipes, key = { it.id }) { recipe ->
                                val included = recipe.id in selectedCollection.recipeIds
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Checkbox(
                                        checked = included,
                                        onCheckedChange = { onToggleRecipeInCollection(selectedCollection, recipe.id) },
                                    )
                                    Text(
                                        text = recipe.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showAddRecipePicker = false }) { Text("Done") }
                },
            )
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 12.dp,
                bottom = bottomPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .testTag("collections_screen"),
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    WorkspaceSwitcherPill(
                        activeFamily = workspaceState.activeFamily,
                        role = workspaceState.currentUserRole,
                        workspaceCount = workspaceState.families.size,
                        onClick = onOpenWorkspaceSwitcher,
                        modifier = Modifier.weight(1f),
                    )
                    if (recipeState.canEditRecipes) {
                        PrimaryCoralButton(
                            text = "New",
                            icon = Icons.Rounded.Add,
                            onClick = { showCreateDialog = true },
                            tag = "create_collection_button",
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ErrorBanner(message = recipeState.errorMessage, onDismiss = onClearMessages)
                    StatusToastBanner(message = recipeState.statusBanner, onDismiss = onClearMessages)
                }
            }

            item {
                Text(
                    text = "Collections & Favourites",
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Favourites Summary Section
            item {
                PastelPopCard(containerColor = extended.coralCard) {
                    Text(
                        text = "YOUR FAVOURITES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${favoriteRecipes.size} saved ${if (favoriteRecipes.size == 1) "dish" else "dishes"}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                    if (favoriteRecipes.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(favoriteRecipes, key = { "col_fav_${it.id}" }) { recipe ->
                                CompactRecipePillCard(recipe = recipe, onClick = { onRecipeClick(recipe) })
                            }
                        }
                    }
                }
            }

            // Family Collections List
            item {
                Text(
                    text = "Family Collections (${recipeState.collections.size})",
                    style = MaterialTheme.typography.titleLarge,
                )
            }

            if (recipeState.collections.isEmpty()) {
                item {
                    EmptyStateCard(
                        emoji = "📚",
                        title = "Organize Your Cookbook",
                        subtitle = "Group dishes into collections like Grandma's Specials, Festival Recipes, Quick Breakfasts, or Sunday Lunch.",
                        action = if (recipeState.canEditRecipes) {
                            {
                                NeonVioletButton(
                                    text = "Create First Collection",
                                    icon = Icons.Rounded.Add,
                                    onClick = { showCreateDialog = true },
                                    tag = "empty_create_collection_button",
                                )
                            }
                        } else null,
                    )
                }
            } else {
                items(recipeState.collections, key = { it.id }) { col ->
                    val accent = parseAccentHex(col.accentColor, extended.aiAccent)
                    Surface(
                        onClick = { onSelectCollection(col.id) },
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("collection_card_${col.id}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(16.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = accent.copy(alpha = 0.22f),
                                modifier = Modifier.size(52.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(col.emoji.ifBlank { "📖" }, fontSize = 24.sp)
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = col.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (col.description.isNotBlank()) {
                                    Text(
                                        text = col.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${col.recipeIds.size} ${if (col.recipeIds.size == 1) "recipe" else "recipes"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CollectionFormDialog(
            title = "Create Collection",
            confirmLabel = "Create",
            isMutating = recipeState.isMutating,
            onDismiss = { showCreateDialog = false },
            onSubmit = { name, desc, emoji, accent ->
                onCreateCollection(name, desc, emoji, accent)
                showCreateDialog = false
            },
        )
    }

    editingCollection?.let { col ->
        CollectionFormDialog(
            title = "Edit Collection",
            confirmLabel = "Save",
            initialName = col.name,
            initialDescription = col.description,
            initialEmoji = col.emoji,
            initialAccent = col.accentColor,
            isMutating = recipeState.isMutating,
            onDismiss = { editingCollection = null },
            onSubmit = { name, desc, emoji, accent ->
                onUpdateCollection(col, name, desc, emoji, accent)
                editingCollection = null
            },
        )
    }

    deletingCollection?.let { col ->
        ConfirmActionDialog(
            title = "Delete \"${col.name}\"?",
            body = "Recipes inside this collection remain safe in your cookbook; only the collection folder is removed.",
            confirmLabel = "Delete Collection",
            isMutating = recipeState.isMutating,
            onConfirm = {
                onDeleteCollection(col)
                deletingCollection = null
                onSelectCollection(null)
            },
            onDismiss = { deletingCollection = null },
        )
    }
}

@Composable
private fun CollectionFormDialog(
    title: String,
    confirmLabel: String,
    initialName: String = "",
    initialDescription: String = "",
    initialEmoji: String = "📖",
    initialAccent: String = "#8B5CF6",
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var description by remember { mutableStateOf(initialDescription) }
    var emoji by remember { mutableStateOf(initialEmoji) }
    var accent by remember { mutableStateOf(initialAccent) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (initialName.isBlank()) {
                    Text("Quick Suggestions", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(RecipeCatalog.collectionPresets) { preset ->
                            Surface(
                                onClick = {
                                    name = preset.name
                                    description = preset.desc
                                    emoji = preset.emoji
                                    accent = preset.accent
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Text(
                                    text = "${preset.emoji} ${preset.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Collection Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("collection_name_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(RecipeCatalog.collectionEmojis) { em ->
                        Surface(
                            onClick = { emoji = em },
                            shape = CircleShape,
                            color = if (emoji == em) FamilyFeastThemeTokens.extended.aiAccent.copy(alpha = 0.25f)
                            else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) { Text(em, fontSize = 20.sp) }
                        }
                    }
                }
                AccentColorPicker(selectedHex = accent, onSelect = { accent = it })
            }
        },
        confirmButton = {
            PrimaryCoralButton(
                text = confirmLabel,
                enabled = name.trim().length >= 2 && !isMutating,
                isLoading = isMutating,
                onClick = { onSubmit(name.trim(), description.trim(), emoji, accent) },
                tag = "confirm_collection_button",
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

// =============================================================================
// 2. FULL-SCREEN COOK MODE RUNNER (Wake Lock + Live Timers + Scaled Ingredients)
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CookModeScreen(
    recipe: Recipe,
    media: List<RecipeMedia>,
    targetServings: Double,
    onExit: () -> Unit,
) {
    BackHandler { onExit() }

    val context = LocalContext.current
    val extended = FamilyFeastThemeTokens.extended
    val sortedSteps = remember(recipe.steps) { recipe.steps.sortedBy { it.stepNumber } }
    val mediaById = remember(media) { media.associateBy { it.id } }

    var currentIndex by remember(recipe.id) { mutableIntStateOf(0) }
    var showIngredientsSheet by remember { mutableStateOf(false) }

    val currentStep = sortedSteps.getOrNull(currentIndex)
    val initialSeconds = (currentStep?.durationMinutes ?: 0) * 60
    var remainingSeconds by remember(currentIndex, initialSeconds) { mutableIntStateOf(initialSeconds) }
    var timerRunning by remember(currentIndex) { mutableStateOf(false) }

    // Keep screen awake while actively cooking
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(timerRunning, remainingSeconds) {
        if (timerRunning && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
            if (remainingSeconds == 0) timerRunning = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(18.dp)
            .testTag("cook_mode_screen"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onExit, modifier = Modifier.testTag("cook_mode_exit_button")) {
                Icon(Icons.Rounded.Close, contentDescription = "Exit Cook Mode")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "COOK MODE",
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.limeAccent,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
                onClick = { showIngredientsSheet = true },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("cook_mode_ingredients_button"),
            ) {
                Icon(Icons.Rounded.FormatListBulleted, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Ingredients", maxLines = 1, softWrap = false)
            }
        }

        Spacer(Modifier.height(10.dp))

        if (sortedSteps.isEmpty()) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth()) {
                EmptyStateCard(
                    emoji = "👨‍🍳",
                    title = "No Steps Recorded",
                    subtitle = "Edit this recipe to add numbered steps for guided Cook Mode.",
                )
            }
        } else {
            val progress = (currentIndex + 1).toFloat() / sortedSteps.size.toFloat()
            LinearProgressIndicator(
                progress = { progress },
                color = extended.limeAccent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp)),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Step ${currentIndex + 1} of ${sortedSteps.size}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("cook_mode_step_counter"),
            )

            Spacer(Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(22.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        Text(
                            text = currentStep?.instruction.orEmpty(),
                            style = MaterialTheme.typography.headlineSmall,
                            lineHeight = 32.sp,
                        )
                    }
                    if (!currentStep?.note.isNullOrBlank()) {
                        item {
                            PastelPopCard(containerColor = extended.honeyCard) {
                                Text(
                                    text = "CHEF'S NOTE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extended.onWarningContainer,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = currentStep!!.note,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = extended.onWarningContainer,
                                )
                            }
                        }
                    }
                    val stepMedia = currentStep?.photoMediaId?.let { mediaById[it] }
                    if (stepMedia != null && stepMedia.dataUri.isNotBlank()) {
                        item {
                            RecipePhotoBox(
                                dataUri = stepMedia.dataUri,
                                contentDescription = "Step ${currentIndex + 1} illustration",
                                category = "",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(18.dp)),
                            )
                        }
                    }
                    if (initialSeconds > 0) {
                        item {
                            val mins = remainingSeconds / 60
                            val secs = remainingSeconds % 60
                            PastelPopCard(containerColor = extended.lavenderCard) {
                                Text(
                                    text = "STEP TIMER",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = String.format(Locale.US, "%02d:%02d", mins, secs),
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PrimaryCoralButton(
                                        text = if (timerRunning) "Pause" else if (remainingSeconds == 0) "Done!" else "Start Timer",
                                        icon = if (timerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        enabled = remainingSeconds > 0,
                                        onClick = { timerRunning = !timerRunning },
                                        tag = "cook_mode_timer_toggle",
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            timerRunning = false
                                            remainingSeconds = initialSeconds
                                        },
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = "Reset timer", tint = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = { if (currentIndex > 0) currentIndex -= 1 },
                    enabled = currentIndex > 0,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("cook_mode_prev_button"),
                ) {
                    Text("Previous", maxLines = 1, softWrap = false)
                }
                PrimaryCoralButton(
                    text = if (currentIndex < sortedSteps.lastIndex) "Next Step" else "Finish Cooking",
                    onClick = {
                        if (currentIndex < sortedSteps.lastIndex) currentIndex += 1
                        else onExit()
                    },
                    tag = "cook_mode_next_button",
                    modifier = Modifier
                        .weight(1.3f)
                        .height(54.dp),
                )
            }
        }
    }

    if (showIngredientsSheet) {
        ModalBottomSheet(onDismissRequest = { showIngredientsSheet = false }) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .navigationBarsPadding(),
            ) {
                Text(
                    text = "Ingredients (${RecipeEngine.formatCulinaryQuantity(targetServings)} servings)",
                    style = MaterialTheme.typography.titleLarge,
                )
                recipe.ingredients.sortedBy { it.sortOrder }.forEach { ing ->
                    val qty = RecipeEngine.formatCulinaryQuantity(
                        RecipeEngine.scaleQuantity(ing.quantity, recipe.servings, targetServings)
                    )
                    val prefix = listOf(qty, ing.unit.trim()).filter { it.isNotBlank() }.joinToString(" ")
                    Text(
                        text = "• ${if (prefix.isNotBlank()) "$prefix " else ""}${ing.name}${if (ing.prepNote.isNotBlank()) " — ${ing.prepNote}" else ""}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

// =============================================================================
// 3. FAMILY SHOPPING LIST SHEET (Real Firestore Items Added from Recipes)
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShoppingListSheet(
    familyName: String,
    items: List<ShoppingItem>,
    canEdit: Boolean,
    onToggleItem: (ShoppingItem) -> Unit,
    onDeleteItem: (ShoppingItem) -> Unit,
    onClearChecked: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .navigationBarsPadding()
                .testTag("shopping_list_sheet"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Family Shopping List",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$familyName • ${items.count { !it.checked }} remaining",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (canEdit && items.any { it.checked }) {
                    TextButton(onClick = onClearChecked) {
                        Text("Clear Checked", maxLines = 1, softWrap = false)
                    }
                }
            }

            if (items.isEmpty()) {
                EmptyStateCard(
                    emoji = "🛒",
                    title = "Shopping List is Clear",
                    subtitle = "Open any recipe and tap Shop to add scaled ingredients directly here.",
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(340.dp),
                ) {
                    items(items, key = { it.id }) { item ->
                        val qty = RecipeEngine.formatCulinaryQuantity(item.quantity)
                        val measure = listOf(qty, item.unit.trim()).filter { it.isNotBlank() }.joinToString(" ")
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Checkbox(
                                    checked = item.checked,
                                    enabled = canEdit,
                                    onCheckedChange = { onToggleItem(item) },
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (measure.isNotBlank()) "$measure ${item.name}" else item.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None,
                                    )
                                    if (item.sourceRecipeTitle.isNotBlank()) {
                                        Text(
                                            text = "From ${item.sourceRecipeTitle}${if (item.prepNote.isNotBlank()) " • ${item.prepNote}" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (canEdit) {
                                    IconButton(onClick = { onDeleteItem(item) }) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove item",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}
