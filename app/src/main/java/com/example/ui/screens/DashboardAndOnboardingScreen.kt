package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ActivityLogEntry
import com.example.data.model.FamilyInvitation
import com.example.data.model.FamilyRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.NeonVioletButton
import com.example.ui.components.PastelPopCard
import com.example.ui.components.PrimaryCoralButton
import com.example.ui.components.RoleBadge
import com.example.ui.components.StatusToastBanner
import com.example.ui.components.WorkspaceSwitcherPill
import com.example.ui.theme.DeepInk
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.theme.InkTextLight
import com.example.ui.viewmodel.WorkspaceUiState
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun FamilyOnboardingScreen(
    uiState: WorkspaceUiState,
    onCreateFamilyClick: () -> Unit,
    onJoinByCodeClick: () -> Unit,
    onAcceptInvitation: (FamilyInvitation) -> Unit,
    onRejectInvitation: (FamilyInvitation) -> Unit,
    onClearMessages: () -> Unit,
    bottomPadding: PaddingValues,
) {
    val extended = FamilyFeastThemeTokens.extended
    val firstName = uiState.profile?.displayName
        ?.trim()
        ?.substringBefore(' ')
        ?.takeIf { it.isNotBlank() } ?: "Chef"

    LazyColumn(
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 16.dp,
            bottom = bottomPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ErrorBanner(message = uiState.errorMessage, onDismiss = onClearMessages)
                StatusToastBanner(message = uiState.statusBanner, onDismiss = onClearMessages)
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, extended.aiAccent.copy(alpha = 0.45f)),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_family_kitchen_hero),
                        contentDescription = "Welcome to your Family Feast kitchen",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp),
                    ) {
                        Text(
                            text = "Welcome, $firstName",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                        )
                        Text(
                            text = "Create your first family workspace or accept an invitation.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                    }
                }
            }
        }

        if (uiState.incomingInvitations.isNotEmpty()) {
            item {
                IncomingInvitationsPopCard(
                    invitations = uiState.incomingInvitations,
                    isMutating = uiState.isMutating,
                    onAccept = onAcceptInvitation,
                    onReject = onRejectInvitation,
                )
            }
        }

        item {
            PastelPopCard(
                containerColor = extended.lavenderCard,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Start a New Family Kitchen",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkTextLight,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "You'll start as the workspace Owner and can invite relatives as Editors or Viewers anytime.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkTextLight.copy(alpha = 0.78f),
                )
                Spacer(Modifier.height(16.dp))
                PrimaryCoralButton(
                    text = "Create Family Workspace",
                    icon = Icons.Rounded.Add,
                    onClick = onCreateFamilyClick,
                    isLoading = uiState.isMutating,
                    tag = "onboarding_create_family_button",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item {
            PastelPopCard(
                containerColor = extended.honeyCard,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Already Have an Invite Code?",
                    style = MaterialTheme.typography.titleLarge,
                    color = InkTextLight,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Enter a 72-hour single-use code shared by a family Owner to join their kitchen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkTextLight.copy(alpha = 0.78f),
                )
                Spacer(Modifier.height(14.dp))
                NeonVioletButton(
                    text = "Join with Invite Code",
                    icon = Icons.Rounded.Key,
                    onClick = onJoinByCodeClick,
                    tag = "onboarding_join_code_button",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
fun HomeDashboardScreen(
    uiState: WorkspaceUiState,
    onOpenWorkspaceSwitcher: () -> Unit,
    onCreateFamilyClick: () -> Unit,
    onEditFamilyClick: () -> Unit,
    onInviteMemberClick: () -> Unit,
    onJoinByCodeClick: () -> Unit,
    onOpenMembersTab: () -> Unit,
    onAcceptInvitation: (FamilyInvitation) -> Unit,
    onRejectInvitation: (FamilyInvitation) -> Unit,
    onClearMessages: () -> Unit,
    bottomPadding: PaddingValues,
) {
    val activeFamily = uiState.activeFamily
    val extended = FamilyFeastThemeTokens.extended
    val isOwner = uiState.currentUserRole == FamilyRole.OWNER
    val firstName = uiState.profile?.displayName
        ?.trim()
        ?.substringBefore(' ')
        ?.takeIf { it.isNotBlank() } ?: "Chef"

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
        // Top workspace switcher header row
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                WorkspaceSwitcherPill(
                    activeFamily = activeFamily,
                    role = uiState.currentUserRole,
                    workspaceCount = uiState.families.size,
                    onClick = onOpenWorkspaceSwitcher,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Surface(
                    onClick = onCreateFamilyClick,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dashboard_quick_add_family_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Create new family workspace",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Greeting header
        item {
            Column {
                Text(
                    text = "Hello, $firstName",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = activeFamily?.name ?: "Your Family Kitchen",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ErrorBanner(message = uiState.errorMessage, onDismiss = onClearMessages)
                StatusToastBanner(message = uiState.statusBanner, onDismiss = onClearMessages)
            }
        }

        if (uiState.incomingInvitations.isNotEmpty()) {
            item {
                IncomingInvitationsPopCard(
                    invitations = uiState.incomingInvitations,
                    isMutating = uiState.isMutating,
                    onAccept = onAcceptInvitation,
                    onReject = onRejectInvitation,
                )
            }
        }

        // Signature Soft Lavender Hero Card (matches reference visual hierarchy)
        if (activeFamily != null) {
            item {
                PastelPopCard(
                    containerColor = extended.lavenderCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("active_family_hero_card"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.72f)),
                            ) {
                                Text(text = activeFamily.avatarEmoji.ifBlank { "🍲" }, fontSize = 24.sp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "ACTIVE WORKSPACE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkTextLight.copy(alpha = 0.65f),
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${activeFamily.memberCount} ${if (activeFamily.memberCount == 1L) "family member" else "family members"}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkTextLight,
                                )
                            }
                        }
                        RoleBadge(role = uiState.currentUserRole)
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = activeFamily.description.ifBlank {
                            "Collaborative family kitchen scoped securely to this workspace."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkTextLight.copy(alpha = 0.82f),
                    )

                    Spacer(Modifier.height(16.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Surface(
                            onClick = onOpenMembersTab,
                            shape = RoundedCornerShape(999.dp),
                            color = DeepInk,
                            contentColor = Color.White,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("hero_manage_members_button"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Icon(Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Members", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        if (isOwner) {
                            Surface(
                                onClick = onEditFamilyClick,
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.82f),
                                contentColor = InkTextLight,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("hero_edit_family_button"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Edit", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }

            // Two-column Pastel Action Cards (Soft Lime + Warm Honey)
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    PastelPopCard(
                        containerColor = extended.limeCard,
                        onClick = if (isOwner) onInviteMemberClick else onJoinByCodeClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag(if (isOwner) "dashboard_invite_card" else "dashboard_join_code_card"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(DeepInk),
                        ) {
                            Icon(
                                imageVector = if (isOwner) Icons.Rounded.PersonAdd else Icons.Rounded.Key,
                                contentDescription = null,
                                tint = extended.limeAccent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = if (isOwner) "Invite Family" else "Join Kitchen",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkTextLight,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isOwner) {
                                "${uiState.activeFamilySentInvitations.count { it.status == "pending" }} pending invites"
                            } else {
                                "Enter an invite code"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = InkTextLight.copy(alpha = 0.72f),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    PastelPopCard(
                        containerColor = extended.honeyCard,
                        onClick = onOpenWorkspaceSwitcher,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_switch_workspace_card"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(DeepInk),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                tint = extended.honeyCard,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Switch Kitchen",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkTextLight,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${uiState.families.size} ${if (uiState.families.size == 1) "workspace" else "workspaces"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkTextLight.copy(alpha = 0.72f),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Server-enforced role capabilities card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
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
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(extended.aiAccent.copy(alpha = 0.2f)),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = extended.aiAccent,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Your ${uiState.currentUserRole.label} Permissions",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = when (uiState.currentUserRole) {
                                    FamilyRole.OWNER -> "Full workspace control: edit kitchen details, manage members, roles, invitations, and ownership."
                                    FamilyRole.EDITOR -> "Collaborate on family recipes, meal plans, and groceries. Ownership & role controls stay protected."
                                    FamilyRole.VIEWER -> "Read-only access to permitted family content. Ask a workspace Owner for Editor access."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Recent Workspace Activity Audit Log
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = extended.aiAccent,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Workspace Activity",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            if (uiState.isLoadingMembers && uiState.activityLogs.isEmpty()) {
                item {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                    ) {
                        CircularProgressIndicator(
                            color = extended.aiAccent,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            } else if (uiState.activityLogs.isEmpty()) {
                item {
                    EmptyStateCard(
                        emoji = "📒",
                        title = "No activity recorded yet",
                        subtitle = "Member joins, role updates, and workspace changes will appear here in real time.",
                    )
                }
            } else {
                items(uiState.activityLogs.take(8), key = { it.id }) { entry ->
                    ActivityLogRow(entry = entry)
                }
            }
        }
    }
}

@Composable
fun IncomingInvitationsPopCard(
    invitations: List<FamilyInvitation>,
    isMutating: Boolean,
    onAccept: (FamilyInvitation) -> Unit,
    onReject: (FamilyInvitation) -> Unit,
) {
    val extended = FamilyFeastThemeTokens.extended
    PastelPopCard(
        containerColor = extended.limeCard,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("incoming_invitations_card"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.MailOutline,
                contentDescription = null,
                tint = InkTextLight,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Pending Family Invitations (${invitations.size})",
                style = MaterialTheme.typography.titleMedium,
                color = InkTextLight,
            )
        }
        Spacer(Modifier.height(10.dp))
        invitations.forEachIndexed { idx, invite ->
            if (idx > 0) Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.78f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = invite.familyName,
                            style = MaterialTheme.typography.titleSmall,
                            color = InkTextLight,
                            modifier = Modifier.weight(1f),
                        )
                        RoleBadge(role = invite.parsedRole())
                    }
                    Text(
                        text = "Invited by ${invite.invitedByName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkTextLight.copy(alpha = 0.72f),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryCoralButton(
                            text = "Accept",
                            onClick = { onAccept(invite) },
                            enabled = !isMutating,
                            tag = "accept_invite_${invite.id}",
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = { onReject(invite) },
                            enabled = !isMutating,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = InkTextLight),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("reject_invite_${invite.id}"),
                        ) {
                            Text("Decline", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityLogRow(entry: ActivityLogEntry) {
    val timeLabel = entry.createdAt?.toDate()?.let { date ->
        SimpleDateFormat("MMM d • h:mm a", Locale.getDefault()).format(date)
    } ?: "Just now"

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Text(
                    text = when (entry.actionType) {
                        "family_created" -> "🏡"
                        "family_updated" -> "✨"
                        "invitation_created" -> "💌"
                        "member_joined" -> "🎉"
                        "member_role_updated" -> "🛡️"
                        "member_removed" -> "👋"
                        "ownership_transferred" -> "👑"
                        else -> "📌"
                    },
                    fontSize = 16.sp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${entry.actorName} • $timeLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
