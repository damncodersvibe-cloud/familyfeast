package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.InviteTokenUtils
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.ActivityLogEntry
import com.example.data.model.FamilyInvitation
import com.example.data.model.FamilyMember
import com.example.data.model.FamilyRole
import com.example.data.model.FamilyWorkspace
import com.example.data.model.InvitationStatus
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.Locale
import java.util.UUID

internal class AccountHasWorkspacesException : IllegalStateException()

class FamilyWorkspaceRepository(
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
            ?: throw IllegalStateException("Please sign in to continue.")
    }

    private fun currentDisplayName(): String {
        val user = auth.currentUser
        return user?.displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore('@')?.takeIf { it.isNotBlank() }
            ?: "Family Chef"
    }

    private fun currentEmailLower(): String {
        return auth.currentUser?.email?.trim()?.lowercase(Locale.US).orEmpty()
    }

    private fun currentAvatarUrl(): String {
        return auth.currentUser?.photoUrl?.toString()?.take(500).orEmpty()
    }

    private fun newDocId(prefix: String): String {
        return "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(20)}"
    }

    // -------------------------------------------------------------------------
    // User Profile & Preferences (/users/{uid})
    // -------------------------------------------------------------------------
    suspend fun ensureUserProfile(): Result<UserProfile> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "email" to currentEmailLower(),
                    "displayName" to currentDisplayName().take(80),
                    "avatarUrl" to currentAvatarUrl(),
                    "activeFamilyId" to "",
                    "unitSystem" to "metric",
                    "themeMode" to "system",
                    "dietaryTags" to emptyList<String>(),
                    "allergens" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
                val created = docRef.get().await()
                Result.success(
                    created.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserProfile(
                        id = uid,
                        userId = uid,
                        email = currentEmailLower(),
                        displayName = currentDisplayName(),
                    )
                )
            } else {
                val email = currentEmailLower()
                val changedEmail = email.isNotBlank() && email != snap.getString("email")
                val currentSnapshot = if (changedEmail && auth.currentUser?.isEmailVerified == true) {
                    docRef.update("email", email, "updatedAt", FieldValue.serverTimestamp()).await()
                    docRef.get().await()
                } else {
                    snap
                }
                Result.success(
                    currentSnapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserProfile(id = uid, userId = uid)
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateActiveFamilyPreference(familyId: String): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "activeFamilyId" to familyId,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(
        displayName: String,
        unitSystem: String,
        themeMode: String,
        dietaryTags: List<String>? = null,
        allergens: List<String>? = null,
    ): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val trimmedName = displayName.trim()
            require(trimmedName.length in 1..80) { "Display name must be 1 to 80 characters." }
            require(unitSystem in listOf("metric", "imperial")) { "Invalid unit system." }
            require(themeMode in listOf("dark", "light", "system")) { "Invalid theme mode." }

            val signedInUser = checkNotNull(auth.currentUser)
            check(signedInUser.uid == uid)
            if (signedInUser.displayName != trimmedName) {
                val request = UserProfileChangeRequest.Builder().setDisplayName(trimmedName).build()
                signedInUser.updateProfile(request).await()
            }

            path = "users/$uid"
            val payload = mutableMapOf<String, Any>(
                "displayName" to trimmedName,
                "unitSystem" to unitSystem,
                "themeMode" to themeMode,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (dietaryTags != null) {
                payload["dietaryTags"] = dietaryTags
                    .map { it.trim().take(40) }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(15)
            }
            if (allergens != null) {
                payload["allergens"] = allergens
                    .map { it.trim().take(40) }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(15)
            }
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    internal suspend fun deletePersonalAccount(user: FirebaseUser) {
        val uid = requireUserId()
        check(uid == user.uid)

        val token = user.getIdToken(true).await()
        val ageSeconds = token.issuedAtTimestamp - token.authTimestamp
        if (token.authTimestamp <= 0 || ageSeconds !in 0..240) {
            throw FirebaseAuthRecentLoginRequiredException(
                "ERROR_REQUIRES_RECENT_LOGIN",
                "Sign in again to delete this account.",
            )
        }

        // Check on the server even if Settings currently shows an empty workspace list.
        val memberships = db.collection("families")
            .whereArrayContains("memberUids", uid)
            .limit(1)
            .get(Source.SERVER)
            .await()
        if (!memberships.isEmpty) throw AccountHasWorkspacesException()

        val profileRef = db.collection("users").document(uid)
        val backup = profileRef.get(Source.SERVER).await().data
        withContext(NonCancellable) {
            // Profile writes require a live auth identity. Restore the profile when
            // authentication rejects deletion and the current identity is still valid.
            try {
                if (backup != null) profileRef.delete().await()
                user.delete().await()
            } catch (error: Exception) {
                if (backup != null && error !is FirebaseAuthInvalidUserException && auth.currentUser?.uid == uid) {
                    try {
                        user.reload().await()
                        db.runTransaction { transaction ->
                            if (!transaction.get(profileRef).exists()) {
                                transaction.set(
                                    profileRef,
                                    backup + mapOf(
                                        "createdAt" to FieldValue.serverTimestamp(),
                                        "updatedAt" to FieldValue.serverTimestamp(),
                                    ),
                                )
                            }
                        }.await()
                    } catch (restoreError: Exception) {
                        error.addSuppressed(restoreError)
                    }
                }
                throw error
            }
        }
    }

    // -------------------------------------------------------------------------
    // Multi-Family Workspaces (/families/{familyId})
    // -------------------------------------------------------------------------
    fun observeUserFamilies(uid: String): Flow<List<FamilyWorkspace>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "families"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FamilyWorkspace::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createFamilyWorkspace(
        name: String,
        description: String,
        avatarEmoji: String,
        accentColor: String,
    ): Result<String> {
        var path = "families"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanDesc = description.trim()
            require(InviteTokenUtils.isValidFamilyName(cleanName)) {
                "Family name must be between 2 and 60 characters."
            }
            require(InviteTokenUtils.isValidFamilyDescription(cleanDesc)) {
                "Description cannot exceed 240 characters."
            }

            val familyId = newDocId("fam")
            path = "families/$familyId"
            val familyRef = db.collection("families").document(familyId)
            val memberRef = familyRef.collection("members").document(uid)
            val logRef = familyRef.collection("activityLogs").document(newDocId("log"))
            val userRef = db.collection("users").document(uid)

            val displayName = currentDisplayName().take(80)
            val batch = db.batch()
            batch.set(
                familyRef,
                mapOf(
                    "name" to cleanName,
                    "description" to cleanDesc,
                    "avatarEmoji" to avatarEmoji.ifBlank { "🍲" }.take(16),
                    "accentColor" to accentColor.ifBlank { "#8B5CF6" }.take(16),
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "memberCount" to 1,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                memberRef,
                mapOf(
                    "userId" to uid,
                    "familyId" to familyId,
                    "ownerId" to uid,
                    "displayName" to displayName,
                    "email" to currentEmailLower(),
                    "avatarUrl" to currentAvatarUrl(),
                    "role" to FamilyRole.OWNER.wireValue,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                logRef,
                mapOf(
                    "familyId" to familyId,
                    "ownerId" to uid,
                    "actorUid" to uid,
                    "actorName" to displayName,
                    "actionType" to "family_created",
                    "summary" to "Created family workspace \"$cleanName\"",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "activeFamilyId" to familyId,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(familyId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFamilyDetails(
        family: FamilyWorkspace,
        name: String,
        description: String,
        avatarEmoji: String,
        accentColor: String,
    ): Result<Unit> {
        val path = "families/${family.id}"
        return try {
            val uid = requireUserId()
            require(family.ownerId == uid) { "Only the workspace Owner can edit family details." }
            val cleanName = name.trim()
            val cleanDesc = description.trim()
            require(InviteTokenUtils.isValidFamilyName(cleanName)) {
                "Family name must be between 2 and 60 characters."
            }
            require(InviteTokenUtils.isValidFamilyDescription(cleanDesc)) {
                "Description cannot exceed 240 characters."
            }

            val familyRef = db.collection("families").document(family.id)
            val logRef = familyRef.collection("activityLogs").document(newDocId("log"))
            val batch = db.batch()
            batch.update(
                familyRef,
                mapOf(
                    "name" to cleanName,
                    "description" to cleanDesc,
                    "avatarEmoji" to avatarEmoji.ifBlank { "🍲" }.take(16),
                    "accentColor" to accentColor.ifBlank { "#8B5CF6" }.take(16),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                logRef,
                mapOf(
                    "familyId" to family.id,
                    "ownerId" to family.ownerId,
                    "actorUid" to uid,
                    "actorName" to currentDisplayName().take(80),
                    "actionType" to "family_updated",
                    "summary" to "Updated workspace details for \"$cleanName\"",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Members & Roles (/families/{familyId}/members/{memberUid})
    // -------------------------------------------------------------------------
    suspend fun fetchFamilyMembers(family: FamilyWorkspace): Result<List<FamilyMember>> {
        val path = "families/${family.id}/members"
        return try {
            requireUserId()
            val members = coroutineScope {
                family.memberUids.map { memberUid ->
                    async {
                        val snap = db.collection("families")
                            .document(family.id)
                            .collection("members")
                            .document(memberUid)
                            .get()
                            .await()
                        if (snap.exists()) {
                            snap.toObject(
                                FamilyMember::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        } else null
                    }
                }.awaitAll().filterNotNull()
            }.sortedWith(
                compareBy<FamilyMember> {
                    when (it.parsedRole()) {
                        FamilyRole.OWNER -> 0
                        FamilyRole.EDITOR -> 1
                        FamilyRole.VIEWER -> 2
                    }
                }.thenBy { it.displayName.lowercase(Locale.US) }
            )
            Result.success(members)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun updateMemberRole(
        family: FamilyWorkspace,
        targetMember: FamilyMember,
        newRole: FamilyRole,
    ): Result<Unit> {
        val path = "families/${family.id}/members/${targetMember.userId}"
        return try {
            val uid = requireUserId()
            require(family.ownerId == uid) { "Only the workspace Owner can change member roles." }
            require(targetMember.userId != uid) { "Use Transfer Ownership to change the Owner role." }
            require(newRole == FamilyRole.EDITOR || newRole == FamilyRole.VIEWER) {
                "Role can only be changed to Editor or Viewer."
            }

            val familyRef = db.collection("families").document(family.id)
            val memberRef = familyRef.collection("members").document(targetMember.userId)
            val logRef = familyRef.collection("activityLogs").document(newDocId("log"))

            val batch = db.batch()
            batch.update(
                memberRef,
                mapOf(
                    "role" to newRole.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                familyRef,
                mapOf("updatedAt" to FieldValue.serverTimestamp())
            )
            batch.set(
                logRef,
                mapOf(
                    "familyId" to family.id,
                    "ownerId" to family.ownerId,
                    "actorUid" to uid,
                    "actorName" to currentDisplayName().take(80),
                    "actionType" to "member_role_updated",
                    "summary" to "Changed ${targetMember.displayName}'s role to ${newRole.label}",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeMember(
        family: FamilyWorkspace,
        targetMember: FamilyMember,
    ): Result<Unit> {
        val path = "families/${family.id}/members/${targetMember.userId}"
        return try {
            val uid = requireUserId()
            require(family.ownerId == uid) { "Only the workspace Owner can remove members." }
            require(targetMember.userId != uid) { "Owner cannot remove themselves." }

            val familyRef = db.collection("families").document(family.id)
            val memberRef = familyRef.collection("members").document(targetMember.userId)
            val logRef = familyRef.collection("activityLogs").document(newDocId("log"))

            val batch = db.batch()
            batch.delete(memberRef)
            batch.update(
                familyRef,
                mapOf(
                    "memberUids" to FieldValue.arrayRemove(targetMember.userId),
                    "memberCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                logRef,
                mapOf(
                    "familyId" to family.id,
                    "ownerId" to family.ownerId,
                    "actorUid" to uid,
                    "actorName" to currentDisplayName().take(80),
                    "actionType" to "member_removed",
                    "summary" to "Removed ${targetMember.displayName} from ${family.name}",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveWorkspace(family: FamilyWorkspace): Result<Unit> {
        val path = "families/${family.id}"
        return try {
            val uid = requireUserId()
            require(family.ownerId != uid) {
                "Transfer ownership to another member before leaving this workspace."
            }
            val familyRef = db.collection("families").document(family.id)
            val memberRef = familyRef.collection("members").document(uid)

            val batch = db.batch()
            batch.delete(memberRef)
            batch.update(
                familyRef,
                mapOf(
                    "memberUids" to FieldValue.arrayRemove(uid),
                    "memberCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun transferOwnership(
        family: FamilyWorkspace,
        members: List<FamilyMember>,
        newOwner: FamilyMember,
    ): Result<Unit> {
        val path = "families/${family.id}"
        return try {
            val uid = requireUserId()
            require(family.ownerId == uid) { "Only the current Owner can transfer ownership." }
            require(newOwner.userId != uid && newOwner.userId in family.memberUids) {
                "Select an existing family member to transfer ownership."
            }

            val familyRef = db.collection("families").document(family.id)
            val batch = db.batch()
            batch.update(
                familyRef,
                mapOf(
                    "ownerId" to newOwner.userId,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                familyRef.collection("members").document(newOwner.userId),
                mapOf(
                    "role" to FamilyRole.OWNER.wireValue,
                    "ownerId" to newOwner.userId,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                familyRef.collection("members").document(uid),
                mapOf(
                    "role" to FamilyRole.EDITOR.wireValue,
                    "ownerId" to newOwner.userId,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            members.filter { it.userId != uid && it.userId != newOwner.userId }.forEach { other ->
                batch.update(
                    familyRef.collection("members").document(other.userId),
                    mapOf(
                        "ownerId" to newOwner.userId,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            val logRef = familyRef.collection("activityLogs").document(newDocId("log"))
            batch.set(
                logRef,
                mapOf(
                    "familyId" to family.id,
                    "ownerId" to newOwner.userId,
                    "actorUid" to uid,
                    "actorName" to currentDisplayName().take(80),
                    "actionType" to "ownership_transferred",
                    "summary" to "Transferred ownership to ${newOwner.displayName}",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSoleOwnerWorkspace(family: FamilyWorkspace): Result<Unit> {
        val path = "families/${family.id}"
        return try {
            val uid = requireUserId()
            require(family.ownerId == uid && family.memberUids.size == 1) {
                "Remove other members or transfer ownership before deleting this workspace."
            }
            val familyRef = db.collection("families").document(family.id)
            val memberRef = familyRef.collection("members").document(uid)
            val batch = db.batch()
            batch.delete(memberRef)
            batch.delete(familyRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Secure Single-Use Expiring Invitations (/invitations/{inviteId})
    // -------------------------------------------------------------------------
    fun observeSentInvitations(ownerUid: String): Flow<List<FamilyInvitation>> = flow {
        if (ownerUid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "invitations"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerId", ownerUid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FamilyInvitation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == ownerUid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeIncomingInvitations(uid: String, email: String): Flow<List<FamilyInvitation>> = flow {
        val normalizedEmail = email.trim().lowercase(Locale.US)
        if (uid.isBlank() || normalizedEmail.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "invitations"
        emitAll(
            db.collection(path)
                .whereEqualTo("inviteeEmail", normalizedEmail)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FamilyInvitation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter {
                        it.parsedStatus() == InvitationStatus.PENDING && !it.expiredNow()
                    }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createInvitation(
        family: FamilyWorkspace,
        inviteeEmail: String,
        role: FamilyRole,
    ): Result<FamilyInvitation> {
        var path = "invitations"
        return try {
            val uid = requireUserId()
            require(family.ownerId == uid) { "Only the workspace Owner can send invitations." }
            require(role == FamilyRole.EDITOR || role == FamilyRole.VIEWER) {
                "Invitations can assign Editor or Viewer roles."
            }
            val cleanEmail = inviteeEmail.trim().lowercase(Locale.US)
            require(InviteTokenUtils.isValidEmailOrBlank(cleanEmail)) {
                "Enter a valid email address or leave blank for a shareable secret code."
            }

            val rawCode = InviteTokenUtils.generateInviteCode()
            val tokenHash = InviteTokenUtils.tokenHashFromCode(rawCode)
            val inviteId = InviteTokenUtils.inviteIdFromCode(rawCode)
            val expiresAt = Timestamp(Date(System.currentTimeMillis() + 72L * 60L * 60L * 1000L))

            path = "invitations/$inviteId"
            val inviteRef = db.collection("invitations").document(inviteId)
            val logRef = db.collection("families").document(family.id)
                .collection("activityLogs").document(newDocId("log"))

            val inviterName = currentDisplayName().take(80)
            val batch = db.batch()
            batch.set(
                inviteRef,
                mapOf(
                    "familyId" to family.id,
                    "familyName" to family.name,
                    "ownerId" to family.ownerId,
                    "invitedByUid" to uid,
                    "invitedByName" to inviterName,
                    "inviteeEmail" to cleanEmail,
                    "role" to role.wireValue,
                    "tokenHash" to tokenHash,
                    "inviteCode" to rawCode,
                    "status" to InvitationStatus.PENDING.wireValue,
                    "expiresAt" to expiresAt,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val targetDesc = cleanEmail.ifBlank { "secret invite code" }
            batch.set(
                logRef,
                mapOf(
                    "familyId" to family.id,
                    "ownerId" to family.ownerId,
                    "actorUid" to uid,
                    "actorName" to inviterName,
                    "actionType" to "invitation_created",
                    "summary" to "Created ${role.label} invitation ($targetDesc)",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()

            Result.success(
                FamilyInvitation(
                    id = inviteId,
                    familyId = family.id,
                    familyName = family.name,
                    ownerId = family.ownerId,
                    invitedByUid = uid,
                    invitedByName = inviterName,
                    inviteeEmail = cleanEmail,
                    role = role.wireValue,
                    tokenHash = tokenHash,
                    inviteCode = rawCode,
                    status = InvitationStatus.PENDING.wireValue,
                    expiresAt = expiresAt,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeInvitation(invitation: FamilyInvitation): Result<Unit> {
        val path = "invitations/${invitation.id}"
        return try {
            val uid = requireUserId()
            require(invitation.ownerId == uid) { "Only the workspace Owner can revoke invitations." }
            db.collection("invitations").document(invitation.id).update(
                mapOf(
                    "status" to InvitationStatus.REVOKED.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun lookupInvitationByCode(rawCode: String): Result<FamilyInvitation> {
        val normalized = InviteTokenUtils.normalizeInviteCode(rawCode)
        val inviteId = InviteTokenUtils.inviteIdFromCode(normalized)
        val path = "invitations/$inviteId"
        return try {
            requireUserId()
            require(normalized.length in 6..24) { "Enter a valid invite code (e.g. FF-XXXX-XXXX-XXXX)." }
            val snap = db.collection("invitations").document(inviteId).get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("No active invitation matched that code."))
            }
            val invitation = snap.toObject(
                FamilyInvitation::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("Could not read invitation."))

            if (invitation.parsedStatus() != InvitationStatus.PENDING) {
                return Result.failure(IllegalStateException("This invitation has already been ${invitation.status}."))
            }
            if (invitation.expiredNow()) {
                return Result.failure(IllegalStateException("This invitation has expired. Ask the family owner for a new code."))
            }
            Result.success(invitation)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun acceptInvitation(invitation: FamilyInvitation): Result<String> {
        val path = "invitations/${invitation.id}"
        return try {
            val uid = requireUserId()
            require(invitation.parsedStatus() == InvitationStatus.PENDING) {
                "This invitation is no longer pending."
            }
            require(!invitation.expiredNow()) {
                "This invitation has expired."
            }

            val familyRef = db.collection("families").document(invitation.familyId)
            val inviteRef = db.collection("invitations").document(invitation.id)
            val memberRef = familyRef.collection("members").document(uid)
            val logRef = familyRef.collection("activityLogs").document(newDocId("log"))
            val userRef = db.collection("users").document(uid)

            val displayName = currentDisplayName().take(80)
            val batch = db.batch()
            batch.update(
                inviteRef,
                mapOf(
                    "status" to InvitationStatus.ACCEPTED.wireValue,
                    "acceptedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                memberRef,
                mapOf(
                    "userId" to uid,
                    "familyId" to invitation.familyId,
                    "ownerId" to invitation.ownerId,
                    "displayName" to displayName,
                    "email" to currentEmailLower(),
                    "avatarUrl" to currentAvatarUrl(),
                    "role" to invitation.role,
                    "inviteId" to invitation.id,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                familyRef,
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "memberCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                logRef,
                mapOf(
                    "familyId" to invitation.familyId,
                    "ownerId" to invitation.ownerId,
                    "actorUid" to uid,
                    "actorName" to displayName,
                    "actionType" to "member_joined",
                    "summary" to "$displayName joined as ${invitation.parsedRole().label}",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "activeFamilyId" to invitation.familyId,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(invitation.familyId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectInvitation(invitation: FamilyInvitation): Result<Unit> {
        val path = "invitations/${invitation.id}"
        return try {
            requireUserId()
            require(invitation.parsedStatus() == InvitationStatus.PENDING) {
                "This invitation is no longer pending."
            }
            db.collection("invitations").document(invitation.id).update(
                mapOf(
                    "status" to InvitationStatus.REJECTED.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Append-Only Audit / Activity Logs (/families/{familyId}/activityLogs)
    // -------------------------------------------------------------------------
    fun observeActivityLogs(
        family: FamilyWorkspace,
        currentUid: String,
    ): Flow<List<ActivityLogEntry>> = flow {
        if (family.id.isBlank() || currentUid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "families/${family.id}/activityLogs"
        val query = if (family.ownerId == currentUid) {
            db.collection("families").document(family.id)
                .collection("activityLogs")
                .whereEqualTo("ownerId", currentUid)
        } else {
            db.collection("families").document(family.id)
                .collection("activityLogs")
                .whereEqualTo("actorUid", currentUid)
        }

        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ActivityLogEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }.take(25)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == currentUid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }
}
