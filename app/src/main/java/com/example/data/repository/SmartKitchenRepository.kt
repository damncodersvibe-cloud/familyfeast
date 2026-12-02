package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.ai.PantryItem
import com.example.core.OperationType
import com.example.core.SmartKitchenEngine
import com.example.core.handleFirestoreError
import com.example.data.model.AutomationEvent
import com.example.data.model.AutomationEventType
import com.example.data.model.CurrencyOption
import com.example.data.model.KitchenNotification
import com.example.data.model.LeftoverItem
import com.example.data.model.LeftoverStatus
import com.example.data.model.MealPlan
import com.example.data.model.MealPlanItem
import com.example.data.model.MealPlanStatus
import com.example.data.model.MealSourceType
import com.example.data.model.NotificationPreference
import com.example.data.model.PantryTransaction
import com.example.data.model.PantryTransactionType
import com.example.data.model.ShoppingHistoryEntry
import com.example.data.model.ShoppingList
import com.example.data.model.ShoppingListItem
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

private const val TAG = "SmartKitchenRepository"

/**
 * Dual-mode Phase 5 Smart Kitchen Repository.
 * - Cloud Mode (`db != null`): persists to the provisioned named Firestore database with
 *   exact 1:1 field parity against `firestore.rules`, atomic transactions for concurrent
 *   pantry adjustments, append-only audit ledgers, and deterministic idempotent events.
 * - Guest Local Mode (`db == null`): runs 100% locally in memory with ZERO Firestore calls.
 */
class SmartKitchenRepository(
    private val db: FirebaseFirestore?,
) {
    constructor(context: Context, isGuestMode: Boolean) : this(
        db = if (isGuestMode) {
            null
        } else {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        }
    )

    // In-memory workspace-isolated stores for Guest Mode & JVM unit tests
    private val localMealPlans = mutableMapOf<String, MutableList<MealPlan>>()
    private val localMealItems = mutableMapOf<String, MutableList<MealPlanItem>>()
    private val localPantry = mutableMapOf<String, MutableList<PantryItem>>()
    private val localPantryTx = mutableMapOf<String, MutableList<PantryTransaction>>()
    private val localShoppingLists = mutableMapOf<String, MutableList<ShoppingList>>()
    private val localShoppingItems = mutableMapOf<String, MutableList<ShoppingListItem>>() // key: "$familyId|$listId"
    private val localShoppingHistory = mutableMapOf<String, MutableList<ShoppingHistoryEntry>>()
    private val localLeftovers = mutableMapOf<String, MutableList<LeftoverItem>>()
    private val localNotifications = mutableMapOf<String, MutableList<KitchenNotification>>()
    private val localNotifPrefs = mutableMapOf<String, NotificationPreference>() // key: "$familyId|$userId"
    private val localAutomationEvents = mutableMapOf<String, MutableList<AutomationEvent>>()

    val isGuestLocalOnly: Boolean get() = db == null

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(18)}"

    private fun familyDoc(firestore: FirebaseFirestore, familyId: String) =
        firestore.collection("families").document(familyId)

    // =========================================================================
    // 1. MEAL PLANS & SCHEDULED MEALS
    // =========================================================================

    suspend fun loadMealPlans(familyId: String): List<MealPlan> {
        val firestore = db ?: return localMealPlans[familyId].orEmpty().toList()
        val path = "families/$familyId/mealPlans"
        return try {
            val snap = familyDoc(firestore, familyId).collection("mealPlans").get().await()
            snap.documents.map { d ->
                MealPlan(
                    id = d.id,
                    familyId = d.getString("familyId").orEmpty(),
                    title = d.getString("title").orEmpty(),
                    startDateIso = d.getString("startDateIso").orEmpty(),
                    endDateIso = d.getString("endDateIso").orEmpty(),
                    notes = d.getString("notes").orEmpty(),
                    currency = d.getString("currency").orEmpty().ifBlank { CurrencyOption.INR.code },
                    budgetLimit = d.getDouble("budgetLimit"),
                    createdByUid = d.getString("createdByUid").orEmpty(),
                    updatedByUid = d.getString("updatedByUid").orEmpty(),
                    createdAt = d.getTimestamp("createdAt"),
                    updatedAt = d.getTimestamp("updatedAt"),
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.LIST, path)
            emptyList()
        }
    }

    suspend fun loadMealPlanItems(familyId: String): List<MealPlanItem> {
        val firestore = db ?: return localMealItems[familyId].orEmpty()
            .sortedWith(compareBy<MealPlanItem> { it.dateIso }.thenBy { it.sortOrder })
        val path = "families/$familyId/mealPlanItems"
        return try {
            val snap = familyDoc(firestore, familyId).collection("mealPlanItems").get().await()
            snap.documents.map { d ->
                MealPlanItem(
                    id = d.id,
                    familyId = d.getString("familyId").orEmpty(),
                    planId = d.getString("planId").orEmpty(),
                    dateIso = d.getString("dateIso").orEmpty(),
                    mealCategory = d.getString("mealCategory").orEmpty().ifBlank { "Dinner" },
                    sortOrder = (d.getLong("sortOrder") ?: 0L).toInt(),
                    recipeId = d.getString("recipeId").orEmpty(),
                    recipeTitle = d.getString("recipeTitle").orEmpty(),
                    customTitle = d.getString("customTitle").orEmpty(),
                    servings = d.getDouble("servings") ?: 4.0,
                    notes = d.getString("notes").orEmpty(),
                    status = d.getString("status").orEmpty().ifBlank { MealPlanStatus.PLANNED.wireValue },
                    sourceType = d.getString("sourceType").orEmpty().ifBlank { MealSourceType.MANUAL.wireValue },
                    createdByUid = d.getString("createdByUid").orEmpty(),
                    updatedByUid = d.getString("updatedByUid").orEmpty(),
                    createdAt = d.getTimestamp("createdAt"),
                    updatedAt = d.getTimestamp("updatedAt"),
                )
            }.sortedWith(compareBy<MealPlanItem> { it.dateIso }.thenBy { it.sortOrder })
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.LIST, path)
            emptyList()
        }
    }

    suspend fun createMealPlanItem(item: MealPlanItem): Result<MealPlanItem> {
        val cleanTitle = item.recipeTitle.trim().take(140)
        val cleanCustom = item.customTitle.trim().take(140)
        if (cleanTitle.isBlank() && cleanCustom.isBlank()) {
            return Result.failure(IllegalArgumentException("Meal must have a recipe or custom meal name."))
        }
        val id = item.id.ifBlank { newId("meal") }
        val now = Timestamp.now()
        val normalized = item.copy(
            id = id,
            recipeTitle = cleanTitle,
            customTitle = cleanCustom,
            mealCategory = item.mealCategory.trim().ifBlank { "Dinner" }.take(48),
            servings = item.servings.coerceIn(0.5, 100.0),
            sortOrder = item.sortOrder.coerceIn(0, 500),
            notes = item.notes.trim().take(500),
            createdAt = now,
            updatedAt = now,
        )

        val firestore = db
        if (firestore == null) {
            localMealItems.getOrPut(normalized.familyId) { mutableListOf() }.add(normalized)
            return Result.success(normalized)
        }

        val path = "families/${normalized.familyId}/mealPlanItems/$id"
        return try {
            familyDoc(firestore, normalized.familyId)
                .collection("mealPlanItems")
                .document(id)
                .set(
                    mapOf(
                        "familyId" to normalized.familyId,
                        "planId" to normalized.planId.take(128),
                        "dateIso" to normalized.dateIso.take(10),
                        "mealCategory" to normalized.mealCategory,
                        "sortOrder" to normalized.sortOrder,
                        "recipeId" to normalized.recipeId.take(128),
                        "recipeTitle" to normalized.recipeTitle,
                        "customTitle" to normalized.customTitle,
                        "servings" to normalized.servings,
                        "notes" to normalized.notes,
                        "status" to normalized.status,
                        "sourceType" to normalized.sourceType,
                        "createdByUid" to normalized.createdByUid,
                        "updatedByUid" to normalized.updatedByUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(normalized)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMealPlanItem(item: MealPlanItem, actorUid: String): Result<MealPlanItem> {
        val updated = item.copy(
            recipeTitle = item.recipeTitle.trim().take(140),
            customTitle = item.customTitle.trim().take(140),
            mealCategory = item.mealCategory.trim().ifBlank { "Dinner" }.take(48),
            servings = item.servings.coerceIn(0.5, 100.0),
            sortOrder = item.sortOrder.coerceIn(0, 500),
            notes = item.notes.trim().take(500),
            updatedByUid = actorUid,
            updatedAt = Timestamp.now(),
        )
        val firestore = db
        if (firestore == null) {
            val list = localMealItems.getOrPut(updated.familyId) { mutableListOf() }
            val idx = list.indexOfFirst { it.id == updated.id }
            if (idx >= 0) list[idx] = updated else list.add(updated)
            return Result.success(updated)
        }

        val path = "families/${updated.familyId}/mealPlanItems/${updated.id}"
        return try {
            familyDoc(firestore, updated.familyId)
                .collection("mealPlanItems")
                .document(updated.id)
                .update(
                    mapOf(
                        "planId" to updated.planId.take(128),
                        "dateIso" to updated.dateIso.take(10),
                        "mealCategory" to updated.mealCategory,
                        "sortOrder" to updated.sortOrder,
                        "recipeId" to updated.recipeId.take(128),
                        "recipeTitle" to updated.recipeTitle,
                        "customTitle" to updated.customTitle,
                        "servings" to updated.servings,
                        "notes" to updated.notes,
                        "status" to updated.status,
                        "sourceType" to updated.sourceType,
                        "updatedByUid" to actorUid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(updated)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMealPlanItem(familyId: String, itemId: String): Result<Unit> {
        val firestore = db
        if (firestore == null) {
            localMealItems[familyId]?.removeAll { it.id == itemId }
            return Result.success(Unit)
        }
        val path = "families/$familyId/mealPlanItems/$itemId"
        return try {
            familyDoc(firestore, familyId).collection("mealPlanItems").document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // =========================================================================
    // 2. RICH PANTRY MANAGER & IMMUTABLE TRANSACTION LEDGER
    // =========================================================================

    suspend fun loadPantryItems(familyId: String): List<PantryItem> {
        val firestore = db ?: return localPantry[familyId].orEmpty().toList()
        val path = "families/$familyId/pantryItems"
        return try {
            val snap = familyDoc(firestore, familyId)
                .collection("pantryItems")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .get()
                .await()
            snap.documents.map { d ->
                PantryItem(
                    id = d.id,
                    familyId = d.getString("familyId").orEmpty(),
                    name = d.getString("name").orEmpty(),
                    quantity = d.getDouble("quantity"),
                    unit = d.getString("unit").orEmpty(),
                    category = d.getString("category").orEmpty().ifBlank { "Pantry" },
                    purchaseDateEpochMs = d.getLong("purchaseDateEpochMs"),
                    expiryDateEpochMs = d.getLong("expiryDateEpochMs"),
                    storageLocation = d.getString("storageLocation").orEmpty().ifBlank { "Pantry" },
                    estimatedCost = d.getDouble("estimatedCost"),
                    currency = d.getString("currency").orEmpty().ifBlank { CurrencyOption.INR.code },
                    minStockThreshold = d.getDouble("minStockThreshold"),
                    notes = d.getString("notes").orEmpty(),
                    adminNegativeOverride = d.getBoolean("adminNegativeOverride") ?: false,
                    updatedByUid = d.getString("updatedByUid").orEmpty(),
                    createdAt = d.getTimestamp("createdAt"),
                    updatedAt = d.getTimestamp("updatedAt"),
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.LIST, path)
            emptyList()
        }
    }

    suspend fun upsertPantryItem(
        item: PantryItem,
        actorUid: String,
        actorName: String,
        isOwner: Boolean,
        isNew: Boolean,
    ): Result<PantryItem> {
        val cleanName = item.name.trim().take(120)
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Ingredient name is required."))
        val allowNeg = item.adminNegativeOverride && isOwner
        val qty = item.quantity
        if (qty != null && qty < 0.0 && !allowNeg) {
            return Result.failure(IllegalArgumentException("Pantry quantity cannot be negative without an Owner admin correction."))
        }

        val id = item.id.ifBlank { newId("pan") }
        val now = Timestamp.now()
        val normalized = item.copy(
            id = id,
            name = cleanName,
            unit = item.unit.trim().take(24),
            category = item.category.trim().ifBlank { "Pantry" }.take(48),
            storageLocation = item.storageLocation.trim().ifBlank { "Pantry" }.take(60),
            currency = CurrencyOption.fromCode(item.currency).code,
            notes = item.notes.trim().take(500),
            adminNegativeOverride = allowNeg,
            updatedByUid = actorUid,
            createdAt = item.createdAt ?: now,
            updatedAt = now,
        )

        val firestore = db
        if (firestore == null) {
            val list = localPantry.getOrPut(normalized.familyId) { mutableListOf() }
            val idx = list.indexOfFirst { it.id == id }
            if (idx >= 0) list[idx] = normalized else list.add(0, normalized)
            if (isNew && qty != null && qty > 0.0) {
                appendLocalPantryTransaction(
                    PantryTransaction(
                        id = newId("ptx"),
                        familyId = normalized.familyId,
                        pantryItemId = id,
                        itemName = normalized.name,
                        transactionType = PantryTransactionType.PURCHASE.wireValue,
                        deltaQuantity = qty,
                        previousQuantity = 0.0,
                        resultingQuantity = qty,
                        unit = normalized.unit,
                        estimatedCost = normalized.estimatedCost,
                        currency = normalized.currency,
                        reason = "Initial pantry stock logged",
                        isAdminCorrection = false,
                        actorUid = actorUid,
                        actorName = actorName,
                        createdAt = now,
                    )
                )
            }
            return Result.success(normalized)
        }

        val path = "families/${normalized.familyId}/pantryItems/$id"
        return try {
            val baseMap = mutableMapOf<String, Any?>(
                "name" to normalized.name,
                "quantity" to normalized.quantity,
                "unit" to normalized.unit,
                "category" to normalized.category,
                "purchaseDateEpochMs" to normalized.purchaseDateEpochMs,
                "expiryDateEpochMs" to normalized.expiryDateEpochMs,
                "storageLocation" to normalized.storageLocation,
                "estimatedCost" to normalized.estimatedCost,
                "currency" to normalized.currency,
                "minStockThreshold" to normalized.minStockThreshold,
                "notes" to normalized.notes,
                "adminNegativeOverride" to normalized.adminNegativeOverride,
                "updatedByUid" to actorUid,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (isNew) {
                baseMap["familyId"] = normalized.familyId
                baseMap["createdAt"] = FieldValue.serverTimestamp()
                familyDoc(firestore, normalized.familyId).collection("pantryItems").document(id).set(baseMap).await()
                if (qty != null && qty > 0.0) {
                    recordPantryTransaction(
                        PantryTransaction(
                            id = newId("ptx"),
                            familyId = normalized.familyId,
                            pantryItemId = id,
                            itemName = normalized.name,
                            transactionType = PantryTransactionType.PURCHASE.wireValue,
                            deltaQuantity = qty,
                            previousQuantity = 0.0,
                            resultingQuantity = qty,
                            unit = normalized.unit,
                            estimatedCost = normalized.estimatedCost,
                            currency = normalized.currency,
                            reason = "Initial pantry stock logged",
                            isAdminCorrection = false,
                            actorUid = actorUid,
                            actorName = actorName,
                        )
                    )
                }
            } else {
                familyDoc(firestore, normalized.familyId).collection("pantryItems").document(id).update(baseMap).await()
            }
            Result.success(normalized)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Concurrent-safe pantry stock adjustment using Firestore transactions in Cloud Mode
     * and synchronized mutation in Guest Mode. Strictly prevents negative stock unless
     * `isAdminOverride == true && isOwner == true`, and always logs an immutable transaction.
     */
    suspend fun adjustPantryQuantity(
        familyId: String,
        itemId: String,
        delta: Double,
        txType: PantryTransactionType,
        reason: String,
        estimatedCost: Double? = null,
        actorUid: String,
        actorName: String,
        isOwner: Boolean,
        isAdminOverride: Boolean = false,
    ): Result<Pair<PantryItem, PantryTransaction>> {
        if (isAdminOverride && !isOwner) {
            return Result.failure(SecurityException("Only the family Owner can perform an admin negative-stock correction."))
        }
        val allowNeg = isAdminOverride && isOwner
        val txId = newId("ptx")
        val now = Timestamp.now()

        val firestore = db
        if (firestore == null) {
            synchronized(localPantry) {
                val list = localPantry[familyId] ?: return Result.failure(IllegalStateException("Pantry item not found."))
                val idx = list.indexOfFirst { it.id == itemId }
                if (idx < 0) return Result.failure(IllegalStateException("Pantry item not found."))
                val current = list[idx]
                val prevQty = current.quantity ?: 0.0
                val nextQty = Math.round((prevQty + delta) * 100.0) / 100.0
                if (nextQty < 0.0 && !allowNeg) {
                    return Result.failure(
                        IllegalArgumentException("Cannot reduce ${current.name} below 0 (current: $prevQty ${current.unit}).")
                    )
                }
                val updated = current.copy(
                    quantity = nextQty,
                    adminNegativeOverride = allowNeg && nextQty < 0.0,
                    updatedByUid = actorUid,
                    updatedAt = now,
                )
                list[idx] = updated
                val tx = PantryTransaction(
                    id = txId,
                    familyId = familyId,
                    pantryItemId = itemId,
                    itemName = updated.name,
                    transactionType = if (isAdminOverride) PantryTransactionType.ADMIN_CORRECTION.wireValue else txType.wireValue,
                    deltaQuantity = delta,
                    previousQuantity = prevQty,
                    resultingQuantity = nextQty,
                    unit = updated.unit,
                    estimatedCost = estimatedCost,
                    currency = updated.currency,
                    reason = reason.trim().ifBlank { txType.label }.take(300),
                    isAdminCorrection = isAdminOverride,
                    actorUid = actorUid,
                    actorName = actorName.take(100),
                    createdAt = now,
                )
                appendLocalPantryTransaction(tx)
                return Result.success(updated to tx)
            }
        }

        val itemRef = familyDoc(firestore, familyId).collection("pantryItems").document(itemId)
        val txRef = familyDoc(firestore, familyId).collection("pantryTransactions").document(txId)
        val path = "families/$familyId/pantryItems/$itemId"
        return try {
            val pair = firestore.runTransaction { transaction ->
                val snap = transaction.get(itemRef)
                if (!snap.exists()) throw IllegalStateException("Pantry item not found.")
                val prevQty = snap.getDouble("quantity") ?: 0.0
                val nextQty = Math.round((prevQty + delta) * 100.0) / 100.0
                val name = snap.getString("name").orEmpty()
                val unit = snap.getString("unit").orEmpty()
                val currency = snap.getString("currency").orEmpty().ifBlank { CurrencyOption.INR.code }

                if (nextQty < 0.0 && !allowNeg) {
                    throw IllegalArgumentException("Cannot reduce $name below 0 (current: $prevQty $unit).")
                }

                transaction.update(
                    itemRef,
                    mapOf(
                        "quantity" to nextQty,
                        "adminNegativeOverride" to (allowNeg && nextQty < 0.0),
                        "updatedByUid" to actorUid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                val effectiveType = if (isAdminOverride) PantryTransactionType.ADMIN_CORRECTION.wireValue else txType.wireValue
                val cleanReason = reason.trim().ifBlank { txType.label }.take(300)
                transaction.set(
                    txRef,
                    mapOf(
                        "familyId" to familyId,
                        "pantryItemId" to itemId,
                        "itemName" to name,
                        "transactionType" to effectiveType,
                        "deltaQuantity" to delta,
                        "previousQuantity" to prevQty,
                        "resultingQuantity" to nextQty,
                        "unit" to unit,
                        "estimatedCost" to estimatedCost,
                        "currency" to currency,
                        "reason" to cleanReason,
                        "isAdminCorrection" to isAdminOverride,
                        "actorUid" to actorUid,
                        "actorName" to actorName.take(100),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )

                val updatedItem = PantryItem(
                    id = itemId,
                    familyId = familyId,
                    name = name,
                    quantity = nextQty,
                    unit = unit,
                    category = snap.getString("category").orEmpty().ifBlank { "Pantry" },
                    purchaseDateEpochMs = snap.getLong("purchaseDateEpochMs"),
                    expiryDateEpochMs = snap.getLong("expiryDateEpochMs"),
                    storageLocation = snap.getString("storageLocation").orEmpty().ifBlank { "Pantry" },
                    estimatedCost = snap.getDouble("estimatedCost"),
                    currency = currency,
                    minStockThreshold = snap.getDouble("minStockThreshold"),
                    notes = snap.getString("notes").orEmpty(),
                    adminNegativeOverride = allowNeg && nextQty < 0.0,
                    updatedByUid = actorUid,
                    createdAt = snap.getTimestamp("createdAt"),
                    updatedAt = now,
                )
                val tx = PantryTransaction(
                    id = txId,
                    familyId = familyId,
                    pantryItemId = itemId,
                    itemName = name,
                    transactionType = effectiveType,
                    deltaQuantity = delta,
                    previousQuantity = prevQty,
                    resultingQuantity = nextQty,
                    unit = unit,
                    estimatedCost = estimatedCost,
                    currency = currency,
                    reason = cleanReason,
                    isAdminCorrection = isAdminOverride,
                    actorUid = actorUid,
                    actorName = actorName.take(100),
                    createdAt = now,
                )
                updatedItem to tx
            }.await()
            Result.success(pair)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePantryItem(familyId: String, itemId: String): Result<Unit> {
        val firestore = db
        if (firestore == null) {
            localPantry[familyId]?.removeAll { it.id == itemId }
            return Result.success(Unit)
        }
        val path = "families/$familyId/pantryItems/$itemId"
        return try {
            familyDoc(firestore, familyId).collection("pantryItems").document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun loadPantryTransactions(familyId: String): List<PantryTransaction> {
        val firestore = db ?: return localPantryTx[familyId].orEmpty()
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        val path = "families/$familyId/pantryTransactions"
        return try {
            val snap = familyDoc(firestore, familyId)
                .collection("pantryTransactions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .get()
                .await()
            snap.documents.map { d ->
                PantryTransaction(
                    id = d.id,
                    familyId = d.getString("familyId").orEmpty(),
                    pantryItemId = d.getString("pantryItemId").orEmpty(),
                    itemName = d.getString("itemName").orEmpty(),
                    transactionType = d.getString("transactionType").orEmpty(),
                    deltaQuantity = d.getDouble("deltaQuantity") ?: 0.0,
                    previousQuantity = d.getDouble("previousQuantity"),
                    resultingQuantity = d.getDouble("resultingQuantity"),
                    unit = d.getString("unit").orEmpty(),
                    estimatedCost = d.getDouble("estimatedCost"),
                    currency = d.getString("currency").orEmpty().ifBlank { CurrencyOption.INR.code },
                    reason = d.getString("reason").orEmpty(),
                    isAdminCorrection = d.getBoolean("isAdminCorrection") ?: false,
                    actorUid = d.getString("actorUid").orEmpty(),
                    actorName = d.getString("actorName").orEmpty(),
                    createdAt = d.getTimestamp("createdAt"),
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.LIST, path)
            emptyList()
        }
    }

    private fun appendLocalPantryTransaction(tx: PantryTransaction) {
        localPantryTx.getOrPut(tx.familyId) { mutableListOf() }.add(0, tx)
    }

    private suspend fun recordPantryTransaction(tx: PantryTransaction) {
        val firestore = db ?: run {
            appendLocalPantryTransaction(tx)
            return
        }
        try {
            familyDoc(firestore, tx.familyId)
                .collection("pantryTransactions")
                .document(tx.id)
                .set(
                    mapOf(
                        "familyId" to tx.familyId,
                        "pantryItemId" to tx.pantryItemId,
                        "itemName" to tx.itemName.take(120),
                        "transactionType" to tx.transactionType,
                        "deltaQuantity" to tx.deltaQuantity,
                        "previousQuantity" to tx.previousQuantity,
                        "resultingQuantity" to tx.resultingQuantity,
                        "unit" to tx.unit.take(24),
                        "estimatedCost" to tx.estimatedCost,
                        "currency" to CurrencyOption.fromCode(tx.currency).code,
                        "reason" to tx.reason.take(300),
                        "isAdminCorrection" to tx.isAdminCorrection,
                        "actorUid" to tx.actorUid,
                        "actorName" to tx.actorName.take(100),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w(TAG, "Non-fatal failure recording pantry transaction: ${e.message}")
        }
    }

    // =========================================================================
    // 3. MULTI-LIST SHOPPING SYSTEM & SHOPPING HISTORY
    // =========================================================================

    suspend fun loadShoppingLists(familyId: String): List<ShoppingList> {
        val firestore = db ?: return localShoppingLists[familyId].orEmpty()
            .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
        val path = "families/$familyId/shoppingLists"
        return try {
            val snap = familyDoc(firestore, familyId)
                .collection("shoppingLists")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .get()
                .await()
            snap.documents.map { d ->
                ShoppingList(
                    id = d.id,
                    familyId = d.getString("familyId").orEmpty(),
                    title = d.getString("title").orEmpty(),
                    sourceType = d.getString("sourceType").orEmpty().ifBlank { "manual" },
                    linkedPlanId = d.getString("linkedPlanId").orEmpty(),
                    status = d.getString("status").orEmpty().ifBlank { "active" },
                    currency = d.getString("currency").orEmpty().ifBlank { CurrencyOption.INR.code },
                    budgetLimit = d.getDouble("budgetLimit"),
                    estimatedTotal = d.getDouble("estimatedTotal") ?: 0.0,
                    notes = d.getString("notes").orEmpty(),
                    createdByUid = d.getString("createdByUid").orEmpty(),
                    updatedByUid = d.getString("updatedByUid").orEmpty(),
                    createdAt = d.getTimestamp("createdAt"),
                    updatedAt = d.getTimestamp("updatedAt"),
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.LIST, path)
            emptyList()
        }
    }

    suspend fun createShoppingList(list: ShoppingList): Result<ShoppingList> {
        val cleanTitle = list.title.trim().take(120)
        if (cleanTitle.isBlank()) return Result.failure(IllegalArgumentException("Shopping list title is required."))
        val id = list.id.ifBlank { newId("slist") }
        val now = Timestamp.now()
        val normalized = list.copy(
            id = id,
            title = cleanTitle,
            currency = CurrencyOption.fromCode(list.currency).code,
            estimatedTotal = list.estimatedTotal.coerceAtLeast(0.0),
            notes = list.notes.trim().take(500),
            createdAt = now,
            updatedAt = now,
        )

        val firestore = db
        if (firestore == null) {
            localShoppingLists.getOrPut(normalized.familyId) { mutableListOf() }.add(0, normalized)
            return Result.success(normalized)
        }

        val path = "families/${normalized.familyId}/shoppingLists/$id"
        return try {
            familyDoc(firestore, normalized.familyId)
                .collection("shoppingLists")
                .document(id)
                .set(
                    mapOf(
                        "familyId" to normalized.familyId,
                        "title" to normalized.title,
                        "sourceType" to normalized.sourceType,
                        "linkedPlanId" to normalized.linkedPlanId.take(128),
                        "status" to normalized.status,
                        "currency" to normalized.currency,
                        "budgetLimit" to normalized.budgetLimit,
                        "estimatedTotal" to normalized.estimatedTotal,
                        "notes" to normalized.notes,
                        "createdByUid" to normalized.createdByUid,
                        "updatedByUid" to normalized.updatedByUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(normalized)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateShoppingList(list: ShoppingList, actorUid: String): Result<ShoppingList> {
        val updated = list.copy(
            title = list.title.trim().ifBlank { "Groceries" }.take(120),
            currency = CurrencyOption.fromCode(list.currency).code,
            estimatedTotal = list.estimatedTotal.coerceAtLeast(0.0),
            notes = list.notes.trim().take(500),
            updatedByUid = actorUid,
            updatedAt = Timestamp.now(),
        )
        val firestore = db
        if (firestore == null) {
            val store = localShoppingLists.getOrPut(updated.familyId) { mutableListOf() }
            val idx = store.indexOfFirst { it.id == updated.id }
            if (idx >= 0) store[idx] = updated else store.add(0, updated)
            return Result.success(updated)
        }
        val path = "families/${updated.familyId}/shoppingLists/${updated.id}"
        return try {
            familyDoc(firestore, updated.familyId)
                .collection("shoppingLists")
                .document(updated.id)
                .update(
                    mapOf(
                        "title" to updated.title,
                        "sourceType" to updated.sourceType,
                        "linkedPlanId" to updated.linkedPlanId.take(128),
                        "status" to updated.status,
                        "currency" to updated.currency,
                        "budgetLimit" to updated.budgetLimit,
                        "estimatedTotal" to updated.estimatedTotal,
                        "notes" to updated.notes,
                        "updatedByUid" to actorUid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(updated)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteShoppingList(familyId: String, listId: String): Result<Unit> {
        val firestore = db
        if (firestore == null) {
            localShoppingLists[familyId]?.removeAll { it.id == listId }
            localShoppingItems.remove("$familyId|$listId")
            return Result.success(Unit)
        }
        val path = "families/$familyId/shoppingLists/$listId"
        return try {
            val listRef = familyDoc(firestore, familyId).collection("shoppingLists").document(listId)
            val items = listRef.collection("items").get().await()
            val batch = firestore.batch()
            items.documents.forEach { batch.delete(it.reference) }
            batch.delete(listRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun loadShoppingListItems(familyId: String, listId: String): List<ShoppingListItem> {
        val firestore = db ?: return localShoppingItems["$familyId|$listId"].orEmpty().toList()
        val path = "families/$familyId/shoppingLists/$listId/items"
        return try {
            val snap = familyDoc(firestore, familyId)
                .collection("shoppingLists")
                .document(listId)
                .collection("items")
                .get()
                .await()
            snap.documents.map { d ->
                val srcIds = (d.get("sourceRecipeIds") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                val srcTitles = (d.get("sourceRecipeTitles") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                ShoppingListItem(
                    id = d.id,
                    familyId = d.getString("familyId").orEmpty(),
                    listId = d.getString("listId").orEmpty(),
                    name = d.getString("name").orEmpty(),
                    normalizedName = d.getString("normalizedName").orEmpty(),
                    quantity = d.getDouble("quantity"),
                    unit = d.getString("unit").orEmpty(),
                    category = d.getString("category").orEmpty().ifBlank { "Pantry" },
                    optional = d.getBoolean("optional") ?: false,
                    incompatibleUnitWarning = d.getBoolean("incompatibleUnitWarning") ?: false,
                    pantryAvailableQty = d.getDouble("pantryAvailableQty"),
                    pantryAvailableUnit = d.getString("pantryAvailableUnit").orEmpty(),
                    deductedFromPantry = d.getBoolean("deductedFromPantry") ?: false,
                    sourceRecipeIds = srcIds,
                    sourceRecipeTitles = srcTitles,
                    estimatedCost = d.getDouble("estimatedCost"),
                    currency = d.getString("currency").orEmpty().ifBlank { CurrencyOption.INR.code },
                    assignedToUid = d.getString("assignedToUid").orEmpty(),
                    assignedToName = d.getString("assignedToName").orEmpty(),
                    purchased = d.getBoolean("purchased") ?: false,
                    purchasedByUid = d.getString("purchasedByUid").orEmpty(),
                    notes = d.getString("notes").orEmpty(),
                    createdByUid = d.getString("createdByUid").orEmpty(),
                    createdAt = d.getTimestamp("createdAt"),
                    updatedAt = d.getTimestamp("updatedAt"),
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.LIST, path)
            emptyList()
        }
    }

    suspend fun upsertShoppingListItem(item: ShoppingListItem, isNew: Boolean): Result<ShoppingListItem> {
        val cleanName = item.name.trim().take(120)
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Item name is required."))
        val id = item.id.ifBlank { newId("sitem") }
        val now = Timestamp.now()
        val normalized = item.copy(
            id = id,
            name = cleanName,
            normalizedName = SmartKitchenEngine.normalizeIngredientName(cleanName).ifBlank { cleanName.lowercase() }.take(120),
            unit = item.unit.trim().take(24),
            category = item.category.trim().ifBlank { SmartKitchenEngine.inferGroceryCategory(cleanName) }.take(48),
            currency = CurrencyOption.fromCode(item.currency).code,
            notes = item.notes.trim().take(300),
            createdAt = item.createdAt ?: now,
            updatedAt = now,
        )

        val firestore = db
        if (firestore == null) {
            val key = "${normalized.familyId}|${normalized.listId}"
            val store = localShoppingItems.getOrPut(key) { mutableListOf() }
            val idx = store.indexOfFirst { it.id == id }
            if (idx >= 0) store[idx] = normalized else store.add(normalized)
            return Result.success(normalized)
        }

        val path = "families/${normalized.familyId}/shoppingLists/${normalized.listId}/items/$id"
        return try {
            val docRef = familyDoc(firestore, normalized.familyId)
                .collection("shoppingLists")
                .document(normalized.listId)
                .collection("items")
                .document(id)
            val fields = mutableMapOf<String, Any?>(
                "name" to normalized.name,
                "normalizedName" to normalized.normalizedName,
                "quantity" to normalized.quantity,
                "unit" to normalized.unit,
                "category" to normalized.category,
                "optional" to normalized.optional,
                "incompatibleUnitWarning" to normalized.incompatibleUnitWarning,
                "pantryAvailableQty" to normalized.pantryAvailableQty,
                "pantryAvailableUnit" to normalized.pantryAvailableUnit.take(24),
                "deductedFromPantry" to normalized.deductedFromPantry,
                "sourceRecipeIds" to normalized.sourceRecipeIds.take(40),
                "sourceRecipeTitles" to normalized.sourceRecipeTitles.take(40),
                "estimatedCost" to normalized.estimatedCost,
                "currency" to normalized.currency,
                "assignedToUid" to normalized.assignedToUid.take(128),
                "assignedToName" to normalized.assignedToName.take(100),
                "purchased" to normalized.purchased,
                "purchasedByUid" to normalized.purchasedByUid.take(128),
                "notes" to normalized.notes,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (isNew) {
                fields["familyId"] = normalized.familyId
                fields["listId"] = normalized.listId
                fields["createdByUid"] = normalized.createdByUid
                fields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fields).await()
            } else {
                docRef.update(fields).await()
            }
            Result.success(normalized)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteShoppingListItem(familyId: String, listId: String, itemId: String): Result<Unit> {
        val firestore = db
        if (firestore == null) {
            localShoppingItems["$familyId|$listId"]?.removeAll { it.id == itemId }
            return Result.success(Unit)
        }
        val path = "families/$familyId/shoppingLists/$listId/items/$itemId"
        return try {
            familyDoc(firestore, familyId)
                .collection("shoppingLists")
                .document(listId)
                .collection("items")
                .document(itemId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun loadShoppingHistory(familyId: String): List<ShoppingHistoryEntry> {
        val firestore = db ?: return localShoppingHistory[familyId].orEmpty()
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        val path = "families/$familyId/shoppingHistory"
        return try {
            val snap = familyDoc(firestore, familyId)
                .collection("shoppingHistory")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .get()
                .await()
            snap.documents.map { d ->
                ShoppingHistoryEntry(
                    id = d.id,
                    familyId = d.getString("familyId").orEmpty(),
                    listId = d.getString("listId").orEmpty(),
                    listTitle = d.getString("listTitle").orEmpty(),
                    purchasedItemCount = (d.getLong("purchasedItemCount") ?: 0L).toInt(),
                    totalEstimatedCost = d.getDouble("totalEstimatedCost") ?: 0.0,
                    currency = d.getString("currency").orEmpty().ifBlank { CurrencyOption.INR.code },
                    actorUid = d.getString("actorUid").orEmpty(),
                    actorName = d.getString("actorName").orEmpty(),
                    summary = d.getString("summary").orEmpty(),
                    createdAt = d.getTimestamp("createdAt"),
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.LIST, path)
            emptyList()
        }
    }

    suspend fun recordShoppingHistory(entry: ShoppingHistoryEntry): Result<ShoppingHistoryEntry> {
        val id = entry.id.ifBlank { newId("shist") }
        val now = Timestamp.now()
        val normalized = entry.copy(
            id = id,
            listTitle = entry.listTitle.trim().ifBlank { "Shopping Trip" }.take(120),
            currency = CurrencyOption.fromCode(entry.currency).code,
            summary = entry.summary.trim().take(500),
            createdAt = now,
        )
        val firestore = db
        if (firestore == null) {
            localShoppingHistory.getOrPut(normalized.familyId) { mutableListOf() }.add(0, normalized)
            return Result.success(normalized)
        }
        val path = "families/${normalized.familyId}/shoppingHistory/$id"
        return try {
            familyDoc(firestore, normalized.familyId)
                .collection("shoppingHistory")
                .document(id)
                .set(
                    mapOf(
                        "familyId" to normalized.familyId,
                        "listId" to normalized.listId.take(128),
                        "listTitle" to normalized.listTitle,
                        "purchasedItemCount" to normalized.purchasedItemCount.coerceAtLeast(0),
                        "totalEstimatedCost" to normalized.totalEstimatedCost.coerceAtLeast(0.0),
                        "currency" to normalized.currency,
                        "actorUid" to normalized.actorUid,
                        "actorName" to normalized.actorName.take(100),
                        "summary" to normalized.summary,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(normalized)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // =========================================================================
    // 4. LEFTOVER MANAGEMENT
    // =========================================================================

    suspend fun loadLeftovers(familyId: String): List<LeftoverItem> {
        val firestore = db ?: return localLeftovers[familyId].orEmpty().toList()
        val path = "families/$familyId/leftoverItems"
        return try {
            val snap = familyDoc(firestore, familyId).collection("leftoverItems").get().await()
            snap.documents.map { d ->
                LeftoverItem(
                    id = d.id,
                    familyId = d.getString("familyId").orEmpty(),
                    dishName = d.getString("dishName").orEmpty(),
                    sourceRecipeId = d.getString("sourceRecipeId").orEmpty(),
                    quantityText = d.getString("quantityText").orEmpty(),
                    servingsRemaining = d.getDouble("servingsRemaining") ?: 2.0,
                    preparedDateEpochMs = d.getLong("preparedDateEpochMs") ?: System.currentTimeMillis(),
                    storageMethod = d.getString("storageMethod").orEmpty().ifBlank { "Refrigerator" },
                    useByDateEpochMs = d.getLong("useByDateEpochMs"),
                    notes = d.getString("notes").orEmpty(),
                    status = d.getString("status").orEmpty().ifBlank { LeftoverStatus.ACTIVE.wireValue },
                    createdByUid = d.getString("createdByUid").orEmpty(),
                    updatedByUid = d.getString("updatedByUid").orEmpty(),
                    createdAt = d.getTimestamp("createdAt"),
                    updatedAt = d.getTimestamp("updatedAt"),
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.LIST, path)
            emptyList()
        }
    }

    suspend fun upsertLeftover(item: LeftoverItem, actorUid: String, isNew: Boolean): Result<LeftoverItem> {
        val cleanName = item.dishName.trim().take(140)
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Leftover dish name is required."))
        val id = item.id.ifBlank { newId("left") }
        val now = Timestamp.now()
        val normalized = item.copy(
            id = id,
            dishName = cleanName,
            quantityText = item.quantityText.trim().take(80),
            servingsRemaining = item.servingsRemaining.coerceIn(0.0, 100.0),
            storageMethod = item.storageMethod.takeIf { it in listOf("Refrigerator", "Freezer", "Countertop", "Other") } ?: "Refrigerator",
            notes = item.notes.trim().take(500),
            updatedByUid = actorUid,
            createdAt = item.createdAt ?: now,
            updatedAt = now,
        )

        val firestore = db
        if (firestore == null) {
            val list = localLeftovers.getOrPut(normalized.familyId) { mutableListOf() }
            val idx = list.indexOfFirst { it.id == id }
            if (idx >= 0) list[idx] = normalized else list.add(0, normalized)
            return Result.success(normalized)
        }

        val path = "families/${normalized.familyId}/leftoverItems/$id"
        return try {
            val docRef = familyDoc(firestore, normalized.familyId).collection("leftoverItems").document(id)
            val fields = mutableMapOf<String, Any?>(
                "dishName" to normalized.dishName,
                "sourceRecipeId" to normalized.sourceRecipeId.take(128),
                "quantityText" to normalized.quantityText,
                "servingsRemaining" to normalized.servingsRemaining,
                "preparedDateEpochMs" to normalized.preparedDateEpochMs,
                "storageMethod" to normalized.storageMethod,
                "useByDateEpochMs" to normalized.useByDateEpochMs,
                "notes" to normalized.notes,
                "status" to normalized.status,
                "updatedByUid" to actorUid,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (isNew) {
                fields["familyId"] = normalized.familyId
                fields["createdByUid"] = normalized.createdByUid
                fields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fields).await()
            } else {
                docRef.update(fields).await()
            }
            Result.success(normalized)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLeftover(familyId: String, leftoverId: String): Result<Unit> {
        val firestore = db
        if (firestore == null) {
            localLeftovers[familyId]?.removeAll { it.id == leftoverId }
            return Result.success(Unit)
        }
        val path = "families/$familyId/leftoverItems/$leftoverId"
        return try {
            familyDoc(firestore, familyId).collection("leftoverItems").document(leftoverId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // =========================================================================
    // 5. NOTIFICATIONS, PREFERENCES & IDEMPOTENT AUTOMATION EVENTS
    // =========================================================================

    suspend fun loadNotificationPreference(familyId: String, userId: String): NotificationPreference {
        val defaultPref = NotificationPreference(familyId = familyId, userId = userId)
        val firestore = db ?: return localNotifPrefs["$familyId|$userId"] ?: defaultPref
        val path = "families/$familyId/notificationPreferences/$userId"
        return try {
            val d = familyDoc(firestore, familyId).collection("notificationPreferences").document(userId).get().await()
            if (!d.exists()) return defaultPref
            NotificationPreference(
                familyId = d.getString("familyId").orEmpty().ifBlank { familyId },
                userId = d.getString("userId").orEmpty().ifBlank { userId },
                expiryLeadDays = (d.getLong("expiryLeadDays") ?: 3L).toInt().coerceIn(1, 30),
                notifyExpiringSoon = d.getBoolean("notifyExpiringSoon") ?: true,
                notifyExpired = d.getBoolean("notifyExpired") ?: true,
                notifyLowStock = d.getBoolean("notifyLowStock") ?: true,
                notifyShoppingUpdates = d.getBoolean("notifyShoppingUpdates") ?: true,
                notifyMealPlanReminders = d.getBoolean("notifyMealPlanReminders") ?: true,
                quietHoursStart = d.getString("quietHoursStart").orEmpty().ifBlank { "22:00" },
                quietHoursEnd = d.getString("quietHoursEnd").orEmpty().ifBlank { "07:00" },
                updatedAt = d.getTimestamp("updatedAt"),
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.GET, path)
            defaultPref
        }
    }

    suspend fun saveNotificationPreference(pref: NotificationPreference): Result<NotificationPreference> {
        val normalized = pref.copy(
            expiryLeadDays = pref.expiryLeadDays.coerceIn(1, 30),
            quietHoursStart = pref.quietHoursStart.take(8),
            quietHoursEnd = pref.quietHoursEnd.take(8),
            updatedAt = Timestamp.now(),
        )
        val firestore = db
        if (firestore == null) {
            localNotifPrefs["${normalized.familyId}|${normalized.userId}"] = normalized
            return Result.success(normalized)
        }
        val path = "families/${normalized.familyId}/notificationPreferences/${normalized.userId}"
        return try {
            familyDoc(firestore, normalized.familyId)
                .collection("notificationPreferences")
                .document(normalized.userId)
                .set(
                    mapOf(
                        "familyId" to normalized.familyId,
                        "userId" to normalized.userId,
                        "expiryLeadDays" to normalized.expiryLeadDays,
                        "notifyExpiringSoon" to normalized.notifyExpiringSoon,
                        "notifyExpired" to normalized.notifyExpired,
                        "notifyLowStock" to normalized.notifyLowStock,
                        "notifyShoppingUpdates" to normalized.notifyShoppingUpdates,
                        "notifyMealPlanReminders" to normalized.notifyMealPlanReminders,
                        "quietHoursStart" to normalized.quietHoursStart,
                        "quietHoursEnd" to normalized.quietHoursEnd,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(normalized)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun loadNotifications(familyId: String): List<KitchenNotification> {
        val firestore = db ?: return localNotifications[familyId].orEmpty()
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        val path = "families/$familyId/notifications"
        return try {
            val snap = familyDoc(firestore, familyId)
                .collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
                .get()
                .await()
            snap.documents.map { d ->
                KitchenNotification(
                    id = d.id,
                    familyId = d.getString("familyId").orEmpty(),
                    userId = d.getString("userId").orEmpty(),
                    category = d.getString("category").orEmpty(),
                    title = d.getString("title").orEmpty(),
                    body = d.getString("body").orEmpty(),
                    relatedEntityId = d.getString("relatedEntityId").orEmpty(),
                    idempotencyKey = d.getString("idempotencyKey").orEmpty(),
                    read = d.getBoolean("read") ?: false,
                    createdAt = d.getTimestamp("createdAt"),
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.LIST, path)
            emptyList()
        }
    }

    /**
     * Records a notification idempotently using a deterministic document ID derived from
     * `idempotencyKey`. Returns `true` if newly created, `false` if skipped as duplicate.
     */
    suspend fun recordNotificationIdempotent(notification: KitchenNotification): Boolean {
        val docId = "n_${notification.idempotencyKey.take(60)}"
        val now = Timestamp.now()
        val normalized = notification.copy(id = docId, createdAt = now)

        val firestore = db
        if (firestore == null) {
            val list = localNotifications.getOrPut(normalized.familyId) { mutableListOf() }
            if (list.any { it.idempotencyKey == normalized.idempotencyKey }) return false
            list.add(0, normalized)
            return true
        }

        val docRef = familyDoc(firestore, normalized.familyId).collection("notifications").document(docId)
        return try {
            val existing = docRef.get().await()
            if (existing.exists()) return false
            docRef.set(
                mapOf(
                    "familyId" to normalized.familyId,
                    "userId" to normalized.userId.take(128),
                    "category" to normalized.category,
                    "title" to normalized.title.take(140),
                    "body" to normalized.body.take(500),
                    "relatedEntityId" to normalized.relatedEntityId.take(128),
                    "idempotencyKey" to normalized.idempotencyKey.take(160),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            true
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w(TAG, "Non-fatal notification write error: ${e.message}")
            false
        }
    }

    suspend fun markNotificationRead(familyId: String, notifId: String): Result<Unit> {
        val firestore = db
        if (firestore == null) {
            val list = localNotifications[familyId]
            val idx = list?.indexOfFirst { it.id == notifId } ?: -1
            if (idx >= 0 && list != null) list[idx] = list[idx].copy(read = true)
            return Result.success(Unit)
        }
        return try {
            familyDoc(firestore, familyId)
                .collection("notifications")
                .document(notifId)
                .update("read", true)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, "families/$familyId/notifications/$notifId")
            Result.failure(e)
        }
    }

    suspend fun loadAutomationEvents(familyId: String): List<AutomationEvent> {
        val firestore = db ?: return localAutomationEvents[familyId].orEmpty()
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        val path = "families/$familyId/automationEvents"
        return try {
            val snap = familyDoc(firestore, familyId)
                .collection("automationEvents")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .get()
                .await()
            snap.documents.map { d ->
                AutomationEvent(
                    id = d.id,
                    familyId = d.getString("familyId").orEmpty(),
                    eventType = d.getString("eventType").orEmpty(),
                    idempotencyKey = d.getString("idempotencyKey").orEmpty(),
                    actorUid = d.getString("actorUid").orEmpty(),
                    summary = d.getString("summary").orEmpty(),
                    payloadJson = d.getString("payloadJson").orEmpty(),
                    deliveryStatus = d.getString("deliveryStatus").orEmpty().ifBlank { "recorded" },
                    createdAt = d.getTimestamp("createdAt"),
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.LIST, path)
            emptyList()
        }
    }

    /**
     * Emits an immutable idempotent domain automation event. If an event with the same
     * deterministic `idempotencyKey` already exists for this family, skips duplicate creation.
     */
    suspend fun emitAutomationEvent(
        familyId: String,
        eventType: AutomationEventType,
        idempotencyKey: String,
        actorUid: String,
        summary: String,
        payloadJson: String = "{}",
    ): Pair<Boolean, AutomationEvent> {
        val docId = "e_${idempotencyKey.take(60)}"
        val now = Timestamp.now()
        val event = AutomationEvent(
            id = docId,
            familyId = familyId,
            eventType = eventType.wireValue,
            idempotencyKey = idempotencyKey.take(160),
            actorUid = actorUid,
            summary = summary.trim().take(500),
            payloadJson = payloadJson.take(8000),
            deliveryStatus = "recorded",
            createdAt = now,
        )

        val firestore = db
        if (firestore == null) {
            val list = localAutomationEvents.getOrPut(familyId) { mutableListOf() }
            if (list.any { it.idempotencyKey == event.idempotencyKey }) {
                return false to event.copy(deliveryStatus = "skipped_duplicate")
            }
            list.add(0, event)
            return true to event
        }

        val docRef = familyDoc(firestore, familyId).collection("automationEvents").document(docId)
        return try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                false to event.copy(deliveryStatus = "skipped_duplicate")
            } else {
                docRef.set(
                    mapOf(
                        "familyId" to event.familyId,
                        "eventType" to event.eventType,
                        "idempotencyKey" to event.idempotencyKey,
                        "actorUid" to event.actorUid,
                        "summary" to event.summary,
                        "payloadJson" to event.payloadJson,
                        "deliveryStatus" to "recorded",
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                true to event
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w(TAG, "Non-fatal automation event emission error: ${e.message}")
            false to event.copy(deliveryStatus = "failed")
        }
    }
}
