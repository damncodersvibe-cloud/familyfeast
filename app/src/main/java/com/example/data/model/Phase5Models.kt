package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import java.util.UUID

enum class CurrencyOption(val code: String, val symbol: String, val label: String) {
    INR("INR", "₹", "Indian Rupee (₹)"),
    USD("USD", "$", "US Dollar ($)"),
    EUR("EUR", "€", "Euro (€)"),
    GBP("GBP", "£", "British Pound (£)");

    companion object {
        fun fromCode(raw: String?): CurrencyOption =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: INR
    }
}

enum class MealCalendarMode(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
}

enum class MealPlanStatus(val wireValue: String, val label: String) {
    PLANNED("planned", "Planned"),
    COOKED("cooked", "Cooked"),
    SKIPPED("skipped", "Skipped");

    companion object {
        fun fromWire(raw: String?): MealPlanStatus =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: PLANNED
    }
}

enum class MealSourceType(val wireValue: String, val label: String) {
    MANUAL("manual", "Custom Meal"),
    SAVED_RECIPE("saved_recipe", "Family Recipe"),
    AI_APPROVED("ai_approved", "AI Approved");

    companion object {
        fun fromWire(raw: String?): MealSourceType =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: MANUAL
    }
}

object DefaultMealCategories {
    val standard = listOf("Breakfast", "Lunch", "Dinner", "Snacks")
}

object KitchenStorageLocations {
    val defaults = listOf("Pantry", "Refrigerator", "Freezer", "Spice Rack", "Countertop")
    val leftoverMethods = listOf("Refrigerator", "Freezer", "Countertop", "Other")
}

object GroceryCategories {
    val defaults = listOf(
        "Produce",
        "Dairy & Eggs",
        "Grains & Pulses",
        "Spices & Condiments",
        "Protein & Meat",
        "Bakery & Snacks",
        "Beverages",
        "Frozen",
        "Pantry",
    )
}

object PantryCategories {
    val defaults = listOf(
        "Fruits",
        "Vegetables",
        "Grains and cereals",
        "Dairy",
        "Protein",
        "Spices",
        "Oils and sauces",
        "Frozen food",
        "Other",
    )

    fun matches(itemCategory: String, selectedCategory: String): Boolean {
        val item = itemCategory.trim().lowercase()
        val sel = selectedCategory.trim().lowercase()
        if (item == sel) return true
        return when (sel) {
            "fruits", "vegetables" -> item == "produce"
            "grains and cereals" -> item == "grains & pulses" || item == "pantry" || item == "bakery & snacks"
            "dairy" -> item == "dairy & eggs"
            "protein" -> item == "protein & meat"
            "spices", "oils and sauces" -> item == "spices & condiments"
            "frozen food" -> item == "frozen"
            "other" -> item == "beverages" || item == "pantry" || item == "other"
            else -> false
        }
    }
}

enum class ExpiryStatus(val wireValue: String, val label: String) {
    FRESH("fresh", "Fresh"),
    EXPIRING_SOON("expiring_soon", "Expiring Soon"),
    EXPIRING_TODAY("expiring_today", "Expiring Today"),
    EXPIRED("expired", "Expired"),
    UNKNOWN("unknown", "No Expiry Date"),
}

enum class PantryTransactionType(val wireValue: String, val label: String) {
    PURCHASE("purchase", "Purchase"),
    CONSUMPTION("consumption", "Consumption"),
    ADJUSTMENT("adjustment", "Adjustment"),
    SPOILAGE("spoilage", "Spoilage"),
    ADMIN_CORRECTION("admin_correction", "Admin Correction");

    companion object {
        fun fromWire(raw: String?): PantryTransactionType =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: ADJUSTMENT
    }
}

enum class LeftoverStatus(val wireValue: String, val label: String) {
    ACTIVE("active", "Available"),
    CONSUMED("consumed", "Consumed"),
    DISCARDED("discarded", "Discarded");

    companion object {
        fun fromWire(raw: String?): LeftoverStatus =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: ACTIVE
    }
}

enum class AutomationEventType(val wireValue: String, val label: String) {
    MEAL_PLAN_FINALIZED("meal_plan_finalized", "Meal Plan Finalized"),
    SHOPPING_LIST_GENERATED("shopping_list_generated", "Shopping List Generated"),
    PANTRY_QUANTITY_UPDATED("pantry_quantity_updated", "Pantry Quantity Updated"),
    INGREDIENT_APPROACHING_EXPIRY("ingredient_approaching_expiry", "Ingredient Approaching Expiry"),
    INGREDIENT_BELOW_THRESHOLD("ingredient_below_threshold", "Ingredient Below Threshold"),
    LEFTOVER_RECORDED("leftover_recorded", "Leftover Recorded");

    companion object {
        fun fromWire(raw: String?): AutomationEventType =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: PANTRY_QUANTITY_UPDATED
    }
}

@Keep
@IgnoreExtraProperties
data class MealPlan(
    val id: String = "plan_${UUID.randomUUID().toString().take(8)}",
    val familyId: String = "",
    val title: String = "Weekly Family Plan",
    val startDateIso: String = "",
    val endDateIso: String = "",
    val notes: String = "",
    val currency: String = CurrencyOption.INR.code,
    val budgetLimit: Double? = null,
    val createdByUid: String = "",
    val updatedByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MealPlanItem(
    val id: String = "meal_${UUID.randomUUID().toString().take(8)}",
    val familyId: String = "",
    val planId: String = "",
    val dateIso: String = "",
    val mealCategory: String = "Dinner",
    val sortOrder: Int = 0,
    val recipeId: String = "",
    val recipeTitle: String = "",
    val customTitle: String = "",
    val servings: Double = 4.0,
    val notes: String = "",
    val status: String = MealPlanStatus.PLANNED.wireValue,
    val sourceType: String = MealSourceType.MANUAL.wireValue,
    val createdByUid: String = "",
    val updatedByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val displayTitle: String
        get() = recipeTitle.ifBlank { customTitle }.ifBlank { "Planned Meal" }

    val isRecipeLinked: Boolean
        get() = recipeId.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class PantryTransaction(
    val id: String = "ptx_${UUID.randomUUID().toString().take(8)}",
    val familyId: String = "",
    val pantryItemId: String = "",
    val itemName: String = "",
    val transactionType: String = PantryTransactionType.ADJUSTMENT.wireValue,
    val deltaQuantity: Double = 0.0,
    val previousQuantity: Double? = null,
    val resultingQuantity: Double? = null,
    val unit: String = "",
    val estimatedCost: Double? = null,
    val currency: String = CurrencyOption.INR.code,
    val reason: String = "",
    val isAdminCorrection: Boolean = false,
    val actorUid: String = "",
    val actorName: String = "",
    val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ShoppingList(
    val id: String = "slist_${UUID.randomUUID().toString().take(8)}",
    val familyId: String = "",
    val title: String = "Weekly Groceries",
    val sourceType: String = "manual", // manual | meal_plan | recipe | ai_proposal
    val linkedPlanId: String = "",
    val status: String = "active", // active | completed | archived
    val currency: String = CurrencyOption.INR.code,
    val budgetLimit: Double? = null,
    val estimatedTotal: Double = 0.0,
    val notes: String = "",
    val createdByUid: String = "",
    val updatedByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ShoppingListItem(
    val id: String = "sitem_${UUID.randomUUID().toString().take(8)}",
    val familyId: String = "",
    val listId: String = "",
    val name: String = "",
    val normalizedName: String = "",
    val quantity: Double? = null,
    val unit: String = "",
    val category: String = "Pantry",
    val optional: Boolean = false,
    val incompatibleUnitWarning: Boolean = false,
    val pantryAvailableQty: Double? = null,
    val pantryAvailableUnit: String = "",
    val deductedFromPantry: Boolean = false,
    val sourceRecipeIds: List<String> = emptyList(),
    val sourceRecipeTitles: List<String> = emptyList(),
    val estimatedCost: Double? = null,
    val currency: String = CurrencyOption.INR.code,
    val assignedToUid: String = "",
    val assignedToName: String = "",
    val purchased: Boolean = false,
    val purchasedByUid: String = "",
    val notes: String = "",
    val createdByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ShoppingHistoryEntry(
    val id: String = "shist_${UUID.randomUUID().toString().take(8)}",
    val familyId: String = "",
    val listId: String = "",
    val listTitle: String = "",
    val purchasedItemCount: Int = 0,
    val totalEstimatedCost: Double = 0.0,
    val currency: String = CurrencyOption.INR.code,
    val actorUid: String = "",
    val actorName: String = "",
    val summary: String = "",
    val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LeftoverItem(
    val id: String = "left_${UUID.randomUUID().toString().take(8)}",
    val familyId: String = "",
    val dishName: String = "",
    val sourceRecipeId: String = "",
    val quantityText: String = "",
    val servingsRemaining: Double = 2.0,
    val preparedDateEpochMs: Long = System.currentTimeMillis(),
    val storageMethod: String = "Refrigerator",
    val useByDateEpochMs: Long? = null,
    val notes: String = "",
    val status: String = LeftoverStatus.ACTIVE.wireValue,
    val createdByUid: String = "",
    val updatedByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class KitchenNotification(
    val id: String = "notif_${UUID.randomUUID().toString().take(8)}",
    val familyId: String = "",
    val userId: String = "",
    val category: String = "expiring_soon", // expiring_soon | expiring_today | expired | low_stock | shopping_update | meal_plan
    val title: String = "",
    val body: String = "",
    val relatedEntityId: String = "",
    val idempotencyKey: String = "",
    val read: Boolean = false,
    val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NotificationPreference(
    val familyId: String = "",
    val userId: String = "",
    val expiryLeadDays: Int = 3,
    val notifyExpiringSoon: Boolean = true,
    val notifyExpired: Boolean = true,
    val notifyLowStock: Boolean = true,
    val notifyShoppingUpdates: Boolean = true,
    val notifyMealPlanReminders: Boolean = true,
    val quietHoursStart: String = "22:00",
    val quietHoursEnd: String = "07:00",
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AutomationEvent(
    val id: String = "evt_${UUID.randomUUID().toString().take(8)}",
    val familyId: String = "",
    val eventType: String = AutomationEventType.PANTRY_QUANTITY_UPDATED.wireValue,
    val idempotencyKey: String = "",
    val actorUid: String = "",
    val summary: String = "",
    val payloadJson: String = "{}",
    val deliveryStatus: String = "recorded", // recorded | dispatched | skipped_duplicate | failed
    val createdAt: Timestamp? = null,
)

// =============================================================================
// Phase 5 Domain Proposal & Intelligence Models (Non-Destructive Workflows)
// =============================================================================

data class AggregatedShoppingProposalItem(
    val key: String,
    val name: String,
    val normalizedName: String,
    val requiredQuantity: Double?,
    val unit: String,
    val category: String,
    val optional: Boolean,
    val incompatibleUnitWarning: Boolean,
    val pantryAvailableQty: Double?,
    val pantryAvailableUnit: String,
    val netQuantityToBuy: Double?,
    val applyPantryDeduction: Boolean,
    val includeInList: Boolean = true,
    val sourceRecipeIds: List<String>,
    val sourceRecipeTitles: List<String>,
    val prepNotes: String = "",
    val estimatedCost: Double? = null,
)

data class PantryDeductionProposal(
    val sourceTitle: String,
    val currency: String = CurrencyOption.INR.code,
    val items: List<AggregatedShoppingProposalItem>,
    val incompatibleUnitCount: Int,
    val pantryMatchedCount: Int,
    val note: String = "Pantry quantities are compared non-destructively. Your pantry inventory will NOT be deducted automatically.",
)

data class AiMealPlanProposalSlot(
    val id: String = "slot_${UUID.randomUUID().toString().take(6)}",
    val dateIso: String,
    val dayLabel: String,
    val mealCategory: String,
    val title: String,
    val isExistingFamilyRecipe: Boolean,
    val existingRecipeId: String = "",
    val servings: Double = 4.0,
    val estimatedMinutes: Int = 30,
    val estimatedCostInr: Double? = null,
    val notes: String = "",
    val selected: Boolean = true,
)

data class SmartRecipeRecommendation(
    val recipe: Recipe,
    val score: Int,
    val pantryMatchPercent: Int,
    val matchedPantryIngredients: List<String>,
    val expiringRescuedIngredients: List<String>,
    val missingIngredients: List<String>,
    val recentlyScheduledPenalty: Boolean,
    val reason: String,
)
