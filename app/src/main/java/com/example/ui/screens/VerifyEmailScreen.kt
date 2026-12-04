package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R

@Composable
internal fun VerifyEmailScreen(
    email: String,
    busy: Boolean,
    error: String?,
    notice: String?,
    onCheck: () -> Unit,
    onResend: () -> Unit,
    onSignOut: () -> Unit,
) {
    LightAuthSystemBars()
    BackHandler { if (!busy) onSignOut() }
    AuthFrame {
        AuthFormHeader(
            title = stringResource(R.string.auth_verify_title),
            subtitle = stringResource(R.string.auth_verify_help, email),
            onBack = onSignOut,
            enabled = !busy,
            extra = { MailIllustration() },
        )
        Spacer(Modifier.height(16.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AuthMessage(error)
            AuthMessage(notice, error = false)
            AuthButton(stringResource(R.string.auth_verify_done), onCheck, busy = busy)
            AuthTextLink(stringResource(R.string.auth_verify_resend), onResend, enabled = !busy)
            AuthTextLink(stringResource(R.string.settings_logout), onSignOut, enabled = !busy)
        }
    }
}
