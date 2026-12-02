package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.ai.AiShoppingProposalItem
import com.example.core.OperationType
import com.example.core.RecipeEngine
import com.example.core.handleFirestoreError
import com.example.data.model.FamilyWorkspace
import com.example.data.model.PendingMediaUpload
import com.example.data.model.Recipe
import com.example.data.model.RecipeCollection
import com.example.data.model.RecipeDraftInput
import com.example.data.model.RecipeFavorite
import com.example.data.model.RecipeMedia
import com.example.data.model.RecipeStatus
import com.example.data.model.RecipeVersion
import com.example.data.model.ShoppingItem
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class RecipeRepository(
    private val db: FirebaseFirestore,
) {
    // CRITICAL: Always initialize with the provisioned named database ID.
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to continue.")
    }

    private fun currentDisplayName(): String {
        val user = auth.currentUser
        return user?.displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore('@')?.takeIf { it.isNotBlank() }
            ?: "Family Chef"
    }

    private fun newDocId(prefix: String): String {
        return "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(20)}"
    }

    private fun unwrapFirestoreOrRethrow(error: Throwable, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        handleFirestoreError(firestoreError ?: error, op, path)
    }

    // -------------------------------------------------------------------------
    // Real-time Workspace-Scoped Observers
    // -------------------------------------------------------------------------
    fun observeRecipes(familyId: String, viewerOnly: Boolean): Flow<List<Recipe>> {
        val path = "families/$familyId/recipes"
        val baseRef = db.collection("families").document(familyId).collection("recipes")
        // Viewers must query published only to satisfy Firestore rules!
        val query = if (viewerOnly) {
            baseRef.whereEqualTo("status", RecipeStatus.PUBLISHED.wireValue)
        } else {
            baseRef
        }
        return query
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching { doc.toObject(Recipe::class.java) }.getOrNull()
                }
            }
            .catch { error ->
                unwrapFirestoreOrRethrow(error, OperationType.LIST, path)
                throw error
            }
    }

    fun observeFavorites(familyId: String): Flow<List<RecipeFavorite>> {
        val path = "families/$familyId/favorites"
        return db.collection("families")
            .document(familyId)
            .collection("favorites")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching { doc.toObject(RecipeFavorite::class.java) }.getOrNull()
                }
            }
            .catch { error ->
                unwrapFirestoreOrRethrow(error, OperationType.LIST, path)
                throw error
            }
    }

    fun observeCollections(familyId: String): Flow<List<RecipeCollection>> {
        val path = "families/$familyId/collections"
        return db.collection("families")
            .document(familyId)
            .collection("collections")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching { doc.toObject(RecipeCollection::class.java) }.getOrNull()
                }.sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                unwrapFirestoreOrRethrow(error, OperationType.LIST, path)
                throw error
            }
    }

    fun observeShoppingItems(familyId: String): Flow<List<ShoppingItem>> {
        val path = "families/$familyId/shoppingItems"
        return db.collection("families")
            .document(familyId)
            .collection("shoppingItems")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching { doc.toObject(ShoppingItem::class.java) }.getOrNull()
                }.sortedWith(
                    compareBy<ShoppingItem> { it.checked }
                        .thenByDescending { it.createdAt?.seconds ?: 0L }
                )
            }
            .catch { error ->
                unwrapFirestoreOrRethrow(error, OperationType.LIST, path)
                throw error
            }
    }

    fun observeRecipeMedia(familyId: String, recipeId: String): Flow<List<RecipeMedia>> {
        val path = "families/$familyId/recipes/$recipeId/media"
        return db.collection("families")
            .document(familyId)
            .collection("recipes")
            .document(recipeId)
            .collection("media")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching { doc.toObject(RecipeMedia::class.java) }.getOrNull()
                }.sortedBy { it.sortOrder }
            }
            .catch { error ->
                unwrapFirestoreOrRethrow(error, OperationType.LIST, path)
                throw error
            }
    }

    fun observeRecipeVersions(familyId: String, recipeId: String): Flow<List<RecipeVersion>> {
        val path = "families/$familyId/recipes/$recipeId/versions"
        return db.collection("families")
            .document(familyId)
            .collection("recipes")
            .document(recipeId)
            .collection("versions")
            .orderBy("versionNumber", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching { doc.toObject(RecipeVersion::class.java) }.getOrNull()
                }
            }
            .catch { error ->
                unwrapFirestoreOrRethrow(error, OperationType.LIST, path)
                throw error
            }
    }

    // -------------------------------------------------------------------------
    // Recipe Create / Edit + Media + Version History Snapshots
    // -------------------------------------------------------------------------
    suspend fun saveRecipe(
        family: FamilyWorkspace,
        existingRecipe: Recipe?,
        input: RecipeDraftInput,
        pendingMedia: List<PendingMediaUpload>,
        removedMediaIds: List<String>,
    ): Result<String> {
        val cleanTitle = input.title.trim()
        if (cleanTitle.length < 2) {
            return Result.failure(IllegalArgumentException("Recipe name must be at least 2 characters."))
        }
        if (input.status == RecipeStatus.PUBLISHED && input.ingredients.none { it.name.isNotBlank() }) {
            return Result.failure(
                IllegalArgumentException("Add at least 1 ingredient before publishing, or save as a Draft.")
            )
        }
        if (input.status == RecipeStatus.PUBLISHED && input.steps.none { it.instruction.isNotBlank() }) {
            return Result.failure(
                IllegalArgumentException("Add at least 1 cooking step before publishing, or save as a Draft.")
            )
        }

        var path = "families/${family.id}/recipes"
        return try {
            val uid = requireUserId()
            val editorName = currentDisplayName().take(80)
            val recipeId = existingRecipe?.id?.takeIf { it.isNotBlank() } ?: newDocId("rec")
            path = "families/${family.id}/recipes/$recipeId"

            val prep = input.prepMinutes.coerceIn(0, 2880)
            val cook = input.cookMinutes.coerceIn(0, 2880)
            val total = prep + cook
            val servings = input.servings.coerceIn(0.5, 100.0)
            val contributorName = input.contributorName.trim().ifBlank { editorName }.take(80)

            val cleanIngredients = input.ingredients
                .filter { it.name.isNotBlank() }
                .take(80)
                .mapIndexed { idx, ing ->
                    ing.copy(
                        id = ing.id.ifBlank { newDocId("ing") },
                        groupName = ing.groupName.trim().take(60),
                        name = ing.name.trim().take(120),
                        unit = ing.unit.trim().take(24),
                        prepNote = ing.prepNote.trim().take(160),
                        sortOrder = idx,
                    )
                }

            val cleanSteps = input.steps
                .filter { it.instruction.isNotBlank() }
                .take(60)
                .mapIndexed { idx, step ->
                    step.copy(
                        id = step.id.ifBlank { newDocId("stp") },
                        stepNumber = idx + 1,
                        instruction = step.instruction.trim().take(1000),
                        durationMinutes = step.durationMinutes?.takeIf { it in 1..1440 },
                        note = step.note.trim().take(300),
                        photoMediaId = step.photoMediaId.trim().take(128),
                    )
                }

            val cleanTags = input.tags.map { it.trim().take(32) }.filter { it.isNotBlank() }.distinct().take(20)
            val cleanDietary = input.dietaryLabels.map { it.trim().take(32) }.filter { it.isNotBlank() }.distinct().take(15)
            val coverData = input.coverImageData.take(310_000)

            val candidateRecipe = Recipe(
                id = recipeId,
                familyId = family.id,
                title = cleanTitle.take(120),
                shortDescription = input.shortDescription.trim().take(400),
                cuisine = input.cuisine.trim().take(60),
                mealCategory = input.mealCategory.trim().take(60),
                prepMinutes = prep,
                cookMinutes = cook,
                totalMinutes = total,
                servings = servings,
                difficulty = input.difficulty.wireValue,
                ingredients = cleanIngredients,
                steps = cleanSteps,
                tags = cleanTags,
                dietaryLabels = cleanDietary,
                contributorUid = existingRecipe?.contributorUid?.ifBlank { uid } ?: uid,
                contributorName = contributorName,
                familyStory = input.familyStory.trim().take(2000),
                sourceInfo = input.sourceInfo.trim().take(300),
                status = input.status.wireValue,
                coverMediaId = input.coverMediaId.trim().take(128),
                coverImageData = coverData,
                currentVersion = existingRecipe?.currentVersion ?: 1,
                favoriteCount = existingRecipe?.favoriteCount ?: 0,
                createdByUid = existingRecipe?.createdByUid ?: uid,
                updatedByUid = uid,
            )

            val newMediaUploads = pendingMedia.filter { !it.isExisting }
            val photosChanged = newMediaUploads.isNotEmpty() || removedMediaIds.isNotEmpty()
            val (changedSections, changeSummary) = RecipeEngine.detectVersionChanges(
                oldRecipe = existingRecipe,
                newRecipe = candidateRecipe,
                photosChanged = photosChanged,
            )

            val shouldCreateVersion = existingRecipe == null || changedSections.isNotEmpty()
            val nextVersion = when {
                existingRecipe == null -> 1
                shouldCreateVersion -> (existingRecipe.currentVersion + 1).coerceAtMost(1000)
                else -> existingRecipe.currentVersion
            }

            val familyRef = db.collection("families").document(family.id)
            val recipeRef = familyRef.collection("recipes").document(recipeId)
            val ingredientMaps = cleanIngredients.mapIndexed { idx, ing -> ing.toFirestoreMap(idx) }
            val stepMaps = cleanSteps.mapIndexed { idx, stp -> stp.toFirestoreMap(idx + 1) }

            val batch = db.batch()
            if (existingRecipe == null) {
                val createPayload = mapOf(
                    "familyId" to family.id,
                    "title" to candidateRecipe.title,
                    "shortDescription" to candidateRecipe.shortDescription,
                    "cuisine" to candidateRecipe.cuisine,
                    "mealCategory" to candidateRecipe.mealCategory,
                    "prepMinutes" to prep,
                    "cookMinutes" to cook,
                    "totalMinutes" to total,
                    "servings" to servings,
                    "difficulty" to candidateRecipe.difficulty,
                    "ingredients" to ingredientMaps,
                    "steps" to stepMaps,
                    "tags" to cleanTags,
                    "dietaryLabels" to cleanDietary,
                    "contributorUid" to uid,
                    "contributorName" to contributorName,
                    "familyStory" to candidateRecipe.familyStory,
                    "sourceInfo" to candidateRecipe.sourceInfo,
                    "status" to candidateRecipe.status,
                    "coverMediaId" to candidateRecipe.coverMediaId,
                    "coverImageData" to coverData,
                    "currentVersion" to 1,
                    "favoriteCount" to 0,
                    "createdByUid" to uid,
                    "updatedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                batch.set(recipeRef, createPayload)
            } else {
                val updatePayload = mapOf(
                    "title" to candidateRecipe.title,
                    "shortDescription" to candidateRecipe.shortDescription,
                    "cuisine" to candidateRecipe.cuisine,
                    "mealCategory" to candidateRecipe.mealCategory,
                    "prepMinutes" to prep,
                    "cookMinutes" to cook,
                    "totalMinutes" to total,
                    "servings" to servings,
                    "difficulty" to candidateRecipe.difficulty,
                    "ingredients" to ingredientMaps,
                    "steps" to stepMaps,
                    "tags" to cleanTags,
                    "dietaryLabels" to cleanDietary,
                    "contributorUid" to candidateRecipe.contributorUid,
                    "contributorName" to contributorName,
                    "familyStory" to candidateRecipe.familyStory,
                    "sourceInfo" to candidateRecipe.sourceInfo,
                    "status" to candidateRecipe.status,
                    "coverMediaId" to candidateRecipe.coverMediaId,
                    "coverImageData" to coverData,
                    "currentVersion" to nextVersion,
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                batch.update(recipeRef, updatePayload)
            }

            // Write new media documents
            newMediaUploads.forEachIndexed { idx, media ->
                val mediaRef = recipeRef.collection("media").document(media.mediaId)
                batch.set(
                    mediaRef,
                    mapOf(
                        "familyId" to family.id,
                        "recipeId" to recipeId,
                        "uploadedByUid" to uid,
                        "mediaRole" to media.mediaRole,
                        "mimeType" to media.mimeType,
                        "sizeBytes" to media.sizeBytes.coerceIn(1, 350_000),
                        "dataUri" to media.dataUri,
                        "caption" to media.caption.trim().take(200),
                        "sortOrder" to media.sortOrder.coerceIn(0, 100),
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }

            // Delete removed media documents
            removedMediaIds.distinct().forEach { mediaId ->
                if (mediaId.isNotBlank()) {
                    batch.delete(recipeRef.collection("media").document(mediaId))
                }
            }

            // Write immutable Recipe Version snapshot
            if (shouldCreateVersion) {
                val verId = newDocId("ver")
                val verRef = recipeRef.collection("versions").document(verId)
                batch.set(
                    verRef,
                    mapOf(
                        "familyId" to family.id,
                        "recipeId" to recipeId,
                        "versionNumber" to nextVersion,
                        "editedByUid" to uid,
                        "editorName" to editorName,
                        "changeSummary" to changeSummary.take(300),
                        "changedSections" to changedSections.take(12),
                        "snapshotTitle" to candidateRecipe.title,
                        "snapshotDescription" to candidateRecipe.shortDescription,
                        "snapshotServings" to servings,
                        "snapshotPrepMinutes" to prep,
                        "snapshotCookMinutes" to cook,
                        "snapshotDifficulty" to candidateRecipe.difficulty,
                        "snapshotCuisine" to candidateRecipe.cuisine,
                        "snapshotMealCategory" to candidateRecipe.mealCategory,
                        "snapshotFamilyStory" to candidateRecipe.familyStory,
                        "snapshotSourceInfo" to candidateRecipe.sourceInfo,
                        "snapshotCoverImageData" to coverData,
                        "snapshotIngredients" to ingredientMaps,
                        "snapshotSteps" to stepMaps,
                        "snapshotTags" to cleanTags,
                        "snapshotDietaryLabels" to cleanDietary,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }

            // Append family activity log
            val logRef = familyRef.collection("activityLogs").document(newDocId("log"))
            val actionType = if (existingRecipe == null) "recipe_created" else "recipe_updated"
            val summary = if (existingRecipe == null) {
                "$editorName added \"${candidateRecipe.title}\" (${candidateRecipe.parsedStatus().label})"
            } else {
                "$editorName updated \"${candidateRecipe.title}\" (v$nextVersion)"
            }
            batch.set(
                logRef,
                mapOf(
                    "familyId" to family.id,
                    "ownerId" to family.ownerId,
                    "actorUid" to uid,
                    "actorName" to editorName,
                    "actionType" to actionType,
                    "summary" to summary.take(240),
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )

            batch.commit().await()
            Result.success(recipeId)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, if (existingRecipe == null) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRecipe(family: FamilyWorkspace, recipe: Recipe): Result<Unit> {
        val path = "families/${family.id}/recipes/${recipe.id}"
        return try {
            val uid = requireUserId()
            val actorName = currentDisplayName().take(80)
            val familyRef = db.collection("families").document(family.id)
            val recipeRef = familyRef.collection("recipes").document(recipe.id)
            val logRef = familyRef.collection("activityLogs").document(newDocId("log"))

            val batch = db.batch()
            batch.delete(recipeRef)
            batch.set(
                logRef,
                mapOf(
                    "familyId" to family.id,
                    "ownerId" to family.ownerId,
                    "actorUid" to uid,
                    "actorName" to actorName,
                    "actionType" to "recipe_deleted",
                    "summary" to "$actorName deleted recipe \"${recipe.title}\"".take(240),
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun restoreRecipeVersion(
        family: FamilyWorkspace,
        recipe: Recipe,
        version: RecipeVersion,
    ): Result<Int> {
        val path = "families/${family.id}/recipes/${recipe.id}"
        return try {
            val uid = requireUserId()
            val editorName = currentDisplayName().take(80)
            val nextVersion = (recipe.currentVersion + 1).coerceAtMost(1000)
            val prep = version.snapshotPrepMinutes.coerceIn(0, 2880)
            val cook = version.snapshotCookMinutes.coerceIn(0, 2880)
            val total = prep + cook
            val ingredientMaps = version.snapshotIngredients.mapIndexed { idx, ing -> ing.toFirestoreMap(idx) }
            val stepMaps = version.snapshotSteps.mapIndexed { idx, stp -> stp.toFirestoreMap(idx + 1) }

            val familyRef = db.collection("families").document(family.id)
            val recipeRef = familyRef.collection("recipes").document(recipe.id)
            val verRef = recipeRef.collection("versions").document(newDocId("ver"))
            val logRef = familyRef.collection("activityLogs").document(newDocId("log"))

            val batch = db.batch()
            batch.update(
                recipeRef,
                mapOf(
                    "title" to version.snapshotTitle,
                    "shortDescription" to version.snapshotDescription,
                    "cuisine" to version.snapshotCuisine,
                    "mealCategory" to version.snapshotMealCategory,
                    "prepMinutes" to prep,
                    "cookMinutes" to cook,
                    "totalMinutes" to total,
                    "servings" to version.snapshotServings.coerceIn(0.5, 100.0),
                    "difficulty" to version.snapshotDifficulty,
                    "ingredients" to ingredientMaps,
                    "steps" to stepMaps,
                    "tags" to version.snapshotTags,
                    "dietaryLabels" to version.snapshotDietaryLabels,
                    "familyStory" to version.snapshotFamilyStory,
                    "sourceInfo" to version.snapshotSourceInfo,
                    "coverImageData" to version.snapshotCoverImageData,
                    "currentVersion" to nextVersion,
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                verRef,
                mapOf(
                    "familyId" to family.id,
                    "recipeId" to recipe.id,
                    "versionNumber" to nextVersion,
                    "editedByUid" to uid,
                    "editorName" to editorName,
                    "changeSummary" to "Restored from v${version.versionNumber}".take(300),
                    "changedSections" to listOf("Version Restore"),
                    "snapshotTitle" to version.snapshotTitle,
                    "snapshotDescription" to version.snapshotDescription,
                    "snapshotServings" to version.snapshotServings.coerceIn(0.5, 100.0),
                    "snapshotPrepMinutes" to prep,
                    "snapshotCookMinutes" to cook,
                    "snapshotDifficulty" to version.snapshotDifficulty,
                    "snapshotCuisine" to version.snapshotCuisine,
                    "snapshotMealCategory" to version.snapshotMealCategory,
                    "snapshotFamilyStory" to version.snapshotFamilyStory,
                    "snapshotSourceInfo" to version.snapshotSourceInfo,
                    "snapshotCoverImageData" to version.snapshotCoverImageData,
                    "snapshotIngredients" to ingredientMaps,
                    "snapshotSteps" to stepMaps,
                    "snapshotTags" to version.snapshotTags,
                    "snapshotDietaryLabels" to version.snapshotDietaryLabels,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                logRef,
                mapOf(
                    "familyId" to family.id,
                    "ownerId" to family.ownerId,
                    "actorUid" to uid,
                    "actorName" to editorName,
                    "actionType" to "recipe_version_restored",
                    "summary" to "$editorName restored \"${recipe.title}\" to v${version.versionNumber}".take(240),
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(nextVersion)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Favourites
    // -------------------------------------------------------------------------
    suspend fun toggleFavorite(
        family: FamilyWorkspace,
        recipe: Recipe,
        currentlyFavorited: Boolean,
    ): Result<Boolean> {
        var path = "families/${family.id}/favorites"
        return try {
            val uid = requireUserId()
            val favId = "${uid}_${recipe.id}"
            path = "families/${family.id}/favorites/$favId"
            val familyRef = db.collection("families").document(family.id)
            val favRef = familyRef.collection("favorites").document(favId)
            val recipeRef = familyRef.collection("recipes").document(recipe.id)

            val batch = db.batch()
            if (currentlyFavorited) {
                batch.delete(favRef)
                if (recipe.favoriteCount > 0) {
                    batch.update(recipeRef, mapOf("favoriteCount" to FieldValue.increment(-1L)))
                }
            } else {
                batch.set(
                    favRef,
                    mapOf(
                        "familyId" to family.id,
                        "recipeId" to recipe.id,
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
                batch.update(recipeRef, mapOf("favoriteCount" to FieldValue.increment(1L)))
            }
            batch.commit().await()
            Result.success(!currentlyFavorited)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Collections (Create / Edit / Delete / Add-Remove / Reorder)
    // -------------------------------------------------------------------------
    suspend fun createCollection(
        family: FamilyWorkspace,
        name: String,
        description: String,
        emoji: String,
        accentColor: String,
    ): Result<String> {
        val cleanName = name.trim()
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Collection name must be at least 2 characters."))
        }
        val colId = newDocId("col")
        val path = "families/${family.id}/collections/$colId"
        return try {
            val uid = requireUserId()
            val actorName = currentDisplayName().take(80)
            val familyRef = db.collection("families").document(family.id)
            val colRef = familyRef.collection("collections").document(colId)
            val logRef = familyRef.collection("activityLogs").document(newDocId("log"))

            val batch = db.batch()
            batch.set(
                colRef,
                mapOf(
                    "familyId" to family.id,
                    "name" to cleanName.take(60),
                    "description" to description.trim().take(240),
                    "emoji" to emoji.ifBlank { "📖" }.take(16),
                    "accentColor" to accentColor.ifBlank { "#8B5CF6" }.take(16),
                    "recipeIds" to emptyList<String>(),
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                logRef,
                mapOf(
                    "familyId" to family.id,
                    "ownerId" to family.ownerId,
                    "actorUid" to uid,
                    "actorName" to actorName,
                    "actionType" to "collection_created",
                    "summary" to "$actorName created collection \"$cleanName\"".take(240),
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(colId)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCollection(
        family: FamilyWorkspace,
        collection: RecipeCollection,
        name: String,
        description: String,
        emoji: String,
        accentColor: String,
        recipeIds: List<String> = collection.recipeIds,
    ): Result<Unit> {
        val cleanName = name.trim()
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Collection name must be at least 2 characters."))
        }
        val path = "families/${family.id}/collections/${collection.id}"
        return try {
            requireUserId()
            db.collection("families")
                .document(family.id)
                .collection("collections")
                .document(collection.id)
                .update(
                    mapOf(
                        "name" to cleanName.take(60),
                        "description" to description.trim().take(240),
                        "emoji" to emoji.ifBlank { "📖" }.take(16),
                        "accentColor" to accentColor.ifBlank { "#8B5CF6" }.take(16),
                        "recipeIds" to recipeIds.distinct().take(200),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCollection(family: FamilyWorkspace, collection: RecipeCollection): Result<Unit> {
        val path = "families/${family.id}/collections/${collection.id}"
        return try {
            requireUserId()
            db.collection("families")
                .document(family.id)
                .collection("collections")
                .document(collection.id)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleRecipeInCollection(
        family: FamilyWorkspace,
        collection: RecipeCollection,
        recipeId: String,
    ): Result<Boolean> {
        val exists = recipeId in collection.recipeIds
        val updated = if (exists) {
            collection.recipeIds.filterNot { it == recipeId }
        } else {
            (collection.recipeIds + recipeId).distinct().take(200)
        }
        return updateCollection(
            family = family,
            collection = collection,
            name = collection.name,
            description = collection.description,
            emoji = collection.emoji,
            accentColor = collection.accentColor,
            recipeIds = updated,
        ).map { !exists }
    }

    // -------------------------------------------------------------------------
    // Shopping List Bridge (Add Scaled Ingredients from Recipe)
    // -------------------------------------------------------------------------
    suspend fun addRecipeIngredientsToShoppingList(
        family: FamilyWorkspace,
        recipe: Recipe,
        targetServings: Double,
    ): Result<Int> {
        val path = "families/${family.id}/shoppingItems"
        return try {
            val uid = requireUserId()
            val actorName = currentDisplayName().take(80)
            val aggregated = RecipeEngine.aggregateIngredientsForShopping(
                ingredients = recipe.ingredients,
                baseServings = recipe.servings,
                targetServings = targetServings,
            )
            if (aggregated.isEmpty()) {
                return Result.failure(IllegalArgumentException("This recipe has no ingredients to add."))
            }

            val familyRef = db.collection("families").document(family.id)
            val batch = db.batch()
            aggregated.take(80).forEach { item ->
                val itemRef = familyRef.collection("shoppingItems").document(newDocId("shp"))
                batch.set(
                    itemRef,
                    mapOf(
                        "familyId" to family.id,
                        "name" to item.name.take(120),
                        "quantity" to item.quantity?.takeIf { it > 0.0 && it <= 100000.0 },
                        "unit" to item.unit.take(24),
                        "prepNote" to item.prepNote.take(160),
                        "sourceRecipeId" to recipe.id.take(128),
                        "sourceRecipeTitle" to recipe.title.take(120),
                        "checked" to false,
                        "addedByUid" to uid,
                        "checkedByUid" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            val logRef = familyRef.collection("activityLogs").document(newDocId("log"))
            batch.set(
                logRef,
                mapOf(
                    "familyId" to family.id,
                    "ownerId" to family.ownerId,
                    "actorUid" to uid,
                    "actorName" to actorName,
                    "actionType" to "shopping_items_added",
                    "summary" to "$actorName added ${aggregated.size} ingredients from \"${recipe.title}\" to shopping list".take(240),
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(aggregated.size)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addProposedShoppingItems(
        family: FamilyWorkspace,
        items: List<AiShoppingProposalItem>,
    ): Result<Int> {
        val validItems = items.filter { it.name.isNotBlank() }.take(60)
        if (validItems.isEmpty()) {
            return Result.failure(IllegalArgumentException("No valid shopping items to add."))
        }
        val path = "families/${family.id}/shoppingItems"
        return try {
            val uid = requireUserId()
            val actorName = currentDisplayName().take(80)
            val familyRef = db.collection("families").document(family.id)
            val batch = db.batch()
            validItems.forEach { item ->
                val itemRef = familyRef.collection("shoppingItems").document(newDocId("shp"))
                batch.set(
                    itemRef,
                    mapOf(
                        "familyId" to family.id,
                        "name" to item.name.trim().take(120),
                        "quantity" to item.quantity?.takeIf { it > 0.0 && it <= 100000.0 },
                        "unit" to item.unit.trim().take(24),
                        "prepNote" to item.prepNote.trim().take(160),
                        "sourceRecipeId" to item.sourceRecipeId.trim().take(128),
                        "sourceRecipeTitle" to item.sourceRecipeTitle.trim().take(120),
                        "checked" to false,
                        "addedByUid" to uid,
                        "checkedByUid" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            val logRef = familyRef.collection("activityLogs").document(newDocId("log"))
            batch.set(
                logRef,
                mapOf(
                    "familyId" to family.id,
                    "ownerId" to family.ownerId,
                    "actorUid" to uid,
                    "actorName" to actorName,
                    "actionType" to "shopping_items_added",
                    "summary" to "$actorName approved adding ${validItems.size} AI-proposed item(s) to shopping list".take(240),
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(validItems.size)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleShoppingItemChecked(family: FamilyWorkspace, item: ShoppingItem): Result<Unit> {
        val path = "families/${family.id}/shoppingItems/${item.id}"
        return try {
            val uid = requireUserId()
            val nextChecked = !item.checked
            db.collection("families")
                .document(family.id)
                .collection("shoppingItems")
                .document(item.id)
                .update(
                    mapOf(
                        "checked" to nextChecked,
                        "checkedByUid" to if (nextChecked) uid else "",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteShoppingItem(family: FamilyWorkspace, item: ShoppingItem): Result<Unit> {
        val path = "families/${family.id}/shoppingItems/${item.id}"
        return try {
            requireUserId()
            db.collection("families")
                .document(family.id)
                .collection("shoppingItems")
                .document(item.id)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearCheckedShoppingItems(family: FamilyWorkspace, items: List<ShoppingItem>): Result<Int> {
        val checkedItems = items.filter { it.checked }
        if (checkedItems.isEmpty()) return Result.success(0)
        val path = "families/${family.id}/shoppingItems"
        return try {
            requireUserId()
            val batch = db.batch()
            val colRef = db.collection("families").document(family.id).collection("shoppingItems")
            checkedItems.forEach { item ->
                batch.delete(colRef.document(item.id))
            }
            batch.commit().await()
            Result.success(checkedItems.size)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun logRecipeShared(family: FamilyWorkspace, recipe: Recipe): Result<Unit> {
        val path = "families/${family.id}/activityLogs"
        return try {
            val uid = requireUserId()
            val actorName = currentDisplayName().take(80)
            db.collection("families")
                .document(family.id)
                .collection("activityLogs")
                .document(newDocId("log"))
                .set(
                    mapOf(
                        "familyId" to family.id,
                        "ownerId" to family.ownerId,
                        "actorUid" to uid,
                        "actorName" to actorName,
                        "actionType" to "recipe_shared",
                        "summary" to "$actorName shared recipe \"${recipe.title}\" with ${family.name}".take(240),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
