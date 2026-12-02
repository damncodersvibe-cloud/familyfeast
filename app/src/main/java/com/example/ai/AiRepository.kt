package com.example.ai

import android.content.Context
import android.util.Log
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

private const val TAG = "AiRepository"

/**
 * Dual-mode AI persistence repository.
 * - Authenticated Cloud Mode (`db != null`): persists conversations, messages, AI recipe drafts,
 *   usage logs, action audit logs, and pantry items into the provisioned named Firestore database,
 *   strictly conforming to every zero-trust field and permission rule in `firestore.rules`.
 * - Guest Local Mode (`db == null`): stores all AI state locally in memory with ZERO Firestore calls.
 */
class AiRepository(
    private val db: FirebaseFirestore?,
) {
    constructor(context: Context, isGuestMode: Boolean) : this(
        db = if (isGuestMode) {
            null
        } else {
            // CRITICAL: Always initialize with the provisioned named database ID.
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        }
    )

    // In-memory store for Guest Mode & unit tests
    private val localConversations = mutableMapOf<String, MutableList<AiConversationRecord>>()
    private val localMessages = mutableMapOf<String, MutableList<AiMessageRecord>>()
    private val localDrafts = mutableMapOf<String, MutableMap<String, AiRecipeDraft>>()
    private val localUsageLogs = mutableMapOf<String, MutableList<AiUsageLogRecord>>()
    private val localActionLogs = mutableMapOf<String, MutableList<AiActionLogRecord>>()
    private val localPantry = mutableMapOf<String, MutableList<PantryItem>>()

    val isGuestLocalOnly: Boolean get() = db == null

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(18)}"

    // -------------------------------------------------------------------------
    // Conversations
    // -------------------------------------------------------------------------
    suspend fun loadConversations(familyId: String, userId: String): List<AiConversationRecord> {
        val firestore = db ?: return localConversations["$familyId|$userId"].orEmpty()
            .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }

        val path = "families/$familyId/aiConversations"
        return try {
            val snap = firestore.collection("families")
                .document(familyId)
                .collection("aiConversations")
                .whereEqualTo("userId", userId)
                .get()
                .await()

            snap.documents.map { doc ->
                AiConversationRecord(
                    id = doc.id,
                    familyId = doc.getString("familyId").orEmpty(),
                    userId = doc.getString("userId").orEmpty(),
                    title = doc.getString("title").orEmpty().ifBlank { "Kitchen Chat" },
                    contextSummary = doc.getString("contextSummary").orEmpty(),
                    activeDraftId = doc.getString("activeDraftId").orEmpty(),
                    messageCount = (doc.getLong("messageCount") ?: 0L).toInt(),
                    provider = doc.getString("provider").orEmpty().ifBlank { "firebase_ai_logic" },
                    modelName = doc.getString("modelName").orEmpty().ifBlank { "gemini-3.8-flash" },
                    createdAt = doc.getTimestamp("createdAt"),
                    updatedAt = doc.getTimestamp("updatedAt"),
                )
            }.sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.LIST, path)
            emptyList()
        }
    }

    suspend fun createConversation(
        familyId: String,
        userId: String,
        title: String,
        provider: String,
        modelName: String,
    ): AiConversationRecord {
        val convId = newId("conv")
        val now = Timestamp.now()
        val record = AiConversationRecord(
            id = convId,
            familyId = familyId,
            userId = userId,
            title = title.trim().ifBlank { "New Kitchen Chat" }.take(120),
            contextSummary = "",
            activeDraftId = "",
            messageCount = 0,
            provider = provider.take(40),
            modelName = modelName.take(64),
            createdAt = now,
            updatedAt = now,
        )

        val firestore = db
        if (firestore == null) {
            val key = "$familyId|$userId"
            localConversations.getOrPut(key) { mutableListOf() }.add(0, record)
            return record
        }

        val path = "families/$familyId/aiConversations/$convId"
        try {
            firestore.collection("families")
                .document(familyId)
                .collection("aiConversations")
                .document(convId)
                .set(
                    mapOf(
                        "familyId" to familyId,
                        "userId" to userId,
                        "title" to record.title,
                        "contextSummary" to "",
                        "activeDraftId" to "",
                        "messageCount" to 0,
                        "provider" to record.provider,
                        "modelName" to record.modelName,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, path)
        }
        return record
    }

    suspend fun updateConversation(record: AiConversationRecord) {
        val firestore = db
        if (firestore == null) {
            val key = "${record.familyId}|${record.userId}"
            val list = localConversations.getOrPut(key) { mutableListOf() }
            val idx = list.indexOfFirst { it.id == record.id }
            val updated = record.copy(updatedAt = Timestamp.now())
            if (idx >= 0) list[idx] = updated else list.add(0, updated)
            return
        }

        val path = "families/${record.familyId}/aiConversations/${record.id}"
        try {
            firestore.collection("families")
                .document(record.familyId)
                .collection("aiConversations")
                .document(record.id)
                .update(
                    mapOf(
                        "title" to record.title.trim().ifBlank { "Kitchen Chat" }.take(120),
                        "contextSummary" to record.contextSummary.take(2000),
                        "activeDraftId" to record.activeDraftId.take(128),
                        "messageCount" to record.messageCount.coerceIn(0, 5000),
                        "provider" to record.provider.take(40),
                        "modelName" to record.modelName.take(64),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    suspend fun deleteConversation(familyId: String, userId: String, conversationId: String) {
        val firestore = db
        if (firestore == null) {
            localConversations["$familyId|$userId"]?.removeAll { it.id == conversationId }
            localMessages.remove(conversationId)
            return
        }

        val convRef = firestore.collection("families")
            .document(familyId)
            .collection("aiConversations")
            .document(conversationId)
        val path = "families/$familyId/aiConversations/$conversationId"
        try {
            val msgs = convRef.collection("messages")
                .whereEqualTo("userId", userId)
                .get()
                .await()
            val batch = firestore.batch()
            msgs.documents.forEach { batch.delete(it.reference) }
            batch.delete(convRef)
            batch.commit().await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, path)
        }
    }

    // -------------------------------------------------------------------------
    // Messages
    // -------------------------------------------------------------------------
    suspend fun loadMessages(familyId: String, userId: String, conversationId: String): List<AiMessageRecord> {
        val firestore = db ?: return localMessages[conversationId].orEmpty().toList()
        val path = "families/$familyId/aiConversations/$conversationId/messages"
        return try {
            val snap = firestore.collection("families")
                .document(familyId)
                .collection("aiConversations")
                .document(conversationId)
                .collection("messages")
                .whereEqualTo("userId", userId)
                .get()
                .await()

            snap.documents.map { doc ->
                @Suppress("UNCHECKED_CAST")
                val tools = (doc.get("toolNames") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                val notes = (doc.get("uncertainNotes") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                AiMessageRecord(
                    id = doc.id,
                    familyId = doc.getString("familyId").orEmpty(),
                    conversationId = doc.getString("conversationId").orEmpty(),
                    userId = doc.getString("userId").orEmpty(),
                    role = doc.getString("role").orEmpty().ifBlank { "assistant" },
                    content = doc.getString("content").orEmpty(),
                    inputModality = doc.getString("inputModality").orEmpty().ifBlank { "text" },
                    toolNames = tools,
                    uncertainNotes = notes,
                    promptTokens = (doc.getLong("promptTokens") ?: 0L).toInt(),
                    completionTokens = (doc.getLong("completionTokens") ?: 0L).toInt(),
                    createdAt = doc.getTimestamp("createdAt"),
                )
            }.sortedBy { it.createdAt?.seconds ?: 0L }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.LIST, path)
            emptyList()
        }
    }

    suspend fun saveMessage(message: AiMessageRecord) {
        val firestore = db
        if (firestore == null) {
            localMessages.getOrPut(message.conversationId) { mutableListOf() }.add(
                message.copy(createdAt = message.createdAt ?: Timestamp.now())
            )
            return
        }

        val path = "families/${message.familyId}/aiConversations/${message.conversationId}/messages/${message.id}"
        try {
            firestore.collection("families")
                .document(message.familyId)
                .collection("aiConversations")
                .document(message.conversationId)
                .collection("messages")
                .document(message.id)
                .set(
                    mapOf(
                        "familyId" to message.familyId,
                        "conversationId" to message.conversationId,
                        "userId" to message.userId,
                        "role" to message.role,
                        "content" to message.content.take(12000),
                        "inputModality" to message.inputModality,
                        "toolNames" to message.toolNames.take(20),
                        "uncertainNotes" to message.uncertainNotes.take(20),
                        "promptTokens" to message.promptTokens.coerceIn(0, 200000),
                        "completionTokens" to message.completionTokens.coerceIn(0, 200000),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    // -------------------------------------------------------------------------
    // AI Recipe Drafts (Editor+ in Cloud Mode)
    // -------------------------------------------------------------------------
    suspend fun loadDraft(familyId: String, userId: String, draftId: String): AiRecipeDraft? {
        if (draftId.isBlank()) return null
        val firestore = db ?: return localDrafts["$familyId|$userId"]?.get(draftId)
        val path = "families/$familyId/aiDraftRecipes/$draftId"
        return try {
            val doc = firestore.collection("families")
                .document(familyId)
                .collection("aiDraftRecipes")
                .document(draftId)
                .get()
                .await()
            if (!doc.exists()) return null
            if (doc.getString("userId") != userId) return null

            val manual = (doc.get("manuallyEditedFields") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            val uncertain = (doc.get("uncertainFields") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            val missing = (doc.get("missingFields") as? List<*>)?.mapNotNull { it as? String }.orEmpty()

            AiRecipeDraft.fromStoredJson(
                id = doc.id,
                familyId = doc.getString("familyId").orEmpty(),
                userId = doc.getString("userId").orEmpty(),
                conversationId = doc.getString("conversationId").orEmpty(),
                linkedRecipeId = doc.getString("linkedRecipeId").orEmpty(),
                status = doc.getString("status").orEmpty(),
                draftJson = doc.getString("draftJson").orEmpty(),
                manuallyEditedFields = manual,
                uncertainFields = uncertain,
                missingFields = missing,
                extractedRawText = doc.getString("extractedRawText").orEmpty(),
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.GET, path)
            null
        }
    }

    suspend fun upsertDraft(draft: AiRecipeDraft, canWriteDrafts: Boolean) {
        if (!canWriteDrafts) return
        val firestore = db
        if (firestore == null) {
            val key = "${draft.familyId}|${draft.userId}"
            localDrafts.getOrPut(key) { mutableMapOf() }[draft.id] = draft
            return
        }

        val docRef = firestore.collection("families")
            .document(draft.familyId)
            .collection("aiDraftRecipes")
            .document(draft.id)
        val path = "families/${draft.familyId}/aiDraftRecipes/${draft.id}"
        try {
            val existing = docRef.get().await()
            val jsonPayload = draft.toJsonString().take(120000)
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "conversationId" to draft.conversationId.take(128),
                        "linkedRecipeId" to draft.linkedRecipeId.take(128),
                        "status" to draft.status.wireValue,
                        "title" to draft.title.take(140),
                        "draftJson" to jsonPayload,
                        "manuallyEditedFields" to draft.manuallyEditedFields.toList().take(40),
                        "uncertainFields" to draft.uncertainFields.take(40),
                        "missingFields" to draft.missingFields.take(40),
                        "extractedRawText" to draft.extractedRawText.take(8000),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "familyId" to draft.familyId,
                        "userId" to draft.userId,
                        "conversationId" to draft.conversationId.take(128),
                        "linkedRecipeId" to draft.linkedRecipeId.take(128),
                        "status" to draft.status.wireValue,
                        "title" to draft.title.take(140),
                        "draftJson" to jsonPayload,
                        "manuallyEditedFields" to draft.manuallyEditedFields.toList().take(40),
                        "uncertainFields" to draft.uncertainFields.take(40),
                        "missingFields" to draft.missingFields.take(40),
                        "extractedRawText" to draft.extractedRawText.take(8000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    // -------------------------------------------------------------------------
    // Append-Only AI Usage & Action Audit Logs
    // -------------------------------------------------------------------------
    suspend fun logUsage(record: AiUsageLogRecord) {
        val firestore = db
        if (firestore == null) {
            localUsageLogs.getOrPut(record.familyId) { mutableListOf() }.add(
                record.copy(createdAt = record.createdAt ?: Timestamp.now())
            )
            return
        }

        val path = "families/${record.familyId}/aiUsageLogs/${record.id}"
        try {
            firestore.collection("families")
                .document(record.familyId)
                .collection("aiUsageLogs")
                .document(record.id)
                .set(
                    mapOf(
                        "familyId" to record.familyId,
                        "userId" to record.userId,
                        "conversationId" to record.conversationId.take(128),
                        "provider" to record.provider.take(40),
                        "modelName" to record.modelName.take(64),
                        "requestType" to record.requestType,
                        "promptTokens" to record.promptTokens.coerceIn(0, 500000),
                        "completionTokens" to record.completionTokens.coerceIn(0, 500000),
                        "totalTokens" to record.totalTokens.coerceIn(0, 1000000),
                        "estimatedCostUsd" to record.estimatedCostUsd.coerceIn(0.0, 100.0),
                        "latencyMs" to record.latencyMs.coerceIn(0L, 300000L),
                        "success" to record.success,
                        "errorCode" to record.errorCode.take(80),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w(TAG, "Non-fatal failure logging AI usage at $path: ${e.message}")
        }
    }

    suspend fun logAction(record: AiActionLogRecord) {
        val firestore = db
        if (firestore == null) {
            localActionLogs.getOrPut(record.familyId) { mutableListOf() }.add(
                record.copy(createdAt = record.createdAt ?: Timestamp.now())
            )
            return
        }

        val path = "families/${record.familyId}/aiActionLogs/${record.id}"
        try {
            firestore.collection("families")
                .document(record.familyId)
                .collection("aiActionLogs")
                .document(record.id)
                .set(
                    mapOf(
                        "familyId" to record.familyId,
                        "userId" to record.userId,
                        "conversationId" to record.conversationId.take(128),
                        "recipeId" to record.recipeId.take(128),
                        "toolName" to record.toolName.take(80),
                        "actionStatus" to record.actionStatus,
                        "actorRole" to record.actorRole,
                        "summary" to record.summary.take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w(TAG, "Non-fatal failure logging AI action at $path: ${e.message}")
        }
    }

    // -------------------------------------------------------------------------
    // Pantry Inventory (Scoped to Active Family)
    // -------------------------------------------------------------------------
    suspend fun loadPantryItems(familyId: String): List<PantryItem> {
        val firestore = db ?: return localPantry[familyId].orEmpty().toList()
        val path = "families/$familyId/pantryItems"
        return try {
            val snap = firestore.collection("families")
                .document(familyId)
                .collection("pantryItems")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .get()
                .await()

            snap.documents.map { doc ->
                PantryItem(
                    id = doc.id,
                    familyId = doc.getString("familyId").orEmpty(),
                    name = doc.getString("name").orEmpty(),
                    quantity = doc.getDouble("quantity"),
                    unit = doc.getString("unit").orEmpty(),
                    category = doc.getString("category").orEmpty().ifBlank { "Pantry" },
                    updatedByUid = doc.getString("updatedByUid").orEmpty(),
                    createdAt = doc.getTimestamp("createdAt"),
                    updatedAt = doc.getTimestamp("updatedAt"),
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.LIST, path)
            emptyList()
        }
    }

    suspend fun addPantryItem(
        familyId: String,
        userId: String,
        name: String,
        quantity: Double?,
        unit: String,
        category: String = "Pantry",
    ): Result<PantryItem> {
        val cleanName = name.trim().take(120)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter an ingredient name."))
        }
        val itemId = newId("pan")
        val now = Timestamp.now()
        val item = PantryItem(
            id = itemId,
            familyId = familyId,
            name = cleanName,
            quantity = quantity?.takeIf { it >= 0.0 && it <= 100000.0 },
            unit = unit.trim().take(24),
            category = category.trim().ifBlank { "Pantry" }.take(48),
            updatedByUid = userId,
            createdAt = now,
            updatedAt = now,
        )

        val firestore = db
        if (firestore == null) {
            localPantry.getOrPut(familyId) { mutableListOf() }.add(0, item)
            return Result.success(item)
        }

        val path = "families/$familyId/pantryItems/$itemId"
        return try {
            firestore.collection("families")
                .document(familyId)
                .collection("pantryItems")
                .document(itemId)
                .set(
                    mapOf(
                        "familyId" to familyId,
                        "name" to item.name,
                        "quantity" to item.quantity,
                        "unit" to item.unit,
                        "category" to item.category,
                        "updatedByUid" to userId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(item)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removePantryItem(familyId: String, itemId: String): Result<Unit> {
        val firestore = db
        if (firestore == null) {
            localPantry[familyId]?.removeAll { it.id == itemId }
            return Result.success(Unit)
        }
        val path = "families/$familyId/pantryItems/$itemId"
        return try {
            firestore.collection("families")
                .document(familyId)
                .collection("pantryItems")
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

    fun getLocalActionLogs(familyId: String): List<AiActionLogRecord> =
        localActionLogs[familyId].orEmpty().toList()

    fun getLocalUsageLogs(familyId: String): List<AiUsageLogRecord> =
        localUsageLogs[familyId].orEmpty().toList()
}
