package com.example

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.data.model.FamilyRole
import com.example.data.model.FamilyWorkspace
import com.example.data.model.Recipe
import com.example.data.model.RecipeCollection
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeStatus
import com.example.data.model.RecipeStep
import com.example.data.model.RecipeVersion
import com.example.data.model.UserProfile
import com.example.ui.screens.CookModeScreen
import com.example.ui.screens.RecipeDashboardScreen
import com.example.ui.screens.RecipeDetailScreen
import com.example.ui.screens.RecipeEditorScreen
import com.example.ui.theme.FamilyFeastTheme
import com.example.ui.viewmodel.RecipeUiState
import com.example.ui.viewmodel.WorkspaceUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase3UiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleFamily = FamilyWorkspace(
        id = "fam_test",
        name = "Patel Kitchen",
        ownerId = "u_alice",
        memberUids = listOf("u_alice", "u_bob"),
        memberCount = 2L,
    )

    private val sampleRecipe = Recipe(
        id = "rec_1",
        familyId = "fam_test",
        title = "Sunday Paneer Tikka",
        shortDescription = "Charred paneer marinated in smoky spices.",
        cuisine = "Indian",
        mealCategory = "Dinner",
        prepMinutes = 20,
        cookMinutes = 25,
        totalMinutes = 45,
        servings = 4.0,
        difficulty = "Medium",
        ingredients = listOf(
            RecipeIngredient(id = "i1", name = "Paneer", quantity = 400.0, unit = "g", prepNote = "cubed"),
            RecipeIngredient(id = "i2", name = "Bell Pepper", quantity = 2.0, unit = "pieces"),
        ),
        steps = listOf(
            RecipeStep(id = "s1", stepNumber = 1, instruction = "Whisk spiced yogurt marinade.", durationMinutes = 5),
            RecipeStep(id = "s2", stepNumber = 2, instruction = "Roast skewers until charred.", durationMinutes = 15),
        ),
        tags = listOf("weekend"),
        dietaryLabels = listOf("Vegetarian"),
        contributorUid = "u_alice",
        contributorName = "Alice",
        familyStory = "A family barbecue staple.",
        status = RecipeStatus.PUBLISHED.wireValue,
        currentVersion = 2,
        favoriteCount = 3,
        createdByUid = "u_alice",
    )

    @Test
    fun `recipe dashboard displays real DB counts, empty state, and hides add button for viewer`() {
        val wsState = WorkspaceUiState(
            isBootstrapping = false,
            userId = "u_bob",
            profile = UserProfile(userId = "u_bob", displayName = "Bob"),
            families = listOf(sampleFamily),
            activeFamily = sampleFamily,
            currentUserRole = FamilyRole.VIEWER,
        )
        val recState = RecipeUiState(
            activeFamily = sampleFamily,
            currentUserRole = FamilyRole.VIEWER,
            recipes = emptyList(),
            collections = listOf(RecipeCollection(id = "c1", name = "Sunday Lunch")),
        )

        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                RecipeDashboardScreen(
                    workspaceState = wsState,
                    recipeState = recState,
                    currentUserId = "u_bob",
                    onOpenWorkspaceSwitcher = {},
                    onOpenShoppingList = {},
                    onAddRecipeClick = {},
                    onRecipeClick = {},
                    onToggleFavorite = {},
                    onOpenCollection = {},
                    onOpenCollectionsTab = {},
                    onUpdateFilter = {},
                    onResetFilters = {},
                    onSortChange = {},
                    onToggleViewMode = {},
                    onLoadMore = {},
                    onAcceptInvitation = {},
                    onRejectInvitation = {},
                    onClearMessages = {},
                    bottomPadding = PaddingValues(0.dp),
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stat_recipe_count").assertTextContains("0", substring = true)
        composeRule.onNodeWithTag("stat_collections_count").assertTextContains("1", substring = true)
        composeRule.onNodeWithTag("add_recipe_fab").assertDoesNotExist()
        composeRule.onNodeWithTag("recipe_dashboard_screen").performScrollToNode(hasTestTag("empty_recipes_state"))
        composeRule.onNodeWithTag("empty_recipes_state").assertIsDisplayed()
    }

    @Test
    fun `recipe editor allows saving incomplete recipe as draft and blocks incomplete publish`() {
        var savedStatus: RecipeStatus? = null
        var savedTitle: String? = null

        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                RecipeEditorScreen(
                    existingRecipe = null,
                    existingMedia = emptyList(),
                    defaultContributorName = "Alice",
                    isMutating = false,
                    errorMessage = null,
                    onClearError = {},
                    onSave = { input, _, _ ->
                        savedStatus = input.status
                        savedTitle = input.title
                    },
                    onCancel = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("recipe_editor_list").performScrollToNode(hasTestTag("recipe_title_input"))
        composeRule.onNodeWithTag("recipe_title_input").performTextInput("Aunt Maya's Mango Lassi")

        // Attempting to Publish without ingredients/steps shows validation error and does not invoke onSave
        composeRule.onNodeWithTag("publish_recipe_button").performClick()
        composeRule.waitForIdle()
        assertEquals(null, savedStatus)

        // Saving incomplete recipe as Draft succeeds immediately
        composeRule.onNodeWithTag("save_draft_button").performClick()
        composeRule.waitForIdle()
        assertEquals(RecipeStatus.DRAFT, savedStatus)
        assertEquals("Aunt Maya's Mango Lassi", savedTitle)
    }

    @Test
    fun `recipe detail scales servings dynamically and enforces viewer RBAC hiding edit and delete`() {
        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                RecipeDetailScreen(
                    recipe = sampleRecipe,
                    familyName = "Patel Kitchen",
                    media = emptyList(),
                    versions = listOf(RecipeVersion(id = "v1", versionNumber = 1, editorName = "Alice", changeSummary = "Initial")),
                    collections = emptyList(),
                    isFavorited = false,
                    canEdit = false,
                    canDelete = false,
                    isMutating = false,
                    errorMessage = null,
                    statusBanner = null,
                    onClearMessages = {},
                    onBack = {},
                    onEditClick = {},
                    onDeleteConfirm = {},
                    onToggleFavorite = {},
                    onToggleCollection = {},
                    onAddToShoppingList = {},
                    onStartCookMode = {},
                    onShareLogged = {},
                    onRestoreVersion = {},
                )
            }
        }

        composeRule.waitForIdle()
        // Viewer cannot see edit/delete buttons
        composeRule.onNodeWithTag("detail_edit_button").assertDoesNotExist()
        composeRule.onNodeWithTag("detail_delete_button").assertDoesNotExist()

        // Scaling servings from 4 -> 8 doubles 400 g Paneer to 800 g Paneer
        composeRule.onNodeWithTag("recipe_detail_list").performScrollToNode(hasTestTag("detail_ingredients_card"))
        composeRule.onNodeWithText("2x").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("servings_value_text").assertTextContains("8", substring = true)
        composeRule.onNodeWithText("800 g Paneer", substring = true).assertIsDisplayed()
    }

    @Test
    fun `cook mode advances through steps and finishes cleanly`() {
        var exited = false
        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                CookModeScreen(
                    recipe = sampleRecipe,
                    media = emptyList(),
                    targetServings = 4.0,
                    onExit = { exited = true },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cook_mode_step_counter").assertTextContains("Step 1 of 2", substring = true)
        composeRule.onNodeWithTag("cook_mode_next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cook_mode_step_counter").assertTextContains("Step 2 of 2", substring = true)
        composeRule.onNodeWithTag("cook_mode_next_button").performClick()
        composeRule.waitForIdle()
        assertTrue(exited)
    }
}
