package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.components.AtmosphericHeaderBackground
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PrimaryCoralButton

internal enum class EmailAuthPage(val title: String, val action: String) {
    SignIn("Sign in", "Sign in"),
    Register("Create account", "Create account"),
    Reset("Forgot password?", "Send reset link"),
}

@Composable
internal fun EmailAuthForm(
    page: EmailAuthPage,
    email: String,
    onEmailChange: (String) -> Unit,
    busy: Boolean,
    onSubmit: (String, String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var validation by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ErrorBanner(message = validation, onDismiss = { validation = null })
        OutlinedTextField(
            value = email,
            onValueChange = {
                onEmailChange(it)
                validation = null
            },
            label = { Text("Email address") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        )
        if (page != EmailAuthPage.Reset) {
            PasswordField("Password", password, !busy) {
                password = it
                validation = null
            }
        }
        if (page == EmailAuthPage.Register) {
            PasswordField("Confirm password", confirmation, !busy) {
                confirmation = it
                validation = null
            }
        }
        PrimaryCoralButton(
            text = page.action,
            onClick = {
                val address = email.trim()
                validation = when {
                    !android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches() -> "Enter a valid email address."
                    page == EmailAuthPage.Register && password.length < 6 -> "Use at least 6 characters."
                    page != EmailAuthPage.Reset && password.isEmpty() -> "Enter your password."
                    page == EmailAuthPage.Register && password != confirmation -> "The passwords must match."
                    else -> null
                }
                if (validation == null) onSubmit(address, password)
            },
            enabled = !busy,
            isLoading = busy && page != EmailAuthPage.SignIn,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PasswordField(label: String, value: String, enabled: Boolean, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = PasswordVisualTransformation(),
        singleLine = true,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun AccountPage(title: String, content: @Composable () -> Unit) {
    AtmosphericHeaderBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineLarge)
            content()
        }
    }
}

@Composable
internal fun VerifyEmailScreen(
    email: String,
    busy: Boolean,
    error: String?,
    notice: String?,
    onDismissError: () -> Unit,
    onCheck: () -> Unit,
    onResend: () -> Unit,
    onSignOut: () -> Unit,
) {
    BackHandler { if (!busy) onSignOut() }
    AccountPage("Verify your email") {
        Text("Open the verification link for $email, then return here.")
        if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        ErrorBanner(message = error, onDismiss = onDismissError)
        notice?.let { Text(it) }
        PrimaryCoralButton(
            text = "I've verified my email",
            onClick = onCheck,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(onClick = onResend, enabled = !busy) { Text("Resend verification email") }
        TextButton(onClick = onSignOut, enabled = !busy) { Text("Sign out") }
    }
}
