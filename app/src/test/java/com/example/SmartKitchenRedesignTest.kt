package com.example

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.example.ai.PantryItem
import com.example.core.SmartKitchenEngine
import com.example.data.model.ExtendedUserPreferences
import com.example.data.model.FamilyMember
import com.example.data.model.FamilyRole
import com.example.data.model.FamilyWorkspace
import com.example.data.model.KitchenNotification
import com.example.data.model.LeftoverItem
import com.example.data.model.LeftoverStatus
import com.example.data.model.MealCalendarMode
import com.example.data.model.MealPlanItem
import com.example.data.model.NotificationPreference
import com.example.data.model.PantryCategories
import com.example.data.model.PantryTransactionType
import com.example.data.model.Recipe
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeStep
import com.example.data.model.ShoppingList
import com.example.data.model.ShoppingListItem
import com.example.data.model.SmartRecipeRecommendation
import com.example.data.model.UserProfile
import com.example.ui.screens.KitchenHomeScreen
import com.example.ui.screens.PantryItemFormDialog
import com.example.ui.screens.RecipeDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SmartKitchenCallbacks
import com.example.ui.screens.SmartKitchenHubScreen
import com.example.ui.theme.FamilyFeastTheme
import com.example.ui.viewmodel.RecipeUiState
import com.example.ui.viewmodel.SmartKitchenSection
import com.example.ui.viewmodel.SmartKitchenUiState
import com.example.ui.viewmodel.WorkspaceUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class SmartKitchenRedesignTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val family = FamilyWorkspace(
        id = "fam_redesign",
        name = "Sharma Kitchen",
        ownerId = "u_sharma",
        memberUids = listOf("u_sharma"),
        memberCount = 1L,
    )

    private val profile = UserProfile(
        userId = "u_sharma",
        email = "sharma@example.com",
        displayName = "Aarav Sharma",
        unitSystem = "metric",
        themeMode = "system",
        dietaryTags = listOf("Vegetarian"),
        allergens = listOf("Peanuts"),
    )

    private val workspaceState = WorkspaceUiState(
        userId = "u_sharma",
        profile = profile,
        families = listOf(family),
        activeFamily = family,
        currentUserRole = FamilyRole.OWNER,
        isBootstrapping = false,
        extendedPreferences = ExtendedUserPreferences(
            dietaryStyle = "Vegetarian",
            preferredCuisines = listOf("Indian"),
            spiceLevel = "Medium",
            textScaleMultiplier = 1.0f,
            reducedMotion = false,
        ),
    )

    private open class NoopCallbacks : SmartKitchenCallbacks {
        override fun onSelectSection(section: SmartKitchenSection) {}
        override fun onClearMessages() {}
        override fun onCalendarModeChange(mode: MealCalendarMode) {}
        override fun onSelectDate(dateIso: String) {}
        override fun onShiftWeek(deltaWeeks: Int) {}
        override fun onJumpToToday() {}
        override fun onAddCustomCategory(name: String) {}
        override fun onScheduleMeal(dateIso: String, category: String, recipe: Recipe?, customTitle: String, servings: Double, notes: String) {}
        override fun onUpdateMeal(item: MealPlanItem) {}
        override fun onDuplicateMeal(item: MealPlanItem, targetDateIso: String) {}
        override fun onMoveMeal(item: MealPlanItem, targetDateIso: String) {}
        override fun onReorderMeal(item: MealPlanItem, moveUp: Boolean) {}
        override fun onDeleteMeal(item: MealPlanItem) {}
        override fun onGenerateShoppingProposal() {}
        override fun onToggleProposalDeduction(key: String) {}
        override fun onToggleProposalIncluded(key: String) {}
        override fun onCommitProposalAsNewList(title: String, budget: Double?) {}
        override fun onDismissProposal() {}
        override fun onSelectShoppingList(listId: String) {}
        override fun onCreateShoppingList(title: String, currency: String, budget: Double?) {}
        override fun onUpdateShoppingListBudget(list: ShoppingList, currency: String, budget: Double?) {}
        override fun onDeleteShoppingList(list: ShoppingList) {}
        override fun onAddCustomShoppingItem(name: String, qty: Double?, unit: String, category: String, cost: Double?, notes: String) {}
        override fun onUpdateShoppingItem(item: ShoppingListItem) {}
        override fun onToggleShoppingPurchased(item: ShoppingListItem) {}
        override fun onAssignShoppingMember(item: ShoppingListItem, member: FamilyMember?) {}
        override fun onDeleteShoppingItem(item: ShoppingListItem) {}
        override fun onUndoShopping() {}
        override fun onCompleteShoppingTrip(syncToPantry: Boolean) {}
        override fun onBuildShareShoppingText(): String = ""
        override fun onPantrySearchChange(query: String) {}
        override fun onPantryCategoryChange(category: String?) {}
        override fun onPantryQuickFilterChange(filter: String) {}
        override fun onTogglePantrySortByExpiry() {}
        override fun onSavePantryItem(item: PantryItem, isNew: Boolean) {}
        override fun onAdjustPantryStock(item: PantryItem, delta: Double, txType: PantryTransactionType, reason: String, cost: Double?, adminOverride: Boolean) {}
        override fun onDeletePantryItem(item: PantryItem) {}
        override fun onSaveLeftover(item: LeftoverItem, isNew: Boolean) {}
        override fun onMarkLeftoverStatus(item: LeftoverItem, status: LeftoverStatus) {}
        override fun onDeleteLeftover(item: LeftoverItem) {}
        override fun onMarkNotificationRead(notif: KitchenNotification) {}
        override fun onSaveNotificationPreferences(pref: NotificationPreference) {}
        override fun onAskAiPrompt(prompt: String) {}
    }

    @Test
    fun `extended user preferences round-trips through JSON and handles corrupt JSON safely`() {
        val original = ExtendedUserPreferences(
            phoneNumber = "+91 9876543210",
            preferredLanguage = "English",
            countryRegion = "India",
            dietaryStyle = "Vegan",
            customDietaryNote = "No onion",
            avoidIngredients = listOf("Mushroom", "Peanut"),
            preferredCuisines = listOf("Indian", "Italian"),
            spiceLevel = "Spicy",
            favoriteIngredients = listOf("Spinach", "Chickpeas"),
            dislikedIngredients = listOf("Okra"),
            cookingSkillLevel = "Intermediate",
            preferredCookMinutes = 30,
            defaultServings = 3,
            householdSize = 4,
            temperatureUnit = "C",
            kitchenEquipment = listOf("Air Fryer", "Pressure Cooker"),
            preferredMealTypes = listOf("Breakfast", "Dinner"),
            mealGoals = listOf("High Protein", "Reduce Food Waste"),
            customMealGoal = "Use leftovers fast",
            notifyCookingReminders = false,
            notifyRecipeRecommendations = true,
            notifyPromotional = false,
            textScaleMultiplier = 1.15f,
            reducedMotion = true,
        )

        val restored = ExtendedUserPreferences.fromJsonString(original.toJsonString())
        assertEquals(original, restored)

        val fallback = ExtendedUserPreferences.fromJsonString("{not valid json")
        assertEquals(ExtendedUserPreferences(), fallback)
    }

    @Test
    fun `pantry categories match standard food groups and normalize legacy categories`() {
        assertEquals(9, PantryCategories.defaults.size)
        assertTrue(PantryCategories.matches("Produce", "Vegetables"))
        assertTrue(PantryCategories.matches("Pantry", "Grains and cereals"))
        assertTrue(PantryCategories.matches("Dairy & Eggs", "Dairy"))
        assertTrue(PantryCategories.matches("Frozen", "Frozen food"))
        assertTrue(PantryCategories.matches("Spices", "Spices"))
        assertFalse(PantryCategories.matches("Dairy", "Spices"))
    }

    @Test
    fun `recommendation engine prioritizes selected ingredients and respects dietary and allergen exclusions`() {
        val veganSpinachRecipe = Recipe(
            id = "rec_palak",
            familyId = family.id,
            title = "Garlic Spinach Bowl",
            cuisine = "Indian",
            dietaryLabels = listOf("Vegan", "Vegetarian"),
            prepMinutes = 10,
            cookMinutes = 15,
            ingredients = listOf(
                RecipeIngredient(name = "Spinach", quantity = 200.0, unit = "g"),
                RecipeIngredient(name = "Garlic", quantity = 2.0, unit = "cloves"),
            ),
        )
        val peanutRecipe = Recipe(
            id = "rec_peanut",
            familyId = family.id,
            title = "Peanut Noodles",
            cuisine = "Asian",
            prepMinutes = 10,
            cookMinutes = 10,
            ingredients = listOf(
                RecipeIngredient(name = "Peanuts", quantity = 50.0, unit = "g"),
                RecipeIngredient(name = "Spinach", quantity = 100.0, unit = "g"),
            ),
        )
        val pantry = listOf(
            PantryItem(id = "p_spinach", name = "Spinach", quantity = 250.0, unit = "g", category = "Vegetables"),
            PantryItem(id = "p_garlic", name = "Garlic", quantity = 4.0, unit = "pcs", category = "Vegetables"),
        )

        val recs = SmartKitchenEngine.recommendRecipesForPlanner(
            recipes = listOf(peanutRecipe, veganSpinachRecipe),
            pantryItems = pantry,
            recentMealPlanItems = emptyList(),
            leftovers = emptyList(),
            avoidedOrAllergenTerms = listOf("Peanuts"),
            preferredDietaryStyle = "Vegan",
            preferredCuisines = listOf("Indian"),
            selectedIngredientNames = setOf("Spinach"),
        )

        assertTrue(recs.any { it.recipe.id == "rec_palak" })
        assertTrue(recs.none { it.recipe.id == "rec_peanut" })
        val palak = recs.first { it.recipe.id == "rec_palak" }
        assertTrue(palak.pantryMatchPercent >= 50)
    }

    @Test
    fun `kitchen home screen renders light theme greeting overview and triggers actions`() {
        var cookClicked = false
        var findRecipesClicked = false
        val today = SmartKitchenEngine.todayIso()
        val recipe = Recipe(
            id = "rec_home_1",
            familyId = family.id,
            title = "Dal Tadka",
            cuisine = "Indian",
            prepMinutes = 10,
            cookMinutes = 20,
            dietaryLabels = listOf("Vegetarian"),
            ingredients = listOf(RecipeIngredient(name = "Toor Dal", quantity = 1.0, unit = "cup")),
        )
        val pantry = listOf(
            PantryItem(id = "p_dal", name = "Toor Dal", quantity = 500.0, unit = "g", category = "Grains and cereals"),
        )
        val kitchenState = SmartKitchenUiState(
            activeFamily = family,
            currentUserId = "u_sharma",
            pantryItems = pantry,
            mealPlanItems = listOf(
                MealPlanItem(id = "m_today", familyId = family.id, dateIso = today, mealCategory = "Dinner", customTitle = "Dal Tadka"),
            ),
        )

        composeRule.setContent {
            FamilyFeastTheme(themeMode = "light") {
                KitchenHomeScreen(
                    workspaceState = workspaceState,
                    recipeState = RecipeUiState(recipes = listOf(recipe)),
                    kitchenState = kitchenState,
                    currentUserId = "u_sharma",
                    onOpenWorkspaceSwitcher = {},
                    onOpenProfile = {},
                    onOpenNotifications = {},
                    onCookWithWhatYouHave = { cookClicked = true },
                    onAskAiChef = {},
                    onScanIngredients = {},
                    onAddIngredient = {},
                    onFindRecipes = { findRecipesClicked = true },
                    onOpenShoppingList = {},
                    onOpenPantryFiltered = {},
                    onOpenPlanner = {},
                    onRecipeClick = {},
                    onToggleFavorite = {},
                    onAcceptInvitation = {},
                    onRejectInvitation = {},
                    onClearMessages = {},
                    bottomPadding = PaddingValues(0.dp),
                )
            }
        }

        composeRule.onNodeWithTag("home_dashboard_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("home_primary_cook_card").assertIsDisplayed()
        composeRule.onNodeWithText("Cook Now").performClick()
        assertTrue(cookClicked)
        composeRule.onNodeWithText("Find Recipes").performClick()
        assertTrue(findRecipesClicked)
    }

    @Test
    fun `smart kitchen overview supports pantry navigation and recommendation cook workflow`() {
        var navigatedSection: SmartKitchenSection? = null
        var quickFilter: String? = null
        val recipe = Recipe(
            id = "rec_sk_1",
            familyId = family.id,
            title = "Paneer Bhurji",
            prepMinutes = 10,
            cookMinutes = 15,
            ingredients = listOf(RecipeIngredient(name = "Paneer", quantity = 200.0, unit = "g")),
        )
        val state = SmartKitchenUiState(
            activeFamily = family,
            currentUserId = "u_sharma",
            currentUserRole = FamilyRole.OWNER,
            activeSection = SmartKitchenSection.OVERVIEW,
            pantryItems = listOf(
                PantryItem(id = "p1", name = "Paneer", quantity = 250.0, unit = "g", category = "Dairy"),
            ),
            recommendations = listOf(
                SmartRecipeRecommendation(
                    recipe = recipe,
                    score = 95,
                    pantryMatchPercent = 100,
                    matchedPantryIngredients = listOf("Paneer"),
                    expiringRescuedIngredients = emptyList(),
                    missingIngredients = emptyList(),
                    recentlyScheduledPenalty = false,
                    reason = "100% matched with your pantry",
                )
            ),
        )

        composeRule.setContent {
            FamilyFeastTheme(themeMode = "light") {
                SmartKitchenHubScreen(
                    workspaceState = workspaceState,
                    kitchenState = state,
                    callbacks = object : NoopCallbacks() {
                        override fun onSelectSection(section: SmartKitchenSection) { navigatedSection = section }
                        override fun onPantryQuickFilterChange(filter: String) { quickFilter = filter }
                    },
                    onOpenWorkspaceSwitcher = {},
                    bottomPadding = PaddingValues(0.dp),
                )
            }
        }

        composeRule.onNodeWithTag("smart_kitchen_hub_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Cook with what you have").assertIsDisplayed()
        composeRule.onNodeWithTag("kitchen_summary_available").performClick()
        assertEquals("all", quickFilter)
        assertEquals(SmartKitchenSection.PANTRY, navigatedSection)
    }

    @Test
    fun `pantry item form validates negative quantities cleanly`() {
        var saved: PantryItem? = null
        composeRule.setContent {
            FamilyFeastTheme(themeMode = "light") {
                PantryItemFormDialog(
                    title = "Add Pantry Ingredient",
                    currency = "INR",
                    initial = null,
                    onDismiss = {},
                    onSave = { saved = it },
                )
            }
        }

        composeRule.onNodeWithTag("pantry_name_input").performTextReplacement("Tomatoes")
        composeRule.onNodeWithText("Quantity").performTextReplacement("-5")
        composeRule.onNodeWithTag("confirm_pantry_save_btn").performClick()
        composeRule.onNodeWithText("Quantity must be 0 or greater.").assertIsDisplayed()
        assertEquals(null, saved)

        composeRule.onNodeWithText("Quantity").performTextReplacement("2")
        composeRule.onNodeWithTag("confirm_pantry_save_btn").performClick()
        assertEquals("Tomatoes", saved?.name)
        assertEquals(2.0, saved?.quantity ?: 0.0, 0.01)
    }

    @Test
    fun `recipe detail displays pantry ingredient availability and adds missing items to shopping list`() {
        var addedMissing: List<RecipeIngredient> = emptyList()
        val recipe = Recipe(
            id = "rec_det_1",
            familyId = family.id,
            title = "Lemon Pasta",
            prepMinutes = 10,
            cookMinutes = 15,
            servings = 2.0,
            ingredients = listOf(
                RecipeIngredient(id = "i1", name = "Spaghetti", quantity = 200.0, unit = "g"),
                RecipeIngredient(id = "i2", name = "Lemon", quantity = 1.0, unit = "pcs"),
            ),
            steps = listOf(RecipeStep(id = "s1", stepNumber = 1, instruction = "Boil pasta and toss with lemon.")),
        )
        val pantry = listOf(
            PantryItem(id = "p_spag", name = "Spaghetti", quantity = 500.0, unit = "g", category = "Grains and cereals"),
        )

        composeRule.setContent {
            FamilyFeastTheme(themeMode = "light") {
                RecipeDetailScreen(
                    recipe = recipe,
                    familyName = family.name,
                    media = emptyList(),
                    versions = emptyList(),
                    collections = emptyList(),
                    isFavorited = false,
                    canEdit = true,
                    canDelete = true,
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
                    pantryItems = pantry,
                    onAddMissingToShoppingList = { missing, _ -> addedMissing = missing },
                )
            }
        }

        composeRule.onNodeWithText("In Pantry").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Missing").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("add_missing_ingredients_button").performScrollTo().performClick()
        assertEquals(1, addedMissing.size)
        assertEquals("Lemon", addedMissing.first().name)
    }

    @Test
    fun `settings screen navigates to dietary and appearance subpages and saves updates`() {
        var savedDietary: Pair<List<String>, List<String>>? = null
        var savedTheme: String? = null
        var savedExtPrefs: ExtendedUserPreferences? = null

        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                SettingsScreen(
                    uiState = workspaceState,
                    onSavePreferences = { _, _, theme -> savedTheme = theme },
                    onOpenWorkspaceSwitcher = {},
                    onSignOutClick = {},
                    onClearMessages = {},
                    bottomPadding = PaddingValues(0.dp),
                    onSaveDietaryPreferences = { tags, allergens, ext ->
                        savedDietary = tags to allergens
                        savedExtPrefs = ext
                    },
                    onSaveExtendedPreferences = { savedExtPrefs = it },
                )
            }
        }

        composeRule.onNodeWithTag("account_settings_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("account_settings_screen")
            .performScrollToNode(hasTestTag("settings_row_dietary"))
        composeRule.onNodeWithTag("settings_row_dietary").performClick()
        composeRule.onNodeWithTag("diet_style_vegan").performClick()
        composeRule.onNodeWithTag("settings_subpage_list")
            .performScrollToNode(hasTestTag("save_dietary_preferences_button"))
        composeRule.onNodeWithTag("save_dietary_preferences_button").performClick()
        assertTrue(savedDietary?.first?.contains("Vegan") == true)
        assertEquals("Vegan", savedExtPrefs?.dietaryStyle)

        composeRule.onNodeWithTag("settings_subpage_back").performClick()
        composeRule.onNodeWithTag("account_settings_screen")
            .performScrollToNode(hasTestTag("settings_row_appearance"))
        composeRule.onNodeWithTag("settings_row_appearance").performClick()
        composeRule.onNodeWithTag("theme_light_chip").performClick()
        composeRule.onNodeWithText("Appearance & Accessibility").assertIsDisplayed()
        assertEquals("light", savedTheme)
    }
}
