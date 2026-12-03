package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.PantryItem
import com.example.core.RecipeEngine
import com.example.core.SmartKitchenEngine
import com.example.data.model.AggregatedShoppingProposalItem
import com.example.data.model.AiMealPlanProposalSlot
import com.example.data.model.AutomationEvent
import com.example.data.model.AutomationEventType
import com.example.data.model.CurrencyOption
import com.example.data.model.DefaultMealCategories
import com.example.data.model.ExpiryStatus
import com.example.data.model.ExtendedUserPreferences
import com.example.data.model.FamilyMember
import com.example.data.model.FamilyRole
import com.example.data.model.FamilyWorkspace
import com.example.data.model.KitchenNotification
import com.example.data.model.LeftoverItem
import com.example.data.model.LeftoverStatus
import com.example.data.model.MealCalendarMode
import com.example.data.model.MealPlanItem
import com.example.data.model.MealPlanStatus
import com.example.data.model.MealSourceType
import com.example.data.model.NotificationPreference
import com.example.data.model.PantryCategories
import com.example.data.model.PantryDeductionProposal
import com.example.data.model.PantryTransaction
import com.example.data.model.PantryTransactionType
import com.example.data.model.Recipe
import com.example.data.model.ShoppingHistoryEntry
import com.example.data.model.ShoppingList
import com.example.data.model.ShoppingListItem
import com.example.data.model.SmartRecipeRecommendation
import com.example.data.repository.SmartKitchenRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SmartKitchenSection(val label: String) {
    OVERVIEW("Overview"),
    PLANNER("Planner"),
    SHOPPING("Shopping"),
    PANTRY("Pantry"),
    LEFTOVERS("Leftovers"),
    ALERTS("Alerts"),
}

sealed interface ShoppingUndoAction {
    data class TogglePurchased(val listId: String, val item: ShoppingListItem) : ShoppingUndoAction
    data class DeleteItem(val listId: String, val item: ShoppingListItem) : ShoppingUndoAction
}

data class SmartKitchenUiState(
    val activeFamily: FamilyWorkspace? = null,
    val currentUserId: String = "",
    val currentUserName: String = "Family Chef",
    val currentUserRole: FamilyRole = FamilyRole.VIEWER,
    val familyMembers: List<FamilyMember> = emptyList(),
    val recipes: List<Recipe> = emptyList(),

    val activeSection: SmartKitchenSection = SmartKitchenSection.OVERVIEW,
    val selectedIngredientIds: Set<String> = emptySet(),
    val userDietaryTags: List<String> = emptyList(),
    val userAllergens: List<String> = emptyList(),
    val extendedPreferences: ExtendedUserPreferences = ExtendedUserPreferences(),
    val isLoading: Boolean = false,
    val isMutating: Boolean = false,
    val errorMessage: String? = null,
    val statusBanner: String? = null,

    // Meal Planner
    val calendarMode: MealCalendarMode = MealCalendarMode.WEEKLY,
    val selectedDateIso: String = SmartKitchenEngine.todayIso(),
    val customMealCategories: List<String> = emptyList(),
    val mealPlanItems: List<MealPlanItem> = emptyList(),
    val plannerDietFilter: String? = null,
    val plannerMaxMinutes: Int? = null,
    val recommendations: List<SmartRecipeRecommendation> = emptyList(),

    // Multi-list Shopping System
    val defaultCurrency: String = CurrencyOption.INR.code,
    val shoppingLists: List<ShoppingList> = emptyList(),
    val activeShoppingListId: String? = null,
    val activeShoppingItems: List<ShoppingListItem> = emptyList(),
    val shoppingHistory: List<ShoppingHistoryEntry> = emptyList(),
    val pendingDeductionProposal: PantryDeductionProposal? = null,
    val lastUndoAction: ShoppingUndoAction? = null,

    // Pantry Manager
    val pantryItems: List<PantryItem> = emptyList(),
    val pantryTransactions: List<PantryTransaction> = emptyList(),
    val pantrySearchQuery: String = "",
    val pantryCategoryFilter: String? = null,
    val pantrySortByExpiry: Boolean = true,
    val pantryQuickFilter: String = "all", // all | low_stock | expiring | expired

    // Leftovers
    val leftovers: List<LeftoverItem> = emptyList(),

    // Alerts, Preferences & Automation Events
    val notifications: List<KitchenNotification> = emptyList(),
    val notificationPreference: NotificationPreference = NotificationPreference(),
    val automationEvents: List<AutomationEvent> = emptyList(),
) {
    val canMutate: Boolean
        get() = currentUserRole == FamilyRole.OWNER || currentUserRole == FamilyRole.EDITOR

    val isOwner: Boolean
        get() = currentUserRole == FamilyRole.OWNER

    val allMealCategories: List<String>
        get() = (DefaultMealCategories.standard + customMealCategories).distinct()

    val activeShoppingList: ShoppingList?
        get() = shoppingLists.firstOrNull { it.id == activeShoppingListId } ?: shoppingLists.firstOrNull()

    val unreadAlertCount: Int
        get() = notifications.count { !it.read }

    val filteredPantryItems: List<PantryItem>
        get() {
            val q = pantrySearchQuery.trim().lowercase()
            val leadDays = notificationPreference.expiryLeadDays
            val base = pantryItems.filter { item ->
                val matchQ = q.isBlank() ||
                    item.name.lowercase().contains(q) ||
                    item.category.lowercase().contains(q) ||
                    item.storageLocation.lowercase().contains(q)
                val matchCat = pantryCategoryFilter.isNullOrBlank() ||
                    PantryCategories.matches(item.category, pantryCategoryFilter)
                val exp = SmartKitchenEngine.evaluateExpiryStatus(item.expiryDateEpochMs, leadDays)
                val matchQuick = when (pantryQuickFilter) {
                    "low_stock" -> SmartKitchenEngine.isLowStock(item)
                    "expiring" -> exp == ExpiryStatus.EXPIRING_TODAY || exp == ExpiryStatus.EXPIRING_SOON
                    "expired" -> exp == ExpiryStatus.EXPIRED
                    else -> true
                }
                matchQ && matchCat && matchQuick
            }
            return if (pantrySortByExpiry) {
                base.sortedWith(compareBy<PantryItem> { it.expiryDateEpochMs ?: Long.MAX_VALUE }.thenBy { it.name.lowercase() })
            } else {
                base.sortedBy { it.name.lowercase() }
            }
        }
}

class SmartKitchenViewModel(
    private val repository: SmartKitchenRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SmartKitchenUiState())
    val uiState: StateFlow<SmartKitchenUiState> = _uiState.asStateFlow()

    private var boundFamilyId: String? = null

    fun bindContext(
        family: FamilyWorkspace?,
        userId: String,
        userName: String,
        role: FamilyRole,
        members: List<FamilyMember>,
        recipes: List<Recipe>,
        dietaryTags: List<String> = emptyList(),
        allergens: List<String> = emptyList(),
        extendedPreferences: ExtendedUserPreferences = ExtendedUserPreferences(),
    ) {
        val familyChanged = family?.id != boundFamilyId
        boundFamilyId = family?.id

        _uiState.update { state ->
            state.copy(
                activeFamily = family,
                currentUserId = userId,
                currentUserName = userName.ifBlank { "Family Chef" },
                currentUserRole = role,
                familyMembers = members,
                recipes = recipes,
                userDietaryTags = dietaryTags,
                userAllergens = allergens,
                extendedPreferences = extendedPreferences,
            )
        }

        if (family == null) {
            _uiState.update {
                it.copy(
                    mealPlanItems = emptyList(),
                    shoppingLists = emptyList(),
                    activeShoppingListId = null,
                    activeShoppingItems = emptyList(),
                    pantryItems = emptyList(),
                    pantryTransactions = emptyList(),
                    leftovers = emptyList(),
                    notifications = emptyList(),
                    automationEvents = emptyList(),
                )
            }
            return
        }

        if (familyChanged) {
            refreshAll(family.id, userId)
        } else {
            recomputeRecommendations()
        }
    }

    fun selectSection(section: SmartKitchenSection) {
        _uiState.update { it.copy(activeSection = section) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, statusBanner = null) }
    }

    fun refreshAll(
        familyId: String = _uiState.value.activeFamily?.id.orEmpty(),
        userId: String = _uiState.value.currentUserId,
    ) {
        if (familyId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val meals = repository.loadMealPlanItems(familyId)
            val pantry = repository.loadPantryItems(familyId)
            val pantryTx = repository.loadPantryTransactions(familyId)
            val lists = repository.loadShoppingLists(familyId)
            val activeListId = _uiState.value.activeShoppingListId
                ?.takeIf { id -> lists.any { it.id == id } }
                ?: lists.firstOrNull()?.id
            val activeItems = if (activeListId != null) {
                repository.loadShoppingListItems(familyId, activeListId)
            } else emptyList()
            val history = repository.loadShoppingHistory(familyId)
            val leftovers = repository.loadLeftovers(familyId)
            val pref = repository.loadNotificationPreference(familyId, userId)
            val events = repository.loadAutomationEvents(familyId)

            // Idempotently evaluate expiry & low-stock alerts without creating duplicates
            evaluateAndRecordAlerts(familyId, userId, pantry, leftovers, pref)
            val notifications = repository.loadNotifications(familyId)
            val refreshedEvents = repository.loadAutomationEvents(familyId)

            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    mealPlanItems = meals,
                    pantryItems = pantry,
                    pantryTransactions = pantryTx,
                    shoppingLists = lists,
                    activeShoppingListId = activeListId,
                    activeShoppingItems = activeItems,
                    shoppingHistory = history,
                    leftovers = leftovers,
                    notificationPreference = pref,
                    notifications = notifications,
                    automationEvents = refreshedEvents.ifEmpty { events },
                )
            }
            recomputeRecommendations()
        }
    }

    // =========================================================================
    // 1. MEAL PLANNER OPERATIONS
    // =========================================================================

    fun setCalendarMode(mode: MealCalendarMode) {
        _uiState.update { it.copy(calendarMode = mode) }
    }

    fun selectDate(dateIso: String) {
        _uiState.update { it.copy(selectedDateIso = dateIso) }
    }

    fun shiftWeek(deltaWeeks: Int) {
        val next = SmartKitchenEngine.addDaysIso(_uiState.value.selectedDateIso, deltaWeeks * 7)
        _uiState.update { it.copy(selectedDateIso = next) }
    }

    fun jumpToToday() {
        _uiState.update { it.copy(selectedDateIso = SmartKitchenEngine.todayIso()) }
    }

    fun addCustomMealCategory(name: String) {
        val clean = name.trim().take(40)
        if (clean.isBlank()) return
        _uiState.update { state ->
            state.copy(
                customMealCategories = (state.customMealCategories + clean).distinct(),
                statusBanner = "Added meal category \"$clean\".",
            )
        }
    }

    fun setPlannerFilters(diet: String?, maxMinutes: Int?) {
        _uiState.update { it.copy(plannerDietFilter = diet, plannerMaxMinutes = maxMinutes) }
        recomputeRecommendations()
    }

    fun toggleSelectedPantryIngredient(itemId: String) {
        _uiState.update { state ->
            val next = if (itemId in state.selectedIngredientIds) {
                state.selectedIngredientIds - itemId
            } else {
                state.selectedIngredientIds + itemId
            }
            state.copy(selectedIngredientIds = next)
        }
        recomputeRecommendations()
    }

    fun clearSelectedPantryIngredients() {
        _uiState.update { it.copy(selectedIngredientIds = emptySet()) }
        recomputeRecommendations()
    }

    private fun recomputeRecommendations() {
        val s = _uiState.value
        val ext = s.extendedPreferences
        val selectedNames = s.pantryItems
            .filter { it.id in s.selectedIngredientIds }
            .map { it.name }
            .toSet()
        val avoidedTerms = (s.userAllergens + ext.avoidIngredients + ext.dislikedIngredients).distinct()
        val effectiveDiet = s.plannerDietFilter?.takeIf { it.isNotBlank() }
            ?: ext.dietaryStyle.takeIf { !it.equals("None", ignoreCase = true) && !it.equals("Non-Vegetarian", ignoreCase = true) }
            ?: s.userDietaryTags.firstOrNull()
        val recs = SmartKitchenEngine.recommendRecipesForPlanner(
            recipes = s.recipes,
            pantryItems = s.pantryItems,
            recentMealPlanItems = s.mealPlanItems,
            leftovers = s.leftovers,
            dietaryFilter = effectiveDiet,
            maxPrepMinutes = s.plannerMaxMinutes,
            leadDays = s.notificationPreference.expiryLeadDays,
            preferredCuisines = ext.preferredCuisines,
            avoidedOrAllergenTerms = avoidedTerms,
            preferredCookMinutes = ext.preferredCookMinutes.takeIf { it > 0 },
            preferredDietaryStyle = ext.dietaryStyle,
            preferredMealGoals = ext.mealGoals,
            selectedIngredientNames = selectedNames,
        )
        _uiState.update { it.copy(recommendations = recs) }
    }

    fun scheduleMeal(
        dateIso: String,
        mealCategory: String,
        recipe: Recipe?,
        customTitle: String,
        servings: Double,
        notes: String,
        sourceType: MealSourceType = if (recipe != null) MealSourceType.SAVED_RECIPE else MealSourceType.MANUAL,
    ) {
        val s = _uiState.value
        val familyId = s.activeFamily?.id ?: return
        if (!s.canMutate) {
            _uiState.update { it.copy(errorMessage = "Viewer role has read-only access to the meal planner.") }
            return
        }
        val dayCount = s.mealPlanItems.count { it.dateIso == dateIso }
        val item = MealPlanItem(
            familyId = familyId,
            dateIso = dateIso,
            mealCategory = mealCategory.ifBlank { "Dinner" },
            sortOrder = dayCount,
            recipeId = recipe?.id.orEmpty(),
            recipeTitle = recipe?.title.orEmpty(),
            customTitle = if (recipe == null) customTitle.trim() else "",
            servings = servings.coerceIn(0.5, 100.0),
            notes = notes.trim(),
            status = MealPlanStatus.PLANNED.wireValue,
            sourceType = sourceType.wireValue,
            createdByUid = s.currentUserId,
            updatedByUid = s.currentUserId,
        )
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.createMealPlanItem(item).fold(
                onSuccess = { saved ->
                    _uiState.update { st ->
                        st.copy(
                            isMutating = false,
                            mealPlanItems = (st.mealPlanItems + saved).sortedWith(compareBy<MealPlanItem> { it.dateIso }.thenBy { it.sortOrder }),
                            statusBanner = "Scheduled \"${saved.displayTitle}\" for ${SmartKitchenEngine.shortDateHeader(saved.dateIso)}.",
                        )
                    }
                    recomputeRecommendations()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isMutating = false, errorMessage = err.message ?: "Failed to schedule meal.") }
                },
            )
        }
    }

    /**
     * Applies an explicitly user-approved AI Meal Plan Proposal (never auto-scheduled).
     * Emits an idempotent `meal_plan_finalized` automation event.
     */
    fun applyApprovedAiMealPlan(slots: List<AiMealPlanProposalSlot>) {
        val s = _uiState.value
        val familyId = s.activeFamily?.id ?: return
        if (!s.canMutate) {
            _uiState.update { it.copy(errorMessage = "Only Owners and Editors can save meal plans.") }
            return
        }
        val approvedSlots = slots.filter { it.selected }
        if (approvedSlots.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            val created = mutableListOf<MealPlanItem>()
            for ((idx, slot) in approvedSlots.withIndex()) {
                val item = MealPlanItem(
                    familyId = familyId,
                    dateIso = slot.dateIso,
                    mealCategory = slot.mealCategory,
                    sortOrder = idx,
                    recipeId = if (slot.isExistingFamilyRecipe) slot.existingRecipeId else "",
                    recipeTitle = if (slot.isExistingFamilyRecipe) slot.title else "",
                    customTitle = if (slot.isExistingFamilyRecipe) "" else slot.title,
                    servings = slot.servings,
                    notes = slot.notes,
                    status = MealPlanStatus.PLANNED.wireValue,
                    sourceType = MealSourceType.AI_APPROVED.wireValue,
                    createdByUid = s.currentUserId,
                    updatedByUid = s.currentUserId,
                )
                repository.createMealPlanItem(item).getOrNull()?.let { created.add(it) }
            }
            val startIso = approvedSlots.minOfOrNull { it.dateIso } ?: SmartKitchenEngine.todayIso()
            val key = SmartKitchenEngine.buildIdempotencyKey(familyId, AutomationEventType.MEAL_PLAN_FINALIZED, "ai_$startIso", startIso)
            repository.emitAutomationEvent(
                familyId = familyId,
                eventType = AutomationEventType.MEAL_PLAN_FINALIZED,
                idempotencyKey = key,
                actorUid = s.currentUserId,
                summary = "Approved AI meal plan with ${created.size} meals starting $startIso",
                payloadJson = "{\"mealCount\":${created.size},\"startDate\":\"$startIso\"}",
            )
            val events = repository.loadAutomationEvents(familyId)
            _uiState.update { st ->
                st.copy(
                    isMutating = false,
                    mealPlanItems = (st.mealPlanItems + created).sortedWith(compareBy<MealPlanItem> { it.dateIso }.thenBy { it.sortOrder }),
                    automationEvents = events,
                    statusBanner = "Saved ${created.size} approved meal(s) to your family planner.",
                )
            }
            recomputeRecommendations()
        }
    }

    fun updateMealItem(updated: MealPlanItem) {
        val s = _uiState.value
        if (!s.canMutate) {
            _uiState.update { it.copy(errorMessage = "Viewer role cannot edit scheduled meals.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            repository.updateMealPlanItem(updated, s.currentUserId).fold(
                onSuccess = { saved ->
                    _uiState.update { st ->
                        st.copy(
                            isMutating = false,
                            mealPlanItems = st.mealPlanItems.map { if (it.id == saved.id) saved else it }
                                .sortedWith(compareBy<MealPlanItem> { it.dateIso }.thenBy { it.sortOrder }),
                            statusBanner = "Updated \"${saved.displayTitle}\".",
                        )
                    }
                    recomputeRecommendations()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isMutating = false, errorMessage = err.message ?: "Failed to update meal.") }
                },
            )
        }
    }

    fun duplicateMealItem(item: MealPlanItem, targetDateIso: String) {
        val s = _uiState.value
        if (!s.canMutate) return
        val copy = item.copy(
            id = "",
            dateIso = targetDateIso,
            status = MealPlanStatus.PLANNED.wireValue,
            createdByUid = s.currentUserId,
            updatedByUid = s.currentUserId,
        )
        viewModelScope.launch {
            repository.createMealPlanItem(copy).onSuccess { saved ->
                _uiState.update { st ->
                    st.copy(
                        mealPlanItems = (st.mealPlanItems + saved).sortedWith(compareBy<MealPlanItem> { it.dateIso }.thenBy { it.sortOrder }),
                        statusBanner = "Duplicated \"${saved.displayTitle}\" to ${SmartKitchenEngine.shortDateHeader(targetDateIso)}.",
                    )
                }
            }
        }
    }

    fun moveMealItemToDate(item: MealPlanItem, newDateIso: String) {
        updateMealItem(item.copy(dateIso = newDateIso))
    }

    fun reorderMealWithinDay(item: MealPlanItem, moveUp: Boolean) {
        val s = _uiState.value
        if (!s.canMutate) return
        val sameDay = s.mealPlanItems.filter { it.dateIso == item.dateIso }.sortedBy { it.sortOrder }
        val idx = sameDay.indexOfFirst { it.id == item.id }
        val swapIdx = if (moveUp) idx - 1 else idx + 1
        if (idx < 0 || swapIdx !in sameDay.indices) return
        val a = sameDay[idx].copy(sortOrder = swapIdx)
        val b = sameDay[swapIdx].copy(sortOrder = idx)
        viewModelScope.launch {
            repository.updateMealPlanItem(a, s.currentUserId)
            repository.updateMealPlanItem(b, s.currentUserId)
            _uiState.update { st ->
                st.copy(
                    mealPlanItems = st.mealPlanItems.map {
                        when (it.id) {
                            a.id -> a
                            b.id -> b
                            else -> it
                        }
                    }.sortedWith(compareBy<MealPlanItem> { it.dateIso }.thenBy { it.sortOrder }),
                )
            }
        }
    }

    fun deleteMealItem(item: MealPlanItem) {
        val s = _uiState.value
        val familyId = s.activeFamily?.id ?: return
        if (!s.canMutate) return
        viewModelScope.launch {
            repository.deleteMealPlanItem(familyId, item.id).onSuccess {
                _uiState.update { st ->
                    st.copy(
                        mealPlanItems = st.mealPlanItems.filterNot { it.id == item.id },
                        statusBanner = "Removed \"${item.displayTitle}\" from planner.",
                    )
                }
                recomputeRecommendations()
            }
        }
    }

    // =========================================================================
    // 2. MULTI-LIST SHOPPING SYSTEM & NON-DESTRUCTIVE PANTRY DEDUCTION
    // =========================================================================

    fun selectShoppingList(listId: String) {
        val familyId = _uiState.value.activeFamily?.id ?: return
        viewModelScope.launch {
            val items = repository.loadShoppingListItems(familyId, listId)
            _uiState.update { it.copy(activeShoppingListId = listId, activeShoppingItems = items, lastUndoAction = null) }
        }
    }

    fun createShoppingList(
        title: String,
        currency: String = _uiState.value.defaultCurrency,
        budgetLimit: Double? = null,
        sourceType: String = "manual",
    ) {
        val s = _uiState.value
        val familyId = s.activeFamily?.id ?: return
        if (!s.canMutate) {
            _uiState.update { it.copy(errorMessage = "Viewer role cannot create shopping lists.") }
            return
        }
        val list = ShoppingList(
            familyId = familyId,
            title = title.trim().ifBlank { "Weekly Groceries" },
            sourceType = sourceType,
            currency = CurrencyOption.fromCode(currency).code,
            budgetLimit = budgetLimit,
            createdByUid = s.currentUserId,
            updatedByUid = s.currentUserId,
        )
        viewModelScope.launch {
            repository.createShoppingList(list).fold(
                onSuccess = { created ->
                    _uiState.update { st ->
                        st.copy(
                            shoppingLists = listOf(created) + st.shoppingLists,
                            activeShoppingListId = created.id,
                            activeShoppingItems = emptyList(),
                            statusBanner = "Created shopping list \"${created.title}\".",
                        )
                    }
                },
                onFailure = { err -> _uiState.update { it.copy(errorMessage = err.message) } },
            )
        }
    }

    fun updateShoppingListBudget(list: ShoppingList, currency: String, budgetLimit: Double?) {
        val s = _uiState.value
        if (!s.canMutate) return
        viewModelScope.launch {
            repository.updateShoppingList(list.copy(currency = currency, budgetLimit = budgetLimit), s.currentUserId)
                .onSuccess { saved ->
                    _uiState.update { st ->
                        st.copy(
                            defaultCurrency = saved.currency,
                            shoppingLists = st.shoppingLists.map { if (it.id == saved.id) saved else it },
                            statusBanner = "Updated list budget & currency (${saved.currency}).",
                        )
                    }
                }
        }
    }

    fun deleteShoppingList(list: ShoppingList) {
        val s = _uiState.value
        val familyId = s.activeFamily?.id ?: return
        if (!s.canMutate) return
        viewModelScope.launch {
            repository.deleteShoppingList(familyId, list.id).onSuccess {
                val remaining = _uiState.value.shoppingLists.filterNot { it.id == list.id }
                val nextId = remaining.firstOrNull()?.id
                val nextItems = if (nextId != null) repository.loadShoppingListItems(familyId, nextId) else emptyList()
                _uiState.update { st ->
                    st.copy(
                        shoppingLists = remaining,
                        activeShoppingListId = nextId,
                        activeShoppingItems = nextItems,
                        statusBanner = "Deleted shopping list \"${list.title}\".",
                    )
                }
            }
        }
    }

    /**
     * Step 1 of Meal-Plan -> Shopping List generation: builds a NON-DESTRUCTIVE
     * reviewable PantryDeductionProposal so the user can inspect unit-safe aggregations,
     * see incompatible unit warnings, and override any pantry deduction before saving.
     */
    fun prepareShoppingProposalFromCurrentWeek() {
        val s = _uiState.value
        val weekDates = SmartKitchenEngine.weekDatesIso(s.selectedDateIso).toSet()
        val weekMeals = s.mealPlanItems.filter { it.dateIso in weekDates && it.recipeId.isNotBlank() }
        val recipesById = s.recipes.associateBy { it.id }
        val contributions = weekMeals.mapNotNull { meal ->
            val recipe = recipesById[meal.recipeId] ?: return@mapNotNull null
            SmartKitchenEngine.RecipeContribution(recipe = recipe, targetServings = meal.servings)
        }
        if (contributions.isEmpty()) {
            _uiState.update {
                it.copy(errorMessage = "No saved recipes scheduled in this week yet. Schedule recipes first to generate a shopping list.")
            }
            return
        }
        val proposal = SmartKitchenEngine.buildShoppingProposal(
            sourceTitle = "Week of ${SmartKitchenEngine.shortDateHeader(weekDates.min())}",
            contributions = contributions,
            pantryItems = s.pantryItems,
            currency = s.activeShoppingList?.currency ?: s.defaultCurrency,
        )
        _uiState.update { it.copy(pendingDeductionProposal = proposal) }
    }

    fun prepareShoppingProposalFromRecipes(selectedRecipes: List<Recipe>) {
        val s = _uiState.value
        if (selectedRecipes.isEmpty()) return
        val contributions = selectedRecipes.map {
            SmartKitchenEngine.RecipeContribution(recipe = it, targetServings = it.servings)
        }
        val proposal = SmartKitchenEngine.buildShoppingProposal(
            sourceTitle = if (selectedRecipes.size == 1) selectedRecipes.first().title else "${selectedRecipes.size} Family Recipes",
            contributions = contributions,
            pantryItems = s.pantryItems,
            currency = s.activeShoppingList?.currency ?: s.defaultCurrency,
        )
        _uiState.update { it.copy(pendingDeductionProposal = proposal) }
    }

    fun toggleProposalItemDeduction(itemKey: String) {
        _uiState.update { state ->
            val prop = state.pendingDeductionProposal ?: return@update state
            val updated = prop.items.map { item ->
                if (item.key != itemKey) item
                else {
                    val nextApply = !item.applyPantryDeduction
                    val effectiveQty = if (nextApply) item.netQuantityToBuy else item.requiredQuantity
                    item.copy(
                        applyPantryDeduction = nextApply,
                        includeInList = (effectiveQty == null || effectiveQty > 0.0),
                    )
                }
            }
            state.copy(pendingDeductionProposal = prop.copy(items = updated))
        }
    }

    fun toggleProposalItemIncluded(itemKey: String) {
        _uiState.update { state ->
            val prop = state.pendingDeductionProposal ?: return@update state
            val updated = prop.items.map { item ->
                if (item.key == itemKey) item.copy(includeInList = !item.includeInList) else item
            }
            state.copy(pendingDeductionProposal = prop.copy(items = updated))
        }
    }

    fun dismissDeductionProposal() {
        _uiState.update { it.copy(pendingDeductionProposal = null) }
    }

    /**
     * Step 2: Commits the user-approved shopping proposal into a NEW shopping list
     * (never silently overwriting an existing shopping list) and emits an idempotent event.
     */
    fun commitShoppingProposalAsNewList(listTitle: String, budgetLimit: Double?) {
        val s = _uiState.value
        val familyId = s.activeFamily?.id ?: return
        val prop = s.pendingDeductionProposal ?: return
        if (!s.canMutate) {
            _uiState.update { it.copy(errorMessage = "Viewer role cannot create shopping lists.") }
            return
        }
        val chosen = prop.items.filter { it.includeInList }
        if (chosen.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Select at least one item to add to the shopping list.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            val newList = ShoppingList(
                familyId = familyId,
                title = listTitle.trim().ifBlank { prop.sourceTitle },
                sourceType = "meal_plan",
                currency = prop.currency,
                budgetLimit = budgetLimit,
                notes = "Generated with non-destructive pantry comparison (pantry stock unchanged).",
                createdByUid = s.currentUserId,
                updatedByUid = s.currentUserId,
            )
            repository.createShoppingList(newList).fold(
                onSuccess = { createdList ->
                    val savedItems = mutableListOf<ShoppingListItem>()
                    for (pItem: AggregatedShoppingProposalItem in chosen) {
                        val qtyToBuy = if (pItem.applyPantryDeduction) pItem.netQuantityToBuy else pItem.requiredQuantity
                        val sItem = ShoppingListItem(
                            familyId = familyId,
                            listId = createdList.id,
                            name = pItem.name,
                            normalizedName = pItem.normalizedName,
                            quantity = qtyToBuy,
                            unit = pItem.unit,
                            category = pItem.category,
                            optional = pItem.optional,
                            incompatibleUnitWarning = pItem.incompatibleUnitWarning,
                            pantryAvailableQty = pItem.pantryAvailableQty,
                            pantryAvailableUnit = pItem.pantryAvailableUnit,
                            deductedFromPantry = pItem.applyPantryDeduction,
                            sourceRecipeIds = pItem.sourceRecipeIds,
                            sourceRecipeTitles = pItem.sourceRecipeTitles,
                            estimatedCost = pItem.estimatedCost,
                            currency = createdList.currency,
                            notes = pItem.prepNotes,
                            createdByUid = s.currentUserId,
                        )
                        repository.upsertShoppingListItem(sItem, isNew = true).getOrNull()?.let { savedItems.add(it) }
                    }
                    val key = SmartKitchenEngine.buildIdempotencyKey(familyId, AutomationEventType.SHOPPING_LIST_GENERATED, createdList.id)
                    repository.emitAutomationEvent(
                        familyId = familyId,
                        eventType = AutomationEventType.SHOPPING_LIST_GENERATED,
                        idempotencyKey = key,
                        actorUid = s.currentUserId,
                        summary = "Generated shopping list \"${createdList.title}\" (${savedItems.size} items)",
                    )
                    val events = repository.loadAutomationEvents(familyId)
                    _uiState.update { st ->
                        st.copy(
                            isMutating = false,
                            pendingDeductionProposal = null,
                            shoppingLists = listOf(createdList) + st.shoppingLists,
                            activeShoppingListId = createdList.id,
                            activeShoppingItems = savedItems,
                            automationEvents = events,
                            activeSection = SmartKitchenSection.SHOPPING,
                            statusBanner = "Created \"${createdList.title}\" with ${savedItems.size} item(s). Pantry untouched.",
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isMutating = false, errorMessage = err.message) }
                },
            )
        }
    }

    fun addCustomShoppingItem(
        name: String,
        quantity: Double?,
        unit: String,
        category: String,
        estimatedCost: Double?,
        notes: String = "",
    ) {
        val s = _uiState.value
        val familyId = s.activeFamily?.id ?: return
        if (!s.canMutate) {
            _uiState.update { it.copy(errorMessage = "Viewer role cannot add shopping items.") }
            return
        }
        viewModelScope.launch {
            var targetList = s.activeShoppingList
            if (targetList == null) {
                val created = repository.createShoppingList(
                    ShoppingList(
                        familyId = familyId,
                        title = "Family Groceries",
                        currency = s.defaultCurrency,
                        createdByUid = s.currentUserId,
                        updatedByUid = s.currentUserId,
                    )
                ).getOrNull() ?: return@launch
                targetList = created
                _uiState.update { st ->
                    st.copy(shoppingLists = listOf(created) + st.shoppingLists, activeShoppingListId = created.id)
                }
            }
            val item = ShoppingListItem(
                familyId = familyId,
                listId = targetList.id,
                name = name.trim(),
                normalizedName = SmartKitchenEngine.normalizeIngredientName(name),
                quantity = quantity,
                unit = unit.trim(),
                category = category.ifBlank { SmartKitchenEngine.inferGroceryCategory(name) },
                estimatedCost = estimatedCost,
                currency = targetList.currency,
                notes = notes.trim(),
                createdByUid = s.currentUserId,
            )
            repository.upsertShoppingListItem(item, isNew = true).onSuccess { saved ->
                val updatedItems = _uiState.value.activeShoppingItems + saved
                syncListEstimatedTotal(targetList, updatedItems)
                _uiState.update { it.copy(activeShoppingItems = updatedItems, statusBanner = "Added \"${saved.name}\".") }
            }
        }
    }

    fun updateShoppingItem(item: ShoppingListItem) {
        val s = _uiState.value
        val list = s.activeShoppingList ?: return
        if (!s.canMutate) return
        viewModelScope.launch {
            repository.upsertShoppingListItem(item, isNew = false).onSuccess { saved ->
                val updatedItems = _uiState.value.activeShoppingItems.map { if (it.id == saved.id) saved else it }
                syncListEstimatedTotal(list, updatedItems)
                _uiState.update { it.copy(activeShoppingItems = updatedItems) }
            }
        }
    }

    fun toggleShoppingItemPurchased(item: ShoppingListItem) {
        val s = _uiState.value
        if (!s.canMutate) return
        val toggled = item.copy(
            purchased = !item.purchased,
            purchasedByUid = if (!item.purchased) s.currentUserId else "",
        )
        viewModelScope.launch {
            repository.upsertShoppingListItem(toggled, isNew = false).onSuccess { saved ->
                _uiState.update { st ->
                    st.copy(
                        activeShoppingItems = st.activeShoppingItems.map { if (it.id == saved.id) saved else it },
                        lastUndoAction = ShoppingUndoAction.TogglePurchased(item.listId, item),
                    )
                }
            }
        }
    }

    fun assignShoppingItemToMember(item: ShoppingListItem, member: FamilyMember?) {
        updateShoppingItem(
            item.copy(
                assignedToUid = member?.userId.orEmpty(),
                assignedToName = member?.displayName.orEmpty(),
            )
        )
    }

    fun deleteShoppingItem(item: ShoppingListItem) {
        val s = _uiState.value
        val familyId = s.activeFamily?.id ?: return
        val list = s.activeShoppingList ?: return
        if (!s.canMutate) return
        viewModelScope.launch {
            repository.deleteShoppingListItem(familyId, item.listId, item.id).onSuccess {
                val remaining = _uiState.value.activeShoppingItems.filterNot { it.id == item.id }
                syncListEstimatedTotal(list, remaining)
                _uiState.update { st ->
                    st.copy(
                        activeShoppingItems = remaining,
                        lastUndoAction = ShoppingUndoAction.DeleteItem(item.listId, item),
                        statusBanner = "Removed \"${item.name}\" (tap Undo to restore).",
                    )
                }
            }
        }
    }

    fun undoLastShoppingAction() {
        val action = _uiState.value.lastUndoAction ?: return
        val s = _uiState.value
        if (!s.canMutate) return
        viewModelScope.launch {
            when (action) {
                is ShoppingUndoAction.TogglePurchased -> {
                    repository.upsertShoppingListItem(action.item, isNew = false).onSuccess { restored ->
                        _uiState.update { st ->
                            st.copy(
                                activeShoppingItems = st.activeShoppingItems.map { if (it.id == restored.id) restored else it },
                                lastUndoAction = null,
                                statusBanner = "Undid change on \"${restored.name}\".",
                            )
                        }
                    }
                }
                is ShoppingUndoAction.DeleteItem -> {
                    repository.upsertShoppingListItem(action.item, isNew = true).onSuccess { restored ->
                        _uiState.update { st ->
                            st.copy(
                                activeShoppingItems = st.activeShoppingItems + restored,
                                lastUndoAction = null,
                                statusBanner = "Restored \"${restored.name}\".",
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * Completes purchased items on the active list into Shopping History, and OPTIONALLY
     * adds purchased items into Pantry ONLY when the user explicitly opts in (`syncToPantry = true`).
     */
    fun completeShoppingTrip(syncPurchasedToPantry: Boolean) {
        val s = _uiState.value
        val familyId = s.activeFamily?.id ?: return
        val list = s.activeShoppingList ?: return
        if (!s.canMutate) return
        val purchased = s.activeShoppingItems.filter { it.purchased }
        if (purchased.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Mark at least one item as purchased before recording a shopping trip.") }
            return
        }
        val totalCost = purchased.mapNotNull { it.estimatedCost }.sum()
        viewModelScope.launch {
            val entry = ShoppingHistoryEntry(
                familyId = familyId,
                listId = list.id,
                listTitle = list.title,
                purchasedItemCount = purchased.size,
                totalEstimatedCost = totalCost,
                currency = list.currency,
                actorUid = s.currentUserId,
                actorName = s.currentUserName,
                summary = "Purchased ${purchased.size} item(s) from ${list.title}" +
                    if (syncPurchasedToPantry) " & added to pantry" else "",
            )
            repository.recordShoppingHistory(entry)

            if (syncPurchasedToPantry) {
                for (item in purchased) {
                    val existing = _uiState.value.pantryItems.firstOrNull {
                        SmartKitchenEngine.normalizeIngredientName(it.name) == item.normalizedName &&
                            SmartKitchenEngine.areUnitsCompatible(it.unit, item.unit)
                    }
                    if (existing != null && item.quantity != null) {
                        val delta = SmartKitchenEngine.convertCompatibleQuantity(item.quantity, item.unit, existing.unit) ?: item.quantity
                        repository.adjustPantryQuantity(
                            familyId = familyId,
                            itemId = existing.id,
                            delta = delta,
                            txType = PantryTransactionType.PURCHASE,
                            reason = "Purchased from ${list.title}",
                            estimatedCost = item.estimatedCost,
                            actorUid = s.currentUserId,
                            actorName = s.currentUserName,
                            isOwner = s.isOwner,
                        )
                    } else {
                        repository.upsertPantryItem(
                            item = PantryItem(
                                familyId = familyId,
                                name = item.name,
                                quantity = item.quantity ?: 1.0,
                                unit = item.unit.ifBlank { "pcs" },
                                category = item.category,
                                purchaseDateEpochMs = System.currentTimeMillis(),
                                storageLocation = "Pantry",
                                estimatedCost = item.estimatedCost,
                                currency = item.currency,
                                updatedByUid = s.currentUserId,
                            ),
                            actorUid = s.currentUserId,
                            actorName = s.currentUserName,
                            isOwner = s.isOwner,
                            isNew = true,
                        )
                    }
                }
            }

            val refreshedHistory = repository.loadShoppingHistory(familyId)
            val refreshedPantry = if (syncPurchasedToPantry) repository.loadPantryItems(familyId) else _uiState.value.pantryItems
            val refreshedTx = if (syncPurchasedToPantry) repository.loadPantryTransactions(familyId) else _uiState.value.pantryTransactions
            _uiState.update { st ->
                st.copy(
                    shoppingHistory = refreshedHistory,
                    pantryItems = refreshedPantry,
                    pantryTransactions = refreshedTx,
                    statusBanner = if (syncPurchasedToPantry) {
                        "Logged shopping trip (${purchased.size} items) & updated pantry stock."
                    } else {
                        "Logged shopping trip (${purchased.size} items) to history."
                    },
                )
            }
        }
    }

    fun buildShareShoppingListText(): String {
        val s = _uiState.value
        val list = s.activeShoppingList ?: return ""
        val familyName = s.activeFamily?.name ?: "Family Kitchen"
        return buildString {
            appendLine("🛒 ${list.title} — $familyName")
            if (list.budgetLimit != null) {
                appendLine("Budget: ${SmartKitchenEngine.formatMoney(list.budgetLimit, list.currency)}")
            }
            appendLine()
            val grouped = s.activeShoppingItems.groupBy { it.category }
            grouped.forEach { (cat, items) ->
                appendLine("[$cat]")
                items.forEach { item ->
                    val box = if (item.purchased) "☑" else "☐"
                    val qty = RecipeEngine.formatCulinaryQuantity(item.quantity)
                    val qtyPart = listOf(qty, item.unit).filter { it.isNotBlank() }.joinToString(" ")
                    val assignee = item.assignedToName.takeIf { it.isNotBlank() }?.let { " (@$it)" }.orEmpty()
                    appendLine("$box ${if (qtyPart.isNotBlank()) "$qtyPart " else ""}${item.name}$assignee")
                }
                appendLine()
            }
        }.trim()
    }

    private suspend fun syncListEstimatedTotal(list: ShoppingList, items: List<ShoppingListItem>) {
        val total = items.mapNotNull { it.estimatedCost }.sum()
        repository.updateShoppingList(list.copy(estimatedTotal = total), _uiState.value.currentUserId)
            .onSuccess { saved ->
                _uiState.update { st ->
                    st.copy(shoppingLists = st.shoppingLists.map { if (it.id == saved.id) saved else it })
                }
            }
    }

    // =========================================================================
    // 3. PANTRY INVENTORY OPERATIONS
    // =========================================================================

    fun setPantrySearch(query: String) {
        _uiState.update { it.copy(pantrySearchQuery = query) }
    }

    fun setPantryCategoryFilter(category: String?) {
        _uiState.update { it.copy(pantryCategoryFilter = category) }
    }

    fun setPantryQuickFilter(filter: String) {
        _uiState.update { it.copy(pantryQuickFilter = filter) }
    }

    fun togglePantrySortByExpiry() {
        _uiState.update { it.copy(pantrySortByExpiry = !it.pantrySortByExpiry) }
    }

    fun savePantryItem(item: PantryItem, isNew: Boolean) {
        val s = _uiState.value
        val familyId = s.activeFamily?.id ?: return
        if (!s.canMutate) {
            _uiState.update { it.copy(errorMessage = "Viewer role has read-only access to pantry inventory.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.upsertPantryItem(
                item = item.copy(familyId = familyId),
                actorUid = s.currentUserId,
                actorName = s.currentUserName,
                isOwner = s.isOwner,
                isNew = isNew,
            ).fold(
                onSuccess = { saved ->
                    val nextPantry = if (isNew) listOf(saved) + _uiState.value.pantryItems
                    else _uiState.value.pantryItems.map { if (it.id == saved.id) saved else it }
                    val tx = repository.loadPantryTransactions(familyId)
                    val key = SmartKitchenEngine.buildIdempotencyKey(familyId, AutomationEventType.PANTRY_QUANTITY_UPDATED, "${saved.id}_${saved.quantity}")
                    repository.emitAutomationEvent(
                        familyId = familyId,
                        eventType = AutomationEventType.PANTRY_QUANTITY_UPDATED,
                        idempotencyKey = key,
                        actorUid = s.currentUserId,
                        summary = "${if (isNew) "Added" else "Updated"} pantry item \"${saved.name}\" (${saved.quantity ?: "—"} ${saved.unit})",
                    )
                    evaluateAndRecordAlerts(familyId, s.currentUserId, nextPantry, _uiState.value.leftovers, _uiState.value.notificationPreference)
                    val notifications = repository.loadNotifications(familyId)
                    val events = repository.loadAutomationEvents(familyId)
                    _uiState.update { st ->
                        st.copy(
                            isMutating = false,
                            pantryItems = nextPantry,
                            pantryTransactions = tx,
                            notifications = notifications,
                            automationEvents = events,
                            statusBanner = if (isNew) "Added \"${saved.name}\" to pantry." else "Updated \"${saved.name}\".",
                        )
                    }
                    recomputeRecommendations()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isMutating = false, errorMessage = err.message) }
                },
            )
        }
    }

    fun adjustPantryItemStock(
        item: PantryItem,
        delta: Double,
        txType: PantryTransactionType,
        reason: String = "",
        estimatedCost: Double? = null,
        isAdminOverride: Boolean = false,
    ) {
        val s = _uiState.value
        val familyId = s.activeFamily?.id ?: return
        if (!s.canMutate) {
            _uiState.update { it.copy(errorMessage = "Viewer role cannot adjust pantry stock.") }
            return
        }
        viewModelScope.launch {
            repository.adjustPantryQuantity(
                familyId = familyId,
                itemId = item.id,
                delta = delta,
                txType = txType,
                reason = reason,
                estimatedCost = estimatedCost,
                actorUid = s.currentUserId,
                actorName = s.currentUserName,
                isOwner = s.isOwner,
                isAdminOverride = isAdminOverride,
            ).fold(
                onSuccess = { (updated, tx) ->
                    val nextPantry = _uiState.value.pantryItems.map { if (it.id == updated.id) updated else it }
                    val key = SmartKitchenEngine.buildIdempotencyKey(familyId, AutomationEventType.PANTRY_QUANTITY_UPDATED, "${updated.id}_${tx.id}")
                    repository.emitAutomationEvent(
                        familyId = familyId,
                        eventType = AutomationEventType.PANTRY_QUANTITY_UPDATED,
                        idempotencyKey = key,
                        actorUid = s.currentUserId,
                        summary = "${txType.label}: ${updated.name} -> ${updated.quantity} ${updated.unit}",
                    )
                    evaluateAndRecordAlerts(familyId, s.currentUserId, nextPantry, _uiState.value.leftovers, _uiState.value.notificationPreference)
                    val notifications = repository.loadNotifications(familyId)
                    val events = repository.loadAutomationEvents(familyId)
                    _uiState.update { st ->
                        st.copy(
                            pantryItems = nextPantry,
                            pantryTransactions = listOf(tx) + st.pantryTransactions,
                            notifications = notifications,
                            automationEvents = events,
                            statusBanner = "${updated.name}: ${RecipeEngine.formatCulinaryQuantity(updated.quantity).ifBlank { updated.quantity.toString() }} ${updated.unit}",
                        )
                    }
                    recomputeRecommendations()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Could not adjust pantry stock.") }
                },
            )
        }
    }

    fun deletePantryItem(item: PantryItem) {
        val s = _uiState.value
        val familyId = s.activeFamily?.id ?: return
        if (!s.canMutate) return
        viewModelScope.launch {
            repository.deletePantryItem(familyId, item.id).onSuccess {
                _uiState.update { st ->
                    st.copy(
                        pantryItems = st.pantryItems.filterNot { it.id == item.id },
                        statusBanner = "Removed \"${item.name}\" from pantry.",
                    )
                }
                recomputeRecommendations()
            }
        }
    }

    // =========================================================================
    // 4. LEFTOVER MANAGEMENT
    // =========================================================================

    fun saveLeftover(item: LeftoverItem, isNew: Boolean) {
        val s = _uiState.value
        val familyId = s.activeFamily?.id ?: return
        if (!s.canMutate) {
            _uiState.update { it.copy(errorMessage = "Viewer role cannot log or edit leftovers.") }
            return
        }
        viewModelScope.launch {
            repository.upsertLeftover(
                item = item.copy(familyId = familyId, createdByUid = item.createdByUid.ifBlank { s.currentUserId }),
                actorUid = s.currentUserId,
                isNew = isNew,
            ).fold(
                onSuccess = { saved ->
                    val nextLeftovers = if (isNew) listOf(saved) + _uiState.value.leftovers
                    else _uiState.value.leftovers.map { if (it.id == saved.id) saved else it }
                    if (isNew) {
                        val key = SmartKitchenEngine.buildIdempotencyKey(familyId, AutomationEventType.LEFTOVER_RECORDED, saved.id)
                        repository.emitAutomationEvent(
                            familyId = familyId,
                            eventType = AutomationEventType.LEFTOVER_RECORDED,
                            idempotencyKey = key,
                            actorUid = s.currentUserId,
                            summary = "Recorded leftover \"${saved.dishName}\" (${saved.storageMethod})",
                        )
                    }
                    evaluateAndRecordAlerts(familyId, s.currentUserId, _uiState.value.pantryItems, nextLeftovers, _uiState.value.notificationPreference)
                    val notifications = repository.loadNotifications(familyId)
                    val events = repository.loadAutomationEvents(familyId)
                    _uiState.update { st ->
                        st.copy(
                            leftovers = nextLeftovers,
                            notifications = notifications,
                            automationEvents = events,
                            statusBanner = if (isNew) "Recorded leftover \"${saved.dishName}\"." else "Updated leftover \"${saved.dishName}\".",
                        )
                    }
                    recomputeRecommendations()
                },
                onFailure = { err -> _uiState.update { it.copy(errorMessage = err.message) } },
            )
        }
    }

    fun markLeftoverStatus(item: LeftoverItem, status: LeftoverStatus) {
        saveLeftover(item.copy(status = status.wireValue), isNew = false)
    }

    fun deleteLeftover(item: LeftoverItem) {
        val s = _uiState.value
        val familyId = s.activeFamily?.id ?: return
        if (!s.canMutate) return
        viewModelScope.launch {
            repository.deleteLeftover(familyId, item.id).onSuccess {
                _uiState.update { st ->
                    st.copy(
                        leftovers = st.leftovers.filterNot { it.id == item.id },
                        statusBanner = "Deleted leftover \"${item.dishName}\".",
                    )
                }
                recomputeRecommendations()
            }
        }
    }

    // =========================================================================
    // 5. ALERTS & NOTIFICATION PREFERENCES
    // =========================================================================

    fun saveNotificationPreferences(pref: NotificationPreference) {
        val s = _uiState.value
        val familyId = s.activeFamily?.id ?: return
        viewModelScope.launch {
            val scoped = pref.copy(familyId = familyId, userId = s.currentUserId)
            repository.saveNotificationPreference(scoped).fold(
                onSuccess = { saved ->
                    evaluateAndRecordAlerts(familyId, s.currentUserId, _uiState.value.pantryItems, _uiState.value.leftovers, saved)
                    val notifications = repository.loadNotifications(familyId)
                    _uiState.update { st ->
                        st.copy(
                            notificationPreference = saved,
                            notifications = notifications,
                            statusBanner = "Saved alert preferences (lead time: ${saved.expiryLeadDays} days).",
                        )
                    }
                },
                onFailure = { err -> _uiState.update { it.copy(errorMessage = err.message) } },
            )
        }
    }

    fun markNotificationRead(notif: KitchenNotification) {
        val familyId = _uiState.value.activeFamily?.id ?: return
        viewModelScope.launch {
            repository.markNotificationRead(familyId, notif.id).onSuccess {
                _uiState.update { st ->
                    st.copy(notifications = st.notifications.map { if (it.id == notif.id) it.copy(read = true) else it })
                }
            }
        }
    }

    private suspend fun evaluateAndRecordAlerts(
        familyId: String,
        userId: String,
        pantryItems: List<PantryItem>,
        leftovers: List<LeftoverItem>,
        prefs: NotificationPreference,
    ) {
        val candidates = SmartKitchenEngine.evaluateAlertCandidates(
            familyId = familyId,
            pantryItems = pantryItems,
            leftovers = leftovers,
            prefs = prefs,
        )
        for (c in candidates) {
            val inserted = repository.recordNotificationIdempotent(
                KitchenNotification(
                    familyId = familyId,
                    userId = "",
                    category = c.category,
                    title = c.title,
                    body = c.body,
                    relatedEntityId = c.relatedEntityId,
                    idempotencyKey = c.idempotencyKey,
                )
            )
            if (inserted) {
                repository.emitAutomationEvent(
                    familyId = familyId,
                    eventType = c.eventType,
                    idempotencyKey = c.idempotencyKey,
                    actorUid = userId,
                    summary = c.title,
                    payloadJson = "{\"entityId\":\"${c.relatedEntityId}\",\"category\":\"${c.category}\"}",
                )
            }
        }
    }
}

class SmartKitchenViewModelFactory(
    private val repository: SmartKitchenRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SmartKitchenViewModel::class.java)) {
            return SmartKitchenViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
