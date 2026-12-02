package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class FamilyRole(val wireValue: String, val label: String) {
    OWNER("owner", "Owner"),
    EDITOR("editor", "Editor"),
    VIEWER("viewer", "Viewer");

    companion object {
        fun fromWire(raw: String?): FamilyRole =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: VIEWER
    }
}

enum class InvitationStatus(val wireValue: String, val label: String) {
    PENDING("pending", "Pending"),
    ACCEPTED("accepted", "Accepted"),
    REJECTED("rejected", "Rejected"),
    REVOKED("revoked", "Revoked");

    companion object {
        fun fromWire(raw: String?): InvitationStatus =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val avatarUrl: String = "",
    val activeFamilyId: String = "",
    val unitSystem: String = "metric",
    val themeMode: String = "dark",
    val dietaryTags: List<String> = emptyList(),
    val allergens: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FamilyWorkspace(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val avatarEmoji: String = "🍲",
    val accentColor: String = "#8B5CF6",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val memberCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FamilyMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val familyId: String = "",
    val ownerId: String = "",
    val displayName: String = "",
    val email: String = "",
    val avatarUrl: String = "",
    val role: String = FamilyRole.VIEWER.wireValue,
    val inviteId: String = "",
    @ServerTimestamp val joinedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedRole(): FamilyRole = FamilyRole.fromWire(role)
}

@Keep
@IgnoreExtraProperties
data class FamilyInvitation(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val familyName: String = "",
    val ownerId: String = "",
    val invitedByUid: String = "",
    val invitedByName: String = "",
    val inviteeEmail: String = "",
    val role: String = FamilyRole.EDITOR.wireValue,
    val tokenHash: String = "",
    val inviteCode: String = "",
    val status: String = InvitationStatus.PENDING.wireValue,
    val acceptedByUid: String = "",
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedRole(): FamilyRole = FamilyRole.fromWire(role)
    fun parsedStatus(): InvitationStatus = InvitationStatus.fromWire(status)
    fun expiredNow(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val exp = expiresAt?.toDate()?.time ?: return true
        return exp <= nowMillis
    }
}

@Keep
@IgnoreExtraProperties
data class ActivityLogEntry(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val ownerId: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actionType: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

object WorkspacePresets {
    val emojis = listOf("🍲", "🥘", "🍛", "🍕", "🥗", "🍜", "🧁", "🌶️", "🏡", "✨")
    val accentHexes = listOf(
        "#8B5CF6", // Neon Violet
        "#FF3D68", // Hot Coral
        "#B8F227", // Electric Lime
        "#FF8A2B", // Tangerine
        "#38BDF8", // Sky Spark
        "#F472B6", // Berry Pop
    )
}
