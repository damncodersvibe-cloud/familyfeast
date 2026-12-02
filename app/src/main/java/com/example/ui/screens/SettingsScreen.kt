package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.components.ErrorBanner
import com.example.ui.components.NeonVioletButton
import com.example.ui.components.PrimaryCoralButton
import com.example.ui.components.RoleBadge
import com.example.ui.components.StatusToastBanner
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.viewmodel.WorkspaceUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: WorkspaceUiState,
    onSavePreferences: (displayName: String, unitSystem: String, themeMode: String) -> Unit,
    onOpenWorkspaceSwitcher: () -> Unit,
    onSignOutClick: () -> Unit,
    onClearMessages: () -> Unit,
    bottomPadding: PaddingValues,
    isGuestMode: Boolean = false,
    isSigningIn: Boolean = false,
    onSignInWithGoogleClick: (() -> Unit)? = null,
) {
    val profile = uiState.profile
    var displayName by remember { mutableStateOf(profile?.displayName.orEmpty()) }
    var unitSystem by remember { mutableStateOf(profile?.unitSystem ?: "metric") }
    var themeMode by remember { mutableStateOf(profile?.themeMode ?: "dark") }

    LaunchedEffect(profile?.displayName, profile?.unitSystem, profile?.themeMode) {
        if (profile != null) {
            if (displayName.isBlank()) displayName = profile.displayName
            unitSystem = profile.unitSystem
            themeMode = profile.themeMode
        }
    }

    val extended = FamilyFeastThemeTokens.extended

    LazyColumn(
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = bottomPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        item {
            Text(
                text = "Account & Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ErrorBanner(message = uiState.errorMessage, onDismiss = onClearMessages)
                StatusToastBanner(message = uiState.statusBanner, onDismiss = onClearMessages)
            }
        }

        // Signed-in Google Profile Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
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
                            .background(extended.aiAccent.copy(alpha = 0.22f)),
                    ) {
                        val avatar = profile?.avatarUrl.orEmpty()
                        if (avatar.isNotBlank()) {
                            AsyncImage(
                                model = avatar,
                                contentDescription = "Your profile photo",
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape),
                            )
                        } else {
                            Text(
                                text = (profile?.displayName?.take(1) ?: "C").uppercase(),
                                style = MaterialTheme.typography.headlineSmall,
                                color = extended.aiAccent,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile?.displayName?.ifBlank { "Family Chef" } ?: "Family Chef",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = profile?.email.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isGuestMode) Icons.Rounded.CloudOff else Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = if (isGuestMode) MaterialTheme.colorScheme.tertiary else extended.limeAccent,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isGuestMode) "Guest Mode • Local Only" else "Google Sign-In Verified",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isGuestMode) MaterialTheme.colorScheme.tertiary else extended.limeAccent,
                            )
                        }
                    }
                }
            }
        }

        if (isGuestMode && onSignInWithGoogleClick != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extended.aiAccent.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(18.dp),
                    ) {
                        Text(
                            text = "Sync Across Devices & Invite Family",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "You are exploring Family Feast locally in Guest Mode. Sign in with Google anytime to enable cloud sync and shared family kitchens.",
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

        // Editable Profile & Kitchen Preferences
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(18.dp),
                ) {
                    Text(
                        text = "Kitchen Preferences",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { if (it.length <= 80) displayName = it },
                        label = { Text("Display name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_display_name_input"),
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Measurement Units",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(
                                selected = unitSystem == "metric",
                                onClick = { unitSystem = "metric" },
                                label = { Text("Metric (g, ml)", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("unit_metric_chip"),
                            )
                            FilterChip(
                                selected = unitSystem == "imperial",
                                onClick = { unitSystem = "imperial" },
                                label = { Text("Imperial (oz, cups)", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("unit_imperial_chip"),
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Appearance Theme",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(
                                selected = themeMode == "dark",
                                onClick = { themeMode = "dark" },
                                leadingIcon = {
                                    Icon(Icons.Rounded.DarkMode, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("Dark", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("theme_dark_chip"),
                            )
                            FilterChip(
                                selected = themeMode == "light",
                                onClick = { themeMode = "light" },
                                leadingIcon = {
                                    Icon(Icons.Rounded.LightMode, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("Cream", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("theme_light_chip"),
                            )
                            FilterChip(
                                selected = themeMode == "system",
                                onClick = { themeMode = "system" },
                                leadingIcon = {
                                    Icon(Icons.Rounded.SettingsBrightness, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("Auto", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("theme_system_chip"),
                            )
                        }
                    }

                    PrimaryCoralButton(
                        text = "Save Preferences",
                        icon = Icons.Rounded.Check,
                        enabled = displayName.trim().isNotEmpty(),
                        isLoading = uiState.isMutating,
                        onClick = { onSavePreferences(displayName.trim(), unitSystem, themeMode) },
                        tag = "save_preferences_button",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Active Workspace Context
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(18.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Active Workspace",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (uiState.activeFamily != null) {
                            RoleBadge(role = uiState.currentUserRole)
                        }
                    }
                    Text(
                        text = uiState.activeFamily?.name ?: "No workspace selected",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = onOpenWorkspaceSwitcher,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("settings_switch_workspace_button"),
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Switch Family Workspace (${uiState.families.size})")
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
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("sign_out_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isGuestMode) "Exit Guest Mode" else "Sign Out",
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
