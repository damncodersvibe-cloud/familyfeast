package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.ErrorBanner
import com.example.ui.components.StatusToastBanner

internal data class AccountManagement(
    val email: String,
    val emailVerified: Boolean,
    val usesPassword: Boolean,
    val busy: Boolean,
    val error: String?,
    val notice: String?,
    val clearMessages: () -> Unit,
    val changeEmail: (String) -> Unit,
    val sendPasswordReset: () -> Unit,
    val deleteAccount: () -> Unit,
)

@Composable
internal fun ManageAccountSection(
    account: AccountManagement,
    workspaceCount: Int,
    workspacesLoading: Boolean,
    onSignOutClick: () -> Unit,
) {
    var changingEmail by rememberSaveable { mutableStateOf(false) }
    var confirmingPassword by rememberSaveable { mutableStateOf(false) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }

    SettingsSectionCard(stringResource(R.string.settings_manage_account)) {
        Text(
            text = if (account.email.isBlank()) stringResource(R.string.account_no_email)
            else stringResource(R.string.account_email_value, account.email),
            style = MaterialTheme.typography.bodyMedium,
        )
        ErrorBanner(message = account.error, onDismiss = account.clearMessages)
        StatusToastBanner(message = account.notice, onDismiss = account.clearMessages)
        if (account.usesPassword) {
            OutlinedButton(
                onClick = { changingEmail = true },
                enabled = !account.busy && account.email.isNotBlank(),
                modifier = Modifier.fillMaxWidth().testTag("account_change_email"),
            ) { Text(stringResource(R.string.account_change_email)) }
            if (changingEmail) {
                ChangeAccountEmailForm(
                    email = account.email,
                    onCancel = { changingEmail = false },
                    onSubmit = { address ->
                        changingEmail = false
                        account.changeEmail(address)
                    },
                )
            }
            OutlinedButton(
                onClick = { confirmingPassword = true },
                enabled = !account.busy && account.email.isNotBlank(),
                modifier = Modifier.fillMaxWidth().testTag("account_change_password"),
            ) { Text(stringResource(R.string.account_change_password)) }
        } else {
            Text(
                stringResource(R.string.account_provider_security),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AccountSignOutButton(onClick = onSignOutClick, enabled = !account.busy)
        OutlinedButton(
            onClick = { confirmingDelete = true },
            enabled = !account.busy && !workspacesLoading && workspaceCount == 0,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth().testTag("account_delete"),
        ) { Text(stringResource(R.string.account_delete)) }
        if (workspaceCount > 0) {
            Text(
                stringResource(R.string.account_delete_workspace_explanation),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (confirmingPassword) {
        AlertDialog(
            onDismissRequest = { confirmingPassword = false },
            title = { Text(stringResource(R.string.account_change_password)) },
            text = { Text(stringResource(R.string.account_send_reset_help, account.email)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingPassword = false
                    account.sendPasswordReset()
                }) { Text(stringResource(R.string.account_send_reset)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingPassword = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.account_delete)) },
            text = { Text(stringResource(R.string.account_delete_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingDelete = false
                        account.deleteAccount()
                    },
                    enabled = !account.busy && !workspacesLoading && workspaceCount == 0,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("account_confirm_delete"),
                ) { Text(stringResource(R.string.account_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun ChangeAccountEmailForm(
    email: String,
    onCancel: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var newEmail by rememberSaveable { mutableStateOf("") }
    var checked by rememberSaveable { mutableStateOf(false) }
    val address = newEmail.trim()
    val valid = address.length <= 254 && android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches() &&
        !address.equals(email, ignoreCase = true)

    Text(stringResource(R.string.account_change_email_help), style = MaterialTheme.typography.bodySmall)
    OutlinedTextField(
        value = newEmail,
        onValueChange = { if (it.length <= 254) newEmail = it },
        label = { Text(stringResource(R.string.account_new_email)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        isError = checked && !valid,
        supportingText = if (checked && !valid) {
            { Text(stringResource(R.string.account_new_email_invalid)) }
        } else null,
        modifier = Modifier.fillMaxWidth().testTag("account_new_email"),
    )
    OutlinedButton(
        onClick = {
            checked = true
            if (valid) onSubmit(address)
        },
        modifier = Modifier.fillMaxWidth().testTag("account_submit_email"),
    ) { Text(stringResource(R.string.account_send_verification)) }
    TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
}

@Composable
internal fun AccountSignOutButton(onClick: () -> Unit, enabled: Boolean, guest: Boolean = false) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.fillMaxWidth().testTag("sign_out_button"),
    ) {
        Text(stringResource(if (guest) R.string.settings_exit_guest else R.string.settings_logout))
    }
}
