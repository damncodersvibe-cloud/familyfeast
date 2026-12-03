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
import androidx.compose.ui.unit.dp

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
            title = "Verify your email",
            subtitle = "Open the verification link for $email, then return here.",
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
            AuthButton("I've verified my email", onCheck, busy = busy)
            AuthTextLink("Resend verification email", onResend, enabled = !busy)
            AuthTextLink("Log out", onSignOut, enabled = !busy)
        }
    }
}
