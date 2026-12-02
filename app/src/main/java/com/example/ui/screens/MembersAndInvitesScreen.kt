package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.FamilyInvitation
import com.example.data.model.FamilyMember
import com.example.data.model.FamilyRole
import com.example.data.model.InvitationStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PrimaryCoralButton
import com.example.ui.components.RoleBadge
import com.example.ui.components.StatusToastBanner
import com.example.ui.components.WorkspaceSwitcherPill
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.viewmodel.WorkspaceUiState
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun MembersAndInvitesScreen(
    uiState: WorkspaceUiState,
    onOpenWorkspaceSwitcher: () -> Unit,
    onEditFamilyClick: () -> Unit,
    onInviteMemberClick: () -> Unit,
    onJoinByCodeClick: () -> Unit,
    onChangeRole: (FamilyMember, FamilyRole) -> Unit,
    onRequestRemoveMember: (FamilyMember) -> Unit,
    onRequestTransferOwnership: () -> Unit,
    onRequestLeaveWorkspace: () -> Unit,
    onRequestDeleteWorkspace: () -> Unit,
    onRevokeInvitation: (FamilyInvitation) -> Unit,
    onAcceptInvitation: (FamilyInvitation) -> Unit,
    onRejectInvitation: (FamilyInvitation) -> Unit,
    onClearMessages: () -> Unit,
    bottomPadding: PaddingValues,
) {
    val activeFamily = uiState.activeFamily
    val isOwner = uiState.currentUserRole == FamilyRole.OWNER
    val otherMembers = uiState.activeMembers.filter { it.userId != uiState.userId }
    val sentInvites = uiState.activeFamilySentInvitations
    val extended = FamilyFeastThemeTokens.extended

    LazyColumn(
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = bottomPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        item {
            WorkspaceSwitcherPill(
                activeFamily = activeFamily,
                role = uiState.currentUserRole,
                workspaceCount = uiState.families.size,
                onClick = onOpenWorkspaceSwitcher,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Family Members",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (activeFamily != null) {
                            "${activeFamily.memberCount} in ${activeFamily.name}"
                        } else "No active workspace",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                RoleBadge(role = uiState.currentUserRole)
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ErrorBanner(message = uiState.errorMessage, onDismiss = onClearMessages)
                StatusToastBanner(message = uiState.statusBanner, onDismiss = onClearMessages)
            }
        }

        // Action row
        if (activeFamily != null) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isOwner) {
                        PrimaryCoralButton(
                            text = "Invite Member",
                            icon = Icons.Rounded.PersonAdd,
                            onClick = onInviteMemberClick,
                            tag = "members_invite_button",
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = onEditFamilyClick,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("members_edit_family_button"),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit", maxLines = 1, softWrap = false)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onJoinByCodeClick,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("members_join_code_button"),
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Join via Invite Code", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Member cards
        if (uiState.isLoadingMembers && uiState.activeMembers.isEmpty()) {
            item {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                ) {
                    CircularProgressIndicator(color = extended.aiAccent)
                }
            }
        } else if (uiState.activeMembers.isEmpty()) {
            item {
                EmptyStateCard(
                    emoji = "👨‍👩‍👧‍👦",
                    title = "No members loaded yet",
                    subtitle = "Create or switch to a family workspace to manage members.",
                )
            }
        } else {
            items(uiState.activeMembers, key = { it.userId }) { member ->
                MemberCard(
                    member = member,
                    isSelf = member.userId == uiState.userId,
                    canManage = isOwner && member.userId != uiState.userId,
                    isMutating = uiState.isMutating,
                    onChangeRole = { newRole -> onChangeRole(member, newRole) },
                    onRemove = { onRequestRemoveMember(member) },
                )
            }
        }

        // Owner Sent Invitations
        if (isOwner && activeFamily != null) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Workspace Invitations (${sentInvites.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            if (sentInvites.isEmpty()) {
                item {
                    EmptyStateCard(
                        emoji = "✉️",
                        title = "No invitations sent yet",
                        subtitle = "Generate a 72-hour single-use invite code or email invite to add relatives.",
                    )
                }
            } else {
                items(sentInvites, key = { it.id }) { invite ->
                    SentInvitationCard(
                        invitation = invite,
                        isMutating = uiState.isMutating,
                        onRevoke = { onRevokeInvitation(invite) },
                    )
                }
            }
        }

        // Incoming Invitations for current user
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

        // Join via code shortcut for owners too
        if (isOwner) {
            item {
                OutlinedButton(
                    onClick = onJoinByCodeClick,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("owner_join_another_code_button"),
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Join Family with Invite Code", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Workspace Ownership & Leave/Delete Controls
        if (activeFamily != null) {
            item {
                Spacer(Modifier.height(4.dp))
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
                        Text(
                            text = "Workspace Governance",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (isOwner) {
                            if (otherMembers.isNotEmpty()) {
                                Text(
                                    text = "As Owner, transfer ownership to another member before leaving this workspace.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedButton(
                                    onClick = onRequestTransferOwnership,
                                    enabled = !uiState.isMutating,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("transfer_ownership_button"),
                                ) {
                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Transfer Ownership", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                            } else {
                                Text(
                                    text = "You are the sole member of this workspace. You can delete it permanently if you no longer need it.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedButton(
                                    onClick = onRequestDeleteWorkspace,
                                    enabled = !uiState.isMutating,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("delete_workspace_button"),
                                ) {
                                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Delete Workspace", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        } else {
                            Text(
                                text = "Leaving removes your access to ${activeFamily.name} immediately. You will need a new invite to rejoin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = onRequestLeaveWorkspace,
                                enabled = !uiState.isMutating,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("leave_workspace_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Leave ${activeFamily.name}", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberCard(
    member: FamilyMember,
    isSelf: Boolean,
    canManage: Boolean,
    isMutating: Boolean,
    onChangeRole: (FamilyRole) -> Unit,
    onRemove: () -> Unit,
) {
    val role = member.parsedRole()
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("member_card_${member.userId}"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(FamilyFeastThemeTokens.extended.aiAccent.copy(alpha = 0.2f)),
                ) {
                    if (member.avatarUrl.isNotBlank()) {
                        AsyncImage(
                            model = member.avatarUrl,
                            contentDescription = "${member.displayName} avatar",
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape),
                        )
                    } else {
                        Text(
                            text = member.displayName.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = FamilyFeastThemeTokens.extended.aiAccent,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isSelf) "${member.displayName} (You)" else member.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (member.email.isNotBlank()) {
                        Text(
                            text = member.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                RoleBadge(role = role)
            }

            if (canManage) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = role == FamilyRole.EDITOR,
                            enabled = !isMutating && role != FamilyRole.EDITOR,
                            onClick = { onChangeRole(FamilyRole.EDITOR) },
                            label = { Text("Editor") },
                            modifier = Modifier.testTag("set_role_editor_${member.userId}"),
                        )
                        FilterChip(
                            selected = role == FamilyRole.VIEWER,
                            enabled = !isMutating && role != FamilyRole.VIEWER,
                            onClick = { onChangeRole(FamilyRole.VIEWER) },
                            label = { Text("Viewer") },
                            modifier = Modifier.testTag("set_role_viewer_${member.userId}"),
                        )
                    }
                    IconButton(
                        onClick = onRemove,
                        enabled = !isMutating,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("remove_member_${member.userId}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonRemove,
                            contentDescription = "Remove ${member.displayName}",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SentInvitationCard(
    invitation: FamilyInvitation,
    isMutating: Boolean,
    onRevoke: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val status = invitation.parsedStatus()
    val isPending = status == InvitationStatus.PENDING && !invitation.expiredNow()
    val expiryLabel = invitation.expiresAt?.toDate()?.let {
        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(it)
    } ?: "72h"

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sent_invite_${invitation.id}"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = invitation.inviteCode,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (invitation.inviteeEmail.isNotBlank()) {
                            invitation.inviteeEmail
                        } else {
                            "Single-use secret code"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                RoleBadge(role = invitation.parsedRole())
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (isPending) "Pending • Expires $expiryLabel"
                    else if (status == InvitationStatus.PENDING && invitation.expiredNow()) "Expired"
                    else status.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isPending) FamilyFeastThemeTokens.extended.limeAccent
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (isPending) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { clipboard.setText(AnnotatedString(invitation.inviteCode)) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy invite code",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                val text = "Join ${invitation.familyName} on Family Feast (${invitation.parsedRole().label}) with code: ${invitation.inviteCode}"
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Invite Code"))
                            },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share invite code",
                                tint = FamilyFeastThemeTokens.extended.aiAccent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = onRevoke,
                            enabled = !isMutating,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("revoke_invite_${invitation.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = "Revoke invitation",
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
