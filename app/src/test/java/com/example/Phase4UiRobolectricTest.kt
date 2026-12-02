package com.example

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.ai.AiAssistantUiState
import com.example.ai.AiDraftStatus
import com.example.ai.AiIngredientDraft
import com.example.ai.AiMealSuggestion
import com.example.ai.AiMessageRecord
import com.example.ai.AiProposedAction
import com.example.ai.AiProposedActionType
import com.example.ai.AiRecipeDraft
import com.example.ai.AiShoppingProposalItem
import com.example.ai.AiStepDraft
import com.example.ai.FieldProvenance
import com.example.data.model.FamilyRole
import com.example.data.model.FamilyWorkspace
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AiDraftEditorCallbacks
import com.example.ui.screens.AiLiveDraftPanel
import com.example.ui.theme.FamilyFeastTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class Phase4UiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val family = FamilyWorkspace(
        id = "fam_ui",
        name = "Patel Kitchen",
        ownerId = "u_alice",
        memberUids = listOf("u_alice"),
        memberCount = 1L,
    )

    private val noopDraftCallbacks = object : AiDraftEditorCallbacks {
        override fun onTitleChange(value: String) {}
        override fun onDescriptionChange(value: String) {}
        override fun onCuisineChange(value: String) {}
        override fun onCategoryChange(value: String) {}
        override fun onPrepMinutesChange(value: Int?) {}
        override fun onCookMinutesChange(value: Int?) {}
        override fun onServingsChange(value: Double?) {}
        override fun onDifficultyChange(value: String) {}
        override fun onStoryChange(value: String) {}
        override fun onSourceChange(value: String) {}
        override fun onTagsChange(tags: List<String>) {}
        override fun onDietaryChange(labels: List<String>) {}
        override fun onAddIngredient(name: String, quantity: Double?, unit: String, prepNote: String) {}
        override fun onUpdateIngredient(index: Int, updated: AiIngredientDraft) {}
        override fun onRemoveIngredient(index: Int) {}
        override fun onAddStep(instruction: String, durationMinutes: Int?) {}
        override fun onUpdateStep(index: Int, instruction: String, durationMinutes: Int?) {}
        override fun onRemoveStep(index: Int) {}
        override fun onDiscardDraft() {}
        override fun onSaveAsDraft() {}
        override fun onApproveAndPublish() {}
    }

    @Test
    fun `assistant screen renders cookbook vs AI suggestion badges and handles action approval`() {
        var approvedActionId: String? = null
        var openedRecipeId: String? = null

        val assistantMsg = AiMessageRecord(
            id = "m_resp",
            role = "assistant",
            content = "Here are dinner ideas for tonight.",
            toolNames = listOf("generate_meal_suggestions"),
            mealSuggestions = listOf(
                AiMealSuggestion(
                    title = "Mom's Spicy Paneer",
                    description = "From your family cookbook",
                    estimatedMinutes = 30,
                    servings = 4.0,
                    isExistingFamilyRecipe = true,
                    existingRecipeId = "rec_1",
                ),
                AiMealSuggestion(
                    title = "Lemon Herb Chickpea Bowl",
                    description = "Fresh new idea",
                    estimatedMinutes = 20,
                    servings = 4.0,
                    isExistingFamilyRecipe = false,
                ),
            ),
            proposedAction = AiProposedAction(
                id = "prop_1",
                type = AiProposedActionType.ADD_SHOPPING_ITEMS,
                title = "Add Paneer to Shopping List",
                summary = "Requires your approval",
                shoppingItems = listOf(AiShoppingProposalItem("Paneer", 400.0, "g")),
            ),
        )

        val state = AiAssistantUiState(
            activeFamily = family,
            currentUserRole = FamilyRole.OWNER,
            messages = listOf(assistantMsg),
            remainingHourlyQuota = 29,
            sessionPromptTokens = 100,
            sessionCompletionTokens = 80,
        )

        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                AiAssistantScreen(
                    uiState = state,
                    isMutatingRecipe = false,
                    draftCallbacks = noopDraftCallbacks,
                    onSendMessage = { _, _ -> },
                    onRetryLastFailed = {},
                    onAttachPhotos = {},
                    onRemovePhoto = {},
                    onVoiceLanguageChange = {},
                    onVoiceListeningChange = {},
                    onVoiceTranscriptChange = {},
                    onClearVoiceTranscript = {},
                    onStartNewConversation = {},
                    onSelectConversation = {},
                    onDeleteConversation = {},
                    onClearActiveConversation = {},
                    onOpenCookbookRecipe = { openedRecipeId = it },
                    onApproveProposedAction = { _, act -> approvedActionId = act.id },
                    onRejectProposedAction = { _, _ -> },
                    onAddPantryItem = { _, _, _ -> },
                    onRemovePantryItem = {},
                    onClearMessages = {},
                    bottomPadding = PaddingValues(0.dp),
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("IN YOUR COOKBOOK").assertIsDisplayed()
        composeRule.onNodeWithText("NEW AI IDEA").assertIsDisplayed()

        composeRule.onNodeWithTag("meal_suggestion_cookbook").performClick()
        assertEquals("rec_1", openedRecipeId)

        composeRule.onNodeWithTag("ai_proposal_approve_btn").performClick()
        assertEquals("prop_1", approvedActionId)
    }

    @Test
    fun `live draft panel displays provenance badges, OCR uncertainty card, and triggers explicit save`() {
        var saveDraftClicked = false
        var publishClicked = false

        val draft = AiRecipeDraft(
            title = "Grandma's Apple Pie",
            cuisine = "American",
            mealCategory = "Dessert",
            servings = 6.0,
            status = AiDraftStatus.READY_FOR_REVIEW,
            ingredients = listOf(
                AiIngredientDraft(name = "Apples", quantity = 4.0, unit = "pieces", provenance = FieldProvenance.EXTRACTED_FROM_IMAGE),
            ),
            steps = listOf(
                AiStepDraft(stepNumber = 1, instruction = "Bake at 180C for 40 minutes.", provenance = FieldProvenance.EXTRACTED_FROM_IMAGE),
            ),
            fieldProvenance = mapOf("title" to FieldProvenance.CONFIRMED_BY_USER),
            manuallyEditedFields = setOf("title"),
            uncertainFields = listOf("Cinnamon amount smudged"),
            extractedRawText = "Grandma's Apple Pie - 4 apples",
        )

        val callbacks = object : AiDraftEditorCallbacks by noopDraftCallbacks {
            override fun onSaveAsDraft() { saveDraftClicked = true }
            override fun onApproveAndPublish() { publishClicked = true }
        }

        composeRule.setContent {
            FamilyFeastTheme(themeMode = "dark") {
                AiLiveDraftPanel(
                    draft = draft,
                    canEdit = true,
                    isMutating = false,
                    callbacks = callbacks,
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_draft_uncertainty_card").assertIsDisplayed()
        composeRule.onNodeWithText("Edited").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_draft_save_draft_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("ai_draft_publish_btn").performScrollTo().performClick()

        assertTrue(saveDraftClicked)
        assertTrue(publishClicked)
    }
}
