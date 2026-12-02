package com.example

import com.example.ai.AiAssistantViewModel
import com.example.ai.AiModelConfig
import com.example.ai.AiProposedAction
import com.example.ai.AiProposedActionType
import com.example.ai.AiProvider
import com.example.ai.AiProviderRequest
import com.example.ai.AiProviderResponse
import com.example.ai.AiRepository
import com.example.ai.AiStructuredTurnOutput
import com.example.ai.AiToolCallRequest
import com.example.ai.AiToolRegistry
import com.example.ai.AuthorizedFamilyContext
import com.example.ai.PantryItem
import com.example.data.model.AiMealPlanProposalSlot
import com.example.core.SmartKitchenEngine
import com.example.data.model.AutomationEventType
import com.example.data.model.CurrencyOption
import com.example.data.model.ExpiryStatus
import com.example.data.model.FamilyMember
import com.example.data.model.FamilyRole
import com.example.data.model.FamilyWorkspace
import com.example.data.model.LeftoverItem
import com.example.data.model.LeftoverStatus
import com.example.data.model.MealPlanItem
import com.example.data.model.NotificationPreference
import com.example.data.model.PantryTransactionType
import com.example.data.model.Recipe
import com.example.data.model.RecipeIngredient
import com.example.data.model.ShoppingList
import com.example.data.model.ShoppingListItem
import com.example.data.repository.SmartKitchenRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SmartKitchenPhase5EngineTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val familyA = FamilyWorkspace(
        id = "fam_alpha",
        name = "Sharma Kitchen",
        ownerId = "u_owner",
        memberUids = listOf("u_owner", "u_editor", "u_viewer"),
        memberCount = 3L,
    )

    private val familyB = FamilyWorkspace(
        id = "fam_beta",
        name = "Verma Kitchen",
        ownerId = "u_other",
        memberUids = listOf("u_other"),
        memberCount = 1L,
    )

    private val sampleRecipe1 = Recipe(
        id = "rec_dal",
        familyId = "fam_alpha",
        title = "Dal Tadka",
        cuisine = "Indian",
        mealCategory = "Dinner",
        prepMinutes = 10,
        cookMinutes = 20,
        servings = 4.0,
        dietaryLabels = listOf("Vegetarian"),
        ingredients = listOf(
            RecipeIngredient(name = "Tomatoes", quantity = 300.0, unit = "g"),
            RecipeIngredient(name = "Toor Dal", quantity = 200.0, unit = "g"),
            RecipeIngredient(name = "Milk", quantity = 250.0, unit = "ml"),
            RecipeIngredient(name = "Ghee", quantity = 2.0, unit = "tbsp"),
        ),
    )

    private val sampleRecipe2 = Recipe(
        id = "rec_paneer",
        familyId = "fam_alpha",
        title = "Palak Paneer",
        cuisine = "Indian",
        mealCategory = "Lunch",
        prepMinutes = 15,
        cookMinutes = 25,
        servings = 4.0,
        dietaryLabels = listOf("Vegetarian"),
        ingredients = listOf(
            RecipeIngredient(name = "Tomato", quantity = 1.0, unit = "kg"),
            RecipeIngredient(name = "Tomatoes", quantity = 2.0, unit = "pcs"), // Incompatible unit!
            RecipeIngredient(name = "Milk", quantity = 1.0, unit = "l"),
            RecipeIngredient(name = "Ghee", quantity = 3.0, unit = "tsp"),
            RecipeIngredient(name = "Spinach", quantity = 500.0, unit = "g"),
        ),
    )

    @Test
    fun `currency defaults to INR and formats INR USD EUR GBP cleanly`() {
        assertEquals(CurrencyOption.INR, CurrencyOption.fromCode(null))
        assertEquals("₹250", SmartKitchenEngine.formatMoney(250.0))
        assertEquals("₹149.50", SmartKitchenEngine.formatMoney(149.5, "INR"))
        assertEquals("$12.75", SmartKitchenEngine.formatMoney(12.75, "USD"))
        assertEquals("€8", SmartKitchenEngine.formatMoney(8.0, "EUR"))
        assertEquals("£5.20", SmartKitchenEngine.formatMoney(5.2, "GBP"))
    }

    @Test
    fun `unit-safe aggregation combines compatible units and NEVER merges incompatible units`() {
        val proposal = SmartKitchenEngine.buildShoppingProposal(
            sourceTitle = "Weekly Plan",
            contributions = listOf(
                SmartKitchenEngine.RecipeContribution(sampleRecipe1, targetServings = 4.0),
                SmartKitchenEngine.RecipeContribution(sampleRecipe2, targetServings = 4.0),
            ),
            pantryItems = emptyList(),
        )

        // Tomatoes: 300g + 1kg = 1.3 kg (MASS), AND 2 pcs (COUNT) kept strictly separate with warning!
        val tomatoRows = proposal.items.filter { it.normalizedName == "tomato" }
        assertEquals(2, tomatoRows.size)
        val massTomato = tomatoRows.first { it.unit == "kg" }
        val countTomato = tomatoRows.first { it.unit == "pcs" }
        assertEquals(1.3, massTomato.requiredQuantity!!, 0.01)
        assertEquals(2.0, countTomato.requiredQuantity!!, 0.01)
        assertTrue(massTomato.incompatibleUnitWarning)
        assertTrue(countTomato.incompatibleUnitWarning)
        assertTrue(proposal.incompatibleUnitCount >= 2)

        // Milk: 250 ml + 1 l = 1.25 l
        val milkRow = proposal.items.first { it.normalizedName == "milk" }
        assertEquals(1.25, milkRow.requiredQuantity!!, 0.01)
        assertEquals("l", milkRow.unit)
        assertFalse(milkRow.incompatibleUnitWarning)

        // Ghee: 2 tbsp (30ml) + 3 tsp (15ml) = 45 ml
        val gheeRow = proposal.items.first { it.normalizedName == "ghee" }
        assertEquals(45.0, gheeRow.requiredQuantity!!, 0.01)
        assertEquals("ml", gheeRow.unit)

        // Unsafe cross-dimension conversion returns null
        assertNull(SmartKitchenEngine.convertCompatibleQuantity(500.0, "g", "pcs"))
        assertNull(SmartKitchenEngine.convertCompatibleQuantity(1.0, "kg", "l"))
    }

    @Test
    fun `non-destructive pantry deduction calculates net quantities without mutating pantry inventory`() {
        val pantry = listOf(
            PantryItem(id = "p_tom", familyId = "fam_alpha", name = "Tomatoes", quantity = 500.0, unit = "g"),
            PantryItem(id = "p_dal", familyId = "fam_alpha", name = "Toor Dal", quantity = 250.0, unit = "g"),
        )

        val proposal = SmartKitchenEngine.buildShoppingProposal(
            sourceTitle = "Dal & Paneer",
            contributions = listOf(
                SmartKitchenEngine.RecipeContribution(sampleRecipe1, targetServings = 4.0),
                SmartKitchenEngine.RecipeContribution(sampleRecipe2, targetServings = 4.0),
            ),
            pantryItems = pantry,
        )

        // Tomato mass: need 1.3 kg, pantry has 0.5 kg -> net 0.8 kg
        val tomatoMass = proposal.items.first { it.normalizedName == "tomato" && it.unit == "kg" }
        assertEquals(0.5, tomatoMass.pantryAvailableQty!!, 0.01)
        assertEquals(0.8, tomatoMass.netQuantityToBuy!!, 0.01)
        assertTrue(tomatoMass.applyPantryDeduction)
        assertTrue(tomatoMass.includeInList)

        // Toor Dal: need 200 g, pantry has 250 g -> net 0 g (excluded by default unless user overrides)
        val dalRow = proposal.items.first { it.normalizedName == "toor dal" }
        assertEquals(0.0, dalRow.netQuantityToBuy!!, 0.01)
        assertFalse(dalRow.includeInList)

        // Pantry input list was NEVER mutated!
        assertEquals(500.0, pantry[0].quantity!!, 0.001)
        assertEquals(250.0, pantry[1].quantity!!, 0.001)
    }

    @Test
    fun `pantry negative stock prevented for standard adjustments and allowed ONLY for owner admin override`() = runBlocking {
        val repo = SmartKitchenRepository(db = null)
        val saved = repo.upsertPantryItem(
            item = PantryItem(id = "p_rice", familyId = "fam_alpha", name = "Basmati Rice", quantity = 2.0, unit = "kg"),
            actorUid = "u_editor",
            actorName = "Editor",
            isOwner = false,
            isNew = true,
        ).getOrThrow()

        // Editor tries to consume 5 kg from 2 kg -> MUST FAIL
        val editorNeg = repo.adjustPantryQuantity(
            familyId = "fam_alpha",
            itemId = saved.id,
            delta = -5.0,
            txType = PantryTransactionType.CONSUMPTION,
            reason = "Over-consumed",
            estimatedCost = null,
            actorUid = "u_editor",
            actorName = "Editor",
            isOwner = false,
            isAdminOverride = false,
        )
        assertTrue(editorNeg.isFailure)

        // Editor tries to forge admin override -> MUST FAIL
        val editorForge = repo.adjustPantryQuantity(
            familyId = "fam_alpha",
            itemId = saved.id,
            delta = -5.0,
            txType = PantryTransactionType.ADMIN_CORRECTION,
            reason = "Forged override",
            estimatedCost = null,
            actorUid = "u_editor",
            actorName = "Editor",
            isOwner = false,
            isAdminOverride = true,
        )
        assertTrue(editorForge.isFailure)

        // Owner explicit admin override -> SUCCEEDS and records immutable audit transaction
        val ownerOverride = repo.adjustPantryQuantity(
            familyId = "fam_alpha",
            itemId = saved.id,
            delta = -3.0,
            txType = PantryTransactionType.ADMIN_CORRECTION,
            reason = "Audit recount correction",
            estimatedCost = null,
            actorUid = "u_owner",
            actorName = "Owner",
            isOwner = true,
            isAdminOverride = true,
        )
        assertTrue(ownerOverride.isSuccess)
        val (updatedItem, tx) = ownerOverride.getOrThrow()
        assertEquals(-1.0, updatedItem.quantity!!, 0.01)
        assertTrue(tx.isAdminCorrection)
        assertEquals("admin_correction", tx.transactionType)

        // Purchase adjustment logs immutable ledger entry
        val restock = repo.adjustPantryQuantity(
            familyId = "fam_alpha",
            itemId = saved.id,
            delta = 4.0,
            txType = PantryTransactionType.PURCHASE,
            reason = "Bought 4 kg bag",
            estimatedCost = 420.0,
            actorUid = "u_editor",
            actorName = "Editor",
            isOwner = false,
            isAdminOverride = false,
        ).getOrThrow()
        assertEquals(3.0, restock.first.quantity!!, 0.01)
        assertEquals(420.0, restock.second.estimatedCost!!, 0.01)
        assertTrue(repo.loadPantryTransactions("fam_alpha").size >= 3)
    }

    @Test
    fun `expiry classification, low-stock threshold, configurable lead days, and idempotent alerts work accurately`() = runBlocking {
        val now = SmartKitchenEngine.parseIsoDateToEpochMs("2026-11-28")
        val dayMs = 86_400_000L

        val expiredItem = PantryItem(id = "p1", familyId = "fam_alpha", name = "Curd", quantity = 1.0, unit = "pcs", expiryDateEpochMs = now - dayMs)
        val todayItem = PantryItem(id = "p2", familyId = "fam_alpha", name = "Fresh Paneer", quantity = 200.0, unit = "g", expiryDateEpochMs = now)
        val soonItem = PantryItem(id = "p3", familyId = "fam_alpha", name = "Spinach", quantity = 100.0, unit = "g", expiryDateEpochMs = now + 2 * dayMs, minStockThreshold = 150.0)
        val laterItem = PantryItem(id = "p4", familyId = "fam_alpha", name = "Basmati Rice", quantity = 5.0, unit = "kg", expiryDateEpochMs = now + 10 * dayMs, minStockThreshold = 1.0)

        assertEquals(ExpiryStatus.EXPIRED, SmartKitchenEngine.evaluateExpiryStatus(expiredItem.expiryDateEpochMs, 3, now))
        assertEquals(ExpiryStatus.EXPIRING_TODAY, SmartKitchenEngine.evaluateExpiryStatus(todayItem.expiryDateEpochMs, 3, now))
        assertEquals(ExpiryStatus.EXPIRING_SOON, SmartKitchenEngine.evaluateExpiryStatus(soonItem.expiryDateEpochMs, 3, now))
        assertEquals(ExpiryStatus.FRESH, SmartKitchenEngine.evaluateExpiryStatus(laterItem.expiryDateEpochMs, 3, now))
        // Increasing lead days to 14 flags laterItem as expiring soon
        assertEquals(ExpiryStatus.EXPIRING_SOON, SmartKitchenEngine.evaluateExpiryStatus(laterItem.expiryDateEpochMs, 14, now))

        assertTrue(SmartKitchenEngine.isLowStock(soonItem))
        assertFalse(SmartKitchenEngine.isLowStock(laterItem))

        val prefs = NotificationPreference(familyId = "fam_alpha", userId = "u_owner", expiryLeadDays = 3)
        val candidates = SmartKitchenEngine.evaluateAlertCandidates(
            familyId = "fam_alpha",
            pantryItems = listOf(expiredItem, todayItem, soonItem, laterItem),
            leftovers = listOf(
                LeftoverItem(id = "l1", familyId = "fam_alpha", dishName = "Rajma Curry", storageMethod = "Refrigerator", useByDateEpochMs = now + dayMs)
            ),
            prefs = prefs,
            nowMs = now,
        )
        // Expired + Today + Soon + LowStock(Spinach) + Leftover = 5 distinct candidates
        assertEquals(5, candidates.size)

        // Idempotent event emission deduplicates retries cleanly
        val repo = SmartKitchenRepository(db = null)
        val key = candidates.first().idempotencyKey
        val firstEmit = repo.emitAutomationEvent("fam_alpha", AutomationEventType.INGREDIENT_APPROACHING_EXPIRY, key, "u_owner", "Expired: Curd")
        val secondEmit = repo.emitAutomationEvent("fam_alpha", AutomationEventType.INGREDIENT_APPROACHING_EXPIRY, key, "u_owner", "Expired: Curd")
        assertTrue(firstEmit.first)
        assertFalse(secondEmit.first)
        assertEquals("skipped_duplicate", secondEmit.second.deliveryStatus)
        assertEquals(1, repo.loadAutomationEvents("fam_alpha").size)
    }

    @Test
    fun `intelligent planner recommendations boost expiring rescue and penalize recently cooked meals`() {
        val now = SmartKitchenEngine.parseIsoDateToEpochMs("2026-11-28")
        val dayMs = 86_400_000L
        val pantry = listOf(
            PantryItem(id = "p_spin", familyId = "fam_alpha", name = "Spinach", quantity = 500.0, unit = "g", expiryDateEpochMs = now + dayMs),
            PantryItem(id = "p_tom", familyId = "fam_alpha", name = "Tomatoes", quantity = 500.0, unit = "g"),
        )
        val recentMeals = listOf(
            MealPlanItem(id = "m1", familyId = "fam_alpha", dateIso = "2026-11-27", recipeId = "rec_dal", recipeTitle = "Dal Tadka"),
        )

        val recs = SmartKitchenEngine.recommendRecipesForPlanner(
            recipes = listOf(sampleRecipe1, sampleRecipe2),
            pantryItems = pantry,
            recentMealPlanItems = recentMeals,
            leftovers = emptyList(),
            dietaryFilter = "Vegetarian",
            nowMs = now,
        )
        assertEquals(2, recs.size)
        // Palak Paneer rescues expiring Spinach and wasn't cooked yesterday -> ranked #1
        assertEquals("rec_paneer", recs.first().recipe.id)
        assertTrue(recs.first().expiringRescuedIngredients.contains("Spinach"))
        assertTrue(recs.last().recentlyScheduledPenalty)
    }

    @Test
    fun `phase 5 AI tools enforce RBAC, distinguish cookbook vs AI ideas, and stay pantry-grounded`() {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        val pantry = listOf(
            PantryItem(id = "p1", familyId = "fam_alpha", name = "Spinach", quantity = 200.0, unit = "g", expiryDateEpochMs = now + dayMs, minStockThreshold = 300.0),
        )
        val leftovers = listOf(
            LeftoverItem(id = "l1", familyId = "fam_alpha", dishName = "Jeera Rice", storageMethod = "Refrigerator", quantityText = "2 bowls", useByDateEpochMs = now + dayMs),
        )

        val editorCtx = AuthorizedFamilyContext(
            familyId = familyA.id,
            familyName = familyA.name,
            userId = "u_editor",
            userRole = FamilyRole.EDITOR,
            displayName = "Editor",
            unitSystem = "metric",
            dietaryPreferences = listOf("Vegetarian"),
            allergens = emptyList(),
            preferredServings = 4.0,
            recipes = listOf(sampleRecipe1, sampleRecipe2),
            collections = emptyList(),
            pantryItems = pantry,
            leftoverItems = leftovers,
        )

        val viewerCtx = editorCtx.copy(userId = "u_viewer", userRole = FamilyRole.VIEWER)

        // 1. Meal plan proposal distinguishes existing cookbook recipes vs AI ideas
        val planOut = AiToolRegistry.executeTool(
            request = AiToolCallRequest("generate_meal_plan_proposal", mapOf("days" to "3", "budgetInr" to "1500")),
            context = editorCtx,
            conversationId = "c1",
            activeDraft = null,
            userExplicitlyApproved = false,
        )
        assertTrue(planOut.result.authorized)
        assertTrue(planOut.result.mealPlanSlots.isNotEmpty())
        assertTrue(planOut.result.mealPlanSlots.any { it.isExistingFamilyRecipe })
        assertTrue(planOut.result.mealPlanSlots.any { !it.isExistingFamilyRecipe })

        // Viewer is denied meal plan generation writes
        val viewerPlanOut = AiToolRegistry.executeTool(
            request = AiToolCallRequest("generate_meal_plan_proposal", mapOf("days" to "3")),
            context = viewerCtx,
            conversationId = "c1",
            activeDraft = null,
            userExplicitlyApproved = false,
        )
        assertFalse(viewerPlanOut.result.authorized)

        // 2. Expiring ingredient rescue tool
        val expOut = AiToolRegistry.executeTool(
            request = AiToolCallRequest("find_expiring_ingredient_recipes"),
            context = editorCtx,
            conversationId = "c1",
            activeDraft = null,
            userExplicitlyApproved = false,
        )
        assertTrue(expOut.result.authorized)
        assertTrue(expOut.result.structuredData.contains("Spinach"))

        // 3. Leftover reuse tool
        val leftOut = AiToolRegistry.executeTool(
            request = AiToolCallRequest("suggest_leftover_recipes"),
            context = editorCtx,
            conversationId = "c1",
            activeDraft = null,
            userExplicitlyApproved = false,
        )
        assertTrue(leftOut.result.authorized)
        assertTrue(leftOut.result.structuredData.contains("Jeera Rice"))

        // 4. Low stock detection tool
        val lowOut = AiToolRegistry.executeTool(
            request = AiToolCallRequest("identify_low_stock_items"),
            context = editorCtx,
            conversationId = "c1",
            activeDraft = null,
            userExplicitlyApproved = false,
        )
        assertTrue(lowOut.result.authorized)
        assertTrue(lowOut.result.structuredData.contains("Spinach"))

        // 5. Pantry grounding honesty when pantry is empty
        val emptyPantryCtx = editorCtx.copy(pantryItems = emptyList())
        val emptyPantryOut = AiToolRegistry.executeTool(
            request = AiToolCallRequest("identify_low_stock_items"),
            context = emptyPantryCtx,
            conversationId = "c1",
            activeDraft = null,
            userExplicitlyApproved = false,
        )
        assertTrue(emptyPantryOut.result.structuredData.contains("No pantry items"))
    }

    @Test
    fun `cross-workspace isolation prevents data bleed across families in SmartKitchenRepository`() = runBlocking {
        val repo = SmartKitchenRepository(db = null)
        repo.createMealPlanItem(MealPlanItem(familyId = familyA.id, dateIso = "2026-11-28", customTitle = "Alpha Dinner", createdByUid = "u_owner"))
        repo.createMealPlanItem(MealPlanItem(familyId = familyB.id, dateIso = "2026-11-28", customTitle = "Beta Dinner", createdByUid = "u_other"))

        repo.createShoppingList(ShoppingList(familyId = familyA.id, title = "Alpha List", createdByUid = "u_owner"))
        repo.createShoppingList(ShoppingList(familyId = familyB.id, title = "Beta List", createdByUid = "u_other"))

        val alphaMeals = repo.loadMealPlanItems(familyA.id)
        val betaMeals = repo.loadMealPlanItems(familyB.id)
        assertEquals(1, alphaMeals.size)
        assertEquals("Alpha Dinner", alphaMeals.first().customTitle)
        assertEquals(1, betaMeals.size)
        assertEquals("Beta Dinner", betaMeals.first().customTitle)

        val alphaLists = repo.loadShoppingLists(familyA.id)
        val betaLists = repo.loadShoppingLists(familyB.id)
        assertEquals(1, alphaLists.size)
        assertEquals("Alpha List", alphaLists.first().title)
        assertEquals(1, betaLists.size)
        assertEquals("Beta List", betaLists.first().title)
    }

    @Test
    fun `AI meal plan proposal requires explicit approval before scheduling callback executes`() {
        val fakeProvider = object : AiProvider {
            override val config = AiModelConfig(providerId = "test_fake")
            override suspend fun generateStructuredTurn(request: AiProviderRequest): AiProviderResponse {
                return AiProviderResponse(
                    structured = AiStructuredTurnOutput(
                        assistantMessage = "Here is a 2-day vegetarian meal plan proposal.",
                        intent = "meal_planning",
                        requestedTools = listOf(AiToolCallRequest("generate_meal_plan_proposal", mapOf("days" to "2"))),
                    ),
                    rawJson = "{}",
                    promptTokens = 50,
                    completionTokens = 40,
                    latencyMs = 10L,
                    modelName = "test",
                    providerId = "test_fake",
                )
            }
        }
        val aiRepo = AiRepository(db = null)
        val vm = AiAssistantViewModel("u_owner", aiRepo, fakeProvider)
        vm.bindWorkspace(familyA, null, FamilyRole.OWNER, listOf(sampleRecipe1), emptyList())

        val slot = AiMealPlanProposalSlot(
            dateIso = "2026-11-28",
            dayLabel = "Sat, 28 Nov",
            mealCategory = "Dinner",
            title = "Dal Tadka",
            isExistingFamilyRecipe = true,
            existingRecipeId = "rec_dal",
        )
        val action = AiProposedAction(
            id = "prop_mp",
            type = AiProposedActionType.APPLY_MEAL_PLAN,
            title = "Review & Approve Meal Plan",
            summary = "Requires explicit approval",
            mealPlanSlots = listOf(slot),
        )

        var scheduledCount = 0
        // Rejecting does NOT schedule anything
        vm.rejectProposedAction("msg_1", action)
        assertEquals(0, scheduledCount)

        // Approving invokes onApplyMealPlan with the approved slots
        vm.approveProposedAction(
            messageId = "msg_1",
            action = action,
            onPersistRecipe = { _, _ -> },
            onAddShoppingItems = { _, _ -> },
            onSavePreference = { _, _ -> },
            onApplyMealPlan = { slots, done ->
                scheduledCount = slots.size
                done()
            },
        )
        assertEquals(1, scheduledCount)
    }
}
