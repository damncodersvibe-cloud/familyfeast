package com.example

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.example.ai.VoiceInputController
import com.example.data.local.AppLanguage
import com.example.data.local.AppLanguageSettings
import com.example.data.model.UserProfile
import com.example.ui.screens.AccountManagement
import com.example.ui.screens.ManageAccountSection
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.FamilyFeastTheme
import com.example.ui.viewmodel.WorkspaceUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h850dp")
class AccountSettingsUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `profile updates the name without overwriting saved unit and theme settings`() {
        var saved: Triple<String, String, String>? = null
        val profile = UserProfile(userId = "chef", displayName = "Jamie", unitSystem = "imperial", themeMode = "dark")
        compose.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                SettingsScreen(
                    uiState = WorkspaceUiState(profile = profile, isBootstrapping = false),
                    onSavePreferences = { name, units, theme -> saved = Triple(name, units, theme) },
                    onOpenWorkspaceSwitcher = {},
                    onSignOutClick = {},
                    onClearMessages = {},
                    bottomPadding = PaddingValues(),
                )
            }
        }
        compose.onNodeWithTag("settings_row_personal").performScrollTo().performClick()
        compose.onNodeWithTag("settings_display_name_input").performScrollTo().performTextReplacement("Alex")
        compose.onNodeWithTag("save_personal_info_button").performScrollTo().performClick()
        assertEquals(Triple("Alex", "imperial", "dark"), saved)
    }

    @Test
    fun `email changes require a different valid address and password reset asks for confirmation`() {
        var email: String? = null
        var resetRequested = false
        compose.setContent {
            FamilyFeastTheme(themeMode = "light") {
                ManageAccountSection(
                    account(changeEmail = { email = it }, sendReset = { resetRequested = true }),
                    workspaceCount = 0,
                    workspacesLoading = false,
                    onSignOutClick = {},
                )
            }
        }
        compose.onNodeWithTag("account_change_email").performClick()
        compose.onNodeWithTag("account_new_email").performTextReplacement("chef@example.test")
        compose.onNodeWithTag("account_submit_email").performClick()
        compose.onNodeWithText("Enter a valid email address different from your current one.").assertIsDisplayed()
        assertEquals(null, email)
        compose.onNodeWithTag("account_new_email").performTextReplacement("new@example.test")
        compose.onNodeWithTag("account_submit_email").performClick()
        assertEquals("new@example.test", email)

        compose.onNodeWithTag("account_change_password").performClick()
        compose.onNodeWithText("Cancel").performClick()
        assertFalse(resetRequested)
        compose.onNodeWithTag("account_change_password").performClick()
        compose.onNodeWithText("Send Reset Link").performClick()
        assertTrue(resetRequested)
    }

    @Test
    fun `account deletion requires explicit confirmation and logout remains available`() {
        var deleted = false
        var loggedOut = false
        compose.setContent {
            FamilyFeastTheme(themeMode = "light") {
                ManageAccountSection(
                    account(delete = { deleted = true }),
                    workspaceCount = 0,
                    workspacesLoading = false,
                    onSignOutClick = { loggedOut = true },
                )
            }
        }
        compose.onNodeWithTag("account_delete").performClick()
        compose.onNodeWithText("Cancel").performClick()
        assertFalse(deleted)
        compose.onNodeWithTag("account_delete").performClick()
        compose.onNodeWithTag("account_confirm_delete").performClick()
        assertTrue(deleted)
        compose.onNodeWithTag("sign_out_button").performClick()
        assertTrue(loggedOut)
    }

    @Test
    fun `workspace membership blocks account deletion`() {
        compose.setContent {
            FamilyFeastTheme(themeMode = "light") {
                ManageAccountSection(account(), workspaceCount = 1, workspacesLoading = false, onSignOutClick = {})
            }
        }
        compose.onNodeWithTag("account_delete").assertIsNotEnabled()
    }

    @Test
    fun `Hindi resources are used by the settings and account screens`() {
        compose.setContent {
            val localized = AppLanguageSettings.localizedContext(LocalContext.current, AppLanguage.HINDI)
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalConfiguration provides localized.resources.configuration,
            ) {
                FamilyFeastTheme(themeMode = "light") {
                    SettingsScreen(
                        uiState = WorkspaceUiState(isBootstrapping = false),
                        onSavePreferences = { _, _, _ -> },
                        onOpenWorkspaceSwitcher = {},
                        onSignOutClick = {},
                        onClearMessages = {},
                        bottomPadding = PaddingValues(),
                        account = account(),
                    )
                }
            }
        }
        compose.onNodeWithText("खाता").assertIsDisplayed()
        compose.onNodeWithTag("account_settings_screen").performScrollToNode(hasTestTag("settings_row_security"))
        compose.onNodeWithText("खाता प्रबंधित करें").assertIsDisplayed()
        compose.onNodeWithTag("settings_row_security").performClick()
        compose.onNodeWithTag("settings_subpage_list").performScrollToNode(hasTestTag("account_change_email"))
        compose.onNodeWithText("ईमेल बदलें").assertIsDisplayed()

        compose.onNodeWithTag("settings_subpage_back").performClick()
        compose.onNodeWithTag("account_settings_screen").performScrollToNode(hasTestTag("settings_row_personal"))
        compose.onNodeWithTag("settings_row_personal").performClick()
        compose.onNodeWithTag("settings_subpage_list").performScrollToNode(hasText("ऐप की भाषा"))
        compose.onNodeWithText("ऐप की भाषा").assertIsDisplayed()
    }

    @Test
    fun `Android stores the chosen app language and can return to the device language`() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        try {
            AppLanguageSettings.set(activity, AppLanguage.HINDI)
            assertEquals(AppLanguage.HINDI, AppLanguageSettings.selected(activity))
            AppLanguageSettings.set(activity, AppLanguage.DEVICE)
            assertEquals(AppLanguage.DEVICE, AppLanguageSettings.selected(activity))
        } finally {
            AppLanguageSettings.set(activity, AppLanguage.DEVICE)
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun `voice language follows the app language until explicitly changed`() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val hindi = AppLanguageSettings.localizedContext(activity, AppLanguage.HINDI)
        try {
            assertEquals("hi-IN", VoiceInputController.preferredLanguage(hindi))
            VoiceInputController.savePreferredLanguage(hindi, "en-IN")
            assertEquals("en-IN", VoiceInputController.preferredLanguage(hindi))
        } finally {
            hindi.getSharedPreferences("voice_preferences", Context.MODE_PRIVATE).edit().clear().apply()
            controller.pause().stop().destroy()
        }
    }

    private fun account(
        changeEmail: (String) -> Unit = {},
        sendReset: () -> Unit = {},
        delete: () -> Unit = {},
    ) = AccountManagement(
        email = "chef@example.test",
        emailVerified = true,
        usesPassword = true,
        busy = false,
        error = null,
        notice = null,
        clearMessages = {},
        changeEmail = changeEmail,
        sendPasswordReset = sendReset,
        deleteAccount = delete,
    )
}
