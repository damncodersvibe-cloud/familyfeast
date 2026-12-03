package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject

/**
 * Rich, user-scoped kitchen, dietary, cooking, goal, notification, and accessibility preferences
 * persisted across restarts via DataStore (and synced with Firestore UserProfile fields where applicable).
 */
data class ExtendedUserPreferences(
    // Personal information
    val phoneNumber: String = "",
    val preferredLanguage: String = "English",
    val countryRegion: String = "",

    // Food & dietary preferences
    val dietaryStyle: String = "None", // None | Vegetarian | Vegan | Eggetarian | Non-Vegetarian | Pescatarian | Other
    val customDietaryNote: String = "",
    val avoidIngredients: List<String> = emptyList(),
    val preferredCuisines: List<String> = emptyList(),
    val spiceLevel: String = "Medium", // Mild | Medium | Spicy | Extra Spicy
    val favoriteIngredients: List<String> = emptyList(),
    val dislikedIngredients: List<String> = emptyList(),

    // Cooking preferences
    val cookingSkillLevel: String = "Home Cook", // Beginner | Home Cook | Intermediate | Advanced
    val preferredCookMinutes: Int = 0, // 0 = Any duration
    val defaultServings: Int = 4,
    val householdSize: Int = 4,
    val temperatureUnit: String = "C", // C | F
    val kitchenEquipment: List<String> = emptyList(),
    val preferredMealTypes: List<String> = listOf("Breakfast", "Lunch", "Dinner"),

    // Nutrition & meal goals
    val mealGoals: List<String> = emptyList(),
    val customMealGoal: String = "",

    // Extra notification channels (complements Firestore NotificationPreference)
    val notifyCookingReminders: Boolean = true,
    val notifyRecipeRecommendations: Boolean = true,
    val notifyPromotional: Boolean = false,

    // Accessibility & display
    val textScaleMultiplier: Float = 1.0f,
    val reducedMotion: Boolean = false,
) {
    fun toJsonString(): String {
        val obj = JSONObject()
        obj.put("phoneNumber", phoneNumber)
        obj.put("preferredLanguage", preferredLanguage)
        obj.put("countryRegion", countryRegion)
        obj.put("dietaryStyle", dietaryStyle)
        obj.put("customDietaryNote", customDietaryNote)
        obj.put("avoidIngredients", JSONArray(avoidIngredients))
        obj.put("preferredCuisines", JSONArray(preferredCuisines))
        obj.put("spiceLevel", spiceLevel)
        obj.put("favoriteIngredients", JSONArray(favoriteIngredients))
        obj.put("dislikedIngredients", JSONArray(dislikedIngredients))
        obj.put("cookingSkillLevel", cookingSkillLevel)
        obj.put("preferredCookMinutes", preferredCookMinutes)
        obj.put("defaultServings", defaultServings)
        obj.put("householdSize", householdSize)
        obj.put("temperatureUnit", temperatureUnit)
        obj.put("kitchenEquipment", JSONArray(kitchenEquipment))
        obj.put("preferredMealTypes", JSONArray(preferredMealTypes))
        obj.put("mealGoals", JSONArray(mealGoals))
        obj.put("customMealGoal", customMealGoal)
        obj.put("notifyCookingReminders", notifyCookingReminders)
        obj.put("notifyRecipeRecommendations", notifyRecipeRecommendations)
        obj.put("notifyPromotional", notifyPromotional)
        obj.put("textScaleMultiplier", textScaleMultiplier.toDouble())
        obj.put("reducedMotion", reducedMotion)
        return obj.toString()
    }

    companion object {
        val dietaryStyleOptions = listOf(
            "None",
            "Vegetarian",
            "Vegan",
            "Eggetarian",
            "Non-Vegetarian",
            "Pescatarian",
            "Other",
        )
        val commonAllergens = listOf(
            "Peanuts",
            "Tree Nuts",
            "Dairy",
            "Eggs",
            "Gluten / Wheat",
            "Soy",
            "Shellfish",
            "Fish",
            "Sesame",
        )
        val spiceLevels = listOf("Mild", "Medium", "Spicy", "Extra Spicy")
        val skillLevels = listOf("Beginner", "Home Cook", "Intermediate", "Advanced")
        val cookDurationOptions = listOf(0, 15, 30, 45, 60)
        val equipmentOptions = listOf(
            "Stovetop",
            "Oven",
            "Air Fryer",
            "Pressure Cooker",
            "Microwave",
            "Blender",
            "Slow Cooker",
            "Grill",
        )
        val mealGoalOptions = listOf(
            "Balanced meals",
            "High-protein meals",
            "Budget-friendly cooking",
            "Quick meals",
            "Reduce food waste",
        )
        val languageOptions = listOf("English", "Hindi", "Spanish", "French", "German")

        fun fromJsonString(raw: String?): ExtendedUserPreferences {
            if (raw.isNullOrBlank()) return ExtendedUserPreferences()
            return try {
                val obj = JSONObject(raw)
                ExtendedUserPreferences(
                    phoneNumber = obj.optString("phoneNumber", ""),
                    preferredLanguage = obj.optString("preferredLanguage", "English").ifBlank { "English" },
                    countryRegion = obj.optString("countryRegion", ""),
                    dietaryStyle = obj.optString("dietaryStyle", "None").ifBlank { "None" },
                    customDietaryNote = obj.optString("customDietaryNote", ""),
                    avoidIngredients = obj.optStringList("avoidIngredients"),
                    preferredCuisines = obj.optStringList("preferredCuisines"),
                    spiceLevel = obj.optString("spiceLevel", "Medium").ifBlank { "Medium" },
                    favoriteIngredients = obj.optStringList("favoriteIngredients"),
                    dislikedIngredients = obj.optStringList("dislikedIngredients"),
                    cookingSkillLevel = obj.optString("cookingSkillLevel", "Home Cook").ifBlank { "Home Cook" },
                    preferredCookMinutes = obj.optInt("preferredCookMinutes", 0).coerceAtLeast(0),
                    defaultServings = obj.optInt("defaultServings", 4).coerceIn(1, 20),
                    householdSize = obj.optInt("householdSize", 4).coerceIn(1, 20),
                    temperatureUnit = obj.optString("temperatureUnit", "C").let { if (it == "F") "F" else "C" },
                    kitchenEquipment = obj.optStringList("kitchenEquipment"),
                    preferredMealTypes = obj.optStringList("preferredMealTypes")
                        .ifEmpty { listOf("Breakfast", "Lunch", "Dinner") },
                    mealGoals = obj.optStringList("mealGoals"),
                    customMealGoal = obj.optString("customMealGoal", ""),
                    notifyCookingReminders = obj.optBoolean("notifyCookingReminders", true),
                    notifyRecipeRecommendations = obj.optBoolean("notifyRecipeRecommendations", true),
                    notifyPromotional = obj.optBoolean("notifyPromotional", false),
                    textScaleMultiplier = obj.optDouble("textScaleMultiplier", 1.0).toFloat().coerceIn(0.85f, 1.35f),
                    reducedMotion = obj.optBoolean("reducedMotion", false),
                )
            } catch (_: Exception) {
                ExtendedUserPreferences()
            }
        }

        private fun JSONObject.optStringList(key: String): List<String> {
            val arr = optJSONArray(key) ?: return emptyList()
            return buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotBlank()) add(v)
                }
            }.distinct()
        }
    }
}
