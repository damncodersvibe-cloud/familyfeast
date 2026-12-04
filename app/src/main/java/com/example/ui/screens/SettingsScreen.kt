package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SoupKitchen
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.AppLanguageSettings
import com.example.data.model.ExtendedUserPreferences
import com.example.data.model.NotificationPreference
import com.example.ui.components.ErrorBanner
import com.example.ui.components.KitchenStatusBadge
import com.example.ui.components.NeonVioletButton
import com.example.ui.components.StatusToastBanner
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.theme.MotionTokens
import com.example.ui.viewmodel.WorkspaceUiState
import androidx.compose.ui.res.stringResource
import com.example.R

@Composable
internal fun SettingsScreen(
    uiState: WorkspaceUiState,
    onSavePreferences: (displayName: String, unitSystem: String, themeMode: String) -> Unit,
    onOpenWorkspaceSwitcher: () -> Unit,
    onSignOutClick: () -> Unit,
    onClearMessages: () -> Unit,
    bottomPadding: PaddingValues,
    isGuestMode: Boolean = false,
    isSigningIn: Boolean = false,
    onSignInWithGoogleClick: (() -> Unit)? = null,
    onSaveDietaryPreferences: ((List<String>, List<String>, ExtendedUserPreferences) -> Unit)? = null,
    onSaveExtendedPreferences: ((ExtendedUserPreferences) -> Unit)? = null,
    notificationPreference: NotificationPreference = NotificationPreference(),
    onSaveNotificationPreference: ((NotificationPreference) -> Unit)? = null,
    onOpenHouseholdMembers: (() -> Unit)? = null,
    onOpenSmartKitchenPantry: (() -> Unit)? = null,
    onOpenSmartKitchenShopping: (() -> Unit)? = null,
    authProviderLabel: String = if (isGuestMode) "Local Guest" else "Signed-in account",
    isEmailVerified: Boolean = true,
    isEmailPasswordAccount: Boolean = false,
    onBuildExportData: (() -> String)? = null,
    account: AccountManagement? = null,
) {
    val profile = uiState.profile
    val ext = uiState.extendedPreferences
    val reducedMotion = FamilyFeastThemeTokens.reducedMotion
    var activePage by rememberSaveable { mutableStateOf(AccountSettingsPage.MAIN) }

    AnimatedContent(
        targetState = activePage,
        transitionSpec = MotionTokens.screenContentTransform(reducedMotion),
        label = "accountSettingsPage",
    ) { page ->
        when (page) {
            AccountSettingsPage.MAIN -> AccountSettingsMainPage(
                uiState = uiState,
                isGuestMode = isGuestMode,
                isSigningIn = isSigningIn,
                isEmailVerified = isEmailVerified,
                isEmailPasswordAccount = isEmailPasswordAccount,
                onSignInWithGoogleClick = onSignInWithGoogleClick,
                onNavigate = { activePage = it },
                onSignOutClick = onSignOutClick,
                onClearMessages = onClearMessages,
                bottomPadding = bottomPadding,
            )

            AccountSettingsPage.PERSONAL -> PersonalInfoSettingsPage(
                uiState = uiState,
                onSave = { name, updatedExt ->
                    onSavePreferences(
                        name,
                        profile?.unitSystem ?: "metric",
                        profile?.themeMode ?: "system",
                    )
                    onSaveExtendedPreferences?.invoke(updatedExt)
                },
                onBack = { activePage = AccountSettingsPage.MAIN },
                onClearMessages = onClearMessages,
                bottomPadding = bottomPadding,
            )

            AccountSettingsPage.DIETARY -> DietaryPreferencesPage(
                uiState = uiState,
                onSave = { tags, allergens, updatedExt ->
                    if (onSaveDietaryPreferences != null) {
                        onSaveDietaryPreferences(tags, allergens, updatedExt)
                    } else {
                        onSaveExtendedPreferences?.invoke(updatedExt)
                    }
                },
                onBack = { activePage = AccountSettingsPage.MAIN },
                onClearMessages = onClearMessages,
                bottomPadding = bottomPadding,
            )

            AccountSettingsPage.COOKING -> CookingPreferencesPage(
                uiState = uiState,
                onSave = { unitSystem, updatedExt ->
                    onSavePreferences(
                        profile?.displayName?.ifBlank { "Family Chef" } ?: "Family Chef",
                        unitSystem,
                        profile?.themeMode ?: "system",
                    )
                    onSaveExtendedPreferences?.invoke(updatedExt)
                },
                onBack = { activePage = AccountSettingsPage.MAIN },
                onClearMessages = onClearMessages,
                bottomPadding = bottomPadding,
            )

            AccountSettingsPage.GOALS -> MealGoalsSettingsPage(
                uiState = uiState,
                onSave = { updatedExt -> onSaveExtendedPreferences?.invoke(updatedExt) },
                onBack = { activePage = AccountSettingsPage.MAIN },
                onClearMessages = onClearMessages,
                bottomPadding = bottomPadding,
            )

            AccountSettingsPage.NOTIFICATIONS -> NotificationSettingsPage(
                uiState = uiState,
                notificationPreference = notificationPreference,
                onSaveNotificationPreference = { pref -> onSaveNotificationPreference?.invoke(pref) },
                onSaveExtendedPreferences = { updatedExt -> onSaveExtendedPreferences?.invoke(updatedExt) },
                onBack = { activePage = AccountSettingsPage.MAIN },
                onClearMessages = onClearMessages,
                bottomPadding = bottomPadding,
            )

            AccountSettingsPage.APPEARANCE -> AppearanceAccessibilityPage(
                uiState = uiState,
                onSaveAppearance = { themeMode, updatedExt ->
                    onSavePreferences(
                        profile?.displayName?.ifBlank { "Family Chef" } ?: "Family Chef",
                        profile?.unitSystem ?: "metric",
                        themeMode,
                    )
                    onSaveExtendedPreferences?.invoke(updatedExt)
                },
                onBack = { activePage = AccountSettingsPage.MAIN },
                onClearMessages = onClearMessages,
                bottomPadding = bottomPadding,
            )

            AccountSettingsPage.HOUSEHOLD -> HouseholdSettingsPage(
                uiState = uiState,
                isGuestMode = isGuestMode,
                onOpenWorkspaceSwitcher = onOpenWorkspaceSwitcher,
                onOpenMembers = { onOpenHouseholdMembers?.invoke() },
                onOpenPantry = { onOpenSmartKitchenPantry?.invoke() },
                onOpenShopping = { onOpenSmartKitchenShopping?.invoke() },
                onBack = { activePage = AccountSettingsPage.MAIN },
                onClearMessages = onClearMessages,
                bottomPadding = bottomPadding,
            )

            AccountSettingsPage.SECURITY -> SecurityPrivacySettingsPage(
                account = account,
                uiState = uiState,
                isGuestMode = isGuestMode,
                authProviderLabel = authProviderLabel,
                isEmailVerified = isEmailVerified,
                isEmailPasswordAccount = isEmailPasswordAccount,
                onBuildExportData = onBuildExportData ?: {
                    "Family Feast Export\nUser: ${profile?.displayName.orEmpty()} (${profile?.email.orEmpty()})\nKitchen: ${uiState.activeFamily?.name.orEmpty()}\nTheme: ${profile?.themeMode ?: "system"}\nDietary Style: ${ext.dietaryStyle}"
                },
                onSignOutClick = onSignOutClick,
                onBack = { activePage = AccountSettingsPage.MAIN },
                onClearMessages = onClearMessages,
                bottomPadding = bottomPadding,
            )

            AccountSettingsPage.HELP -> HelpSupportSettingsPage(
                uiState = uiState,
                onBack = { activePage = AccountSettingsPage.MAIN },
                onClearMessages = onClearMessages,
                bottomPadding = bottomPadding,
            )
        }
    }
}

@Composable
private fun AccountSettingsMainPage(
    uiState: WorkspaceUiState,
    isGuestMode: Boolean,
    isSigningIn: Boolean,
    isEmailVerified: Boolean,
    isEmailPasswordAccount: Boolean,
    onSignInWithGoogleClick: (() -> Unit)?,
    onNavigate: (AccountSettingsPage) -> Unit,
    onSignOutClick: () -> Unit,
    onClearMessages: () -> Unit,
    bottomPadding: PaddingValues,
) {
    val extended = FamilyFeastThemeTokens.extended
    val profile = uiState.profile
    val ext = uiState.extendedPreferences
    val displayName = profile?.displayName?.ifBlank { "Family Chef" } ?: "Family Chef"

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
            .testTag("account_settings_screen"),
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_account_heading),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        if (!uiState.errorMessage.isNullOrBlank() || !uiState.statusBanner.isNullOrBlank()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ErrorBanner(message = uiState.errorMessage, onDismiss = onClearMessages)
                    StatusToastBanner(message = uiState.statusBanner, onDismiss = onClearMessages)
                }
            }
        }

        // A. Profile Header
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(extended.secondarySurface),
                    ) {
                        val avatar = profile?.avatarUrl.orEmpty()
                        if (avatar.isNotBlank()) {
                            AsyncImage(
                                model = avatar,
                                contentDescription = "Your profile photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(56.dp).clip(CircleShape),
                            )
                        } else {
                            Text(
                                text = displayName.take(1).uppercase(),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = profile?.email.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(6.dp))
                        val verifiedState = !isGuestMode && (isEmailVerified || !isEmailPasswordAccount)
                        KitchenStatusBadge(
                            text = when {
                                isGuestMode -> "Local Guest Session"
                                verifiedState -> stringResource(R.string.settings_verified)
                                else -> stringResource(R.string.settings_unverified)
                            },
                            icon = if (verifiedState) Icons.Rounded.VerifiedUser else Icons.Rounded.WarningAmber,
                            containerColor = when {
                                isGuestMode -> MaterialTheme.colorScheme.surfaceVariant
                                verifiedState -> extended.successContainer
                                else -> extended.warningContainer
                            },
                            contentColor = when {
                                isGuestMode -> MaterialTheme.colorScheme.onSurfaceVariant
                                verifiedState -> extended.onSuccessContainer
                                else -> extended.onWarningContainer
                            },
                        )
                    }
                    TextButton(
                        onClick = { onNavigate(AccountSettingsPage.PERSONAL) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_edit_profile_button"),
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit")
                    }
                }
            }
        }

        if (isGuestMode && onSignInWithGoogleClick != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = extended.secondarySurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Text(
                            text = "Sync Across Devices & Invite Family",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "You are using Family Feast locally in Guest Mode. Sign in anytime to sync kitchens across devices.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        NeonVioletButton(
                            text = "Sign In with Google",
                            icon = Icons.AutoMirrored.Rounded.Login,
                            isLoading = isSigningIn,
                            enabled = !isSigningIn,
                            onClick = onSignInWithGoogleClick,
                            tag = "guest_upgrade_google_button",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // B-E. Personal, Food, Cooking & Meal Goals
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "PROFILE & CULINARY PREFERENCES",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        SettingsMenuRow(
                            icon = Icons.Rounded.PersonOutline,
                            title = stringResource(R.string.settings_personal),
                            subtitle = stringResource(R.string.settings_personal_summary),
                            valueText = stringResource(AppLanguageSettings.selected(LocalContext.current).label),
                            onClick = { onNavigate(AccountSettingsPage.PERSONAL) },
                            tag = "settings_row_personal",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        SettingsMenuRow(
                            icon = Icons.Rounded.Restaurant,
                            title = "Food & Dietary Preferences",
                            subtitle = "Diet style, allergies, cuisines & spice level",
                            valueText = ext.dietaryStyle.takeIf { it != "None" },
                            onClick = { onNavigate(AccountSettingsPage.DIETARY) },
                            tag = "settings_row_dietary",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        SettingsMenuRow(
                            icon = Icons.Rounded.SoupKitchen,
                            title = "Cooking Preferences",
                            subtitle = "Skill, duration, servings, units & equipment",
                            valueText = if (profile?.unitSystem == "imperial") "Imperial" else "Metric",
                            onClick = { onNavigate(AccountSettingsPage.COOKING) },
                            tag = "settings_row_cooking",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        SettingsMenuRow(
                            icon = Icons.Rounded.Flag,
                            title = "Nutrition & Meal Goals",
                            subtitle = "Optional cooking & waste-reduction goals",
                            valueText = ext.mealGoals.size.takeIf { it > 0 }?.let { "$it active" },
                            onClick = { onNavigate(AccountSettingsPage.GOALS) },
                            tag = "settings_row_goals",
                        )
                    }
                }
            }
        }

        // F-H. Notifications, Appearance & Household
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "APP & HOUSEHOLD",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        SettingsMenuRow(
                            icon = Icons.Rounded.Notifications,
                            title = "Notifications & Reminders",
                            subtitle = "Expiry, low-stock, planner & cooking alerts",
                            onClick = { onNavigate(AccountSettingsPage.NOTIFICATIONS) },
                            tag = "settings_row_notifications",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        SettingsMenuRow(
                            icon = Icons.Rounded.Palette,
                            title = stringResource(R.string.settings_appearance),
                            subtitle = stringResource(R.string.settings_appearance_summary),
                            valueText = (profile?.themeMode ?: "system").replaceFirstChar { it.uppercase() },
                            onClick = { onNavigate(AccountSettingsPage.APPEARANCE) },
                            tag = "settings_row_appearance",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        SettingsMenuRow(
                            icon = Icons.Rounded.Groups,
                            title = "Kitchen & Household",
                            subtitle = uiState.activeFamily?.name ?: "Workspaces, members & pantry",
                            valueText = "${uiState.families.size} kitchen(s)",
                            onClick = { onNavigate(AccountSettingsPage.HOUSEHOLD) },
                            tag = "settings_row_household",
                        )
                    }
                }
            }
        }

        // I-J. Security & Support
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "SECURITY & SUPPORT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        SettingsMenuRow(
                            icon = Icons.Rounded.Security,
                            title = stringResource(R.string.settings_manage_account),
                            subtitle = stringResource(R.string.settings_security_summary),
                            onClick = { onNavigate(AccountSettingsPage.SECURITY) },
                            tag = "settings_row_security",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        SettingsMenuRow(
                            icon = Icons.AutoMirrored.Rounded.HelpOutline,
                            title = "Help & Support",
                            subtitle = "FAQ, feedback, privacy policy & app version",
                            onClick = { onNavigate(AccountSettingsPage.HELP) },
                            tag = "settings_row_help",
                        )
                    }
                }
            }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = onSignOutClick,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("sign_out_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isGuestMode) stringResource(R.string.settings_exit_guest) else stringResource(R.string.settings_logout),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
