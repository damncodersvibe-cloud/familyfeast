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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.SmartKitchenEngine
import com.example.data.model.CookingSession
import com.example.data.model.ExpiryStatus
import com.example.data.model.FamilyInvitation
import com.example.data.model.Recipe
import com.example.data.model.SmartRecipeRecommendation
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.KitchenSectionHeader
import com.example.ui.components.KitchenStatusBadge
import com.example.ui.components.NeonVioletButton
import com.example.ui.components.PrimaryCoralButton
import com.example.ui.components.StatusToastBanner
import com.example.ui.components.WorkspaceSwitcherPill
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.theme.LoadingSkeletonBox
import com.example.ui.viewmodel.RecipeUiState
import com.example.ui.viewmodel.SmartKitchenUiState
import com.example.ui.viewmodel.WorkspaceUiState
import java.util.Calendar

@Composable
fun KitchenHomeScreen(
    workspaceState: WorkspaceUiState,
    recipeState: RecipeUiState,
    kitchenState: SmartKitchenUiState,
    currentUserId: String,
    onOpenWorkspaceSwitcher: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenNotifications: () -> Unit,
    onCookWithWhatYouHave: () -> Unit,
    onAskAiChef: () -> Unit,
    onScanIngredients: () -> Unit,
    onAddIngredient: () -> Unit,
    onFindRecipes: () -> Unit,
    onOpenShoppingList: () -> Unit,
    onOpenPantryFiltered: (String) -> Unit,
    onOpenPlanner: () -> Unit,
    onRecipeClick: (Recipe) -> Unit,
    onToggleFavorite: (Recipe) -> Unit,
    onAcceptInvitation: (FamilyInvitation) -> Unit,
    onRejectInvitation: (FamilyInvitation) -> Unit,
    onClearMessages: () -> Unit,
    resumableSession: CookingSession? = null,
    onResumeCooking: (() -> Unit)? = null,
    onDismissResumableSession: (() -> Unit)? = null,
    bottomPadding: PaddingValues,
) {
    val extended = FamilyFeastThemeTokens.extended
    val profile = workspaceState.profile
    val firstName = profile?.displayName?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() } ?: "Chef"
    val todayIso = remember { SmartKitchenEngine.todayIso() }
    val todayHeader = remember(todayIso) { SmartKitchenEngine.shortDateHeader(todayIso) }
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 4..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val leadDays = kitchenState.notificationPreference.expiryLeadDays
    val availableCount = remember(kitchenState.pantryItems) {
        kitchenState.pantryItems.count { (it.quantity ?: 0.0) > 0.0 }
    }
    val expiringCount = remember(kitchenState.pantryItems, leadDays) {
        kitchenState.pantryItems.count { item ->
            val st = SmartKitchenEngine.evaluateExpiryStatus(item.expiryDateEpochMs, leadDays)
            st == ExpiryStatus.EXPIRING_TODAY || st == ExpiryStatus.EXPIRING_SOON || st == ExpiryStatus.EXPIRED
        }
    }
    val lowStockCount = remember(kitchenState.pantryItems) {
        kitchenState.pantryItems.count { SmartKitchenEngine.isLowStock(it) }
    }
    val todayMeals = remember(kitchenState.mealPlanItems, todayIso) {
        kitchenState.mealPlanItems.filter { it.dateIso == todayIso }.sortedBy { it.sortOrder }
    }
    val myFavorites = remember(recipeState.favorites, currentUserId) {
        recipeState.myFavoriteRecipeIds(currentUserId)
    }
    val recommended = remember(kitchenState.recommendations, recipeState.recipes) {
        if (kitchenState.recommendations.isNotEmpty()) {
            kitchenState.recommendations.take(8)
        } else {
            recipeState.recipes.take(8).map {
                SmartRecipeRecommendation(
                    recipe = it,
                    score = 0,
                    pantryMatchPercent = 0,
                    matchedPantryIngredients = emptyList(),
                    expiringRescuedIngredients = emptyList(),
                    missingIngredients = it.ingredients.map { ing -> ing.name },
                    recentlyScheduledPenalty = false,
                    reason = "${it.totalMinutes}m • ${it.difficulty}",
                )
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 12.dp,
            bottom = bottomPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("home_dashboard_screen"),
    ) {
        // 1. Clean Personal Header: Greeting + Date + Avatar + Alerts
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$todayHeader${if (todayMeals.isNotEmpty()) " • ${todayMeals.size} planned" else ""}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "$greeting, $firstName",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box {
                            Surface(
                                onClick = onOpenNotifications,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("home_notifications_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Notifications,
                                        contentDescription = "Kitchen notifications (${kitchenState.unreadAlertCount} unread)",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            if (kitchenState.unreadAlertCount > 0) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.error),
                                ) {
                                    Text(
                                        text = kitchenState.unreadAlertCount.coerceAtMost(9).toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onError,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        Surface(
                            onClick = onOpenProfile,
                            shape = CircleShape,
                            color = extended.secondarySurface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("home_profile_avatar_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                val avatarUrl = profile?.avatarUrl.orEmpty()
                                if (avatarUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = avatarUrl,
                                        contentDescription = "Open Account Settings",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                                    )
                                } else {
                                    Text(
                                        text = firstName.take(1).uppercase(),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }

                WorkspaceSwitcherPill(
                    activeFamily = workspaceState.activeFamily,
                    role = workspaceState.currentUserRole,
                    workspaceCount = workspaceState.families.size,
                    onClick = onOpenWorkspaceSwitcher,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Banners & Resumable Session
        if (!recipeState.errorMessage.isNullOrBlank() ||
            !workspaceState.errorMessage.isNullOrBlank() ||
            !recipeState.statusBanner.isNullOrBlank() ||
            !workspaceState.statusBanner.isNullOrBlank() ||
            (resumableSession != null && onResumeCooking != null && onDismissResumableSession != null)
        ) {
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
        }

        // Pending invitations
        if (workspaceState.incomingInvitations.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = extended.warningContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Text(
                            text = "Family Kitchen Invitation",
                            style = MaterialTheme.typography.titleMedium,
                            color = extended.onWarningContainer,
                        )
                        workspaceState.incomingInvitations.forEach { invite ->
                            Text(
                                text = "${invite.invitedByName} invited you to ${invite.familyName} as ${invite.parsedRole().label}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = extended.onWarningContainer,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryCoralButton(
                                    text = "Join Kitchen",
                                    onClick = { onAcceptInvitation(invite) },
                                    tag = "dashboard_accept_invite_${invite.id}",
                                )
                                OutlinedButton(
                                    onClick = { onRejectInvitation(invite) },
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text("Decline", color = extended.onWarningContainer)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Primary Intelligent Action Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = extended.secondarySurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_primary_cook_card"),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Kitchen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Smart Kitchen Assistant",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = "What would you like to cook today?",
                        style = MaterialTheme.typography.headlineMedium,
                        color = extended.onSecondarySurface,
                    )
                    Text(
                        text = if (availableCount > 0) {
                            "Match recipes with $availableCount available pantry ingredient(s) or ask AI Chef for tailored ideas."
                        } else {
                            "Add pantry ingredients or chat with AI Chef to plan meals from your family cookbook."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        PrimaryCoralButton(
                            text = "Cook Now",
                            icon = Icons.Rounded.RestaurantMenu,
                            onClick = onCookWithWhatYouHave,
                            tag = "home_cook_now_button",
                            modifier = Modifier.weight(1f),
                        )
                        NeonVioletButton(
                            text = "AI Chef",
                            icon = Icons.Rounded.AutoAwesome,
                            onClick = onAskAiChef,
                            tag = "home_ai_chef_button",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // 3. Quick Actions Compact Grid (only real functional actions)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KitchenSectionHeader(title = "Quick Actions")
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    HomeQuickActionTile(
                        icon = Icons.Rounded.CameraAlt,
                        label = "Scan Recipe",
                        onClick = onScanIngredients,
                        tag = "quick_action_scan",
                        modifier = Modifier.weight(1f),
                    )
                    HomeQuickActionTile(
                        icon = Icons.Rounded.Add,
                        label = "Add Ingredients",
                        onClick = onAddIngredient,
                        tag = "quick_action_add_ingredient",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    HomeQuickActionTile(
                        icon = Icons.Rounded.Search,
                        label = "Find Recipes",
                        onClick = onFindRecipes,
                        tag = "quick_action_find_recipes",
                        modifier = Modifier.weight(1f),
                    )
                    HomeQuickActionTile(
                        icon = Icons.Rounded.ShoppingCart,
                        label = if (kitchenState.activeShoppingItems.any { !it.purchased }) {
                            "Shopping (${kitchenState.activeShoppingItems.count { !it.purchased }})"
                        } else {
                            "Shopping List"
                        },
                        onClick = onOpenShoppingList,
                        tag = "quick_action_shopping",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // 4. Kitchen Overview (Real User Data)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KitchenSectionHeader(
                    title = "Kitchen Overview",
                    actionLabel = "Open Pantry",
                    onAction = { onOpenPantryFiltered("all") },
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    HomeOverviewTile(
                        label = "Available Items",
                        value = availableCount.toString(),
                        icon = Icons.Rounded.Inventory2,
                        statusColor = extended.success,
                        onClick = { onOpenPantryFiltered("all") },
                        tag = "overview_available_tile",
                        modifier = Modifier.weight(1f),
                    )
                    HomeOverviewTile(
                        label = "Expiring Soon",
                        value = expiringCount.toString(),
                        icon = Icons.Rounded.Schedule,
                        statusColor = if (expiringCount > 0) extended.warning else extended.success,
                        onClick = { onOpenPantryFiltered("expiring") },
                        tag = "overview_expiring_tile",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    HomeOverviewTile(
                        label = "Low Stock",
                        value = lowStockCount.toString(),
                        icon = Icons.Rounded.WarningAmber,
                        statusColor = if (lowStockCount > 0) MaterialTheme.colorScheme.error else extended.success,
                        onClick = { onOpenPantryFiltered("low_stock") },
                        tag = "overview_low_stock_tile",
                        modifier = Modifier.weight(1f),
                    )
                    HomeOverviewTile(
                        label = "Planned Today",
                        value = todayMeals.size.toString(),
                        icon = Icons.Rounded.CalendarMonth,
                        statusColor = MaterialTheme.colorScheme.primary,
                        onClick = onOpenPlanner,
                        tag = "overview_planned_today_tile",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // 5. Today's Meals Preview (only when meals exist today)
        if (todayMeals.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KitchenSectionHeader(
                        title = "Today's Meals",
                        actionLabel = "Planner",
                        onAction = onOpenPlanner,
                    )
                    todayMeals.take(3).forEach { meal ->
                        Surface(
                            onClick = onOpenPlanner,
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(14.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = meal.mealCategory,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = meal.displayTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                KitchenStatusBadge(
                                    text = "${meal.servings.toInt().coerceAtLeast(1)} serv",
                                    icon = Icons.Rounded.CheckCircleOutline,
                                    containerColor = extended.secondarySurface,
                                    contentColor = extended.onSecondarySurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Personalized Recipes
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KitchenSectionHeader(
                    title = "Recommended for You",
                    subtitle = if (recommended.isNotEmpty()) "Based on pantry availability & preferences" else null,
                    actionLabel = "All Recipes",
                    onAction = onFindRecipes,
                )
                if (recipeState.isLoadingRecipes) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LoadingSkeletonBox(modifier = Modifier.width(220.dp).height(180.dp), cornerRadius = 18.dp)
                        LoadingSkeletonBox(modifier = Modifier.width(220.dp).height(180.dp), cornerRadius = 18.dp)
                    }
                } else if (recommended.isEmpty()) {
                    EmptyStateCard(
                        emoji = "🍲",
                        title = "Your Kitchen Cookbook Awaits",
                        subtitle = "Create a family recipe or ask AI Chef to draft one from a photo or voice note.",
                        action = {
                            PrimaryCoralButton(
                                text = "Explore Recipes",
                                icon = Icons.Rounded.RestaurantMenu,
                                onClick = onFindRecipes,
                            )
                        },
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(recommended, key = { it.recipe.id }) { rec ->
                            HomeRecipeRecommendationCard(
                                recommendation = rec,
                                isFavorited = rec.recipe.id in myFavorites,
                                onClick = { onRecipeClick(rec.recipe) },
                                onToggleFavorite = { onToggleFavorite(rec.recipe) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeQuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val extended = FamilyFeastThemeTokens.extended
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.testTag(tag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(extended.secondarySurface),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun HomeOverviewTile(
    label: String,
    value: String,
    icon: ImageVector,
    statusColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .testTag(tag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun HomeRecipeRecommendationCard(
    recommendation: SmartRecipeRecommendation,
    isFavorited: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val recipe = recommendation.recipe
    val extended = FamilyFeastThemeTokens.extended
    val totalIng = recipe.ingredients.count { it.name.isNotBlank() }
    val availCount = recommendation.matchedPantryIngredients.size

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .width(236.dp)
            .testTag("home_rec_card_${recipe.id}"),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(12.dp)),
            ) {
                RecipePhotoBox(
                    dataUri = recipe.coverImageData,
                    contentDescription = "${recipe.title} photograph",
                    category = recipe.mealCategory,
                    modifier = Modifier.fillMaxSize(),
                )
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)),
                ) {
                    Icon(
                        imageVector = if (isFavorited) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isFavorited) "Remove from saved recipes" else "Save recipe",
                        tint = if (isFavorited) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 14.dp),
            ) {
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${recipe.totalMinutes} min • ${recipe.difficulty}${recipe.dietaryLabels.firstOrNull()?.let { " • $it" } ?: ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (totalIng > 0) {
                    KitchenStatusBadge(
                        text = "$availCount/$totalIng ingredients ready",
                        icon = Icons.Rounded.CheckCircleOutline,
                        containerColor = if (availCount > 0) extended.successContainer else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (availCount > 0) extended.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
