package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class RecipeStatus(val wireValue: String, val label: String) {
    DRAFT("draft", "Draft"),
    PUBLISHED("published", "Published");

    companion object {
        fun fromWire(raw: String?): RecipeStatus =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: DRAFT
    }
}

enum class RecipeDifficulty(val wireValue: String, val label: String) {
    EASY("Easy", "Easy"),
    MEDIUM("Medium", "Medium"),
    HARD("Hard", "Hard");

    companion object {
        fun fromWire(raw: String?): RecipeDifficulty =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: EASY
    }
}

enum class RecipeSortOption(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    ALPHABETICAL("Alphabetical (A–Z)"),
    RECENTLY_UPDATED("Recently Updated"),
    MOST_FAVOURITED("Most Favourited"),
}

enum class RecipeViewMode {
    GRID,
    LIST,
}

@Keep
@IgnoreExtraProperties
data class RecipeIngredient(
    val id: String = "",
    val groupName: String = "",
    val name: String = "",
    val quantity: Double? = null,
    val unit: String = "",
    val prepNote: String = "",
    val optional: Boolean = false,
    val sortOrder: Int = 0,
) {
    fun toFirestoreMap(orderIndex: Int): Map<String, Any?> = mapOf(
        "id" to id,
        "groupName" to groupName.trim().take(60),
        "name" to name.trim().take(120),
        "quantity" to quantity?.takeIf { it > 0.0 && it <= 100000.0 },
        "unit" to unit.trim().take(24),
        "prepNote" to prepNote.trim().take(160),
        "optional" to optional,
        "sortOrder" to orderIndex,
    )
}

@Keep
@IgnoreExtraProperties
data class RecipeStep(
    val id: String = "",
    val stepNumber: Int = 1,
    val instruction: String = "",
    val durationMinutes: Int? = null,
    val note: String = "",
    val photoMediaId: String = "",
) {
    fun toFirestoreMap(number: Int): Map<String, Any?> = mapOf(
        "id" to id,
        "stepNumber" to number,
        "instruction" to instruction.trim().take(1000),
        "durationMinutes" to durationMinutes?.takeIf { it in 1..1440 },
        "note" to note.trim().take(300),
        "photoMediaId" to photoMediaId.trim().take(128),
    )
}

@Keep
@IgnoreExtraProperties
data class Recipe(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val title: String = "",
    val shortDescription: String = "",
    val cuisine: String = "",
    val mealCategory: String = "",
    val prepMinutes: Int = 0,
    val cookMinutes: Int = 0,
    val totalMinutes: Int = 0,
    val servings: Double = 4.0,
    val difficulty: String = RecipeDifficulty.EASY.wireValue,
    val ingredients: List<RecipeIngredient> = emptyList(),
    val steps: List<RecipeStep> = emptyList(),
    val tags: List<String> = emptyList(),
    val dietaryLabels: List<String> = emptyList(),
    val contributorUid: String = "",
    val contributorName: String = "",
    val familyStory: String = "",
    val sourceInfo: String = "",
    val status: String = RecipeStatus.DRAFT.wireValue,
    val coverMediaId: String = "",
    val coverImageData: String = "",
    val currentVersion: Int = 1,
    val favoriteCount: Int = 0,
    val createdByUid: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedStatus(): RecipeStatus = RecipeStatus.fromWire(status)
    fun parsedDifficulty(): RecipeDifficulty = RecipeDifficulty.fromWire(difficulty)
}

@Keep
@IgnoreExtraProperties
data class RecipeMedia(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val recipeId: String = "",
    val uploadedByUid: String = "",
    val mediaRole: String = "additional", // "main" | "additional" | "step"
    val mimeType: String = "image/jpeg",
    val sizeBytes: Int = 0,
    val dataUri: String = "",
    val caption: String = "",
    val sortOrder: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RecipeVersion(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val recipeId: String = "",
    val versionNumber: Int = 1,
    val editedByUid: String = "",
    val editorName: String = "",
    val changeSummary: String = "",
    val changedSections: List<String> = emptyList(),
    val snapshotTitle: String = "",
    val snapshotDescription: String = "",
    val snapshotServings: Double = 4.0,
    val snapshotPrepMinutes: Int = 0,
    val snapshotCookMinutes: Int = 0,
    val snapshotDifficulty: String = RecipeDifficulty.EASY.wireValue,
    val snapshotCuisine: String = "",
    val snapshotMealCategory: String = "",
    val snapshotFamilyStory: String = "",
    val snapshotSourceInfo: String = "",
    val snapshotCoverImageData: String = "",
    val snapshotIngredients: List<RecipeIngredient> = emptyList(),
    val snapshotSteps: List<RecipeStep> = emptyList(),
    val snapshotTags: List<String> = emptyList(),
    val snapshotDietaryLabels: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RecipeFavorite(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val recipeId: String = "",
    val userId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RecipeCollection(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val name: String = "",
    val description: String = "",
    val emoji: String = "📖",
    val accentColor: String = "#8B5CF6",
    val recipeIds: List<String> = emptyList(),
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ShoppingItem(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val name: String = "",
    val quantity: Double? = null,
    val unit: String = "",
    val prepNote: String = "",
    val sourceRecipeId: String = "",
    val sourceRecipeTitle: String = "",
    val checked: Boolean = false,
    val addedByUid: String = "",
    val checkedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class PendingMediaUpload(
    val mediaId: String,
    val mediaRole: String, // "main" | "additional" | "step"
    val mimeType: String,
    val sizeBytes: Int,
    val dataUri: String,
    val caption: String = "",
    val sortOrder: Int = 0,
    val isExisting: Boolean = false,
)

data class RecipeDraftInput(
    val title: String,
    val shortDescription: String,
    val cuisine: String,
    val mealCategory: String,
    val prepMinutes: Int,
    val cookMinutes: Int,
    val servings: Double,
    val difficulty: RecipeDifficulty,
    val ingredients: List<RecipeIngredient>,
    val steps: List<RecipeStep>,
    val tags: List<String>,
    val dietaryLabels: List<String>,
    val contributorName: String,
    val familyStory: String,
    val sourceInfo: String,
    val status: RecipeStatus,
    val coverMediaId: String,
    val coverImageData: String,
)

object RecipeCatalog {
    val standardUnits = listOf(
        "g", "kg", "ml", "l", "tsp", "tbsp", "cup", "pieces", "pinch",
        "cloves", "slices", "bunch", "cans", "oz", "lb", "to taste",
    )

    val mealCategories = listOf(
        "Breakfast", "Lunch", "Dinner", "Dessert", "Snacks", "Festive", "Drinks", "Sides",
    )

    val cuisines = listOf(
        "Home Style", "Indian", "Italian", "Mexican", "Mediterranean",
        "Chinese", "Thai", "Japanese", "American", "Middle Eastern", "French", "Fusion",
    )

    val dietaryLabels = listOf(
        "Vegetarian", "Vegan", "Gluten-Free", "Dairy-Free",
        "Nut-Free", "High-Protein", "Kid-Friendly", "Low-Carb", "Spicy",
    )

    data class CollectionPreset(val name: String, val emoji: String, val accent: String, val desc: String)

    val collectionPresets = listOf(
        CollectionPreset("Grandma's Specials", "👵", "#FF8A2B", "Heirloom recipes handed down through generations."),
        CollectionPreset("Festival Recipes", "🪔", "#FF3D68", "Celebratory dishes for holidays and gatherings."),
        CollectionPreset("Quick Breakfasts", "🥞", "#B8F227", "Fast, nourishing starts for busy mornings."),
        CollectionPreset("Sunday Lunch", "🍛", "#8B5CF6", "Slow-simmered family favourites for relaxed weekends."),
        CollectionPreset("Family Favourites", "❤️", "#F472B6", "Most-requested crowd pleasers in our kitchen."),
    )

    val collectionEmojis = listOf("📖", "👵", "🪔", "🥞", "🍛", "❤️", "🍰", "🥗", "🍜", "🌶️", "🔥", "🎉")
}
