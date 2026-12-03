package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.toFriendlyFirestoreMessage
import com.example.data.local.ActiveWorkspaceStore
import com.example.data.model.ActivityLogEntry
import com.example.data.model.ExtendedUserPreferences
import com.example.data.model.FamilyInvitation
import com.example.data.model.FamilyMember
import com.example.data.model.FamilyRole
import com.example.data.model.FamilyWorkspace
import com.example.data.model.UserProfile
import com.example.data.repository.FamilyWorkspaceRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WorkspaceUiState(
    val isBootstrapping: Boolean = true,
    val isMutating: Boolean = false,
    val userId: String = "",
    val profile: UserProfile? = null,
    val families: List<FamilyWorkspace> = emptyList(),
    val activeFamily: FamilyWorkspace? = null,
    val currentUserRole: FamilyRole = FamilyRole.VIEWER,
    val activeMembers: List<FamilyMember> = emptyList(),
    val isLoadingMembers: Boolean = false,
    val sentInvitations: List<FamilyInvitation> = emptyList(),
    val incomingInvitations: List<FamilyInvitation> = emptyList(),
    val lookedUpInvitation: FamilyInvitation? = null,
    val activityLogs: List<ActivityLogEntry> = emptyList(),
    val errorMessage: String? = null,
    val statusBanner: String? = null,
    val extendedPreferences: ExtendedUserPreferences = ExtendedUserPreferences(),
) {
    val activeFamilySentInvitations: List<FamilyInvitation>
        get() = activeFamily?.let { fam ->
            sentInvitations.filter { it.familyId == fam.id }
        }.orEmpty()
}

@OptIn(ExperimentalCoroutinesApi::class)
class WorkspaceViewModel(
    private val currentUserId: String,
    private val currentUserEmail: String,
    private val repository: FamilyWorkspaceRepository,
    private val workspaceStore: ActiveWorkspaceStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WorkspaceUiState(userId = currentUserId))
    val uiState: StateFlow<WorkspaceUiState> = _uiState.asStateFlow()

    private val preferredFamilyId = MutableStateFlow<String?>(null)
    private val activeFamilyFlow = MutableStateFlow<FamilyWorkspace?>(null)

    init {
        bootstrapAndObserve()
    }

    private fun bootstrapAndObserve() {
        viewModelScope.launch {
            val profileResult = repository.ensureUserProfile()
            profileResult.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBootstrapping = false,
                        errorMessage = toFriendlyFirestoreMessage(err, "Could not load your profile."),
                    )
                }
            }
        }

        // Observe persisted local active workspace preference
        viewModelScope.launch {
            workspaceStore.observeActiveFamilyId(currentUserId).collect { savedId ->
                preferredFamilyId.value = savedId
                recomputeActiveFamily(_uiState.value.families)
            }
        }

        // Observe persisted extended user preferences (dietary, cooking, goals, accessibility)
        viewModelScope.launch {
            workspaceStore.observeExtendedPreferences(currentUserId).collect { extPrefs ->
                _uiState.update { it.copy(extendedPreferences = extPrefs) }
            }
        }

        // Observe private user profile
        viewModelScope.launch {
            repository.observeUserProfile(currentUserId)
                .catch { error ->
                    val fsErr = unwrapFirestoreOrRethrow(error)
                    _uiState.update {
                        it.copy(errorMessage = toFriendlyFirestoreMessage(fsErr, "Failed to sync profile."))
                    }
                }
                .collect { profile ->
                    if (profile != null) {
                        workspaceStore.setThemeMode(profile.themeMode)
                        if (preferredFamilyId.value.isNullOrBlank() && profile.activeFamilyId.isNotBlank()) {
                            preferredFamilyId.value = profile.activeFamilyId
                        }
                    }
                    _uiState.update { it.copy(profile = profile) }
                    recomputeActiveFamily(_uiState.value.families)
                }
        }

        // Observe all family workspaces user belongs to (multi-family)
        viewModelScope.launch {
            repository.observeUserFamilies(currentUserId)
                .catch { error ->
                    val fsErr = unwrapFirestoreOrRethrow(error)
                    _uiState.update {
                        it.copy(
                            isBootstrapping = false,
                            errorMessage = toFriendlyFirestoreMessage(fsErr, "Failed to load family workspaces."),
                        )
                    }
                }
                .collect { families ->
                    _uiState.update { it.copy(families = families, isBootstrapping = false) }
                    recomputeActiveFamily(families)
                }
        }

        // Observe outgoing invitations owned by current user
        viewModelScope.launch {
            repository.observeSentInvitations(currentUserId)
                .catch { error ->
                    unwrapFirestoreOrRethrow(error)
                }
                .collect { sent ->
                    _uiState.update { it.copy(sentInvitations = sent) }
                }
        }

        // Observe incoming invitations addressed to user's verified email
        viewModelScope.launch {
            repository.observeIncomingInvitations(currentUserId, currentUserEmail)
                .catch { error ->
                    unwrapFirestoreOrRethrow(error)
                }
                .collect { incoming ->
                    _uiState.update { it.copy(incomingInvitations = incoming) }
                }
        }

        // Observe workspace-scoped members & activity logs whenever activeFamily changes
        // Guarantees zero stale data from a previously selected workspace!
        viewModelScope.launch {
            activeFamilyFlow.collectLatest { family ->
                if (family == null) {
                    _uiState.update {
                        it.copy(
                            activeMembers = emptyList(),
                            currentUserRole = FamilyRole.VIEWER,
                            isLoadingMembers = false,
                        )
                    }
                } else {
                    _uiState.update { it.copy(isLoadingMembers = true, activeMembers = emptyList()) }
                    val membersResult = repository.fetchFamilyMembers(family)
                    membersResult
                        .onSuccess { members ->
                            val myRole = members.firstOrNull { it.userId == currentUserId }?.parsedRole()
                                ?: if (family.ownerId == currentUserId) FamilyRole.OWNER else FamilyRole.VIEWER
                            _uiState.update {
                                it.copy(
                                    activeMembers = members,
                                    currentUserRole = myRole,
                                    isLoadingMembers = false,
                                )
                            }
                        }
                        .onFailure { err ->
                            _uiState.update {
                                it.copy(
                                    isLoadingMembers = false,
                                    errorMessage = toFriendlyFirestoreMessage(err, "Could not load family members."),
                                )
                            }
                        }
                }
            }
        }

        viewModelScope.launch {
            activeFamilyFlow
                .flatMapLatest { family ->
                    if (family == null) flowOf(emptyList())
                    else repository.observeActivityLogs(family, currentUserId)
                        .catch { error ->
                            unwrapFirestoreOrRethrow(error)
                            emit(emptyList())
                        }
                }
                .collect { logs ->
                    _uiState.update { it.copy(activityLogs = logs) }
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

    private fun recomputeActiveFamily(families: List<FamilyWorkspace>) {
        val targetId = preferredFamilyId.value
            ?: _uiState.value.profile?.activeFamilyId?.takeIf { it.isNotBlank() }

        val resolved = families.firstOrNull { it.id == targetId } ?: families.firstOrNull()
        val previous = _uiState.value.activeFamily

        if (previous?.id != resolved?.id) {
            // Immediately clear workspace-scoped collections before new workspace loads to prevent stale bleed
            _uiState.update {
                it.copy(
                    activeFamily = resolved,
                    activeMembers = emptyList(),
                    activityLogs = emptyList(),
                    currentUserRole = if (resolved?.ownerId == currentUserId) FamilyRole.OWNER else FamilyRole.VIEWER,
                )
            }
        } else {
            _uiState.update { it.copy(activeFamily = resolved) }
        }
        activeFamilyFlow.value = resolved
    }

    fun switchWorkspace(familyId: String) {
        if (familyId.isBlank() || familyId == _uiState.value.activeFamily?.id) return
        val target = _uiState.value.families.firstOrNull { it.id == familyId } ?: return
        preferredFamilyId.value = familyId
        recomputeActiveFamily(_uiState.value.families)
        viewModelScope.launch {
            workspaceStore.setActiveFamilyId(currentUserId, familyId)
            repository.updateActiveFamilyPreference(familyId)
            _uiState.update { it.copy(statusBanner = "Switched to ${target.name}") }
        }
    }

    fun createFamily(
        name: String,
        description: String,
        avatarEmoji: String,
        accentColor: String,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.createFamilyWorkspace(name, description, avatarEmoji, accentColor)
                .onSuccess { newFamilyId ->
                    preferredFamilyId.value = newFamilyId
                    workspaceStore.setActiveFamilyId(currentUserId, newFamilyId)
                    _uiState.update {
                        it.copy(isMutating = false, statusBanner = "Created family \"${name.trim()}\"")
                    }
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Failed to create family."),
                        )
                    }
                }
        }
    }

    fun editActiveFamily(
        name: String,
        description: String,
        avatarEmoji: String,
        accentColor: String,
        onSuccess: () -> Unit = {},
    ) {
        val family = _uiState.value.activeFamily ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.updateFamilyDetails(family, name, description, avatarEmoji, accentColor)
                .onSuccess {
                    _uiState.update {
                        it.copy(isMutating = false, statusBanner = "Updated family details")
                    }
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Could not update family."),
                        )
                    }
                }
        }
    }

    fun createInvitation(
        inviteeEmail: String,
        role: FamilyRole,
        onCreated: (FamilyInvitation) -> Unit = {},
    ) {
        val family = _uiState.value.activeFamily ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.createInvitation(family, inviteeEmail, role)
                .onSuccess { invite ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            statusBanner = "Invite code ${invite.inviteCode} created (valid 72h)",
                        )
                    }
                    onCreated(invite)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Failed to create invitation."),
                        )
                    }
                }
        }
    }

    fun revokeInvitation(invitation: FamilyInvitation) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.revokeInvitation(invitation)
                .onSuccess {
                    _uiState.update { it.copy(isMutating = false, statusBanner = "Invitation revoked") }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Could not revoke invitation."),
                        )
                    }
                }
        }
    }

    fun lookupInvitationCode(code: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null, lookedUpInvitation = null) }
            repository.lookupInvitationByCode(code)
                .onSuccess { inv ->
                    _uiState.update { it.copy(isMutating = false, lookedUpInvitation = inv) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Invalid or expired invite code."),
                        )
                    }
                }
        }
    }

    fun clearLookedUpInvitation() {
        _uiState.update { it.copy(lookedUpInvitation = null) }
    }

    fun acceptInvitation(invitation: FamilyInvitation, onJoined: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.acceptInvitation(invitation)
                .onSuccess { familyId ->
                    preferredFamilyId.value = familyId
                    workspaceStore.setActiveFamilyId(currentUserId, familyId)
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            lookedUpInvitation = null,
                            statusBanner = "Joined ${invitation.familyName} as ${invitation.parsedRole().label}",
                        )
                    }
                    onJoined()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Could not accept invitation."),
                        )
                    }
                }
        }
    }

    fun rejectInvitation(invitation: FamilyInvitation) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.rejectInvitation(invitation)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            lookedUpInvitation = null,
                            statusBanner = "Declined invitation to ${invitation.familyName}",
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Could not decline invitation."),
                        )
                    }
                }
        }
    }

    fun changeMemberRole(member: FamilyMember, newRole: FamilyRole) {
        val family = _uiState.value.activeFamily ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.updateMemberRole(family, member, newRole)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            statusBanner = "${member.displayName} is now ${newRole.label}",
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Failed to update member role."),
                        )
                    }
                }
        }
    }

    fun removeMember(member: FamilyMember) {
        val family = _uiState.value.activeFamily ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.removeMember(family, member)
                .onSuccess {
                    _uiState.update {
                        it.copy(isMutating = false, statusBanner = "Removed ${member.displayName}")
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Failed to remove member."),
                        )
                    }
                }
        }
    }

    fun leaveActiveWorkspace() {
        val family = _uiState.value.activeFamily ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.leaveWorkspace(family)
                .onSuccess {
                    preferredFamilyId.value = null
                    workspaceStore.setActiveFamilyId(currentUserId, "")
                    _uiState.update {
                        it.copy(isMutating = false, statusBanner = "Left ${family.name}")
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Could not leave workspace."),
                        )
                    }
                }
        }
    }

    fun transferOwnership(newOwner: FamilyMember) {
        val family = _uiState.value.activeFamily ?: return
        val members = _uiState.value.activeMembers
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.transferOwnership(family, members, newOwner)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            statusBanner = "Transferred ownership to ${newOwner.displayName}",
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Could not transfer ownership."),
                        )
                    }
                }
        }
    }

    fun deleteSoleOwnerWorkspace() {
        val family = _uiState.value.activeFamily ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.deleteSoleOwnerWorkspace(family)
                .onSuccess {
                    preferredFamilyId.value = null
                    workspaceStore.setActiveFamilyId(currentUserId, "")
                    _uiState.update {
                        it.copy(isMutating = false, statusBanner = "Deleted ${family.name}")
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Could not delete workspace."),
                        )
                    }
                }
        }
    }

    fun savePreferences(
        displayName: String,
        unitSystem: String,
        themeMode: String,
        dietaryTags: List<String>? = null,
        allergens: List<String>? = null,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            repository.updateUserPreferences(displayName, unitSystem, themeMode, dietaryTags, allergens)
                .onSuccess {
                    workspaceStore.setThemeMode(themeMode)
                    _uiState.update {
                        it.copy(isMutating = false, statusBanner = "Preferences saved")
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = toFriendlyFirestoreMessage(err, "Could not save preferences."),
                        )
                    }
                }
        }
    }

    fun saveExtendedPreferences(updated: ExtendedUserPreferences, bannerMessage: String = "Settings saved") {
        viewModelScope.launch {
            workspaceStore.saveExtendedPreferences(currentUserId, updated)
            _uiState.update {
                it.copy(
                    extendedPreferences = updated,
                    statusBanner = bannerMessage,
                    errorMessage = null,
                )
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, statusBanner = null) }
    }

    class Factory(
        private val uid: String,
        private val email: String,
        private val repository: FamilyWorkspaceRepository,
        private val workspaceStore: ActiveWorkspaceStore,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WorkspaceViewModel(uid, email, repository, workspaceStore) as T
        }
    }
}
