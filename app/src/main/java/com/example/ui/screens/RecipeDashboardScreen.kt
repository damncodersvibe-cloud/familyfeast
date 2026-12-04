package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.RecipeFilterState
import com.example.data.model.CookingSession
import com.example.data.model.FamilyInvitation
import com.example.data.model.Recipe
import com.example.data.model.RecipeCatalog
import com.example.data.model.RecipeCollection
import com.example.data.model.RecipeDifficulty
import com.example.data.model.RecipeSortOption
import com.example.data.model.RecipeViewMode
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PastelPopCard
import com.example.ui.components.PrimaryCoralButton
import com.example.ui.components.StatusToastBanner
import com.example.ui.components.WorkspaceSwitcherPill
import com.example.ui.components.parseAccentHex
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.viewmodel.RecipeUiState
import com.example.ui.viewmodel.WorkspaceUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecipeDashboardScreen(
    workspaceState: WorkspaceUiState,
    recipeState: RecipeUiState,
    currentUserId: String,
    onOpenWorkspaceSwitcher: () -> Unit,
    onOpenShoppingList: () -> Unit,
    onAddRecipeClick: () -> Unit,
    onRecipeClick: (Recipe) -> Unit,
    onToggleFavorite: (Recipe) -> Unit,
    onOpenCollection: (RecipeCollection) -> Unit,
    onOpenCollectionsTab: () -> Unit,
    onUpdateFilter: ((RecipeFilterState) -> RecipeFilterState) -> Unit,
    onResetFilters: () -> Unit,
    onSortChange: (RecipeSortOption) -> Unit,
    onToggleViewMode: () -> Unit,
    onLoadMore: () -> Unit,
    onAcceptInvitation: (FamilyInvitation) -> Unit,
    onRejectInvitation: (FamilyInvitation) -> Unit,
    onClearMessages: () -> Unit,
    bottomPadding: PaddingValues,
    resumableSession: CookingSession? = null,
    onResumeCooking: (() -> Unit)? = null,
    onDismissResumableSession: (() -> Unit)? = null,
    onOpenCookingHistory: (() -> Unit)? = null,
) {
    val extended = FamilyFeastThemeTokens.extended
    val activeFamily = workspaceState.activeFamily
    val myFavorites = remember(recipeState.favorites, currentUserId) {
        recipeState.myFavoriteRecipeIds(currentUserId)
    }
    val filteredRecipes = remember(
        recipeState.recipes,
        recipeState.favorites,
        recipeState.collections,
        recipeState.filterState,
        currentUserId,
    ) {
        recipeState.filteredRecipes(currentUserId)
    }
    val favoriteRecipes = remember(recipeState.recipes, myFavorites) {
        recipeState.recipes.filter { it.id in myFavorites }
    }
    val paginatedRecipes = remember(filteredRecipes, recipeState.visibleCount) {
        filteredRecipes.take(recipeState.visibleCount)
    }
    val hasActiveFilterOrSearch = recipeState.filterState.searchQuery.isNotBlank() ||
        recipeState.filterState.activeFilterCount() > 0

    var showFiltersPanel by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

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
            .testTag("recipe_dashboard_screen"),
    ) {
        // 1. Top Workspace Switcher + Shopping List Badge + Add Recipe CTA
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                WorkspaceSwitcherPill(
                    activeFamily = activeFamily,
                    role = workspaceState.currentUserRole,
                    workspaceCount = workspaceState.families.size,
                    onClick = onOpenWorkspaceSwitcher,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    Surface(
                        onClick = onOpenShoppingList,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("open_shopping_list_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.ShoppingCart,
                                contentDescription = "Open family shopping list",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    if (recipeState.uncheckedShoppingCount > 0) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 2.dp, y = (-2).dp)
                                .size(21.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                        ) {
                            Text(
                                text = recipeState.uncheckedShoppingCount.coerceAtMost(99).toString(),
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
                if (onOpenCookingHistory != null) {
                    Surface(
                        onClick = onOpenCookingHistory,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("open_cooking_history_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = "Open cooking history",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
                if (recipeState.canEditRecipes) {
                    Surface(
                        onClick = onAddRecipeClick,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("add_recipe_fab"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add new recipe",
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
            }
        }

        // Banners + Interrupted Cooking Session Recovery
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ErrorBanner(
                    message = recipeState.errorMessage ?: workspaceState.errorMessage,
                    onDismiss = onClearMessages,
                )
                StatusToastBanner(
                    message = recipeState.statusBanner ?: workspaceState.statusBanner,
                    onDismiss = onClearMessages,
                )
                if (resumableSession != null && onResumeCooking != null && onDismissResumableSession != null) {
                    ResumeCookingSessionBanner(
                        session = resumableSession,
                        onResumeClick = onResumeCooking,
                        onDismissClick = onDismissResumableSession,
                    )
                }
            }
        }

        // Incoming Family Invitations (preserving Phase 2 flow right on Home)
        if (workspaceState.incomingInvitations.isNotEmpty()) {
            item {
                PastelPopCard(containerColor = extended.honeyCard) {
                    Text(
                        text = "PENDING FAMILY INVITATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.onWarningContainer,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(6.dp))
                    workspaceState.incomingInvitations.forEach { invite ->
                        Text(
                            text = "${invite.invitedByName} invited you to ${invite.familyName} (${invite.parsedRole().label})",
                            style = MaterialTheme.typography.titleSmall,
                            color = extended.onWarningContainer,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryCoralButton(
                                text = "Join Kitchen",
                                onClick = { onAcceptInvitation(invite) },
                                tag = "dashboard_accept_invite_${invite.id}",
                            )
                            OutlinedButton(onClick = { onRejectInvitation(invite) }) {
                                Text("Decline", color = extended.onWarningContainer)
                            }
                        }
                    }
                }
            }
        }

        // 2. Welcome Heading & Real Database Statistics Strip (ZERO fake data)
        item {
            val firstName = workspaceState.profile?.displayName
                ?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() } ?: "Chef"
            Column {
                Text(
                    text = stringResource(R.string.recipes_welcome, firstName),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.recipes_cookbook, activeFamily?.name ?: stringResource(R.string.nav_family)),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    DashboardStatTile(
                        label = stringResource(R.string.nav_recipes),
                        value = recipeState.recipes.size.toString(),
                        containerColor = extended.lavenderCard,
                        tag = "stat_recipe_count",
                        modifier = Modifier.weight(1f),
                    )
                    DashboardStatTile(
                        label = stringResource(R.string.recipes_favourites),
                        value = favoriteRecipes.size.toString(),
                        containerColor = extended.coralCard,
                        tag = "stat_favorites_count",
                        modifier = Modifier.weight(1f),
                    )
                    DashboardStatTile(
                        label = stringResource(R.string.nav_collections),
                        value = recipeState.collections.size.toString(),
                        containerColor = extended.limeCard,
                        tag = "stat_collections_count",
                        modifier = Modifier.weight(1f),
                    )
                    DashboardStatTile(
                        label = stringResource(R.string.recipes_cooks),
                        value = recipeState.contributorSummaries.size.toString(),
                        containerColor = extended.honeyCard,
                        tag = "stat_contributors_count",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // 3. Search Bar + Filter Toggle + Sort Menu + Grid/List Toggle
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = recipeState.filterState.searchQuery,
                    onValueChange = { q -> onUpdateFilter { it.copy(searchQuery = q) } },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.recipes_search_hint),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.recipes_search)) },
                    trailingIcon = {
                        if (recipeState.filterState.searchQuery.isNotBlank()) {
                            IconButton(onClick = { onUpdateFilter { it.copy(searchQuery = "") } }) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.recipes_clear_search))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recipe_search_input"),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val activeCount = recipeState.filterState.activeFilterCount()
                    FilterChip(
                        selected = showFiltersPanel || activeCount > 0,
                        onClick = { showFiltersPanel = !showFiltersPanel },
                        leadingIcon = {
                            Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(
                                text = if (activeCount > 0) stringResource(R.string.recipes_filters_count, activeCount) else stringResource(R.string.recipes_filters),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("toggle_filters_button"),
                    )

                    Box {
                        FilterChip(
                            selected = recipeState.filterState.sortOption != RecipeSortOption.NEWEST,
                            onClick = { showSortMenu = true },
                            leadingIcon = {
                                Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = {
                                Text(
                                    text = recipeState.filterState.sortOption.label,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.testTag("sort_recipes_button"),
                        )
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                        ) {
                            RecipeSortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    onClick = {
                                        showSortMenu = false
                                        onSortChange(option)
                                    },
                                )
                            }
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    Surface(
                        onClick = onToggleViewMode,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("toggle_view_mode_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (recipeState.viewMode == RecipeViewMode.GRID) {
                                    Icons.AutoMirrored.Rounded.ViewList
                                } else {
                                    Icons.Rounded.GridView
                                },
                                contentDescription = if (recipeState.viewMode == RecipeViewMode.GRID) {
                                    "Switch to list view"
                                } else {
                                    "Switch to grid view"
                                },
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                // Expandable Multi-Facet Filter Drawer
                AnimatedVisibility(visible = showFiltersPanel) {
                    RecipeFilterPanel(
                        filter = recipeState.filterState,
                        canSeeDrafts = recipeState.canEditRecipes,
                        cuisines = (recipeState.availableCuisines + RecipeCatalog.cuisines).distinct(),
                        tags = recipeState.availableTags,
                        contributors = recipeState.contributorSummaries.map { it.name },
                        onUpdateFilter = onUpdateFilter,
                        onResetFilters = onResetFilters,
                    )
                }
            }
        }

        // 4. Editorial Circular Category Navigation Row (inspired by reference UI)
        item {
            val circleTones = listOf(
                extended.lavenderCard,
                extended.limeCard,
                extended.honeyCard,
                extended.coralCard,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    val selected = recipeState.filterState.mealCategory == null
                    CircularCategoryItem(
                        emoji = "✨",
                        label = "All",
                        selected = selected,
                        circleTint = extended.lavenderCard,
                        onClick = { onUpdateFilter { it.copy(mealCategory = null) } },
                    )
                }
                itemsIndexed(RecipeCatalog.mealCategories) { idx, category ->
                    val selected = recipeState.filterState.mealCategory == category
                    CircularCategoryItem(
                        emoji = categoryEmoji(category),
                        label = category,
                        selected = selected,
                        circleTint = circleTones[idx % circleTones.size],
                        onClick = {
                            onUpdateFilter {
                                it.copy(mealCategory = if (selected) null else category)
                            }
                        },
                    )
                }
            }
        }

        // 5. Loading State
        if (recipeState.isLoadingRecipes) {
            item {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp)
                        .testTag("recipes_loading_indicator"),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = extended.aiAccent)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.recipes_syncing),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            // 6. Discovery Carousels (only shown when browsing unfiltered & workspace has data)
            if (!hasActiveFilterOrSearch && recipeState.recipes.isNotEmpty()) {
                // Recently Added
                item {
                    SectionHeadingRow(title = stringResource(R.string.recipes_recent))
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(recipeState.recentlyAddedRecipes, key = { "recent_${it.id}" }) { recipe ->
                            CompactRecipePillCard(
                                recipe = recipe,
                                onClick = { onRecipeClick(recipe) },
                            )
                        }
                    }
                }

                // Favourites Strip
                if (favoriteRecipes.isNotEmpty()) {
                    item {
                        SectionHeadingRow(
                            title = stringResource(R.string.recipes_your_favourites, favoriteRecipes.size),
                            actionLabel = stringResource(R.string.recipes_apply_filter),
                            onAction = { onUpdateFilter { it.copy(favoritesOnly = true) } },
                        )
                        Spacer(Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(favoriteRecipes.take(8), key = { "fav_${it.id}" }) { recipe ->
                                CompactRecipePillCard(
                                    recipe = recipe,
                                    onClick = { onRecipeClick(recipe) },
                                )
                            }
                        }
                    }
                }

                // Collections Strip
                if (recipeState.collections.isNotEmpty()) {
                    item {
                        SectionHeadingRow(
                            title = stringResource(R.string.recipes_collections),
                            actionLabel = stringResource(R.string.recipes_see_all),
                            onAction = onOpenCollectionsTab,
                        )
                        Spacer(Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(recipeState.collections, key = { "col_${it.id}" }) { col ->
                                val colAccent = parseAccentHex(col.accentColor, extended.aiAccent)
                                Surface(
                                    onClick = { onOpenCollection(col) },
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, colAccent.copy(alpha = 0.55f)),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    ) {
                                        Text(text = col.emoji.ifBlank { "📖" }, fontSize = 20.sp)
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = col.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = "${col.recipeIds.size} ${if (col.recipeIds.size == 1) "recipe" else "recipes"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Family Contributions (real contributor counts)
                if (recipeState.contributorSummaries.isNotEmpty()) {
                    item {
                        SectionHeadingRow(title = stringResource(R.string.recipes_contributions))
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            recipeState.contributorSummaries.forEach { summary ->
                                Surface(
                                    onClick = {
                                        onUpdateFilter { it.copy(contributorName = summary.name) }
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Text(
                                        text = "👨‍🍳 ${summary.name} • ${summary.count}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 7. Main Recipes Heading + Active Filter Summary
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (hasActiveFilterOrSearch) {
                            stringResource(R.string.recipes_matching, filteredRecipes.size)
                        } else {
                            stringResource(R.string.recipes_all_family, filteredRecipes.size)
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    if (hasActiveFilterOrSearch) {
                        TextButton(onClick = onResetFilters) {
                            Text(stringResource(R.string.recipes_reset))
                        }
                    }
                }
            }

            // 8. Empty State vs Grid/List Recipes
            if (filteredRecipes.isEmpty()) {
                item {
                    if (recipeState.recipes.isEmpty()) {
                        EmptyStateCard(
                            emoji = "🍲",
                            title = stringResource(R.string.recipes_empty_title),
                            subtitle = if (recipeState.canEditRecipes) {
                                stringResource(R.string.recipes_empty_editor)
                            } else {
                                stringResource(R.string.recipes_empty_viewer)
                            },
                            modifier = Modifier.testTag("empty_recipes_state"),
                            action = if (recipeState.canEditRecipes) {
                                {
                                    PrimaryCoralButton(
                                        text = stringResource(R.string.recipes_add_first),
                                        icon = Icons.Rounded.Add,
                                        onClick = onAddRecipeClick,
                                        tag = "empty_add_recipe_button",
                                    )
                                }
                            } else null,
                        )
                    } else {
                        EmptyStateCard(
                            emoji = "🔍",
                            title = stringResource(R.string.recipes_no_match),
                            subtitle = stringResource(R.string.recipes_no_match_help),
                            modifier = Modifier.testTag("empty_filtered_recipes_state"),
                            action = {
                                OutlinedButton(onClick = onResetFilters) {
                                    Text(stringResource(R.string.recipes_reset_filters))
                                }
                            },
                        )
                    }
                }
            } else if (recipeState.viewMode == RecipeViewMode.GRID) {
                val rows = paginatedRecipes.chunked(2)
                items(rows.size, key = { idx -> "grid_row_${rows[idx].first().id}" }) { rowIndex ->
                    val pair = rows[rowIndex]
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        pair.forEachIndexed { colIndex, recipe ->
                            RecipeGridCard(
                                recipe = recipe,
                                isFavorited = recipe.id in myFavorites,
                                accentIndex = rowIndex * 2 + colIndex,
                                onClick = { onRecipeClick(recipe) },
                                onToggleFavorite = { onToggleFavorite(recipe) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(paginatedRecipes, key = { "list_${it.id}" }) { recipe ->
                    RecipeListCard(
                        recipe = recipe,
                        isFavorited = recipe.id in myFavorites,
                        onClick = { onRecipeClick(recipe) },
                        onToggleFavorite = { onToggleFavorite(recipe) },
                    )
                }
            }

            // 9. Pagination Load More
            if (filteredRecipes.size > paginatedRecipes.size) {
                item {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedButton(
                            onClick = onLoadMore,
                            modifier = Modifier.testTag("load_more_recipes_button"),
                        ) {
                            Text("Load More (${filteredRecipes.size - paginatedRecipes.size} remaining)")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CircularCategoryItem(
    emoji: String,
    label: String,
    selected: Boolean,
    circleTint: Color,
    onClick: () -> Unit,
) {
    val extended = FamilyFeastThemeTokens.extended
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(64.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(vertical = 2.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(if (selected) extended.aiAccent else circleTint.copy(alpha = 0.92f))
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    shape = CircleShape,
                ),
        ) {
            Text(text = emoji, fontSize = 24.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) extended.aiAccent else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DashboardStatTile(
    label: String,
    value: String,
    containerColor: Color,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .testTag(tag),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SectionHeadingRow(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipeFilterPanel(
    filter: RecipeFilterState,
    canSeeDrafts: Boolean,
    cuisines: List<String>,
    tags: List<String>,
    contributors: List<String>,
    onUpdateFilter: ((RecipeFilterState) -> RecipeFilterState) -> Unit,
    onResetFilters: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recipe_filter_panel"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Combinable Filters",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onResetFilters) { Text("Clear All") }
            }

            // Quick toggles: Favourites & Status
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = filter.favoritesOnly,
                    onClick = { onUpdateFilter { it.copy(favoritesOnly = !it.favoritesOnly) } },
                    label = { Text("❤️ Favourites Only") },
                )
                if (canSeeDrafts) {
                    FilterChip(
                        selected = filter.statusFilter == "published",
                        onClick = {
                            onUpdateFilter {
                                it.copy(statusFilter = if (it.statusFilter == "published") null else "published")
                            }
                        },
                        label = { Text("Published") },
                    )
                    FilterChip(
                        selected = filter.statusFilter == "draft",
                        onClick = {
                            onUpdateFilter {
                                it.copy(statusFilter = if (it.statusFilter == "draft") null else "draft")
                            }
                        },
                        label = { Text("Drafts") },
                    )
                }
            }

            // Ingredient keyword filter
            OutlinedTextField(
                value = filter.ingredientQuery,
                onValueChange = { ing -> onUpdateFilter { it.copy(ingredientQuery = ing) } },
                label = { Text("Contains Ingredient") },
                placeholder = { Text("e.g. garlic, paneer, cinnamon") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            // Difficulty
            Text("Difficulty", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RecipeDifficulty.entries.forEach { diff ->
                    val sel = filter.difficulty == diff.wireValue
                    FilterChip(
                        selected = sel,
                        onClick = { onUpdateFilter { it.copy(difficulty = if (sel) null else diff.wireValue) } },
                        label = { Text(diff.label) },
                    )
                }
            }

            // Prep & Cook time ceilings
            Text("Max Prep Time", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 60).forEach { mins ->
                    val sel = filter.maxPrepMinutes == mins
                    FilterChip(
                        selected = sel,
                        onClick = { onUpdateFilter { it.copy(maxPrepMinutes = if (sel) null else mins) } },
                        label = { Text("≤ ${mins}m") },
                    )
                }
            }

            Text("Max Cook Time", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 60).forEach { mins ->
                    val sel = filter.maxCookMinutes == mins
                    FilterChip(
                        selected = sel,
                        onClick = { onUpdateFilter { it.copy(maxCookMinutes = if (sel) null else mins) } },
                        label = { Text("≤ ${mins}m") },
                    )
                }
            }

            // Dietary labels
            Text("Dietary Labels", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(RecipeCatalog.dietaryLabels) { label ->
                    val sel = filter.dietaryLabel == label
                    FilterChip(
                        selected = sel,
                        onClick = { onUpdateFilter { it.copy(dietaryLabel = if (sel) null else label) } },
                        label = { Text(label) },
                    )
                }
            }

            // Cuisine
            Text("Cuisine", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(cuisines) { cuisine ->
                    val sel = filter.cuisine == cuisine
                    FilterChip(
                        selected = sel,
                        onClick = { onUpdateFilter { it.copy(cuisine = if (sel) null else cuisine) } },
                        label = { Text(cuisine) },
                    )
                }
            }

            if (tags.isNotEmpty()) {
                Text("Tags", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tags) { tag ->
                        val sel = filter.tag == tag
                        FilterChip(
                            selected = sel,
                            onClick = { onUpdateFilter { it.copy(tag = if (sel) null else tag) } },
                            label = { Text("#$tag") },
                        )
                    }
                }
            }

            if (contributors.isNotEmpty()) {
                Text("Contributor", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(contributors) { person ->
                        val sel = filter.contributorName == person
                        FilterChip(
                            selected = sel,
                            onClick = { onUpdateFilter { it.copy(contributorName = if (sel) null else person) } },
                            label = { Text(person) },
                        )
                    }
                }
            }
        }
    }
}
