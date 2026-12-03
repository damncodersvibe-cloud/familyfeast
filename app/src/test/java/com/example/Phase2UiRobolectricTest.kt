package com.example

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.example.data.model.FamilyRole
import com.example.data.model.FamilyWorkspace
import com.example.data.model.RecipeDifficulty
import com.example.data.model.RecipeDraftInput
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeStatus
import com.example.data.model.RecipeStep
import com.example.ui.components.FloatingNavPillBar
import com.example.ui.components.NavDestinationItem
import com.example.ui.components.WorkspaceSwitcherPill
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.FamilyFormDialog
import com.example.ui.screens.LogoutDialog
import com.example.ui.theme.FamilyFeastTheme
import com.example.ui.viewmodel.GuestSessionViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase2UiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `Email registration validates confirmation and submits trimmed address`() {
        var registration: Triple<String, String, String>? = null
        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                AuthScreen(
                    isSigningIn = false,
                    errorMessage = null,
                    onDismissError = {},
                    onSignInWithGoogleClick = {},
                    onCreateAccount = { name, email, password -> registration = Triple(name, email, password) },
                )
            }
        }

        composeRule.onNodeWithTag("get_started_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("register_submit").performScrollTo().performClick()
        composeRule.onNodeWithText("Enter your full name.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Full Name").performScrollTo().performTextInput(" Avery Cook ")
        composeRule.onNodeWithText("Email Address").performScrollTo().performTextInput(" cook@example.com ")
        composeRule.onNodeWithText("Password").performScrollTo().performTextInput("Secret123")
        composeRule.onNodeWithTag("register_submit").performScrollTo().performClick()
        composeRule.onNodeWithText("The passwords must match.").performScrollTo().assertIsDisplayed()
        assertEquals(null, registration)

        composeRule.onNodeWithText("Confirm Password").performScrollTo().performTextInput("Secret123")
        composeRule.onNodeWithTag("register_submit").performScrollTo().performClick()
        assertEquals(Triple("Avery Cook", "cook@example.com", "Secret123"), registration)
    }

    @Test
    fun `Forgot password reuses sign-in address and shows confirmation`() {
        var resetAddress by mutableStateOf<String?>(null)
        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                AuthScreen(
                    isSigningIn = false,
                    errorMessage = null,
                    onDismissError = { resetAddress = null },
                    onSignInWithGoogleClick = {},
                    onResetPassword = { resetAddress = it },
                    resetNotice = resetAddress?.let { "Check your email for the reset link." },
                )
            }
        }

        composeRule.onNodeWithTag("welcome_login").performScrollTo().performClick()
        composeRule.onNodeWithText("Email Address").performScrollTo().performTextInput("not-an-email")
        composeRule.onNodeWithText("Forgot Password?").performScrollTo().performClick()
        composeRule.onNodeWithText("Send Reset Link").performScrollTo().performClick()
        composeRule.onNodeWithText("Enter a valid email address.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Email Address").performTextReplacement("cook@example.com")
        composeRule.onNodeWithText("Send Reset Link").performScrollTo().performClick()
        composeRule.onNodeWithText("Check your email for the reset link.").assertIsDisplayed()
        assertEquals("cook@example.com", resetAddress)

        composeRule.onNodeWithText("Back to Login").performClick()
        composeRule.onNodeWithTag("login_submit").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun `Small screen login validates fields and passes the remember choice`() {
        var signIn: Triple<String, String, Boolean>? = null
        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                AuthScreen(
                    isSigningIn = false,
                    errorMessage = null,
                    onDismissError = {},
                    onSignInWithGoogleClick = {},
                    onEmailSignIn = { email, password, remember -> signIn = Triple(email, password, remember) },
                )
            }
        }

        composeRule.onNodeWithTag("welcome_login").performScrollTo().performClick()
        composeRule.onNodeWithTag("login_submit").performScrollTo().performClick()
        composeRule.onNodeWithText("Enter a valid email address.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Email Address").performScrollTo().performTextInput("cook@example.com")
        composeRule.onNodeWithText("Password").performScrollTo().performTextInput("ExamplePassword")
        composeRule.onNodeWithContentDescription("Show Password").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Hide Password").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Remember Me").performScrollTo().performClick()
        composeRule.onNodeWithTag("login_submit").performScrollTo().performClick()
        assertEquals(Triple("cook@example.com", "ExamplePassword", false), signIn)
    }

    @Test
    @Config(qualifiers = "w800dp-h760dp-land")
    fun `Tablet login opens registration and exposes the configured Apple action`() {
        var appleClicked = false
        composeRule.setContent {
            FamilyFeastTheme(themeMode = "light") {
                AuthScreen(
                    isSigningIn = false,
                    errorMessage = null,
                    onDismissError = {},
                    onSignInWithGoogleClick = {},
                    onSignInWithApple = { appleClicked = true },
                )
            }
        }

        composeRule.onNodeWithTag("welcome_login").performScrollTo().performClick()
        composeRule.onNodeWithTag("login_register").performScrollTo().performClick()
        composeRule.onNodeWithTag("register_submit").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("apple_sign_in_button").performScrollTo().assertIsEnabled().performClick()
        assertTrue(appleClicked)
    }

    @Test
    fun `Logout confirmation only signs out after confirm`() {
        var visible by mutableStateOf(true)
        var loggedOut = false
        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                if (visible) LogoutDialog(
                    isGuest = false,
                    busy = false,
                    onCancel = { visible = false },
                    onConfirm = { loggedOut = true; visible = false },
                )
            }
        }
        composeRule.onNodeWithText("Log Out?").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithTag("logout_dialog").assertDoesNotExist()
        assertTrue(!loggedOut)

        composeRule.runOnIdle { visible = true }
        composeRule.onNodeWithTag("confirm_logout").performClick()
        composeRule.onNodeWithTag("logout_dialog").assertDoesNotExist()
        assertTrue(loggedOut)
    }

    @Test
    fun `AuthScreen displays Google Sign-In button and triggers callback`() {
        var clicked = false
        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                AuthScreen(
                    isSigningIn = false,
                    errorMessage = null,
                    onDismissError = {},
                    onSignInWithGoogleClick = { clicked = true },
                )
            }
        }

        composeRule.onNodeWithTag("welcome_login").performScrollTo().performClick()
        composeRule.onNodeWithTag("apple_sign_in_button").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("google_sign_in_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(clicked)
    }

    @Test
    fun `WorkspaceSwitcherPill displays active family metadata and responds to clicks`() {
        var opened = false
        val sampleFamily = FamilyWorkspace(
            id = "fam_1",
            name = "Sunday Pasta Crew",
            avatarEmoji = "🍲",
            accentColor = "#8B5CF6",
            ownerId = "u1",
            memberUids = listOf("u1", "u2"),
            memberCount = 2L,
        )

        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                WorkspaceSwitcherPill(
                    activeFamily = sampleFamily,
                    role = FamilyRole.OWNER,
                    workspaceCount = 3,
                    onClick = { opened = true },
                )
            }
        }

        composeRule.onNodeWithText("Sunday Pasta Crew").assertIsDisplayed()
        composeRule.onNodeWithText("Owner • 3 kitchens").assertIsDisplayed()
        composeRule.onNodeWithTag("workspace_switcher_pill").performClick()
        assertTrue(opened)
    }

    @Test
    fun `FamilyFormDialog validates family name length before enabling submit`() {
        var submittedName = ""
        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                FamilyFormDialog(
                    title = "Create Family Kitchen",
                    confirmLabel = "Create Kitchen",
                    isMutating = false,
                    onDismiss = {},
                    onSubmit = { name, _, _, _ -> submittedName = name },
                )
            }
        }

        // Empty name -> submit disabled
        composeRule.onNodeWithTag("family_form_submit_button").assertIsNotEnabled()

        // Valid name -> submit enabled & triggers callback
        composeRule.onNodeWithTag("family_name_input").performTextInput("Nonna's Kitchen")
        composeRule.onNodeWithTag("family_form_submit_button")
            .assertIsEnabled()
            .performClick()

        assertEquals("Nonna's Kitchen", submittedName)
    }

    @Test
    fun `FloatingNavPillBar switches selected route cleanly`() {
        var selected = ROUTE_HOME
        val items = listOf(
            NavDestinationItem(ROUTE_HOME, "Home", Icons.Rounded.Home),
            NavDestinationItem(ROUTE_MEMBERS, "Members", Icons.Rounded.Groups, badgeCount = 2),
            NavDestinationItem(ROUTE_SETTINGS, "Settings", Icons.Rounded.Settings),
        )

        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                FloatingNavPillBar(
                    items = items,
                    selectedRoute = selected,
                    onSelect = { selected = it },
                )
            }
        }

        composeRule.onNodeWithTag("nav_tab_members").performClick()
        assertEquals(ROUTE_MEMBERS, selected)
    }

    @Test
    fun `AuthScreen displays Continue as Guest button and triggers callback`() {
        var guestClicked = false
        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                AuthScreen(
                    isSigningIn = false,
                    errorMessage = null,
                    onDismissError = {},
                    onSignInWithGoogleClick = {},
                    onContinueAsGuestClick = { guestClicked = true },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("welcome_login").performScrollTo().performClick()
        composeRule.onNodeWithTag("continue_as_guest_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(guestClicked)
    }

    @Test
    fun `GuestSessionViewModel supports local recipes, versions, collections, and workspace isolation without Firebase`() {
        val vm = GuestSessionViewModel(workspaceStore = null)
        assertEquals("Guest Kitchen", vm.workspaceUiState.value.activeFamily?.name)
        assertEquals(0, vm.recipeUiState.value.recipes.size)

        var savedId = ""
        vm.saveRecipe(
            existingRecipe = null,
            input = RecipeDraftInput(
                title = "Tomato Basil Soup",
                shortDescription = "Cozy weeknight classic",
                cuisine = "Italian",
                mealCategory = "Dinner",
                prepMinutes = 10,
                cookMinutes = 25,
                servings = 4.0,
                difficulty = RecipeDifficulty.EASY,
                ingredients = listOf(
                    RecipeIngredient(id = "i1", name = "Tomatoes", quantity = 500.0, unit = "g"),
                ),
                steps = listOf(
                    RecipeStep(id = "s1", stepNumber = 1, instruction = "Simmer and blend."),
                ),
                tags = listOf("Cozy"),
                dietaryLabels = listOf("Vegetarian"),
                contributorName = "Guest Chef",
                familyStory = "",
                sourceInfo = "",
                status = RecipeStatus.PUBLISHED,
                coverMediaId = "",
                coverImageData = "",
            ),
            pendingMedia = emptyList(),
            removedMediaIds = emptyList(),
            onSaved = { savedId = it },
        )

        assertTrue(savedId.isNotBlank())
        assertEquals(1, vm.recipeUiState.value.recipes.size)
        vm.selectRecipe(savedId)
        assertEquals(1, vm.recipeUiState.value.selectedRecipeVersions.size)

        val saved = vm.recipeUiState.value.recipes.first()
        vm.toggleFavorite(saved)
        assertEquals(1, vm.recipeUiState.value.favorites.size)

        vm.addIngredientsToShoppingList(saved, 8.0)
        assertEquals(1, vm.recipeUiState.value.shoppingItems.size)
        assertEquals(1000.0, vm.recipeUiState.value.shoppingItems.first().quantity)

        // Switching to a new workspace isolates recipes cleanly
        vm.createFamily("Holiday Baking", "Cookies and cakes", "🧁", "#FF3D68")
        assertEquals("Holiday Baking", vm.workspaceUiState.value.activeFamily?.name)
        assertEquals(0, vm.recipeUiState.value.recipes.size)
    }
}
