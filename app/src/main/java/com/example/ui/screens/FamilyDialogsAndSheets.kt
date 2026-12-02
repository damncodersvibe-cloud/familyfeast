package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.sp
import com.example.core.InviteTokenUtils
import com.example.data.model.FamilyInvitation
import com.example.data.model.FamilyMember
import com.example.data.model.FamilyRole
import com.example.data.model.FamilyWorkspace
import com.example.data.model.WorkspacePresets
import com.example.ui.components.AccentColorPicker
import com.example.ui.components.EmojiAvatarPicker
import com.example.ui.components.NeonVioletButton
import com.example.ui.components.PrimaryCoralButton
import com.example.ui.components.RoleBadge
import com.example.ui.components.parseAccentHex
import com.example.ui.theme.FamilyFeastThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceSwitcherBottomSheet(
    families: List<FamilyWorkspace>,
    activeFamilyId: String?,
    currentUserId: String,
    onSelectFamily: (String) -> Unit,
    onCreateFamilyClick: () -> Unit,
    onJoinByCodeClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = FamilyFeastThemeTokens.extended
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Text(
                text = "Your Family Kitchens",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Switch workspaces instantly without signing out.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(families, key = { it.id }) { family ->
                    val isSelected = family.id == activeFamilyId
                    val accent = parseAccentHex(family.accentColor, extended.aiAccent)
                    val inferredRole = if (family.ownerId == currentUserId) FamilyRole.OWNER else null
                    Surface(
                        onClick = {
                            onSelectFamily(family.id)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(20.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            MaterialTheme.colorScheme.background.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) accent else MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("switcher_item_${family.id}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.22f))
                                    .border(1.5.dp, accent, CircleShape),
                            ) {
                                Text(text = family.avatarEmoji.ifBlank { "🍲" }, fontSize = 22.sp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = family.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${family.memberCount} ${if (family.memberCount == 1L) "member" else "members"}" +
                                        if (inferredRole == FamilyRole.OWNER) " • Owner" else " • Member",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Active workspace",
                                    tint = extended.limeAccent,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                PrimaryCoralButton(
                    text = "New Family",
                    onClick = {
                        onDismiss()
                        onCreateFamilyClick()
                    },
                    icon = Icons.Rounded.Add,
                    tag = "switcher_create_family_button",
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onJoinByCodeClick()
                    },
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("switcher_join_code_button"),
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Join Code", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun FamilyFormDialog(
    title: String,
    confirmLabel: String,
    initialName: String = "",
    initialDescription: String = "",
    initialEmoji: String = WorkspacePresets.emojis.first(),
    initialAccent: String = WorkspacePresets.accentHexes.first(),
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (name: String, description: String, emoji: String, accentHex: String) -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var description by remember(initialDescription) { mutableStateOf(initialDescription) }
    var emoji by remember(initialEmoji) { mutableStateOf(initialEmoji) }
    var accentHex by remember(initialAccent) { mutableStateOf(initialAccent) }

    val nameValid = InviteTokenUtils.isValidFamilyName(name)
    val descValid = InviteTokenUtils.isValidFamilyDescription(description)

    AlertDialog(
        onDismissRequest = { if (!isMutating) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(text = title, style = MaterialTheme.typography.headlineSmall)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    label = { Text("Family name *") },
                    placeholder = { Text("e.g., Sunday Pasta Crew") },
                    singleLine = true,
                    isError = name.isNotBlank() && !nameValid,
                    supportingText = {
                        Text(
                            if (name.isNotBlank() && !nameValid) "2–60 characters required"
                            else "${name.trim().length}/60"
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("family_name_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 240) description = it },
                    label = { Text("Kitchen tagline (optional)") },
                    placeholder = { Text("Heirloom recipes, weekend bakes & weeknight dinners") },
                    minLines = 2,
                    maxLines = 3,
                    isError = !descValid,
                    supportingText = { Text("${description.trim().length}/240") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("family_description_input"),
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Kitchen Emblem",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    EmojiAvatarPicker(selectedEmoji = emoji, onSelect = { emoji = it })
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Accent Glow",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    AccentColorPicker(selectedHex = accentHex, onSelect = { accentHex = it })
                }
            }
        },
        confirmButton = {
            PrimaryCoralButton(
                text = confirmLabel,
                onClick = { onSubmit(name, description, emoji, accentHex) },
                enabled = nameValid && descValid,
                isLoading = isMutating,
                tag = "family_form_submit_button",
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isMutating,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun InviteMemberDialog(
    familyName: String,
    isMutating: Boolean,
    createdInvite: FamilyInvitation?,
    onCreateInvite: (email: String, role: FamilyRole) -> Unit,
    onDismiss: () -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(FamilyRole.EDITOR) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var copiedNotice by remember(createdInvite?.id) { mutableStateOf(false) }

    val emailValid = InviteTokenUtils.isValidEmailOrBlank(email)

    AlertDialog(
        onDismissRequest = { if (!isMutating) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (createdInvite == null) "Invite to $familyName" else "Invitation Ready",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            if (createdInvite == null) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = "Enter a family member's Google email to deliver it straight to their app, or leave blank for a single-use secret code (valid 72h).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Member's Google email (optional)") },
                        placeholder = { Text("name@example.com") },
                        singleLine = true,
                        isError = !emailValid,
                        supportingText = {
                            Text(
                                if (!emailValid) "Enter a valid email or leave blank"
                                else if (email.isBlank()) "Mode: Shareable single-use secret code"
                                else "Mode: Verified email invite + backup code"
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("invite_email_input"),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Assign Role",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = selectedRole == FamilyRole.EDITOR,
                                onClick = { selectedRole = FamilyRole.EDITOR },
                                label = { Text("Editor") },
                                modifier = Modifier.testTag("invite_role_editor"),
                            )
                            FilterChip(
                                selected = selectedRole == FamilyRole.VIEWER,
                                onClick = { selectedRole = FamilyRole.VIEWER },
                                label = { Text("Viewer") },
                                modifier = Modifier.testTag("invite_role_viewer"),
                            )
                        }
                        Text(
                            text = if (selectedRole == FamilyRole.EDITOR) {
                                "Editors can create and update family recipes, meal plans, and groceries."
                            } else {
                                "Viewers have read-only access to permitted family content."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Share this single-use code with your invited ${createdInvite.parsedRole().label}. It expires automatically after 72 hours.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, FamilyFeastThemeTokens.extended.aiAccent),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(16.dp),
                        ) {
                            Text(
                                text = createdInvite.inviteCode,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("created_invite_code_text"),
                            )
                            if (createdInvite.inviteeEmail.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Locked to ${createdInvite.inviteeEmail}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(createdInvite.inviteCode))
                                copiedNotice = true
                            },
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("copy_invite_code_button"),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (copiedNotice) "Copied" else "Copy", maxLines = 1, softWrap = false)
                        }
                        NeonVioletButton(
                            text = "Share",
                            icon = Icons.Rounded.Share,
                            onClick = {
                                val shareText = "Join our Family Feast kitchen \"${createdInvite.familyName}\" as ${createdInvite.parsedRole().label}!\n\nInvite code: ${createdInvite.inviteCode}\n(Valid for 72 hours, single-use)"
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Family Feast Invitation")
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Family Invite"))
                            },
                            tag = "share_invite_code_button",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (createdInvite == null) {
                PrimaryCoralButton(
                    text = "Generate Invite",
                    onClick = { onCreateInvite(email, selectedRole) },
                    enabled = emailValid,
                    isLoading = isMutating,
                    tag = "create_invite_submit_button",
                )
            } else {
                PrimaryCoralButton(
                    text = "Done",
                    onClick = onDismiss,
                    tag = "invite_done_button",
                )
            }
        },
        dismissButton = {
            if (createdInvite == null) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isMutating,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text("Cancel")
                }
            }
        },
    )
}

@Composable
fun JoinByCodeDialog(
    lookedUpInvitation: FamilyInvitation?,
    isMutating: Boolean,
    onLookupCode: (String) -> Unit,
    onAccept: (FamilyInvitation) -> Unit,
    onReject: (FamilyInvitation) -> Unit,
    onDismiss: () -> Unit,
) {
    var code by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isMutating) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(text = "Join a Family Kitchen", style = MaterialTheme.typography.headlineSmall)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (lookedUpInvitation == null) {
                    Text(
                        text = "Enter the single-use invite code shared by a family Owner (for example FF-9K4P-X7M2-Q8R5).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.uppercase() },
                        label = { Text("Invite code") },
                        placeholder = { Text("FF-XXXX-XXXX-XXXX") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("join_code_input"),
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, FamilyFeastThemeTokens.extended.aiAccent),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(16.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = lookedUpInvitation.familyName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                RoleBadge(role = lookedUpInvitation.parsedRole())
                            }
                            Text(
                                text = "Invited by ${lookedUpInvitation.invitedByName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "Your role is locked by the server to ${lookedUpInvitation.parsedRole().label}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (lookedUpInvitation == null) {
                PrimaryCoralButton(
                    text = "Find Invite",
                    onClick = { onLookupCode(code) },
                    enabled = code.trim().length >= 6,
                    isLoading = isMutating,
                    tag = "lookup_invite_button",
                )
            } else {
                PrimaryCoralButton(
                    text = "Accept & Join",
                    onClick = { onAccept(lookedUpInvitation) },
                    isLoading = isMutating,
                    tag = "accept_code_invite_button",
                )
            }
        },
        dismissButton = {
            if (lookedUpInvitation != null) {
                TextButton(
                    onClick = { onReject(lookedUpInvitation) },
                    enabled = !isMutating,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("decline_code_invite_button"),
                ) {
                    Text("Decline", color = MaterialTheme.colorScheme.error)
                }
            } else {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isMutating,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text("Cancel")
                }
            }
        },
    )
}

@Composable
fun TransferOwnershipDialog(
    candidates: List<FamilyMember>,
    isMutating: Boolean,
    onConfirmTransfer: (FamilyMember) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedUid by remember(candidates) { mutableStateOf(candidates.firstOrNull()?.userId) }

    AlertDialog(
        onDismissRequest = { if (!isMutating) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Transfer Ownership", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose a member to become the new workspace Owner. Your role will become Editor immediately.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                candidates.forEach { member ->
                    val selected = member.userId == selectedUid
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.background,
                        border = BorderStroke(
                            if (selected) 2.dp else 1.dp,
                            if (selected) FamilyFeastThemeTokens.extended.aiAccent else MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedUid = member.userId },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                tint = FamilyFeastThemeTokens.extended.aiAccent,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = member.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = member.email.ifBlank { member.parsedRole().label },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            RoleBadge(role = member.parsedRole())
                        }
                    }
                }
            }
        },
        confirmButton = {
            val target = candidates.firstOrNull { it.userId == selectedUid }
            PrimaryCoralButton(
                text = "Transfer Now",
                onClick = { if (target != null) onConfirmTransfer(target) },
                enabled = target != null,
                isLoading = isMutating,
                tag = "confirm_transfer_ownership_button",
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isMutating,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun ConfirmActionDialog(
    title: String,
    body: String,
    confirmLabel: String,
    isDestructive: Boolean = true,
    isMutating: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!isMutating) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(text = title, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = !isMutating,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("confirm_dialog_action_button"),
            ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isMutating,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Text("Cancel")
            }
        },
    )
}
