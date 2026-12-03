package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AiShoppingProposalItem
import com.example.core.RecipeEngine
import com.example.core.RecipeFilterState
import com.example.data.local.ActiveWorkspaceStore
import com.example.data.model.ActivityLogEntry
import com.example.data.model.ExtendedUserPreferences
import com.example.data.model.FamilyInvitation
import com.example.data.model.FamilyMember
import com.example.data.model.FamilyRole
import com.example.data.model.FamilyWorkspace
import com.example.data.model.PendingMediaUpload
import com.example.data.model.Recipe
import com.example.data.model.RecipeCollection
import com.example.data.model.RecipeDraftInput
import com.example.data.model.RecipeFavorite
import com.example.data.model.RecipeMedia
import com.example.data.model.RecipeSortOption
import com.example.data.model.RecipeVersion
import com.example.data.model.RecipeViewMode
import com.example.data.model.ShoppingItem
import com.example.data.model.UserProfile
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * 100% local on-device Guest Mode session controller.
 *
 * Security & Compliance:
 * - Makes ZERO Firebase Auth anonymous calls and ZERO Cloud Firestore calls.
 * - Starts with a real empty local kitchen (zero fake sample recipes).
 * - Preserves full multi-workspace isolation, recipe versioning, photo uploads,
 *   collections, favourites, shopping list aggregation, and theme switching locally.
 */
class GuestSessionViewModel(
    private val workspaceStore: ActiveWorkspaceStore? = null,
) : ViewModel() {

    companion object {
        const val GUEST_USER_ID = "guest_local"
        private const val INITIAL_FAMILY_ID = "fam_guest_local_1"
        private const val CLOUD_SYNC_NOTICE =
            "Sign in with Google from Settings to invite family members and sync across devices."
    }

    private val recipesByFamily = mutableMapOf<String, List<Recipe>>()
    private val mediaByRecipe = mutableMapOf<String, List<RecipeMedia>>()
    private val versionsByRecipe = mutableMapOf<String, List<RecipeVersion>>()
    private val favoritesByFamily = mutableMapOf<String, List<RecipeFavorite>>()
    private val collectionsByFamily = mutableMapOf<String, List<RecipeCollection>>()
    private val shoppingByFamily = mutableMapOf<String, List<ShoppingItem>>()
    private val logsByFamily = mutableMapOf<String, List<ActivityLogEntry>>()

    private val initialTimestamp = Timestamp.now()
    private val defaultFamily = FamilyWorkspace(
        id = INITIAL_FAMILY_ID,
        name = "Guest Kitchen",
        description = "Your local kitchen on this device",
        avatarEmoji = "🍲",
        accentColor = "#8B5CF6",
        ownerId = GUEST_USER_ID,
        memberUids = listOf(GUEST_USER_ID),
        memberCount = 1L,
        createdAt = initialTimestamp,
        updatedAt = initialTimestamp,
    )

    private val _workspaceUiState = MutableStateFlow(
        WorkspaceUiState(
            isBootstrapping = false,
            isMutating = false,
            userId = GUEST_USER_ID,
            profile = UserProfile(
                id = GUEST_USER_ID,
                userId = GUEST_USER_ID,
                email = "Local Guest Session",
                displayName = "Guest Chef",
                activeFamilyId = INITIAL_FAMILY_ID,
                unitSystem = "metric",
                themeMode = "system",
                createdAt = initialTimestamp,
                updatedAt = initialTimestamp,
            ),
            families = listOf(defaultFamily),
            activeFamily = defaultFamily,
            currentUserRole = FamilyRole.OWNER,
            activeMembers = listOf(buildGuestMember(INITIAL_FAMILY_ID, "Guest Chef")),
            isLoadingMembers = false,
            activityLogs = emptyList(),
        )
    )
    val workspaceUiState: StateFlow<WorkspaceUiState> = _workspaceUiState.asStateFlow()

    private val _recipeUiState = MutableStateFlow(
        RecipeUiState(
            activeFamily = defaultFamily,
            currentUserRole = FamilyRole.OWNER,
            isLoadingRecipes = false,
            recipes = emptyList(),
            favorites = emptyList(),
            collections = emptyList(),
            shoppingItems = emptyList(),
        )
    )
    val recipeUiState: StateFlow<RecipeUiState> = _recipeUiState.asStateFlow()

    init {
        workspaceStore?.let { store ->
            viewModelScope.launch {
                store.observeThemeMode().collect { mode ->
                    _workspaceUiState.update { state ->
                        val prof = state.profile ?: return@update state
                        if (prof.themeMode == mode) state
                        else state.copy(profile = prof.copy(themeMode = mode))
                    }
                }
            }
            viewModelScope.launch {
                store.observeExtendedPreferences(GUEST_USER_ID).collect { extPrefs ->
                    _workspaceUiState.update { it.copy(extendedPreferences = extPrefs) }
                }
            }
        }
    }

    private fun buildGuestMember(familyId: String, displayName: String): FamilyMember {
        val now = Timestamp.now()
        return FamilyMember(
            id = GUEST_USER_ID,
            userId = GUEST_USER_ID,
            familyId = familyId,
            ownerId = GUEST_USER_ID,
            displayName = displayName,
            email = "Local Guest Session",
            role = FamilyRole.OWNER.wireValue,
            joinedAt = now,
            updatedAt = now,
        )
    }

    private fun currentDisplayName(): String =
        _workspaceUiState.value.profile?.displayName?.ifBlank { "Guest Chef" } ?: "Guest Chef"

    private fun appendActivityLog(familyId: String, actionType: String, summary: String) {
        val entry = ActivityLogEntry(
            id = "log_${UUID.randomUUID().toString().take(8)}",
            familyId = familyId,
            ownerId = GUEST_USER_ID,
            actorUid = GUEST_USER_ID,
            actorName = currentDisplayName(),
            actionType = actionType,
            summary = summary,
            createdAt = Timestamp.now(),
        )
        val updated = (listOf(entry) + (logsByFamily[familyId].orEmpty())).take(50)
        logsByFamily[familyId] = updated
        if (_workspaceUiState.value.activeFamily?.id == familyId) {
            _workspaceUiState.update { it.copy(activityLogs = updated) }
        }
    }

    private fun syncActiveFamilyRecipeState(family: FamilyWorkspace?) {
        if (family == null) {
            _recipeUiState.update {
                RecipeUiState(
                    activeFamily = null,
                    currentUserRole = FamilyRole.VIEWER,
                    viewMode = it.viewMode,
                )
            }
            return
        }
        val famId = family.id
        _recipeUiState.update {
            RecipeUiState(
                activeFamily = family,
                currentUserRole = FamilyRole.OWNER,
                isLoadingRecipes = false,
                recipes = recipesByFamily[famId].orEmpty(),
                favorites = favoritesByFamily[famId].orEmpty(),
                collections = collectionsByFamily[famId].orEmpty(),
                shoppingItems = shoppingByFamily[famId].orEmpty(),
                viewMode = it.viewMode,
            )
        }
    }

    // -------------------------------------------------------------------------
    // Workspace Operations (Local)
    // -------------------------------------------------------------------------
    fun switchWorkspace(familyId: String) {
        if (familyId.isBlank() || familyId == _workspaceUiState.value.activeFamily?.id) return
        val target = _workspaceUiState.value.families.firstOrNull { it.id == familyId } ?: return
        _workspaceUiState.update {
            it.copy(
                activeFamily = target,
                currentUserRole = FamilyRole.OWNER,
                activeMembers = listOf(buildGuestMember(target.id, currentDisplayName())),
                activityLogs = logsByFamily[target.id].orEmpty(),
                statusBanner = "Switched to ${target.name}",
                errorMessage = null,
            )
        }
        syncActiveFamilyRecipeState(target)
    }

    fun createFamily(
        name: String,
        description: String,
        avatarEmoji: String,
        accentColor: String,
        onSuccess: () -> Unit = {},
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            _workspaceUiState.update { it.copy(errorMessage = "Please enter a family kitchen name.") }
            return
        }
        val now = Timestamp.now()
        val newFam = FamilyWorkspace(
            id = "fam_guest_${UUID.randomUUID().toString().take(8)}",
            name = cleanName.take(80),
            description = description.trim().take(240),
            avatarEmoji = avatarEmoji.ifBlank { "🍲" },
            accentColor = accentColor.ifBlank { "#8B5CF6" },
            ownerId = GUEST_USER_ID,
            memberUids = listOf(GUEST_USER_ID),
            memberCount = 1L,
            createdAt = now,
            updatedAt = now,
        )
        val updatedFamilies = _workspaceUiState.value.families + newFam
        _workspaceUiState.update {
            it.copy(
                families = updatedFamilies,
                activeFamily = newFam,
                currentUserRole = FamilyRole.OWNER,
                activeMembers = listOf(buildGuestMember(newFam.id, currentDisplayName())),
                activityLogs = emptyList(),
                statusBanner = "Created kitchen \"${newFam.name}\"",
                errorMessage = null,
            )
        }
        syncActiveFamilyRecipeState(newFam)
        appendActivityLog(newFam.id, "family_created", "Created local kitchen ${newFam.name}")
        onSuccess()
    }

    fun editActiveFamily(
        name: String,
        description: String,
        avatarEmoji: String,
        accentColor: String,
        onSuccess: () -> Unit = {},
    ) {
        val current = _workspaceUiState.value.activeFamily ?: return
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            _workspaceUiState.update { it.copy(errorMessage = "Family name cannot be empty.") }
            return
        }
        val updated = current.copy(
            name = cleanName.take(80),
            description = description.trim().take(240),
            avatarEmoji = avatarEmoji.ifBlank { current.avatarEmoji },
            accentColor = accentColor.ifBlank { current.accentColor },
            updatedAt = Timestamp.now(),
        )
        _workspaceUiState.update { state ->
            state.copy(
                families = state.families.map { if (it.id == updated.id) updated else it },
                activeFamily = updated,
                statusBanner = "Updated kitchen details",
                errorMessage = null,
            )
        }
        _recipeUiState.update { it.copy(activeFamily = updated) }
        onSuccess()
    }

    fun deleteSoleOwnerWorkspace() {
        val current = _workspaceUiState.value.activeFamily ?: return
        val remaining = _workspaceUiState.value.families.filterNot { it.id == current.id }
        recipesByFamily.remove(current.id)?.forEach { r ->
            mediaByRecipe.remove(r.id)
            versionsByRecipe.remove(r.id)
        }
        favoritesByFamily.remove(current.id)
        collectionsByFamily.remove(current.id)
        shoppingByFamily.remove(current.id)
        logsByFamily.remove(current.id)

        val nextFamily = remaining.firstOrNull()
        _workspaceUiState.update {
            it.copy(
                families = remaining,
                activeFamily = nextFamily,
                currentUserRole = if (nextFamily != null) FamilyRole.OWNER else FamilyRole.VIEWER,
                activeMembers = nextFamily?.let { f -> listOf(buildGuestMember(f.id, currentDisplayName())) }.orEmpty(),
                activityLogs = nextFamily?.let { f -> logsByFamily[f.id].orEmpty() }.orEmpty(),
                statusBanner = "Deleted ${current.name}",
                errorMessage = null,
            )
        }
        syncActiveFamilyRecipeState(nextFamily)
    }

    fun savePreferences(
        displayName: String,
        unitSystem: String,
        themeMode: String,
        dietaryTags: List<String>? = null,
        allergens: List<String>? = null,
    ) {
        val cleanName = displayName.trim().ifBlank { "Guest Chef" }.take(80)
        val now = Timestamp.now()
        _workspaceUiState.update { state ->
            val currentProf = state.profile ?: UserProfile(id = GUEST_USER_ID, userId = GUEST_USER_ID)
            val updatedProfile = currentProf.copy(
                displayName = cleanName,
                unitSystem = unitSystem,
                themeMode = themeMode,
                dietaryTags = dietaryTags ?: currentProf.dietaryTags,
                allergens = allergens ?: currentProf.allergens,
                updatedAt = now,
            )
            state.copy(
                profile = updatedProfile,
                activeMembers = state.activeMembers.map { it.copy(displayName = cleanName, updatedAt = now) },
                statusBanner = "Preferences saved",
                errorMessage = null,
            )
        }
        workspaceStore?.let { store ->
            viewModelScope.launch { store.setThemeMode(themeMode) }
        }
    }

    fun saveExtendedPreferences(updated: ExtendedUserPreferences, bannerMessage: String = "Settings saved") {
        _workspaceUiState.update {
            it.copy(
                extendedPreferences = updated,
                statusBanner = bannerMessage,
                errorMessage = null,
            )
        }
        workspaceStore?.let { store ->
            viewModelScope.launch { store.saveExtendedPreferences(GUEST_USER_ID, updated) }
        }
    }

    fun showCloudOnlyNotice() {
        _workspaceUiState.update { it.copy(errorMessage = CLOUD_SYNC_NOTICE) }
    }

    fun setAuthError(message: String) {
        _workspaceUiState.update { it.copy(errorMessage = message) }
    }

    fun clearLookedUpInvitation() {
        _workspaceUiState.update { it.copy(lookedUpInvitation = null) }
    }

    // -------------------------------------------------------------------------
    // Recipe Operations (Local)
    // -------------------------------------------------------------------------
    fun selectRecipe(recipeId: String?) {
        if (recipeId.isNullOrBlank()) {
            _recipeUiState.update {
                it.copy(
                    selectedRecipeId = null,
                    selectedRecipeMedia = emptyList(),
                    selectedRecipeVersions = emptyList(),
                    isLoadingDetailExtras = false,
                )
            }
        } else {
            _recipeUiState.update {
                it.copy(
                    selectedRecipeId = recipeId,
                    selectedRecipeMedia = mediaByRecipe[recipeId].orEmpty(),
                    selectedRecipeVersions = versionsByRecipe[recipeId].orEmpty(),
                    isLoadingDetailExtras = false,
                )
            }
        }
    }

    fun updateFilter(transform: (RecipeFilterState) -> RecipeFilterState) {
        _recipeUiState.update {
            it.copy(
                filterState = transform(it.filterState),
                visibleCount = RecipeUiState.PAGE_SIZE,
            )
        }
    }

    fun resetFilters() {
        _recipeUiState.update {
            it.copy(
                filterState = RecipeFilterState(sortOption = it.filterState.sortOption),
                visibleCount = RecipeUiState.PAGE_SIZE,
            )
        }
    }

    fun setSortOption(option: RecipeSortOption) {
        updateFilter { it.copy(sortOption = option) }
    }

    fun toggleViewMode() {
        _recipeUiState.update {
            it.copy(
                viewMode = if (it.viewMode == RecipeViewMode.GRID) RecipeViewMode.LIST else RecipeViewMode.GRID
            )
        }
    }

    fun loadMoreRecipes() {
        _recipeUiState.update { it.copy(visibleCount = it.visibleCount + RecipeUiState.PAGE_SIZE) }
    }

    fun saveRecipe(
        existingRecipe: Recipe?,
        input: RecipeDraftInput,
        pendingMedia: List<PendingMediaUpload>,
        removedMediaIds: List<String>,
        onSaved: (String) -> Unit = {},
    ) {
        val family = _workspaceUiState.value.activeFamily ?: return
        val cleanTitle = input.title.trim()
        if (cleanTitle.isBlank()) {
            _recipeUiState.update { it.copy(errorMessage = "Please enter a recipe title.") }
            return
        }

        val now = Timestamp.now()
        val recipeId = existingRecipe?.id ?: "rec_guest_${UUID.randomUUID().toString().take(8)}"
        val existingMedia = mediaByRecipe[recipeId].orEmpty()
        val keptMedia = existingMedia.filterNot { it.id in removedMediaIds }
        val newMediaItems = pendingMedia.filterNot { it.isExisting }.map { pending ->
            RecipeMedia(
                id = pending.mediaId.ifBlank { "med_${UUID.randomUUID().toString().take(8)}" },
                familyId = family.id,
                recipeId = recipeId,
                uploadedByUid = GUEST_USER_ID,
                mediaRole = pending.mediaRole,
                mimeType = pending.mimeType,
                sizeBytes = pending.sizeBytes,
                dataUri = pending.dataUri,
                caption = pending.caption,
                sortOrder = pending.sortOrder,
                createdAt = now,
            )
        }
        val mergedMedia = (keptMedia + newMediaItems).sortedBy { it.sortOrder }
        mediaByRecipe[recipeId] = mergedMedia

        val mainMedia = mergedMedia.firstOrNull { it.mediaRole == "main" } ?: mergedMedia.firstOrNull()
        val resolvedCoverId = input.coverMediaId.ifBlank { mainMedia?.id.orEmpty() }
        val resolvedCoverData = input.coverImageData.ifBlank { mainMedia?.dataUri.orEmpty() }

        val nextVersionNumber = (existingRecipe?.currentVersion ?: 0) + 1
        val normalizedIngredients = input.ingredients.mapIndexed { idx, ing ->
            ing.copy(
                id = ing.id.ifBlank { "ing_${idx}_${UUID.randomUUID().toString().take(6)}" },
                sortOrder = idx,
            )
        }
        val normalizedSteps = input.steps.mapIndexed { idx, step ->
            step.copy(
                id = step.id.ifBlank { "step_${idx}_${UUID.randomUUID().toString().take(6)}" },
                stepNumber = idx + 1,
            )
        }

        val savedRecipe = Recipe(
            id = recipeId,
            familyId = family.id,
            title = cleanTitle.take(140),
            shortDescription = input.shortDescription.trim().take(500),
            cuisine = input.cuisine.trim().take(60),
            mealCategory = input.mealCategory.trim().take(60),
            prepMinutes = input.prepMinutes.coerceAtLeast(0),
            cookMinutes = input.cookMinutes.coerceAtLeast(0),
            totalMinutes = (input.prepMinutes + input.cookMinutes).coerceAtLeast(0),
            servings = input.servings.coerceAtLeast(0.5),
            difficulty = input.difficulty.wireValue,
            ingredients = normalizedIngredients,
            steps = normalizedSteps,
            tags = input.tags.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
            dietaryLabels = input.dietaryLabels.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
            contributorUid = existingRecipe?.contributorUid?.ifBlank { GUEST_USER_ID } ?: GUEST_USER_ID,
            contributorName = input.contributorName.trim().ifBlank { currentDisplayName() },
            familyStory = input.familyStory.trim().take(2000),
            sourceInfo = input.sourceInfo.trim().take(300),
            status = input.status.wireValue,
            coverMediaId = resolvedCoverId,
            coverImageData = resolvedCoverData,
            currentVersion = nextVersionNumber,
            favoriteCount = existingRecipe?.favoriteCount ?: 0,
            createdByUid = existingRecipe?.createdByUid ?: GUEST_USER_ID,
            updatedByUid = GUEST_USER_ID,
            createdAt = existingRecipe?.createdAt ?: now,
            updatedAt = now,
        )

        val photosChanged = newMediaItems.isNotEmpty() || removedMediaIds.isNotEmpty()
        val (changedSections, summary) = RecipeEngine.detectVersionChanges(
            oldRecipe = existingRecipe,
            newRecipe = savedRecipe,
            photosChanged = photosChanged,
        )

        val versionSnapshot = RecipeVersion(
            id = "ver_${nextVersionNumber}_${UUID.randomUUID().toString().take(6)}",
            familyId = family.id,
            recipeId = recipeId,
            versionNumber = nextVersionNumber,
            editedByUid = GUEST_USER_ID,
            editorName = currentDisplayName(),
            changeSummary = summary,
            changedSections = changedSections,
            snapshotTitle = savedRecipe.title,
            snapshotDescription = savedRecipe.shortDescription,
            snapshotServings = savedRecipe.servings,
            snapshotPrepMinutes = savedRecipe.prepMinutes,
            snapshotCookMinutes = savedRecipe.cookMinutes,
            snapshotDifficulty = savedRecipe.difficulty,
            snapshotCuisine = savedRecipe.cuisine,
            snapshotMealCategory = savedRecipe.mealCategory,
            snapshotFamilyStory = savedRecipe.familyStory,
            snapshotSourceInfo = savedRecipe.sourceInfo,
            snapshotCoverImageData = savedRecipe.coverImageData,
            snapshotIngredients = savedRecipe.ingredients,
            snapshotSteps = savedRecipe.steps,
            snapshotTags = savedRecipe.tags,
            snapshotDietaryLabels = savedRecipe.dietaryLabels,
            createdAt = now,
        )
        val updatedVersions = listOf(versionSnapshot) + versionsByRecipe[recipeId].orEmpty()
        versionsByRecipe[recipeId] = updatedVersions

        val currentRecipes = recipesByFamily[family.id].orEmpty()
        val updatedRecipes = if (existingRecipe == null) {
            listOf(savedRecipe) + currentRecipes
        } else {
            currentRecipes.map { if (it.id == recipeId) savedRecipe else it }
        }
        recipesByFamily[family.id] = updatedRecipes

        val label = if (input.status.wireValue == "draft") "Saved draft" else "Published recipe"
        _recipeUiState.update { state ->
            state.copy(
                recipes = updatedRecipes,
                selectedRecipeMedia = if (state.selectedRecipeId == recipeId) mergedMedia else state.selectedRecipeMedia,
                selectedRecipeVersions = if (state.selectedRecipeId == recipeId) updatedVersions else state.selectedRecipeVersions,
                statusBanner = "$label \"${savedRecipe.title}\"",
                errorMessage = null,
            )
        }
        appendActivityLog(family.id, if (existingRecipe == null) "recipe_created" else "recipe_updated", "$label ${savedRecipe.title}")
        onSaved(recipeId)
    }

    fun deleteRecipe(recipe: Recipe, onDeleted: () -> Unit = {}) {
        val family = _workspaceUiState.value.activeFamily ?: return
        val updatedRecipes = recipesByFamily[family.id].orEmpty().filterNot { it.id == recipe.id }
        recipesByFamily[family.id] = updatedRecipes
        mediaByRecipe.remove(recipe.id)
        versionsByRecipe.remove(recipe.id)

        val updatedFavs = favoritesByFamily[family.id].orEmpty().filterNot { it.recipeId == recipe.id }
        favoritesByFamily[family.id] = updatedFavs

        val updatedCols = collectionsByFamily[family.id].orEmpty().map { col ->
            if (recipe.id in col.recipeIds) col.copy(recipeIds = col.recipeIds.filterNot { it == recipe.id })
            else col
        }
        collectionsByFamily[family.id] = updatedCols

        _recipeUiState.update { state ->
            val wasSelected = state.selectedRecipeId == recipe.id
            state.copy(
                recipes = updatedRecipes,
                favorites = updatedFavs,
                collections = updatedCols,
                selectedRecipeId = if (wasSelected) null else state.selectedRecipeId,
                selectedRecipeMedia = if (wasSelected) emptyList() else state.selectedRecipeMedia,
                selectedRecipeVersions = if (wasSelected) emptyList() else state.selectedRecipeVersions,
                statusBanner = "Deleted \"${recipe.title}\"",
                errorMessage = null,
            )
        }
        onDeleted()
    }

    fun restoreVersion(recipe: Recipe, version: RecipeVersion, onRestored: () -> Unit = {}) {
        val family = _workspaceUiState.value.activeFamily ?: return
        val now = Timestamp.now()
        val newVersionNum = recipe.currentVersion + 1
        val restored = recipe.copy(
            title = version.snapshotTitle,
            shortDescription = version.snapshotDescription,
            servings = version.snapshotServings,
            prepMinutes = version.snapshotPrepMinutes,
            cookMinutes = version.snapshotCookMinutes,
            totalMinutes = version.snapshotPrepMinutes + version.snapshotCookMinutes,
            difficulty = version.snapshotDifficulty,
            cuisine = version.snapshotCuisine,
            mealCategory = version.snapshotMealCategory,
            familyStory = version.snapshotFamilyStory,
            sourceInfo = version.snapshotSourceInfo,
            coverImageData = version.snapshotCoverImageData,
            ingredients = version.snapshotIngredients,
            steps = version.snapshotSteps,
            tags = version.snapshotTags,
            dietaryLabels = version.snapshotDietaryLabels,
            currentVersion = newVersionNum,
            updatedByUid = GUEST_USER_ID,
            updatedAt = now,
        )
        val restoredVersion = version.copy(
            id = "ver_${newVersionNum}_${UUID.randomUUID().toString().take(6)}",
            versionNumber = newVersionNum,
            editedByUid = GUEST_USER_ID,
            editorName = currentDisplayName(),
            changeSummary = "Restored from v${version.versionNumber}",
            changedSections = listOf("Restored"),
            createdAt = now,
        )
        val updatedVersions = listOf(restoredVersion) + versionsByRecipe[recipe.id].orEmpty()
        versionsByRecipe[recipe.id] = updatedVersions

        val updatedRecipes = recipesByFamily[family.id].orEmpty().map {
            if (it.id == recipe.id) restored else it
        }
        recipesByFamily[family.id] = updatedRecipes

        _recipeUiState.update { state ->
            state.copy(
                recipes = updatedRecipes,
                selectedRecipeVersions = if (state.selectedRecipeId == recipe.id) updatedVersions else state.selectedRecipeVersions,
                statusBanner = "Restored v${version.versionNumber} as v$newVersionNum",
                errorMessage = null,
            )
        }
        onRestored()
    }

    fun toggleFavorite(recipe: Recipe) {
        val family = _workspaceUiState.value.activeFamily ?: return
        val currentFavs = favoritesByFamily[family.id].orEmpty()
        val existing = currentFavs.firstOrNull { it.recipeId == recipe.id && it.userId == GUEST_USER_ID }
        val updatedFavs = if (existing != null) {
            currentFavs.filterNot { it.id == existing.id }
        } else {
            currentFavs + RecipeFavorite(
                id = "${recipe.id}_$GUEST_USER_ID",
                familyId = family.id,
                recipeId = recipe.id,
                userId = GUEST_USER_ID,
                createdAt = Timestamp.now(),
            )
        }
        favoritesByFamily[family.id] = updatedFavs

        val delta = if (existing != null) -1 else 1
        val updatedRecipes = recipesByFamily[family.id].orEmpty().map {
            if (it.id == recipe.id) it.copy(favoriteCount = (it.favoriteCount + delta).coerceAtLeast(0)) else it
        }
        recipesByFamily[family.id] = updatedRecipes

        _recipeUiState.update {
            it.copy(
                recipes = updatedRecipes,
                favorites = updatedFavs,
                statusBanner = if (existing == null) "Added \"${recipe.title}\" to favourites"
                else "Removed \"${recipe.title}\" from favourites",
            )
        }
    }

    fun createCollection(
        name: String,
        description: String,
        emoji: String,
        accentColor: String,
        onCreated: () -> Unit = {},
    ) {
        val family = _workspaceUiState.value.activeFamily ?: return
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        val now = Timestamp.now()
        val col = RecipeCollection(
            id = "col_guest_${UUID.randomUUID().toString().take(8)}",
            familyId = family.id,
            name = cleanName.take(80),
            description = description.trim().take(240),
            emoji = emoji.ifBlank { "📖" },
            accentColor = accentColor.ifBlank { "#8B5CF6" },
            recipeIds = emptyList(),
            createdByUid = GUEST_USER_ID,
            createdAt = now,
            updatedAt = now,
        )
        val updatedCols = listOf(col) + collectionsByFamily[family.id].orEmpty()
        collectionsByFamily[family.id] = updatedCols
        _recipeUiState.update {
            it.copy(collections = updatedCols, statusBanner = "Created collection \"${col.name}\"")
        }
        onCreated()
    }

    fun updateCollection(
        collection: RecipeCollection,
        name: String,
        description: String,
        emoji: String,
        accentColor: String,
        recipeIds: List<String> = collection.recipeIds,
        onUpdated: () -> Unit = {},
    ) {
        val family = _workspaceUiState.value.activeFamily ?: return
        val updated = collection.copy(
            name = name.trim().ifBlank { collection.name }.take(80),
            description = description.trim().take(240),
            emoji = emoji.ifBlank { collection.emoji },
            accentColor = accentColor.ifBlank { collection.accentColor },
            recipeIds = recipeIds,
            updatedAt = Timestamp.now(),
        )
        val updatedCols = collectionsByFamily[family.id].orEmpty().map {
            if (it.id == updated.id) updated else it
        }
        collectionsByFamily[family.id] = updatedCols
        _recipeUiState.update {
            it.copy(collections = updatedCols, statusBanner = "Updated collection \"${updated.name}\"")
        }
        onUpdated()
    }

    fun deleteCollection(collection: RecipeCollection, onDeleted: () -> Unit = {}) {
        val family = _workspaceUiState.value.activeFamily ?: return
        val updatedCols = collectionsByFamily[family.id].orEmpty().filterNot { it.id == collection.id }
        collectionsByFamily[family.id] = updatedCols
        _recipeUiState.update {
            it.copy(collections = updatedCols, statusBanner = "Deleted collection \"${collection.name}\"")
        }
        onDeleted()
    }

    fun toggleRecipeInCollection(collection: RecipeCollection, recipeId: String) {
        val family = _workspaceUiState.value.activeFamily ?: return
        val exists = recipeId in collection.recipeIds
        val nextIds = if (exists) collection.recipeIds.filterNot { it == recipeId }
        else collection.recipeIds + recipeId
        val updated = collection.copy(recipeIds = nextIds, updatedAt = Timestamp.now())
        val updatedCols = collectionsByFamily[family.id].orEmpty().map {
            if (it.id == updated.id) updated else it
        }
        collectionsByFamily[family.id] = updatedCols
        _recipeUiState.update {
            it.copy(
                collections = updatedCols,
                statusBanner = if (!exists) "Added to \"${collection.name}\""
                else "Removed from \"${collection.name}\"",
            )
        }
    }

    fun reorderCollectionRecipe(collection: RecipeCollection, fromIndex: Int, toIndex: Int) {
        val family = _workspaceUiState.value.activeFamily ?: return
        if (fromIndex !in collection.recipeIds.indices || toIndex !in collection.recipeIds.indices) return
        val mutable = collection.recipeIds.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        val updated = collection.copy(recipeIds = mutable, updatedAt = Timestamp.now())
        val updatedCols = collectionsByFamily[family.id].orEmpty().map {
            if (it.id == updated.id) updated else it
        }
        collectionsByFamily[family.id] = updatedCols
        _recipeUiState.update { it.copy(collections = updatedCols) }
    }

    fun addIngredientsToShoppingList(recipe: Recipe, targetServings: Double, onAdded: () -> Unit = {}) {
        val family = _workspaceUiState.value.activeFamily ?: return
        val aggregated = RecipeEngine.aggregateIngredientsForShopping(
            ingredients = recipe.ingredients,
            baseServings = recipe.servings,
            targetServings = targetServings,
        )
        val now = Timestamp.now()
        val newItems = aggregated.map { item ->
            ShoppingItem(
                id = "shop_${UUID.randomUUID().toString().take(8)}",
                familyId = family.id,
                name = item.name,
                quantity = item.quantity,
                unit = item.unit,
                prepNote = item.prepNote,
                sourceRecipeId = recipe.id,
                sourceRecipeTitle = recipe.title,
                checked = false,
                addedByUid = GUEST_USER_ID,
                createdAt = now,
                updatedAt = now,
            )
        }
        val updatedShopping = newItems + shoppingByFamily[family.id].orEmpty()
        shoppingByFamily[family.id] = updatedShopping
        _recipeUiState.update {
            it.copy(
                shoppingItems = updatedShopping,
                statusBanner = "Added ${newItems.size} ingredients to shopping list",
            )
        }
        onAdded()
    }

    fun addProposedShoppingItems(items: List<AiShoppingProposalItem>, onAdded: () -> Unit = {}) {
        val family = _workspaceUiState.value.activeFamily ?: return
        val valid = items.filter { it.name.isNotBlank() }
        if (valid.isEmpty()) return
        val now = Timestamp.now()
        val newItems = valid.map { item ->
            ShoppingItem(
                id = "shop_${UUID.randomUUID().toString().take(8)}",
                familyId = family.id,
                name = item.name.trim(),
                quantity = item.quantity,
                unit = item.unit.trim(),
                prepNote = item.prepNote.trim(),
                sourceRecipeId = item.sourceRecipeId,
                sourceRecipeTitle = item.sourceRecipeTitle,
                checked = false,
                addedByUid = GUEST_USER_ID,
                createdAt = now,
                updatedAt = now,
            )
        }
        val updatedShopping = newItems + shoppingByFamily[family.id].orEmpty()
        shoppingByFamily[family.id] = updatedShopping
        _recipeUiState.update {
            it.copy(
                shoppingItems = updatedShopping,
                statusBanner = "Added ${newItems.size} approved item(s) to shopping list",
            )
        }
        onAdded()
    }

    fun toggleShoppingItem(item: ShoppingItem) {
        val family = _workspaceUiState.value.activeFamily ?: return
        val updated = shoppingByFamily[family.id].orEmpty().map {
            if (it.id == item.id) it.copy(checked = !it.checked, checkedByUid = GUEST_USER_ID, updatedAt = Timestamp.now())
            else it
        }
        shoppingByFamily[family.id] = updated
        _recipeUiState.update { it.copy(shoppingItems = updated) }
    }

    fun deleteShoppingItem(item: ShoppingItem) {
        val family = _workspaceUiState.value.activeFamily ?: return
        val updated = shoppingByFamily[family.id].orEmpty().filterNot { it.id == item.id }
        shoppingByFamily[family.id] = updated
        _recipeUiState.update { it.copy(shoppingItems = updated) }
    }

    fun clearCheckedShoppingItems() {
        val family = _workspaceUiState.value.activeFamily ?: return
        val current = shoppingByFamily[family.id].orEmpty()
        val remaining = current.filterNot { it.checked }
        val removed = current.size - remaining.size
        shoppingByFamily[family.id] = remaining
        _recipeUiState.update {
            it.copy(
                shoppingItems = remaining,
                statusBanner = if (removed > 0) "Cleared $removed checked items" else it.statusBanner,
            )
        }
    }

    fun logRecipeShared(recipe: Recipe) {
        val family = _workspaceUiState.value.activeFamily ?: return
        appendActivityLog(family.id, "recipe_shared", "Shared recipe ${recipe.title}")
    }

    fun clearMessages() {
        _workspaceUiState.update { it.copy(errorMessage = null, statusBanner = null) }
        _recipeUiState.update { it.copy(errorMessage = null, statusBanner = null) }
    }

    class Factory(
        private val workspaceStore: ActiveWorkspaceStore,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GuestSessionViewModel(workspaceStore) as T
        }
    }
}
