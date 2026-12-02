package com.example

import com.example.ai.AiAssistantViewModel
import com.example.ai.AiContextBuilder
import com.example.ai.AiDraftStatus
import com.example.ai.AiIngredientDraft
import com.example.ai.AiInvalidOutputException
import com.example.ai.AiMealSuggestion
import com.example.ai.AiMessageRecord
import com.example.ai.AiModelConfig
import com.example.ai.AiProposalDecision
import com.example.ai.AiProposedAction
import com.example.ai.AiProposedActionType
import com.example.ai.AiProvider
import com.example.ai.AiProviderRequest
import com.example.ai.AiProviderResponse
import com.example.ai.AiRateLimiter
import com.example.ai.AiRecipeDraft
import com.example.ai.AiRepository
import com.example.ai.AiResponseValidator
import com.example.ai.AiShoppingProposalItem
import com.example.ai.AiStepDraft
import com.example.ai.AiStructuredTurnOutput
import com.example.ai.AiToolCallRequest
import com.example.ai.AiToolRegistry
import com.example.ai.FieldProvenance
import com.example.ai.PantryItem
import com.example.data.model.FamilyRole
import com.example.data.model.FamilyWorkspace
import com.example.data.model.Recipe
import com.example.data.model.RecipeDraftInput
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeStatus
import com.example.data.model.RecipeStep
import com.example.data.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Deterministic Phase 4 AI Kitchen Agent verification suite.
 * Uses a test-only [FakeAiProvider] to exercise conversation orchestration, tool execution,
 * manual-edit lock preservation, photo OCR uncertainty handling, voice modality, RBAC,
 * family isolation, rate limits, allergy safety disclaimers, and approval/rejection workflows.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiPhase4EngineTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeAiProvider(
        private val responses: ArrayDeque<Result<AiStructuredTurnOutput>>,
        override val config: AiModelConfig = AiModelConfig(),
    ) : AiProvider {
        val capturedRequests = mutableListOf<AiProviderRequest>()

        override suspend fun generateStructuredTurn(request: AiProviderRequest): AiProviderResponse {
            capturedRequests.add(request)
            val next = responses.removeFirstOrNull()
                ?: Result.failure(IllegalStateException("No scripted test response left"))
            val output = next.getOrThrow()
            return AiProviderResponse(
                rawJson = "{}",
                structured = output,
                promptTokens = 120,
                completionTokens = 85,
                latencyMs = 45L,
                providerId = "test_fake_provider",
                modelName = config.chatModelName,
            )
        }
    }

    private val familyA = FamilyWorkspace(
        id = "fam_alpha",
        name = "Alpha Kitchen",
        ownerId = "u_alice",
        memberUids = listOf("u_alice", "u_viewer"),
        memberCount = 2L,
    )

    private val familyB = FamilyWorkspace(
        id = "fam_beta",
        name = "Beta Kitchen",
        ownerId = "u_alice",
        memberUids = listOf("u_alice"),
        memberCount = 1L,
    )

    private val profileAlice = UserProfile(
        userId = "u_alice",
        displayName = "Alice",
        unitSystem = "metric",
        dietaryTags = listOf("Vegetarian"),
        allergens = listOf("Peanuts"),
    )

    private val paneerRecipeA = Recipe(
        id = "rec_paneer_a",
        familyId = "fam_alpha",
        title = "Mom's Spicy Paneer",
        shortDescription = "Smoky tomato-onion gravy with fresh paneer.",
        cuisine = "Indian",
        mealCategory = "Dinner",
        prepMinutes = 15,
        cookMinutes = 20,
        totalMinutes = 35,
        servings = 4.0,
        difficulty = "Easy",
        ingredients = listOf(
            RecipeIngredient(id = "i1", name = "Paneer", quantity = 400.0, unit = "g"),
            RecipeIngredient(id = "i2", name = "Tomato", quantity = 3.0, unit = "pieces"),
            RecipeIngredient(id = "i3", name = "Garam Masala", quantity = 1.0, unit = "tsp"),
        ),
        steps = listOf(
            RecipeStep(id = "s1", stepNumber = 1, instruction = "Sauté aromatics and spices.", durationMinutes = 8),
            RecipeStep(id = "s2", stepNumber = 2, instruction = "Simmer paneer cubes in gravy.", durationMinutes = 12),
        ),
        tags = listOf("spicy", "family-favorite"),
        dietaryLabels = listOf("Vegetarian"),
        status = RecipeStatus.PUBLISHED.wireValue,
    )

    private val draftRecipeA = Recipe(
        id = "rec_secret_draft_a",
        familyId = "fam_alpha",
        title = "Secret Birthday Cake Draft",
        status = RecipeStatus.DRAFT.wireValue,
    )

    private val soupRecipeB = Recipe(
        id = "rec_soup_b",
        familyId = "fam_beta",
        title = "Beta Family Lentil Soup",
        status = RecipeStatus.PUBLISHED.wireValue,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `conversational recipe creation populates draft, locks manual edits, and never overwrites them on later turns`() = runTest {
        val turn1 = AiStructuredTurnOutput(
            assistantMessage = "I've started Mom's Spicy Paneer! I left the chili amount blank so I don't guess.",
            followUpQuestion = "How many grams of paneer does Mom usually use?",
            intent = "create_recipe",
            draftStatus = AiDraftStatus.COLLECTING,
            recipeDraftPatch = AiRecipeDraft(
                title = "Mom's Spicy Paneer",
                cuisine = "Indian",
                mealCategory = "Dinner",
                servings = 4.0,
                ingredients = listOf(
                    AiIngredientDraft(name = "Paneer", quantity = null, unit = "g", provenance = FieldProvenance.INFERRED),
                ),
                fieldProvenance = mapOf(
                    "title" to FieldProvenance.USER_PROVIDED,
                    "cuisine" to FieldProvenance.INFERRED,
                    "servings" to FieldProvenance.AI_SUGGESTED,
                ),
            ),
        )
        val turn2 = AiStructuredTurnOutput(
            assistantMessage = "Updated with cooking steps!",
            intent = "edit_draft",
            draftStatus = AiDraftStatus.READY_FOR_REVIEW,
            recipeDraftPatch = AiRecipeDraft(
                title = "AI Tried To Rename This",
                servings = 2.0,
                steps = listOf(AiStepDraft(stepNumber = 1, instruction = "Cook spices and paneer for 15 minutes.")),
            ),
        )

        val provider = FakeAiProvider(ArrayDeque(listOf(Result.success(turn1), Result.success(turn2))))
        val vm = AiAssistantViewModel("u_alice", AiRepository(null), provider)
        vm.bindWorkspace(familyA, profileAlice, FamilyRole.OWNER, listOf(paneerRecipeA), emptyList())
        advanceUntilIdle()

        // Turn 1: conversational creation
        vm.sendMessage("Add Mom's spicy paneer recipe")
        advanceUntilIdle()

        val afterTurn1 = vm.uiState.value
        assertEquals(2, afterTurn1.messages.size)
        assertEquals("Mom's Spicy Paneer", afterTurn1.activeDraft?.title)
        assertEquals(FieldProvenance.USER_PROVIDED, afterTurn1.activeDraft?.fieldProvenance?.get("title"))
        assertNull(afterTurn1.activeDraft?.ingredients?.first()?.quantity)

        // User manually edits title and servings -> both fields become locked
        vm.updateDraftTitle("Nani's Heirloom Paneer")
        vm.updateDraftServings(6.0)
        advanceUntilIdle()
        assertTrue("title" in vm.uiState.value.activeDraft!!.manuallyEditedFields)
        assertTrue("servings" in vm.uiState.value.activeDraft!!.manuallyEditedFields)

        // Turn 2: AI attempts to send different title & servings -> MUST NOT overwrite locked user edits!
        vm.sendMessage("Add the simmering step please")
        advanceUntilIdle()

        val afterTurn2 = vm.uiState.value.activeDraft!!
        assertEquals("Nani's Heirloom Paneer", afterTurn2.title)
        assertEquals(6.0, afterTurn2.servings)
        assertEquals(1, afterTurn2.steps.size)
        assertEquals(FieldProvenance.CONFIRMED_BY_USER, afterTurn2.fieldProvenance["title"])
    }

    @Test
    fun `photo OCR extraction preserves raw text, uncertainty flags, and image provenance`() = runTest {
        val rawJson = """
            {
              "assistantMessage": "I read Grandma's recipe card. One measurement was smudged so I flagged it for you.",
              "intent": "photo_extract",
              "draftStatus": "ready_for_review",
              "extractedRawText": "Grandma's Apple Pie\n4 apples\n?? tbsp cinnamon\nBake 40 min",
              "uncertainFields": ["cinnamon quantity illegible on card"],
              "recipeDraft": {
                "title": "Grandma's Apple Pie",
                "mealCategory": "Dessert",
                "cookMinutes": 40,
                "ingredients": [
                  {"name": "Apples", "quantity": 4, "unit": "pieces", "provenance": "extracted_from_image"},
                  {"name": "Cinnamon", "quantity": null, "unit": "tbsp", "provenance": "extracted_from_image", "uncertainNote": "Smudged handwriting"}
                ],
                "steps": [
                  {"stepNumber": 1, "instruction": "Bake for 40 minutes.", "durationMinutes": 40, "provenance": "extracted_from_image"}
                ]
              }
            }
        """.trimIndent()

        val parsed = AiResponseValidator.parseAndValidate(
            rawJson = rawJson,
            defaultProvenance = FieldProvenance.EXTRACTED_FROM_IMAGE,
        ).getOrThrow()

        assertEquals("Grandma's Apple Pie", parsed.recipeDraftPatch?.title)
        assertEquals(FieldProvenance.EXTRACTED_FROM_IMAGE, parsed.recipeDraftPatch?.fieldProvenance?.get("title"))
        assertNull(parsed.recipeDraftPatch?.ingredients?.get(1)?.quantity)
        assertTrue(parsed.extractedRawText.contains("?? tbsp cinnamon"))
        assertEquals(1, parsed.uncertainFields.size)
    }

    @Test
    fun `voice modality tags message accurately and supports recipe creation`() = runTest {
        val turn = AiStructuredTurnOutput(
            assistantMessage = "Got your voice dictation for Garlic Pasta!",
            intent = "create_recipe",
            draftStatus = AiDraftStatus.COLLECTING,
            recipeDraftPatch = AiRecipeDraft(title = "Quick Garlic Pasta"),
        )
        val provider = FakeAiProvider(ArrayDeque(listOf(Result.success(turn))))
        val vm = AiAssistantViewModel("u_alice", AiRepository(null), provider)
        vm.bindWorkspace(familyA, profileAlice, FamilyRole.EDITOR, emptyList(), emptyList())
        advanceUntilIdle()

        vm.sendMessage("Make quick garlic pasta with olive oil and chili flakes", modality = "voice")
        advanceUntilIdle()

        val userMsg = vm.uiState.value.messages.first()
        assertEquals("voice", userMsg.inputModality)
        assertEquals("Quick Garlic Pasta", vm.uiState.value.activeDraft?.title)
    }

    @Test
    fun `tool registry executes search, pantry, scaling, meal suggestions, shopping proposals, and blocks forbidden tools`() {
        val pantry = listOf(
            PantryItem(id = "p1", familyId = "fam_alpha", name = "Paneer", quantity = 500.0, unit = "g"),
            PantryItem(id = "p2", familyId = "fam_alpha", name = "Tomato", quantity = 4.0, unit = "pieces"),
        )
        val ctx = AiContextBuilder.buildAuthorizedContext(
            family = familyA,
            profile = profileAlice,
            userId = "u_alice",
            role = FamilyRole.OWNER,
            recipes = listOf(paneerRecipeA, soupRecipeB), // soupRecipeB is from fam_beta and MUST be filtered out!
            collections = emptyList(),
            pantryItems = pantry,
        )

        // Cross-family recipe is strictly excluded from context
        assertEquals(1, ctx.recipes.size)
        assertEquals("rec_paneer_a", ctx.recipes.first().id)

        // 1. search_recipes
        val searchOut = AiToolRegistry.executeTool(
            AiToolCallRequest("search_recipes", mapOf("query" to "paneer")),
            ctx, "conv_1", null,
        )
        assertTrue(searchOut.result.success)
        assertEquals(listOf("rec_paneer_a"), searchOut.result.matchedRecipeIds)
        assertTrue(searchOut.result.mealSuggestions.first().isExistingFamilyRecipe)

        // 2. read_pantry_inventory & find_recipes_by_ingredients
        val pantryOut = AiToolRegistry.executeTool(AiToolCallRequest("read_pantry_inventory"), ctx, "conv_1", null)
        assertTrue(pantryOut.result.structuredData.contains("Paneer"))

        val byIngOut = AiToolRegistry.executeTool(
            AiToolCallRequest("find_recipes_by_ingredients", mapOf("ingredients" to "paneer, tomato")),
            ctx, "conv_1", null,
        )
        assertEquals(listOf("rec_paneer_a"), byIngOut.result.matchedRecipeIds)

        // 3. scale_recipe_servings (4 -> 8 doubles 400g -> 800g)
        val scaleOut = AiToolRegistry.executeTool(
            AiToolCallRequest("scale_recipe_servings", mapOf("recipeId" to "rec_paneer_a", "targetServings" to "8")),
            ctx, "conv_1", null,
        )
        assertTrue(scaleOut.result.success)
        assertTrue(scaleOut.result.structuredData.contains("800 g Paneer"))

        // 4. generate_shopping_list_proposal
        val shopOut = AiToolRegistry.executeTool(
            AiToolCallRequest("generate_shopping_list_proposal", mapOf("recipeId" to "rec_paneer_a", "targetServings" to "8")),
            ctx, "conv_1", null,
        )
        assertTrue(shopOut.result.success)
        assertEquals(3, shopOut.result.shoppingProposals.size)
        assertEquals(800.0, shopOut.result.shoppingProposals.first { it.name == "Paneer" }.quantity)

        // 5. Unapproved add_approved_shopping_items MUST be denied
        val unapprovedShop = AiToolRegistry.executeTool(
            AiToolCallRequest("add_approved_shopping_items"),
            ctx, "conv_1", null,
            userExplicitlyApproved = false,
        )
        assertFalse(unapprovedShop.result.authorized)
        assertEquals("denied", unapprovedShop.actionLog.actionStatus)

        // 6. Forbidden destructive tools MUST be denied
        val deleteAttempt = AiToolRegistry.executeTool(
            AiToolCallRequest("delete_recipe", mapOf("recipeId" to "rec_paneer_a")),
            ctx, "conv_1", null,
        )
        assertFalse(deleteAttempt.result.authorized)
        assertEquals("denied", deleteAttempt.actionLog.actionStatus)
    }

    @Test
    fun `viewer role cannot view drafts, create drafts, or generate shopping proposals`() {
        val viewerCtx = AiContextBuilder.buildAuthorizedContext(
            family = familyA,
            profile = profileAlice,
            userId = "u_viewer",
            role = FamilyRole.VIEWER,
            recipes = listOf(paneerRecipeA, draftRecipeA),
            collections = emptyList(),
            pantryItems = emptyList(),
        )
        // Viewer only sees published recipes
        assertEquals(1, viewerCtx.recipes.size)
        assertEquals("rec_paneer_a", viewerCtx.recipes.first().id)

        // Viewer CAN search published recipes
        val searchOut = AiToolRegistry.executeTool(
            AiToolCallRequest("search_recipes", mapOf("query" to "paneer")),
            viewerCtx, "conv_v", null,
        )
        assertTrue(searchOut.result.authorized)

        // Viewer CANNOT create recipe drafts or propose shopping writes
        val draftOut = AiToolRegistry.executeTool(
            AiToolCallRequest("create_recipe_draft", mapOf("title" to "Unauthorized")),
            viewerCtx, "conv_v", null,
        )
        assertFalse(draftOut.result.authorized)
        assertEquals("denied", draftOut.actionLog.actionStatus)

        val shopOut = AiToolRegistry.executeTool(
            AiToolCallRequest("generate_shopping_list_proposal", mapOf("recipeId" to "rec_paneer_a")),
            viewerCtx, "conv_v", null,
        )
        assertFalse(shopOut.result.authorized)
    }

    @Test
    fun `explicit approve and reject workflow enforces human confirmation before mutating state`() = runTest {
        val proposedItems = listOf(
            AiShoppingProposalItem("Paneer", 400.0, "g", sourceRecipeId = "rec_paneer_a", sourceRecipeTitle = "Mom's Spicy Paneer")
        )
        val turn = AiStructuredTurnOutput(
            assistantMessage = "Here is the shopping list proposal for Mom's Spicy Paneer.",
            intent = "shopping",
            proposedAction = AiProposedAction(
                id = "prop_shop_1",
                type = AiProposedActionType.ADD_SHOPPING_ITEMS,
                title = "Add 1 item to Shopping List",
                summary = "Paneer 400 g",
                shoppingItems = proposedItems,
            ),
        )
        val provider = FakeAiProvider(ArrayDeque(listOf(Result.success(turn))))
        val repo = AiRepository(null)
        val vm = AiAssistantViewModel("u_alice", repo, provider)
        vm.bindWorkspace(familyA, profileAlice, FamilyRole.OWNER, listOf(paneerRecipeA), emptyList())
        advanceUntilIdle()

        vm.sendMessage("Create a shopping list for Mom's Spicy Paneer")
        advanceUntilIdle()

        val msg = vm.uiState.value.messages.last()
        assertEquals(AiProposalDecision.PENDING, msg.proposedAction?.decision)

        // Reject first on a copy check -> no shopping callback fired
        var shoppingAddedCount = 0
        val proposed = msg.proposedAction!!
        vm.rejectProposedAction(msg.id, proposed)
        advanceUntilIdle()
        assertEquals(AiProposalDecision.REJECTED, vm.uiState.value.messages.last().proposedAction?.decision)
        assertEquals(0, shoppingAddedCount)

        // Approve on a fresh proposal -> shopping callback fires and action log records approved
        vm.approveProposedAction(
            messageId = msg.id,
            action = proposed,
            onPersistRecipe = { _: RecipeDraftInput, _ -> },
            onAddShoppingItems = { items, onDone ->
                shoppingAddedCount = items.size
                onDone()
            },
            onSavePreference = { _, _ -> },
        )
        advanceUntilIdle()
        assertEquals(1, shoppingAddedCount)
        assertEquals(AiProposalDecision.APPROVED, vm.uiState.value.messages.last().proposedAction?.decision)
    }

    @Test
    fun `switching family workspace clears prior conversations and drafts immediately`() = runTest {
        val turn = AiStructuredTurnOutput(
            assistantMessage = "Started Alpha draft!",
            recipeDraftPatch = AiRecipeDraft(title = "Alpha Secret Dish"),
        )
        val provider = FakeAiProvider(ArrayDeque(listOf(Result.success(turn))))
        val vm = AiAssistantViewModel("u_alice", AiRepository(null), provider)
        vm.bindWorkspace(familyA, profileAlice, FamilyRole.OWNER, listOf(paneerRecipeA), emptyList())
        advanceUntilIdle()

        vm.sendMessage("Create Alpha Secret Dish")
        advanceUntilIdle()
        assertEquals("Alpha Secret Dish", vm.uiState.value.activeDraft?.title)
        assertEquals(2, vm.uiState.value.messages.size)

        // Switch to Family B -> Alpha messages & draft MUST vanish instantly
        vm.bindWorkspace(familyB, profileAlice, FamilyRole.OWNER, listOf(soupRecipeB), emptyList())
        advanceUntilIdle()
        assertNull(vm.uiState.value.activeDraft)
        assertTrue(vm.uiState.value.messages.isEmpty())
        assertEquals("fam_beta", vm.uiState.value.activeFamily?.id)
    }

    @Test
    fun `provider failure offers retry recovery and malformed JSON is rejected`() = runTest {
        // Malformed JSON validation test
        val badResult = AiResponseValidator.parseAndValidate("NOT VALID JSON {")
        assertTrue(badResult.isFailure)
        assertTrue(badResult.exceptionOrNull() is AiInvalidOutputException)

        // Provider failure -> retry succeeds
        val okTurn = AiStructuredTurnOutput(assistantMessage = "Recovered on retry!")
        val provider = FakeAiProvider(
            ArrayDeque(
                listOf(
                    Result.failure(RuntimeException("Transient network timeout")),
                    Result.success(okTurn),
                )
            )
        )
        val vm = AiAssistantViewModel("u_alice", AiRepository(null), provider)
        vm.bindWorkspace(familyA, profileAlice, FamilyRole.OWNER, emptyList(), emptyList())
        advanceUntilIdle()

        vm.sendMessage("Help me make dal")
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.errorMessage)
        assertNotNull(vm.uiState.value.lastFailedTurn)

        vm.retryLastFailedTurn()
        advanceUntilIdle()
        assertNull(vm.uiState.value.errorMessage)
        assertNull(vm.uiState.value.lastFailedTurn)
        assertEquals("Recovered on retry!", vm.uiState.value.messages.last().content)
    }

    @Test
    fun `allergy disclaimer is enforced automatically and rate limits block excess requests`() {
        val raw = """{"assistantMessage": "You can swap peanut butter for sunflower seed butter."}"""
        val parsed = AiResponseValidator.parseAndValidate(
            rawJson = raw,
            userContextText = "My son has a severe peanut allergy, what can I use?",
        ).getOrThrow()

        assertTrue(parsed.allergyDisclaimerApplied)
        assertTrue(parsed.assistantMessage.contains("cannot guarantee", ignoreCase = true))

        // Rate limiter test (hourly + daily vision caps)
        val limiter = AiRateLimiter(
            config = AiModelConfig(maxHourlyRequestsPerUser = 2, maxDailyRequestsPerUser = 5, maxDailyVisionRequests = 1),
            nowProvider = { 1_000_000L },
        )
        assertTrue(limiter.checkAndConsume("u1", isVision = true).isSuccess)
        // Second vision request blocked by daily vision cap
        assertTrue(limiter.checkAndConsume("u1", isVision = true).isFailure)
        // Second non-vision request succeeds (total 2/2 hourly)
        assertTrue(limiter.checkAndConsume("u1", isVision = false).isSuccess)
        // Third request blocked by hourly cap
        assertTrue(limiter.checkAndConsume("u1", isVision = false).isFailure)
        assertEquals(0, limiter.remainingHourly("u1"))
    }

    @Test
    fun `rolling context window condenses older messages to control prompt size`() {
        val messages = (1..16).map { i ->
            AiMessageRecord(id = "m_$i", role = if (i % 2 == 1) "user" else "assistant", content = "Turn $i content")
        }
        val (summary, recent) = AiContextBuilder.buildWindowedHistory(messages, existingSummary = "", maxRecent = 10)
        assertEquals(10, recent.size)
        assertEquals("m_7", recent.first().id)
        assertTrue(summary.contains("Turn 1 content"))
    }
}
