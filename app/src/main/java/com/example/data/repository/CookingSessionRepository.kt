package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.core.CookModeEngine
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.local.ActiveWorkspaceStore
import com.example.data.model.CookModeStage
import com.example.data.model.CookingSession
import com.example.data.model.CookingSessionNote
import com.example.data.model.CookingTimer
import com.example.data.model.LocalCookingSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import java.util.UUID

private const val TAG = "CookingSessionRepo"

/**
 * Dual-mode Phase 6 Cooking Session Repository:
 * - Always persists local recovery snapshots (via DataStore when available, plus in-memory mirror)
 *   so an interrupted cooking session survives navigation, app restart, or temporary offline mode.
 * - Cloud Mode (`db != null`): syncs sessions, timestamp-accurate timers, and append-only notes to
 *   `/families/{familyId}/cookingSessions/{sessionId}` with strict monotonic `revision` protection
 *   against stale multi-device overwrites.
 * - Guest Local Mode (`db == null`): runs 100% locally without any Firestore calls.
 * - NEVER duplicates or modifies original recipe documents.
 */
class CookingSessionRepository(
    private val db: FirebaseFirestore?,
    private val localStore: ActiveWorkspaceStore? = null,
) {
    constructor(context: Context, isGuestMode: Boolean, localStore: ActiveWorkspaceStore) : this(
        db = if (isGuestMode) {
            null
        } else {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        },
        localStore = localStore,
    )

    // In-memory workspace-scoped stores for instant UI responsiveness, guest mode, & JVM tests
    private val memorySnapshots = mutableMapOf<String, LocalCookingSnapshot>()
    private val memorySessionsByFamily = mutableMapOf<String, MutableList<CookingSession>>()
    private val memoryTimersBySession = mutableMapOf<String, MutableList<CookingTimer>>()
    private val memoryNotesBySession = mutableMapOf<String, MutableList<CookingSessionNote>>()

    private fun scopeKey(uid: String, familyId: String) = "${uid}|${familyId}"

    private fun sessionsCollection(familyId: String) =
        db!!.collection("families").document(familyId).collection("cookingSessions")

    // =========================================================================
    // 1. LOCAL SNAPSHOT PERSISTENCE & RECOVERY
    // =========================================================================

    suspend fun saveLocalSnapshot(
        uid: String,
        familyId: String,
        session: CookingSession,
        timers: List<CookingTimer>,
        stage: CookModeStage,
    ) {
        val snapshot = LocalCookingSnapshot(
            session = session,
            timers = timers,
            stage = stage,
            savedAtEpochMs = System.currentTimeMillis(),
        )
        memorySnapshots[scopeKey(uid, familyId)] = snapshot
        runCatching {
            localStore?.saveCookingSnapshotJson(uid, familyId, snapshot.toJsonString())
        }.onFailure { e ->
            if (e is CancellationException) throw e
            Log.w(TAG, "Local snapshot write failed: ${e.message}")
        }
    }

    suspend fun loadLocalSnapshot(uid: String, familyId: String): LocalCookingSnapshot? {
        memorySnapshots[scopeKey(uid, familyId)]?.let { return it }
        val json = runCatching {
            localStore?.loadCookingSnapshotJson(uid, familyId)
        }.getOrNull() ?: return null
        return LocalCookingSnapshot.fromJsonString(json)?.also {
            memorySnapshots[scopeKey(uid, familyId)] = it
        }
    }

    suspend fun clearLocalSnapshot(uid: String, familyId: String) {
        memorySnapshots.remove(scopeKey(uid, familyId))
        runCatching {
            localStore?.clearCookingSnapshot(uid, familyId)
        }
    }

    // =========================================================================
    // 2. CLOUD + LOCAL SESSION CREATE / UPDATE / RECOVERY
    // =========================================================================

    suspend fun createSession(session: CookingSession): Result<CookingSession> {
        val withId = if (session.id.isBlank()) {
            session.copy(id = "csess_${UUID.randomUUID().toString().replace("-", "").take(16)}")
        } else {
            session
        }
        upsertMemorySession(withId)

        if (db == null) {
            persistLocalHistoryCache(withId.userId, withId.familyId)
            return Result.success(withId)
        }

        return try {
            val payload = hashMapOf<String, Any?>(
                "familyId" to withId.familyId,
                "recipeId" to withId.recipeId,
                "recipeTitle" to withId.recipeTitle.take(160),
                "recipeVersion" to withId.recipeVersion.coerceAtLeast(1),
                "userId" to withId.userId,
                "chefName" to withId.chefName.take(120),
                "status" to withId.status,
                "currentStepIndex" to withId.currentStepIndex.coerceAtLeast(0),
                "completedStepIndices" to withId.completedStepIndices,
                "skippedStepIndices" to withId.skippedStepIndices,
                "totalSteps" to withId.totalSteps.coerceAtLeast(0),
                "baseServings" to withId.baseServings,
                "adjustedServings" to withId.adjustedServings,
                "startedAtEpochMs" to withId.startedAtEpochMs,
                "pausedAtEpochMs" to withId.pausedAtEpochMs,
                "accumulatedPauseMs" to withId.accumulatedPauseMs.coerceAtLeast(0L),
                "completedAtEpochMs" to withId.completedAtEpochMs,
                "preparedIngredientIds" to withId.preparedIngredientIds,
                "unavailableIngredientIds" to withId.unavailableIngredientIds,
                "ingredientOverridesJson" to withId.ingredientOverridesJson.take(24000),
                "notesSummary" to withId.notesSummary.take(2000),
                "revision" to withId.revision.coerceAtLeast(1),
                "deviceId" to withId.deviceId.take(128),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            sessionsCollection(withId.familyId).document(withId.id).set(payload).await()
            persistLocalHistoryCache(withId.userId, withId.familyId)
            Result.success(withId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "families/${withId.familyId}/cookingSessions/${withId.id}")
            // Local snapshot stays intact so cooking is uninterrupted even when offline
            persistLocalHistoryCache(withId.userId, withId.familyId)
            Result.failure(e)
        }
    }

    suspend fun updateSession(session: CookingSession): Result<CookingSession> {
        val currentCached = memorySessionsByFamily[session.familyId]?.firstOrNull { it.id == session.id }
        if (currentCached != null && session.revision < currentCached.revision) {
            return Result.failure(
                IllegalStateException("Blocked stale cooking progress write (revision ${session.revision} < ${currentCached.revision}).")
            )
        }

        upsertMemorySession(session)

        if (db == null) {
            persistLocalHistoryCache(session.userId, session.familyId)
            return Result.success(session)
        }

        return try {
            val updates = hashMapOf<String, Any?>(
                "recipeTitle" to session.recipeTitle.take(160),
                "recipeVersion" to session.recipeVersion.coerceAtLeast(1),
                "chefName" to session.chefName.take(120),
                "status" to session.status,
                "currentStepIndex" to session.currentStepIndex.coerceAtLeast(0),
                "completedStepIndices" to session.completedStepIndices,
                "skippedStepIndices" to session.skippedStepIndices,
                "totalSteps" to session.totalSteps.coerceAtLeast(0),
                "baseServings" to session.baseServings,
                "adjustedServings" to session.adjustedServings,
                "startedAtEpochMs" to session.startedAtEpochMs,
                "pausedAtEpochMs" to session.pausedAtEpochMs,
                "accumulatedPauseMs" to session.accumulatedPauseMs.coerceAtLeast(0L),
                "completedAtEpochMs" to session.completedAtEpochMs,
                "preparedIngredientIds" to session.preparedIngredientIds,
                "unavailableIngredientIds" to session.unavailableIngredientIds,
                "ingredientOverridesJson" to session.ingredientOverridesJson.take(24000),
                "notesSummary" to session.notesSummary.take(2000),
                "revision" to session.revision.coerceAtLeast(1),
                "deviceId" to session.deviceId.take(128),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            sessionsCollection(session.familyId).document(session.id).update(updates).await()
            persistLocalHistoryCache(session.userId, session.familyId)
            Result.success(session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "families/${session.familyId}/cookingSessions/${session.id}")
            persistLocalHistoryCache(session.userId, session.familyId)
            Result.failure(e)
        }
    }

    /**
     * Loads the latest active/interrupted cooking session for this user in this family,
     * comparing local DataStore snapshot against Firestore using monotonic `revision`
     * so stale devices never overwrite newer progress.
     */
    suspend fun loadResumableSession(uid: String, familyId: String): LocalCookingSnapshot? {
        if (uid.isBlank() || familyId.isBlank()) return null
        val local = loadLocalSnapshot(uid, familyId)?.takeIf { it.session.parsedStatus().isActive() }

        if (db == null) return local

        val remoteBest = runCatching {
            val snap = sessionsCollection(familyId)
                .whereEqualTo("userId", uid)
                .orderBy("startedAtEpochMs", Query.Direction.DESCENDING)
                .limit(10)
                .get()
                .await()
            snap.documents
                .mapNotNull { it.toObject(CookingSession::class.java) }
                .firstOrNull { it.parsedStatus().isActive() }
        }.getOrNull()

        if (remoteBest == null) return local
        if (local == null || CookModeEngine.shouldAcceptRemoteSession(local.session, remoteBest)) {
            val remoteTimers = loadTimersForSession(familyId, remoteBest.id)
            val merged = LocalCookingSnapshot(
                session = remoteBest,
                timers = remoteTimers.ifEmpty { local?.timers.orEmpty() },
                stage = if (remoteBest.status == "preparing") CookModeStage.INGREDIENT_PREP else CookModeStage.ACTIVE_COOKING,
            )
            memorySnapshots[scopeKey(uid, familyId)] = merged
            return merged
        }
        return local
    }

    suspend fun loadCookingHistory(familyId: String, uid: String): List<CookingSession> {
        if (familyId.isBlank()) return emptyList()
        if (db == null) {
            hydrateLocalHistoryIfNeeded(uid, familyId)
            return memorySessionsByFamily[familyId].orEmpty()
                .sortedByDescending { it.startedAtEpochMs }
        }

        return try {
            val snap = sessionsCollection(familyId)
                .orderBy("startedAtEpochMs", Query.Direction.DESCENDING)
                .limit(50)
                .get()
                .await()
            val remote = snap.documents.mapNotNull { it.toObject(CookingSession::class.java) }
            val merged = mergeHistory(memorySessionsByFamily[familyId].orEmpty(), remote)
            memorySessionsByFamily[familyId] = merged.toMutableList()
            persistLocalHistoryCache(uid, familyId)
            merged
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "families/$familyId/cookingSessions")
            hydrateLocalHistoryIfNeeded(uid, familyId)
            memorySessionsByFamily[familyId].orEmpty().sortedByDescending { it.startedAtEpochMs }
        }
    }

    // =========================================================================
    // 3. TIMERS & APPEND-ONLY SESSION NOTES
    // =========================================================================

    suspend fun upsertTimer(timer: CookingTimer, isNew: Boolean): Result<CookingTimer> {
        val list = memoryTimersBySession.getOrPut(timer.sessionId) { mutableListOf() }
        val idx = list.indexOfFirst { it.id == timer.id }
        if (idx >= 0) list[idx] = timer else list.add(timer)

        if (db == null) return Result.success(timer)

        return try {
            val ref = sessionsCollection(timer.familyId)
                .document(timer.sessionId)
                .collection("timers")
                .document(timer.id)
            if (isNew) {
                ref.set(
                    hashMapOf<String, Any?>(
                        "familyId" to timer.familyId,
                        "sessionId" to timer.sessionId,
                        "userId" to timer.userId,
                        "label" to timer.label.take(120),
                        "stepNumber" to timer.stepNumber,
                        "durationSeconds" to timer.durationSeconds.coerceIn(1, 86_400),
                        "remainingSecondsAtPause" to timer.remainingSecondsAtPause.coerceIn(0, 86_400),
                        "startedAtEpochMs" to timer.startedAtEpochMs,
                        "targetEndEpochMs" to timer.targetEndEpochMs,
                        "status" to timer.status,
                        "soundEnabled" to timer.soundEnabled,
                        "notifiedAtEpochMs" to timer.notifiedAtEpochMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.update(
                    hashMapOf<String, Any?>(
                        "label" to timer.label.take(120),
                        "stepNumber" to timer.stepNumber,
                        "durationSeconds" to timer.durationSeconds.coerceIn(1, 86_400),
                        "remainingSecondsAtPause" to timer.remainingSecondsAtPause.coerceIn(0, 86_400),
                        "startedAtEpochMs" to timer.startedAtEpochMs,
                        "targetEndEpochMs" to timer.targetEndEpochMs,
                        "status" to timer.status,
                        "soundEnabled" to timer.soundEnabled,
                        "notifiedAtEpochMs" to timer.notifiedAtEpochMs,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(timer)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "families/${timer.familyId}/cookingSessions/${timer.sessionId}/timers/${timer.id}")
            Result.failure(e)
        }
    }

    suspend fun loadTimersForSession(familyId: String, sessionId: String): List<CookingTimer> {
        if (db == null) return memoryTimersBySession[sessionId].orEmpty()
        return runCatching {
            val snap = sessionsCollection(familyId)
                .document(sessionId)
                .collection("timers")
                .get()
                .await()
            val timers = snap.documents.mapNotNull { it.toObject(CookingTimer::class.java) }
            memoryTimersBySession[sessionId] = timers.toMutableList()
            timers
        }.getOrElse {
            memoryTimersBySession[sessionId].orEmpty()
        }
    }

    suspend fun addSessionNote(note: CookingSessionNote): Result<CookingSessionNote> {
        val withId = if (note.id.isBlank()) {
            note.copy(id = "cnote_${UUID.randomUUID().toString().replace("-", "").take(16)}")
        } else {
            note
        }
        val list = memoryNotesBySession.getOrPut(withId.sessionId) { mutableListOf() }
        list.add(0, withId)

        if (db == null) return Result.success(withId)

        return try {
            sessionsCollection(withId.familyId)
                .document(withId.sessionId)
                .collection("notes")
                .document(withId.id)
                .set(
                    hashMapOf<String, Any?>(
                        "familyId" to withId.familyId,
                        "sessionId" to withId.sessionId,
                        "recipeId" to withId.recipeId,
                        "userId" to withId.userId,
                        "authorName" to withId.authorName.take(120),
                        "stepNumber" to withId.stepNumber,
                        "noteText" to withId.noteText.trim().take(1500),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(withId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "families/${withId.familyId}/cookingSessions/${withId.sessionId}/notes/${withId.id}")
            Result.failure(e)
        }
    }

    suspend fun loadNotesForSession(familyId: String, sessionId: String): List<CookingSessionNote> {
        if (db == null) return memoryNotesBySession[sessionId].orEmpty()
        return runCatching {
            val snap = sessionsCollection(familyId)
                .document(sessionId)
                .collection("notes")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get()
                .await()
            val notes = snap.documents.mapNotNull { it.toObject(CookingSessionNote::class.java) }
            memoryNotesBySession[sessionId] = notes.toMutableList()
            notes
        }.getOrElse {
            memoryNotesBySession[sessionId].orEmpty()
        }
    }

    // =========================================================================
    // INTERNAL HELPERS
    // =========================================================================

    private fun upsertMemorySession(session: CookingSession) {
        val list = memorySessionsByFamily.getOrPut(session.familyId) { mutableListOf() }
        val idx = list.indexOfFirst { it.id == session.id }
        if (idx >= 0) {
            if (CookModeEngine.shouldAcceptRemoteSession(list[idx], session)) {
                list[idx] = session
            }
        } else {
            list.add(0, session)
        }
    }

    private fun mergeHistory(local: List<CookingSession>, remote: List<CookingSession>): List<CookingSession> {
        val byId = linkedMapOf<String, CookingSession>()
        local.forEach { byId[it.id] = it }
        remote.forEach { rem ->
            val cur = byId[rem.id]
            if (cur == null || CookModeEngine.shouldAcceptRemoteSession(cur, rem)) {
                byId[rem.id] = rem
            }
        }
        return byId.values.sortedByDescending { it.startedAtEpochMs }
    }

    private suspend fun persistLocalHistoryCache(uid: String, familyId: String) {
        val store = localStore ?: return
        if (uid.isBlank() || familyId.isBlank()) return
        val arr = JSONArray()
        memorySessionsByFamily[familyId].orEmpty()
            .sortedByDescending { it.startedAtEpochMs }
            .take(40)
            .forEach { arr.put(it.toJsonObject()) }
        runCatching {
            store.saveLocalCookingHistoryJson(uid, familyId, arr.toString())
        }
    }

    private suspend fun hydrateLocalHistoryIfNeeded(uid: String, familyId: String) {
        if (memorySessionsByFamily[familyId]?.isNotEmpty() == true) return
        val raw = runCatching { localStore?.loadLocalCookingHistoryJson(uid, familyId) }.getOrNull() ?: return
        runCatching {
            val arr = JSONArray(raw)
            val loaded = (0 until arr.length()).mapNotNull { idx ->
                arr.optJSONObject(idx)?.let { CookingSession.fromJsonObject(it) }
            }
            if (loaded.isNotEmpty()) {
                memorySessionsByFamily[familyId] = loaded.toMutableList()
            }
        }
    }
}
