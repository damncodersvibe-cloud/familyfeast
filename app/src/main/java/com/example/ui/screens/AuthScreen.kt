package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.R
import com.example.data.auth.findActivity
import com.example.ui.theme.FamilyFeastThemeTokens

private enum class AuthPage { Welcome, Login, Register, Reset }

@Composable
fun AuthScreen(
    isSigningIn: Boolean,
    errorMessage: String?,
    onDismissError: () -> Unit,
    onSignInWithGoogleClick: () -> Unit,
    onContinueAsGuestClick: () -> Unit = {},
    onEmailSignIn: (email: String, password: String, rememberMe: Boolean) -> Unit = { _, _, _ -> },
    onCreateAccount: (name: String, email: String, password: String) -> Unit = { _, _, _ -> },
    onResetPassword: (String) -> Unit = {},
    resetNotice: String? = null,
    onSignInWithApple: (() -> Unit)? = null,
    googleAvailable: Boolean = true,
) {
    var page by rememberSaveable { mutableStateOf(AuthPage.Welcome) }
    var registrationBack by rememberSaveable { mutableStateOf(AuthPage.Welcome) }
    var email by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current

    fun goTo(destination: AuthPage) {
        if (isSigningIn) return
        focus.clearFocus()
        onDismissError()
        if (destination == AuthPage.Register) registrationBack = page
        page = destination
    }

    fun back() = goTo(when (page) {
        AuthPage.Reset -> AuthPage.Login
        AuthPage.Register -> registrationBack
        else -> AuthPage.Welcome
    })

    LightAuthSystemBars()
    BackHandler(enabled = page != AuthPage.Welcome || isSigningIn) { back() }

    AnimatedContent(
        targetState = page,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "account page",
    ) { active ->
        AuthFrame(welcome = active == AuthPage.Welcome) {
            when (active) {
                AuthPage.Welcome -> Welcome(
                    onGetStarted = { goTo(AuthPage.Register) },
                    onLogin = { goTo(AuthPage.Login) },
                    enabled = !isSigningIn,
                )

                AuthPage.Login, AuthPage.Register -> CredentialsPage(
                    registering = active == AuthPage.Register,
                    email = email,
                    onEmailChange = { email = it },
                    busy = isSigningIn,
                    serverError = errorMessage,
                    onClearError = onDismissError,
                    onSubmitLogin = onEmailSignIn,
                    onSubmitRegistration = onCreateAccount,
                    onBack = ::back,
                    onReset = { goTo(AuthPage.Reset) },
                    onSwitchPage = { goTo(if (active == AuthPage.Register) AuthPage.Login else AuthPage.Register) },
                    onGoogle = onSignInWithGoogleClick.takeIf { googleAvailable },
                    onApple = onSignInWithApple,
                    onGuest = onContinueAsGuestClick,
                )

                AuthPage.Reset -> ResetPage(
                    email = email,
                    onEmailChange = { email = it },
                    busy = isSigningIn,
                    error = errorMessage,
                    notice = resetNotice,
                    onClearError = onDismissError,
                    onSubmit = onResetPassword,
                    onBack = ::back,
                )
            }
        }
    }
}

@Composable
private fun Welcome(onGetStarted: () -> Unit, onLogin: () -> Unit, enabled: Boolean) {
    var foodVisible by remember { mutableStateOf(false) }
    val foodOffset by animateDpAsState(if (foodVisible) 0.dp else 10.dp, label = "welcome artwork")
    LaunchedEffect(Unit) { foodVisible = true }

    FeastWordmark(large = true)
    Spacer(Modifier.height(16.dp))
    Text(stringResource(R.string.auth_tagline), fontWeight = FontWeight.Bold, color = AuthColors.DeepPurple)
    Spacer(Modifier.height(19.dp))
    AuthHeading(
        title = stringResource(R.string.auth_welcome_title),
        subtitle = stringResource(R.string.auth_welcome_subtitle),
        large = true,
    )
    Spacer(Modifier.height(10.dp))
    Box(
        modifier = Modifier.widthIn(max = 385.dp).fillMaxWidth().aspectRatio(1.72f),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.fillMaxWidth(.94f).aspectRatio(2.35f)
                .clip(RoundedCornerShape(28.dp))
                .background(FamilyFeastThemeTokens.extended.secondarySurface),
        )
        Image(
            painter = painterResource(R.drawable.auth_pasta_hero),
            contentDescription = stringResource(R.string.auth_food_description),
            modifier = Modifier.fillMaxWidth().offset(y = foodOffset),
        )
    }
    Spacer(Modifier.height(8.dp))
    AuthButton(stringResource(R.string.auth_get_started), onGetStarted, enabled = enabled, modifier = Modifier.testTag("get_started_button"))
    val loginLabel = stringResource(R.string.auth_login)
    AuthTextLink(
        stringResource(R.string.auth_existing_account, loginLabel), onLogin, enabled,
        tag = "welcome_login", accent = loginLabel,
    )
}

@Composable
private fun CredentialsPage(
    registering: Boolean,
    email: String,
    onEmailChange: (String) -> Unit,
    busy: Boolean,
    serverError: String?,
    onClearError: () -> Unit,
    onSubmitLogin: (String, String, Boolean) -> Unit,
    onSubmitRegistration: (String, String, String) -> Unit,
    onBack: () -> Unit,
    onReset: () -> Unit,
    onSwitchPage: () -> Unit,
    onGoogle: (() -> Unit)?,
    onApple: (() -> Unit)?,
    onGuest: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var rememberMe by rememberSaveable { mutableStateOf(true) }
    var validation by remember { mutableStateOf<Int?>(null) }
    val focus = LocalFocusManager.current

    fun clearError() {
        validation = null
        onClearError()
    }

    AuthFormHeader(
        title = if (registering) stringResource(R.string.auth_create_account) else stringResource(R.string.auth_welcome_back),
        subtitle = if (registering) stringResource(R.string.auth_register_subtitle) else stringResource(R.string.auth_login_subtitle),
        onBack = onBack,
        enabled = !busy,
    )
    Spacer(Modifier.height(11.dp))
    Column(verticalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
        if (registering) {
            AuthInput(stringResource(R.string.auth_full_name), name, Icons.Rounded.PersonOutline, enabled = !busy) {
                name = it.take(80)
                clearError()
            }
        }
        AuthInput(stringResource(R.string.auth_email), email, Icons.Rounded.Email, KeyboardType.Email, enabled = !busy) {
            onEmailChange(it)
            clearError()
        }
        AuthInput(stringResource(R.string.auth_password), password, Icons.Rounded.Lock, KeyboardType.Password, enabled = !busy) {
            password = it
            clearError()
        }
        if (registering) {
            AuthInput(stringResource(R.string.auth_confirm_password), confirmation, Icons.Rounded.Lock, KeyboardType.Password, enabled = !busy) {
                confirmation = it
                clearError()
            }
            if (password.isNotEmpty()) PasswordStrength(password)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .toggleable(rememberMe, enabled = !busy, role = Role.Checkbox) { rememberMe = it },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Checkbox(
                        checked = rememberMe,
                        onCheckedChange = null,
                        enabled = !busy,
                        colors = CheckboxDefaults.colors(checkedColor = AuthColors.Purple, uncheckedColor = AuthColors.Muted),
                    )
                    Text(stringResource(R.string.auth_remember_me), fontSize = 13.sp)
                }
                AuthTextLink(stringResource(R.string.auth_forgot_password), onReset, !busy)
            }
        }
        AuthMessage(validation?.let { stringResource(it) } ?: serverError)
        AuthButton(
            label = if (registering) stringResource(R.string.auth_create_account) else stringResource(R.string.auth_login),
            onClick = {
                val address = email.trim()
                val fullName = name.trim()
                validation = when {
                    registering && fullName.isEmpty() -> R.string.auth_enter_name
                    !isAuthEmail(address) -> R.string.account_invalid_email
                    password.isEmpty() -> R.string.auth_enter_password
                    registering && password.length < 6 -> R.string.auth_weak_password
                    registering && password != confirmation -> R.string.auth_password_mismatch
                    else -> null
                }
                if (validation == null) {
                    focus.clearFocus()
                    if (registering) onSubmitRegistration(fullName, address, password)
                    else onSubmitLogin(address, password, rememberMe)
                }
            },
            pink = registering,
            busy = busy,
            modifier = Modifier.testTag(if (registering) "register_submit" else "login_submit"),
        )
        SocialSignIn(onGoogle, onApple, busy)
    }
    val nextLabel = stringResource(if (registering) R.string.auth_login else R.string.auth_create_account)
    AuthTextLink(
        stringResource(if (registering) R.string.auth_existing_account else R.string.auth_registration_link, nextLabel),
        onSwitchPage,
        !busy,
        tag = if (registering) "register_login" else "login_register",
        accent = nextLabel,
        accentColor = if (registering) AuthColors.Purple else AuthColors.PinkButton,
    )
    if (!registering) {
        AuthTextLink(stringResource(R.string.auth_guest), onGuest, !busy, tag = "continue_as_guest_button")
    }
}

@Composable
private fun ResetPage(
    email: String,
    onEmailChange: (String) -> Unit,
    busy: Boolean,
    error: String?,
    notice: String?,
    onClearError: () -> Unit,
    onSubmit: (String) -> Unit,
    onBack: () -> Unit,
) {
    var validation by remember { mutableStateOf<Int?>(null) }
    val focus = LocalFocusManager.current
    AuthFormHeader(
        title = stringResource(R.string.auth_forgot_password),
        subtitle = stringResource(R.string.auth_reset_subtitle),
        onBack = onBack,
        enabled = !busy,
        extra = { MailIllustration() },
    )
    Spacer(Modifier.height(16.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        if (notice == null) {
            AuthInput(stringResource(R.string.auth_email), email, Icons.Rounded.Email, KeyboardType.Email, enabled = !busy) {
                onEmailChange(it)
                validation = null
                onClearError()
            }
            AuthMessage(validation?.let { stringResource(it) } ?: error)
            AuthButton(stringResource(R.string.account_send_reset), onClick = {
                val address = email.trim()
                if (isAuthEmail(address)) {
                    focus.clearFocus()
                    onSubmit(address)
                } else {
                    validation = R.string.account_invalid_email
                }
            }, busy = busy)
        } else {
            AuthMessage(notice, error = false)
        }
    }
    Spacer(Modifier.height(8.dp))
    AuthTextLink(stringResource(R.string.auth_back_to_login), onBack, !busy)
}

@Composable
internal fun AuthFormHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    enabled: Boolean = true,
    extra: @Composable () -> Unit = {},
) {
    Box(Modifier.fillMaxWidth().heightIn(min = 92.dp)) {
        IconButton(
            onClick = onBack,
            enabled = enabled,
            modifier = Modifier.align(Alignment.TopStart).offset(x = (-10).dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.auth_back), tint = AuthColors.DeepPurple)
        }
        Box(modifier = Modifier.align(Alignment.Center)) { FeastWordmark() }
    }
    extra()
    AuthHeading(title, subtitle)
}

@Composable
internal fun MailIllustration() {
    Box(
        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp).size(68.dp, 54.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.Email,
            contentDescription = null,
            tint = AuthColors.Pink,
            modifier = Modifier.size(58.dp).rotate(-13f),
        )
        Box(
            Modifier.align(Alignment.BottomEnd).size(25.dp).background(AuthColors.PinkButton, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun AuthInput(
    label: String,
    value: String,
    icon: ImageVector,
    type: KeyboardType = KeyboardType.Text,
    enabled: Boolean,
    onChange: (String) -> Unit,
) {
    val protected = type == KeyboardType.Password
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
        trailingIcon = if (protected) {
            {
                IconButton(onClick = { visible = !visible }, enabled = enabled) {
                    Icon(
                        if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = stringResource(if (visible) R.string.auth_hide_password else R.string.auth_show_password, label),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        } else null,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = type),
        visualTransformation = if (protected && !visible) PasswordVisualTransformation() else VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedLabelColor = MaterialTheme.colorScheme.primary,
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
            unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            focusedTrailingIconColor = MaterialTheme.colorScheme.primary,
            unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            cursorColor = MaterialTheme.colorScheme.primary,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PasswordStrength(password: String) {
    val categories = listOf(
        password.any { it.isLowerCase() },
        password.any { it.isUpperCase() },
        password.any { it.isDigit() },
        password.any { !it.isLetterOrDigit() },
    ).count { it }
    val strength = when {
        password.length >= 12 && categories >= 3 -> 3
        password.length >= 8 && categories >= 2 -> 2
        else -> 1
    }
    val label = stringResource(listOf(R.string.auth_strength_weak, R.string.auth_strength_fair, R.string.auth_strength_strong)[strength - 1])
    val color = listOf(AuthColors.Error, AuthColors.DeepPurple, AuthColors.Success)[strength - 1]
    Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(horizontal = 8.dp)) {
        Text(stringResource(R.string.auth_password_strength, label), fontSize = 12.sp, color = color)
        LinearProgressIndicator(
            progress = { strength / 3f },
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
            color = color,
            trackColor = AuthColors.Line,
        )
    }
}

@Composable
private fun SocialSignIn(onGoogle: (() -> Unit)?, onApple: (() -> Unit)?, busy: Boolean) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp, horizontal = 22.dp),
    ) {
        HorizontalDivider(Modifier.weight(1f), color = AuthColors.Line)
        Text(stringResource(R.string.auth_or), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        HorizontalDivider(Modifier.weight(1f), color = AuthColors.Line)
    }
    ProviderButton("Google", onGoogle, busy, "google_sign_in_button") { GoogleMark() }
    ProviderButton("Apple", onApple, busy, "apple_sign_in_button") {
        Icon(painterResource(R.drawable.auth_apple_mark), contentDescription = null, modifier = Modifier.size(19.dp))
    }
    if (onApple == null || onGoogle == null) {
        val provider = when {
            onApple == null && onGoogle == null -> R.string.auth_providers_unavailable
            onApple == null -> R.string.auth_apple_unavailable
            else -> R.string.auth_google_unavailable
        }
        Text(stringResource(provider), color = AuthColors.Muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun ProviderButton(
    provider: String,
    action: (() -> Unit)?,
    busy: Boolean,
    tag: String,
    icon: @Composable () -> Unit,
) {
    OutlinedButton(
        onClick = { action?.invoke() },
        enabled = action != null && !busy,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            icon()
            Text(stringResource(R.string.auth_continue_with, provider), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun AuthTextLink(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tag: String? = null,
    accent: String? = null,
    accentColor: Color = AuthColors.Purple,
) {
    val linkColor = if (enabled) accentColor else AuthColors.Muted
    val text = buildAnnotatedString {
        if (accent == null) {
            withStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.Bold)) { append(label) }
        } else {
            append(label.removeSuffix(accent))
            withStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.Bold)) { append(accent) }
        }
    }
    TextButton(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(contentColor = AuthColors.Purple),
        modifier = if (tag == null) Modifier else Modifier.testTag(tag),
    ) {
        Text(text, fontFamily = AuthFont, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

private fun isAuthEmail(address: String): Boolean =
    address.length <= 254 && android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()

@Composable
internal fun LightAuthSystemBars() {
    val activity = LocalContext.current.findActivity()
    val useLightBars = !FamilyFeastThemeTokens.extended.isDark
    DisposableEffect(activity, useLightBars) {
        val window = activity?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        val previousStatus = bars?.isAppearanceLightStatusBars
        val previousNavigation = bars?.isAppearanceLightNavigationBars
        bars?.isAppearanceLightStatusBars = useLightBars
        bars?.isAppearanceLightNavigationBars = useLightBars
        onDispose {
            if (bars != null && previousStatus != null) bars.isAppearanceLightStatusBars = previousStatus
            if (bars != null && previousNavigation != null) bars.isAppearanceLightNavigationBars = previousNavigation
        }
    }
}
