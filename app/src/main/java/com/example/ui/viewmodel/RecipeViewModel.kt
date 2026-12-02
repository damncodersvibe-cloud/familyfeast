package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AiShoppingProposalItem
import com.example.core.RecipeEngine
import com.example.core.RecipeFilterState
import com.example.core.toFriendlyFirestoreMessage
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
import com.example.data.repository.RecipeRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ContributorSummary(
    val name: String,
    val count: Int,
)

data class RecipeUiState(
    val activeFamily: FamilyWorkspace? = null,
    val currentUserRole: FamilyRole = FamilyRole.VIEWER,
    val isLoadingRecipes: Boolean = false,
    val isMutating: Boolean = false,
    val recipes: List<Recipe> = emptyList(),
    val favorites: List<RecipeFavorite> = emptyList(),
    val collections: List<RecipeCollection> = emptyList(),
    val shoppingItems: List<ShoppingItem> = emptyList(),
    val filterState: RecipeFilterState = RecipeFilterState(),
    val viewMode: RecipeViewMode = RecipeViewMode.GRID,
    val visibleCount: Int = PAGE_SIZE,
    val selectedRecipeId: String? = null,
    val selectedRecipeMedia: List<RecipeMedia> = emptyList(),
    val selectedRecipeVersions: List<RecipeVersion> = emptyList(),
    val isLoadingDetailExtras: Boolean = false,
    val errorMessage: String? = null,
    val statusBanner: String? = null,
) {
    companion object {
        const val PAGE_SIZE = 12
    }

    val canEditRecipes: Boolean
        get() = currentUserRole == FamilyRole.OWNER || currentUserRole == FamilyRole.EDITOR

    fun canDeleteRecipe(recipe: Recipe, currentUid: String): Boolean {
        return currentUserRole == FamilyRole.OWNER ||
            (currentUserRole == FamilyRole.EDITOR && recipe.createdByUid == currentUid)
    }

    fun myFavoriteRecipeIds(currentUid: String): Set<String> {
        return favorites.filter { it.userId == currentUid }.map { it.recipeId }.toSet()
    }

    val selectedRecipe: Recipe?
        get() = selectedRecipeId?.let { id -> recipes.firstOrNull { it.id == id } }

    val recentlyAddedRecipes: List<Recipe>
        get() = recipes.sortedByDescending { it.createdAt?.seconds ?: it.updatedAt?.seconds ?: 0L }.take(6)

    val contributorSummaries: List<ContributorSummary>
        get() = recipes
            .filter { it.contributorName.isNotBlank() }
            .groupBy { it.contributorName.trim() }
            .map { (name, items) -> ContributorSummary(name = name, count = items.size) }
            .sortedByDescending { it.count }

    val availableCuisines: List<String>
        get() = recipes.map { it.cuisine.trim() }.filter { it.isNotBlank() }.distinct().sorted()

    val availableTags: List<String>
        get() = recipes.flatMap { it.tags }.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted()

    val uncheckedShoppingCount: Int
        get() = shoppingItems.count { !it.checked }

    fun filteredRecipes(currentUid: String): List<Recipe> {
        val colIds = filterState.collectionId?.let { colId ->
            collections.firstOrNull { it.id == colId }?.recipeIds?.toSet() ?: emptySet()
        }
        return RecipeEngine.filterAndSortRecipes(
            recipes = recipes,
            favoriteRecipeIds = myFavoriteRecipeIds(currentUid),
            collectionRecipeIds = colIds,
            filter = filterState,
        )
    }
}

private data class WorkspaceBinding(
    val family: FamilyWorkspace?,
    val role: FamilyRole,
)

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeViewModel(
    val currentUserId: String,
    private val repository: RecipeRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RecipeUiState())
    val uiState: StateFlow<RecipeUiState> = _uiState.asStateFlow()

    private val workspaceBinding = MutableStateFlow(WorkspaceBinding(null, FamilyRole.VIEWER))
    private val detailBinding = MutableStateFlow<Pair<String, String>?>(null) // (familyId, recipeId)

    init {
        observeWorkspaceData()
        observeSelectedRecipeExtras()
    }

    fun bindWorkspace(family: FamilyWorkspace?, role: FamilyRole) {
        val prev = workspaceBinding.value
        if (prev.family?.id == family?.id && prev.role == role) {
            if (prev.family != family) {
                _uiState.update { it.copy(activeFamily = family) }
            }
            return
        }

        val familyChanged = prev.family?.id != family?.id
        if (familyChanged) {
            // Immediately drop all prior workspace recipes, collections, media & versions to prevent cross-family bleed
            detailBinding.value = null
            _uiState.update {
                RecipeUiState(
                    activeFamily = family,
                    currentUserRole = role,
                    isLoadingRecipes = family != null,
                    viewMode = it.viewMode,
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    activeFamily = family,
                    currentUserRole = role,
                    isLoadingRecipes = family != null,
                )
            }
        }
        workspaceBinding.value = WorkspaceBinding(family, role)
    }

    private fun observeWorkspaceData() {
        viewModelScope.launch {
            workspaceBinding
                .flatMapLatest { binding ->
                    val family = binding.family
                    if (family == null) {
                        flowOf(emptyList())
                    } else {
                        val isViewer = binding.role == FamilyRole.VIEWER
                        repository.observeRecipes(family.id, viewerOnly = isViewer)
                            .catch { err ->
                                val fsErr = unwrapFirestoreOrRethrow(err)
                                _uiState.update {
                                    it.copy(
                                        isLoadingRecipes = false,
                                        errorMessage = toFriendlyFirestoreMessage(fsErr, "Could not load family recipes."),
                                    )
                                }
                                emit(emptyList())
                            }
                    }
                }
                .collect { recipes ->
                    _uiState.update { it.copy(recipes = recipes, isLoadingRecipes = false) }
                }
        }

        viewModelScope.launch {
            workspaceBinding
                .flatMapLatest { binding ->
                    val family = binding.family ?: return@flatMapLatest flowOf(emptyList())
                    repository.observeFavorites(family.id)
                        .catch { err ->
                            unwrapFirestoreOrRethrow(err)
                            emit(emptyList())
                        }
                }
                .collect { favs ->
                    _uiState.update { it.copy(favorites = favs) }
                }
        }

        viewModelScope.launch {
            workspaceBinding
                .flatMapLatest { binding ->
                    val family = binding.family ?: return@flatMapLatest flowOf(emptyList())
                    repository.observeCollections(family.id)
                        .catch { err ->
                            unwrapFirestoreOrRethrow(err)
                            emit(emptyList())
                        }
                }
                .collect { cols ->
                    _uiState.update { it.copy(collections = cols) }
                }
        }

        viewModelScope.launch {
            workspaceBinding
                .flatMapLatest { binding ->
                    val family = binding.family ?: return@flatMapLatest flowOf(emptyList())
                    repository.observeShoppingItems(family.id)
                        .catch { err ->
                            unwrapFirestoreOrRethrow(err)
                            emit(emptyList())
                        }
                }
                .collect { items ->
                    _uiState.update { it.copy(shoppingItems = items) }
                }
        }
    }

    private fun observeSelectedRecipeExtras() {
        viewModelScope.launch {
            detailBinding
                .flatMapLatest { pair ->
                    if (pair == null) flowOf(emptyList())
                    else repository.observeRecipeMedia(pair.first, pair.second)
                        .catch { err ->
                            unwrapFirestoreOrRethrow(err)
                            emit(emptyList())
                        }
                }
                .collect { media ->
                    _uiState.update { it.copy(selectedRecipeMedia = media, isLoadingDetailExtras = false) }
                }
        }

        viewModelScope.launch {
            detailBinding
                .flatMapLatest { pair ->
                    if (pair == null) flowOf(emptyList())
                    else repository.observeRecipeVersions(pair.first, pair.second)
                        .catch { err ->
                            unwrapFirestoreOrRethrow(err)
                            emit(emptyList())
                        }
                }
                .collect { versions ->
                    _uiState.update { it.copy(selectedRecipeVersions = versions) }
                }
        }
    }

    private fun unwrapFirestoreOrRethrow(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return firestoreError ?: error
    }

    // -------------------------------------------------------------------------
    // Selection, Filtering, Sorting & Pagination
    // -------------------------------------------------------------------------
    fun selectRecipe(recipeId: String?) {
        val familyId = _uiState.value.activeFamily?.id
        if (recipeId.isNullOrBlank() || familyId.isNullOrBlank()) {
            detailBinding.value = null
            _uiState.update {
                it.copy(
                    selectedRecipeId = null,
                    selectedRecipeMedia = emptyList(),
                    selectedRecipeVersions = emptyList(),
                    isLoadingDetailExtras = false,
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    selectedRecipeId = recipeId,
                    selectedRecipeMedia = emptyList(),
                    selectedRecipeVersions = emptyList(),
                    isLoadingDetailExtras = true,
                )
            }
            detailBinding.value = familyId to recipeId
        }
    }

    fun updateFilter(transform: (RecipeFilterState) -> RecipeFilterState) {
        _uiState.update {
            it.copy(
                filterState = transform(it.filterState),
                visibleCount = RecipeUiState.PAGE_SIZE,
            )
        }
    }

    fun resetFilters() {
        _uiState.update {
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
        _uiState.update {
            it.copy(
                viewMode = if (it.viewMode == RecipeViewMode.GRID) RecipeViewMode.LIST else RecipeViewMode.GRID
            )
        }
    }

    fun loadMoreRecipes() {
        _uiState.update { it.copy(visibleCount = it.visibleCount + RecipeUiState.PAGE_SIZE) }
    }

    // -------------------------------------------------------------------------
    // Mutations (Recipes, Versions, Favourites, Collections, Shopping, Share)
    // -------------------------------------------------------------------------
    fun saveRecipe(
        existingRecipe: Recipe?,
        input: RecipeDraftInput,
        pendingMedia: List<PendingMediaUpload>,
        removedMediaIds: List<String>,
        onSaved: (String) -> Unit = {},
    ) {
        val family = _uiState.value.activeFamily ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.saveRecipe(family, existingRecipe, input, pendingMedia, removedMediaIds)
                .onSuccess { savedId ->
                    val label = if (input.status.wireValue == "draft") "Saved draft" else "Published recipe"
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            statusBanner = "$label \"${input.title.trim()}\"",
                        )
                    }
                    onSaved(savedId)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Could not save recipe."),
                        )
                    }
                }
        }
    }

    fun deleteRecipe(recipe: Recipe, onDeleted: () -> Unit = {}) {
        val family = _uiState.value.activeFamily ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.deleteRecipe(family, recipe)
                .onSuccess {
                    if (_uiState.value.selectedRecipeId == recipe.id) {
                        selectRecipe(null)
                    }
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            statusBanner = "Deleted \"${recipe.title}\"",
                        )
                    }
                    onDeleted()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Could not delete recipe."),
                        )
                    }
                }
        }
    }

    fun restoreVersion(recipe: Recipe, version: RecipeVersion, onRestored: () -> Unit = {}) {
        val family = _uiState.value.activeFamily ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.restoreRecipeVersion(family, recipe, version)
                .onSuccess { newVer ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            statusBanner = "Restored v${version.versionNumber} as v$newVer",
                        )
                    }
                    onRestored()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Could not restore recipe version."),
                        )
                    }
                }
        }
    }

    fun toggleFavorite(recipe: Recipe) {
        val family = _uiState.value.activeFamily ?: return
        val isFav = recipe.id in _uiState.value.myFavoriteRecipeIds(currentUserId)
        viewModelScope.launch {
            repository.toggleFavorite(family, recipe, isFav)
                .onSuccess { nowFav ->
                    _uiState.update {
                        it.copy(
                            statusBanner = if (nowFav) "Added \"${recipe.title}\" to favourites"
                            else "Removed \"${recipe.title}\" from favourites",
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(errorMessage = toFriendlyFirestoreMessage(err, "Could not update favourite."))
                    }
                }
        }
    }

    fun createCollection(
        name: String,
        description: String,
        emoji: String,
        accentColor: String,
        onCreated: () -> Unit = {},
    ) {
        val family = _uiState.value.activeFamily ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.createCollection(family, name, description, emoji, accentColor)
                .onSuccess {
                    _uiState.update {
                        it.copy(isMutating = false, statusBanner = "Created collection \"${name.trim()}\"")
                    }
                    onCreated()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Could not create collection."),
                        )
                    }
                }
        }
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
        val family = _uiState.value.activeFamily ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.updateCollection(family, collection, name, description, emoji, accentColor, recipeIds)
                .onSuccess {
                    _uiState.update {
                        it.copy(isMutating = false, statusBanner = "Updated collection \"${name.trim()}\"")
                    }
                    onUpdated()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Could not update collection."),
                        )
                    }
                }
        }
    }

    fun deleteCollection(collection: RecipeCollection, onDeleted: () -> Unit = {}) {
        val family = _uiState.value.activeFamily ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.deleteCollection(family, collection)
                .onSuccess {
                    _uiState.update {
                        it.copy(isMutating = false, statusBanner = "Deleted collection \"${collection.name}\"")
                    }
                    onDeleted()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Could not delete collection."),
                        )
                    }
                }
        }
    }

    fun toggleRecipeInCollection(collection: RecipeCollection, recipeId: String) {
        val family = _uiState.value.activeFamily ?: return
        viewModelScope.launch {
            repository.toggleRecipeInCollection(family, collection, recipeId)
                .onSuccess { added ->
                    _uiState.update {
                        it.copy(
                            statusBanner = if (added) "Added to \"${collection.name}\""
                            else "Removed from \"${collection.name}\"",
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(errorMessage = toFriendlyFirestoreMessage(err, "Could not update collection."))
                    }
                }
        }
    }

    fun reorderCollectionRecipe(collection: RecipeCollection, fromIndex: Int, toIndex: Int) {
        val family = _uiState.value.activeFamily ?: return
        if (fromIndex !in collection.recipeIds.indices || toIndex !in collection.recipeIds.indices) return
        val mutable = collection.recipeIds.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        viewModelScope.launch {
            repository.updateCollection(
                family = family,
                collection = collection,
                name = collection.name,
                description = collection.description,
                emoji = collection.emoji,
                accentColor = collection.accentColor,
                recipeIds = mutable,
            ).onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = toFriendlyFirestoreMessage(err, "Could not reorder collection."))
                }
            }
        }
    }

    fun addIngredientsToShoppingList(recipe: Recipe, targetServings: Double, onAdded: () -> Unit = {}) {
        val family = _uiState.value.activeFamily ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.addRecipeIngredientsToShoppingList(family, recipe, targetServings)
                .onSuccess { count ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            statusBanner = "Added $count ingredients to family shopping list",
                        )
                    }
                    onAdded()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Could not add ingredients to shopping list."),
                        )
                    }
                }
        }
    }

    fun addProposedShoppingItems(items: List<AiShoppingProposalItem>, onAdded: () -> Unit = {}) {
        val family = _uiState.value.activeFamily ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.addProposedShoppingItems(family, items)
                .onSuccess { count ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            statusBanner = "Added $count approved item(s) to family shopping list",
                        )
                    }
                    onAdded()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Could not add shopping items."),
                        )
                    }
                }
        }
    }

    fun toggleShoppingItem(item: ShoppingItem) {
        val family = _uiState.value.activeFamily ?: return
        viewModelScope.launch {
            repository.toggleShoppingItemChecked(family, item).onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = toFriendlyFirestoreMessage(err, "Could not update shopping item."))
                }
            }
        }
    }

    fun deleteShoppingItem(item: ShoppingItem) {
        val family = _uiState.value.activeFamily ?: return
        viewModelScope.launch {
            repository.deleteShoppingItem(family, item).onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = toFriendlyFirestoreMessage(err, "Could not remove shopping item."))
                }
            }
        }
    }

    fun clearCheckedShoppingItems() {
        val family = _uiState.value.activeFamily ?: return
        viewModelScope.launch {
            repository.clearCheckedShoppingItems(family, _uiState.value.shoppingItems)
                .onSuccess { removed ->
                    if (removed > 0) {
                        _uiState.update { it.copy(statusBanner = "Cleared $removed checked items") }
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(errorMessage = toFriendlyFirestoreMessage(err, "Could not clear checked items."))
                    }
                }
        }
    }

    fun logRecipeShared(recipe: Recipe) {
        val family = _uiState.value.activeFamily ?: return
        viewModelScope.launch {
            repository.logRecipeShared(family, recipe)
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, statusBanner = null) }
    }

    class Factory(
        private val uid: String,
        private val repository: RecipeRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RecipeViewModel(uid, repository) as T
        }
    }
}
