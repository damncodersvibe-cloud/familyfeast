package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.AiAssistantViewModel
import com.example.ai.AiRepository
import com.example.ai.AiShoppingProposalItem
import com.example.core.RecipeFilterState
import com.example.core.configureAppCheck
import com.example.data.auth.EmailSessionPreference
import com.example.data.auth.findActivity
import com.example.data.auth.onGoogleSignInClicked
import com.example.data.auth.signOutUser
import com.example.data.local.ActiveWorkspaceStore
import com.example.data.local.AppLanguageSettings
import com.example.data.model.FamilyInvitation
import com.example.data.model.FamilyMember
import com.example.data.model.FamilyRole
import com.example.data.model.PendingMediaUpload
import com.example.data.model.Recipe
import com.example.data.model.RecipeCollection
import com.example.data.model.RecipeDraftInput
import com.example.data.model.RecipeSortOption
import com.example.data.model.RecipeVersion
import com.example.data.model.ShoppingItem
import com.example.data.repository.AccountHasWorkspacesException
import com.example.data.repository.CookingSessionRepository
import com.example.data.repository.FamilyWorkspaceRepository
import com.example.data.repository.RecipeRepository
import com.example.data.repository.SmartKitchenRepository
import com.example.ui.FamilyFeastAppShell
import com.example.ui.RecipeShellActions
import com.example.ui.WorkspaceShellActions
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.AccountManagement
import com.example.ui.screens.VerifyEmailScreen
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.EmailAuthProvider
import com.example.data.model.ExtendedUserPreferences
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.example.ui.theme.FamilyFeastTheme
import com.example.ui.viewmodel.CookModeViewModel
import com.example.ui.viewmodel.CookModeViewModelFactory
import com.example.ui.viewmodel.GuestSessionViewModel
import com.example.ui.viewmodel.RecipeViewModel
import com.example.ui.viewmodel.SmartKitchenViewModel
import com.example.ui.viewmodel.SmartKitchenViewModelFactory
import com.example.ui.viewmodel.WorkspaceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

const val ROUTE_HOME = "home"
const val ROUTE_KITCHEN = "kitchen"
const val ROUTE_RECIPES = "recipes"
const val ROUTE_PLANNER = "planner"
const val ROUTE_AI = "ai_chef"
const val ROUTE_COLLECTIONS = "collections"
const val ROUTE_MEMBERS = "members"
const val ROUTE_SETTINGS = "settings"

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguageSettings.wrapLegacyContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // CRITICAL: Initialize Firebase App Check BEFORE enableEdgeToEdge, setContent, or ViewModels.
        configureAppCheck(this, intent)
        EmailSessionPreference.initialize(applicationContext, Firebase.auth)
        Firebase.auth.setLanguageCode(resources.configuration.locales[0].language)
        enableEdgeToEdge()

        setContent {
            val appContext = applicationContext
            val workspaceStore = remember(appContext) { ActiveWorkspaceStore(appContext) }
            val themeMode by workspaceStore.observeThemeMode()
                .collectAsStateWithLifecycle(initialValue = "system")
            val textScale by workspaceStore.observeTextScale()
                .collectAsStateWithLifecycle(initialValue = 1f)
            val reducedMotion by workspaceStore.observeReducedMotion()
                .collectAsStateWithLifecycle(initialValue = false)

            FamilyFeastTheme(
                themeMode = themeMode,
                textScaleMultiplier = textScale,
                reducedMotion = reducedMotion,
            ) {
                FamilyFeastRoot(workspaceStore = workspaceStore)
            }
        }
    }
}

@Composable
private fun FamilyFeastRoot(workspaceStore: ActiveWorkspaceStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val workspaceRepository = remember(context) { FamilyWorkspaceRepository(context.applicationContext) }
    val recipeRepository = remember(context) { RecipeRepository(context.applicationContext) }
    val cloudAiRepository = remember(context) { AiRepository(context.applicationContext, isGuestMode = false) }
    val cloudSmartKitchenRepository = remember(context) { SmartKitchenRepository(context.applicationContext, isGuestMode = false) }
    val cloudCookingSessionRepository = remember(context, workspaceStore) {
        CookingSessionRepository(context.applicationContext, isGuestMode = false, localStore = workspaceStore)
    }

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    var isGuestMode by rememberSaveable { mutableStateOf(false) }
    var guestSessionNonce by rememberSaveable { mutableIntStateOf(0) }
    var isSigningIn by remember { mutableStateOf(false) }
    var isSigningOut by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    var authNotice by remember { mutableStateOf<String?>(null) }
    var accountBusy by remember { mutableStateOf(false) }
    var accountError by remember { mutableStateOf<String?>(null) }
    var accountNotice by remember { mutableStateOf<String?>(null) }
    var emailVerified by remember { mutableStateOf(currentUser?.isEmailVerified == true) }

    fun runAuthAction(
        providerError: String? = null,
        action: suspend () -> Unit,
    ) {
        if (isSigningIn) return
        authError = null
        authNotice = null
        isSigningIn = true
        scope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if ((error as? FirebaseAuthException)?.errorCode != "ERROR_WEB_CONTEXT_CANCELED") {
                    authError = providerError ?: emailAuthErrorMessage(context, error)
                }
            } finally {
                isSigningIn = false
            }
        }
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
            emailVerified = firebaseAuth.currentUser?.isEmailVerified == true
            if (firebaseAuth.currentUser != null) isGuestMode = false
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    fun clearAccountMessages() {
        accountError = null
        accountNotice = null
    }

    fun runAccountAction(action: suspend () -> Int?) {
        if (accountBusy || isSigningOut) return
        clearAccountMessages()
        accountBusy = true
        scope.launch {
            try {
                accountNotice = action()?.let(context::getString)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val message = when {
                    error is AccountHasWorkspacesException -> R.string.account_workspaces_remaining
                    error is FirebaseNetworkException -> R.string.account_network_error
                    error is FirebaseTooManyRequestsException -> R.string.account_too_many_requests
                    error is FirebaseAuthException -> when (error.errorCode) {
                        "ERROR_REQUIRES_RECENT_LOGIN" -> R.string.account_sign_in_again
                        "ERROR_EMAIL_ALREADY_IN_USE" -> R.string.account_email_in_use
                        "ERROR_INVALID_EMAIL" -> R.string.account_invalid_email
                        else -> R.string.account_unavailable
                    }
                    else -> R.string.account_unavailable
                }
                accountError = context.getString(message)
            } finally {
                accountBusy = false
            }
        }
    }

    fun launchSignOut(uid: String) {
        if (isSigningOut) return
        isSigningOut = true
        clearAccountMessages()
        authError = null
        authNotice = null
        signOutUser(
            credentialManager = credentialManager,
            scope = scope,
            beforeSignOut = { workspaceStore.clearForUser(uid) },
            onSignOutComplete = {
                currentUser = null
                isSigningOut = false
            },
        )
    }

    val appleError = context.getString(R.string.auth_apple_retry)
    if (BuildConfig.APPLE_SIGN_IN_ENABLED) {
        LaunchedEffect(Unit) {
            Firebase.auth.pendingAuthResult?.let { result ->
                runAuthAction(providerError = appleError) { result.await() }
            }
        }
    }

    val signInWithApple: (() -> Unit)? = if (BuildConfig.APPLE_SIGN_IN_ENABLED) {
        {
            runAuthAction(providerError = appleError) {
                EmailSessionPreference.setRemembered(context, true)
                val auth = Firebase.auth
                val result = auth.pendingAuthResult
                    ?: auth.startActivityForSignInWithProvider(
                        checkNotNull(context.findActivity()),
                        OAuthProvider.newBuilder("apple.com").apply {
                            setScopes(listOf("email", "name"))
                        }.build(),
                    )
                result.await()
            }
        }
    } else null

    fun launchGoogleSignIn(onErrorCallback: (String) -> Unit) {
        if (isSigningIn) return
        authError = null
        authNotice = null
        isSigningIn = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                runCatching { EmailSessionPreference.setRemembered(context, true) }
                currentUser = Firebase.auth.currentUser
                isGuestMode = false
                isSigningIn = false
            },
            onAuthError = { message ->
                isSigningIn = false
                onErrorCallback(message)
            },
            onAuthCancelled = {
                isSigningIn = false
            },
            scope = scope,
        )
    }

    val signedInUser = currentUser
    when {
        signedInUser != null && !emailVerified &&
            signedInUser.providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID } -> {
            VerifyEmailScreen(
                email = signedInUser.email.orEmpty(),
                busy = isSigningIn || isSigningOut,
                error = authError,
                notice = authNotice,
                onCheck = {
                    runAuthAction {
                        signedInUser.reload().await()
                        if (signedInUser.isEmailVerified) {
                            signedInUser.getIdToken(true).await()
                            emailVerified = true
                        } else {
                            authNotice = context.getString(R.string.auth_verify_pending)
                        }
                    }
                },
                onResend = {
                    runAuthAction {
                        signedInUser.sendEmailVerification().await()
                        authNotice = context.getString(R.string.auth_verify_sent)
                    }
                },
                onSignOut = { launchSignOut(signedInUser.uid) },
            )
        }

        signedInUser != null -> {
            // Scope all authenticated UI state & ViewModels to uid so user switch or sign-out drops stale listeners
            key(signedInUser.uid) {
                val workspaceViewModel: WorkspaceViewModel = viewModel(
                    key = "ws_${signedInUser.uid}_${signedInUser.email.orEmpty()}",
                    factory = WorkspaceViewModel.Factory(
                        uid = signedInUser.uid,
                        email = signedInUser.email.orEmpty(),
                        repository = workspaceRepository,
                        workspaceStore = workspaceStore,
                    ),
                )
                val recipeViewModel: RecipeViewModel = viewModel(
                    key = "rec_${signedInUser.uid}",
                    factory = RecipeViewModel.Factory(
                        uid = signedInUser.uid,
                        repository = recipeRepository,
                    ),
                )
                val aiViewModel: AiAssistantViewModel = viewModel(
                    key = "ai_${signedInUser.uid}",
                    factory = AiAssistantViewModel.Factory(
                        uid = signedInUser.uid,
                        repository = cloudAiRepository,
                    ),
                )
                val smartKitchenViewModel: SmartKitchenViewModel = viewModel(
                    key = "kitchen_${signedInUser.uid}",
                    factory = SmartKitchenViewModelFactory(cloudSmartKitchenRepository),
                )
                val cookModeViewModel: CookModeViewModel = viewModel(
                    key = "cook_${signedInUser.uid}",
                    factory = CookModeViewModelFactory(cloudCookingSessionRepository),
                )
                val providerIds = signedInUser.providerData.map { it.providerId }
                val isEmailPasswordAccount = providerIds.contains(EmailAuthProvider.PROVIDER_ID)
                val authProviderLabel = when {
                    providerIds.contains("google.com") -> "Google"
                    providerIds.contains("apple.com") -> "Apple"
                    isEmailPasswordAccount -> "Email & Password"
                    else -> "Signed-in Account"
                }
                AuthenticatedAppShell(
                    workspaceViewModel = workspaceViewModel,
                    recipeViewModel = recipeViewModel,
                    aiViewModel = aiViewModel,
                    smartKitchenViewModel = smartKitchenViewModel,
                    cookModeViewModel = cookModeViewModel,
                    authProviderLabel = authProviderLabel,
                    isEmailVerified = signedInUser.isEmailVerified || emailVerified,
                    isEmailPasswordAccount = isEmailPasswordAccount,
                    onSignOut = { launchSignOut(signedInUser.uid) },
                    account = AccountManagement(
                        email = signedInUser.email.orEmpty(),
                        emailVerified = emailVerified,
                        usesPassword = signedInUser.providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID },
                        busy = accountBusy || isSigningOut,
                        error = accountError,
                        notice = accountNotice,
                        clearMessages = ::clearAccountMessages,
                        changeEmail = { email ->
                            runAccountAction {
                                signedInUser.verifyBeforeUpdateEmail(email).await()
                                R.string.account_email_link_sent
                            }
                        },
                        sendPasswordReset = {
                            runAccountAction {
                                Firebase.auth.sendPasswordResetEmail(checkNotNull(signedInUser.email)).await()
                                R.string.account_reset_sent
                            }
                        },
                        deleteAccount = {
                            runAccountAction {
                                workspaceRepository.deletePersonalAccount(signedInUser)
                                launchSignOut(signedInUser.uid)
                                null
                            }
                        },
                    ),
                )
            }
        }

        isGuestMode -> {
            key("guest_local_$guestSessionNonce") {
                val guestAiRepository = remember(guestSessionNonce) {
                    AiRepository(context.applicationContext, isGuestMode = true)
                }
                val guestSmartKitchenRepository = remember(guestSessionNonce) {
                    SmartKitchenRepository(context.applicationContext, isGuestMode = true)
                }
                val guestCookingSessionRepository = remember(guestSessionNonce, workspaceStore) {
                    CookingSessionRepository(context.applicationContext, isGuestMode = true, localStore = workspaceStore)
                }
                val guestViewModel: GuestSessionViewModel = viewModel(
                    key = "guest_vm_$guestSessionNonce",
                    factory = GuestSessionViewModel.Factory(workspaceStore = workspaceStore),
                )
                val guestAiViewModel: AiAssistantViewModel = viewModel(
                    key = "guest_ai_$guestSessionNonce",
                    factory = AiAssistantViewModel.Factory(
                        uid = GuestSessionViewModel.GUEST_USER_ID,
                        repository = guestAiRepository,
                    ),
                )
                val guestKitchenViewModel: SmartKitchenViewModel = viewModel(
                    key = "guest_kitchen_$guestSessionNonce",
                    factory = SmartKitchenViewModelFactory(guestSmartKitchenRepository),
                )
                val guestCookModeViewModel: CookModeViewModel = viewModel(
                    key = "guest_cook_$guestSessionNonce",
                    factory = CookModeViewModelFactory(guestCookingSessionRepository),
                )
                GuestAppShell(
                    guestViewModel = guestViewModel,
                    aiViewModel = guestAiViewModel,
                    smartKitchenViewModel = guestKitchenViewModel,
                    cookModeViewModel = guestCookModeViewModel,
                    isSigningIn = isSigningIn,
                    onSignInWithGoogle = {
                        launchGoogleSignIn(onErrorCallback = { msg -> guestViewModel.setAuthError(msg) })
                    },
                    onExitGuestMode = {
                        isGuestMode = false
                        guestSessionNonce++
                    },
                )
            }
        }

        else -> {
            AuthScreen(
                isSigningIn = isSigningIn,
                errorMessage = authError,
                onDismissError = {
                    authError = null
                    authNotice = null
                },
                onEmailSignIn = { email, password, rememberMe ->
                    runAuthAction {
                        // Write the policy before calling Firebase so it survives process death during sign-in.
                        EmailSessionPreference.setRemembered(context, rememberMe)
                        try {
                            Firebase.auth.signInWithEmailAndPassword(email, password).await()
                        } catch (error: Exception) {
                            if (error !is CancellationException) EmailSessionPreference.setRemembered(context, true)
                            throw error
                        }
                    }
                },
                onCreateAccount = { fullName, email, password ->
                    runAuthAction {
                        EmailSessionPreference.setRemembered(context, true)
                        val user = checkNotNull(Firebase.auth.createUserWithEmailAndPassword(email, password).await().user)
                        val profileUpdated = try {
                            user.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(fullName).build()).await()
                            true
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            false
                        }
                        user.sendEmailVerification().await()
                        authNotice = if (profileUpdated) {
                            context.getString(R.string.auth_verify_sent)
                        } else {
                            context.getString(R.string.auth_verify_set_name_later)
                        }
                    }
                },
                onResetPassword = { email ->
                    runAuthAction {
                        try {
                            Firebase.auth.sendPasswordResetEmail(email).await()
                        } catch (_: FirebaseAuthInvalidUserException) {
                            // Show the same result for unknown and registered addresses.
                        }
                        authNotice = context.getString(R.string.auth_reset_neutral)
                    }
                },
                resetNotice = authNotice,
                onSignInWithApple = signInWithApple,
                googleAvailable = runCatching { context.getString(R.string.default_web_client_id).isNotBlank() }
                    .getOrDefault(false),
                onSignInWithGoogleClick = {
                    launchGoogleSignIn(onErrorCallback = { msg -> authError = msg })
                },
                onContinueAsGuestClick = {
                    authError = null
                    isGuestMode = true
                },
            )
        }
    }
}

private fun emailAuthErrorMessage(context: Context, error: Exception): String = when (error) {
    is FirebaseNetworkException -> context.getString(R.string.account_network_error)
    is FirebaseTooManyRequestsException -> context.getString(R.string.account_too_many_requests)
    is FirebaseAuthException -> when (error.errorCode) {
        "ERROR_INVALID_EMAIL" -> context.getString(R.string.account_invalid_email)
        "ERROR_EMAIL_ALREADY_IN_USE" -> context.getString(R.string.auth_email_already_used)
        "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL", "ERROR_USER_NOT_FOUND",
        "ERROR_INVALID_LOGIN_CREDENTIALS", "ERROR_USER_DISABLED" -> context.getString(R.string.auth_invalid_login)
        "ERROR_WEAK_PASSWORD", "ERROR_PASSWORD_DOES_NOT_MEET_REQUIREMENTS" ->
            context.getString(R.string.auth_stronger_password)
        "ERROR_OPERATION_NOT_ALLOWED" -> context.getString(R.string.auth_email_unavailable)
        else -> context.getString(R.string.account_unavailable)
    }
    else -> context.getString(R.string.account_unavailable)
}

@Composable
private fun AuthenticatedAppShell(
    workspaceViewModel: WorkspaceViewModel,
    recipeViewModel: RecipeViewModel,
    aiViewModel: AiAssistantViewModel,
    smartKitchenViewModel: SmartKitchenViewModel,
    cookModeViewModel: CookModeViewModel,
    authProviderLabel: String,
    isEmailVerified: Boolean,
    isEmailPasswordAccount: Boolean,
    onSignOut: () -> Unit,
    account: AccountManagement,
) {
    val uiState by workspaceViewModel.uiState.collectAsStateWithLifecycle()
    val recipeUiState by recipeViewModel.uiState.collectAsStateWithLifecycle()

    // Sync active family workspace + role to RecipeViewModel (clears stale workspace data instantly)
    LaunchedEffect(uiState.activeFamily?.id, uiState.currentUserRole, uiState.activeFamily) {
        recipeViewModel.bindWorkspace(uiState.activeFamily, uiState.currentUserRole)
    }

    val workspaceActions = remember(workspaceViewModel) {
        object : WorkspaceShellActions {
            override fun switchWorkspace(familyId: String) = workspaceViewModel.switchWorkspace(familyId)
            override fun createFamily(name: String, description: String, avatarEmoji: String, accentColor: String, onSuccess: () -> Unit) =
                workspaceViewModel.createFamily(name, description, avatarEmoji, accentColor, onSuccess)
            override fun editActiveFamily(name: String, description: String, avatarEmoji: String, accentColor: String, onSuccess: () -> Unit) =
                workspaceViewModel.editActiveFamily(name, description, avatarEmoji, accentColor, onSuccess)
            override fun createInvitation(inviteeEmail: String, role: FamilyRole, onCreated: (FamilyInvitation) -> Unit) =
                workspaceViewModel.createInvitation(inviteeEmail, role, onCreated)
            override fun revokeInvitation(invitation: FamilyInvitation) = workspaceViewModel.revokeInvitation(invitation)
            override fun lookupInvitationCode(code: String) = workspaceViewModel.lookupInvitationCode(code)
            override fun clearLookedUpInvitation() = workspaceViewModel.clearLookedUpInvitation()
            override fun acceptInvitation(invitation: FamilyInvitation, onJoined: () -> Unit) =
                workspaceViewModel.acceptInvitation(invitation, onJoined)
            override fun rejectInvitation(invitation: FamilyInvitation) = workspaceViewModel.rejectInvitation(invitation)
            override fun changeMemberRole(member: FamilyMember, newRole: FamilyRole) =
                workspaceViewModel.changeMemberRole(member, newRole)
            override fun removeMember(member: FamilyMember) = workspaceViewModel.removeMember(member)
            override fun leaveActiveWorkspace() = workspaceViewModel.leaveActiveWorkspace()
            override fun transferOwnership(newOwner: FamilyMember) = workspaceViewModel.transferOwnership(newOwner)
            override fun deleteSoleOwnerWorkspace() = workspaceViewModel.deleteSoleOwnerWorkspace()
            override fun savePreferences(displayName: String, unitSystem: String, themeMode: String) =
                workspaceViewModel.savePreferences(displayName, unitSystem, themeMode)
            override fun saveDietaryPreferences(
                dietaryTags: List<String>,
                allergens: List<String>,
                extendedPrefs: ExtendedUserPreferences,
            ) {
                val currentProfile = workspaceViewModel.uiState.value.profile
                workspaceViewModel.saveExtendedPreferences(extendedPrefs)
                workspaceViewModel.savePreferences(
                    displayName = currentProfile?.displayName?.ifBlank { "Family Chef" } ?: "Family Chef",
                    unitSystem = currentProfile?.unitSystem ?: "metric",
                    themeMode = currentProfile?.themeMode ?: "system",
                    dietaryTags = dietaryTags,
                    allergens = allergens,
                )
            }
            override fun saveExtendedPreferences(extendedPrefs: ExtendedUserPreferences) =
                workspaceViewModel.saveExtendedPreferences(extendedPrefs)
            override fun clearMessages() = workspaceViewModel.clearMessages()
        }
    }

    val recipeActions = remember(recipeViewModel) {
        object : RecipeShellActions {
            override fun selectRecipe(recipeId: String?) = recipeViewModel.selectRecipe(recipeId)
            override fun updateFilter(transform: (RecipeFilterState) -> RecipeFilterState) =
                recipeViewModel.updateFilter(transform)
            override fun resetFilters() = recipeViewModel.resetFilters()
            override fun setSortOption(option: RecipeSortOption) = recipeViewModel.setSortOption(option)
            override fun toggleViewMode() = recipeViewModel.toggleViewMode()
            override fun loadMoreRecipes() = recipeViewModel.loadMoreRecipes()
            override fun saveRecipe(
                existingRecipe: Recipe?,
                input: RecipeDraftInput,
                pendingMedia: List<PendingMediaUpload>,
                removedMediaIds: List<String>,
                onSaved: (String) -> Unit,
            ) = recipeViewModel.saveRecipe(existingRecipe, input, pendingMedia, removedMediaIds, onSaved)
            override fun deleteRecipe(recipe: Recipe) = recipeViewModel.deleteRecipe(recipe)
            override fun restoreVersion(recipe: Recipe, version: RecipeVersion) =
                recipeViewModel.restoreVersion(recipe, version)
            override fun toggleFavorite(recipe: Recipe) = recipeViewModel.toggleFavorite(recipe)
            override fun createCollection(name: String, description: String, emoji: String, accentColor: String) =
                recipeViewModel.createCollection(name, description, emoji, accentColor)
            override fun updateCollection(collection: RecipeCollection, name: String, description: String, emoji: String, accentColor: String) =
                recipeViewModel.updateCollection(collection, name, description, emoji, accentColor)
            override fun deleteCollection(collection: RecipeCollection) = recipeViewModel.deleteCollection(collection)
            override fun toggleRecipeInCollection(collection: RecipeCollection, recipeId: String) =
                recipeViewModel.toggleRecipeInCollection(collection, recipeId)
            override fun reorderCollectionRecipe(collection: RecipeCollection, fromIndex: Int, toIndex: Int) =
                recipeViewModel.reorderCollectionRecipe(collection, fromIndex, toIndex)
            override fun addIngredientsToShoppingList(recipe: Recipe, targetServings: Double, onAdded: () -> Unit) =
                recipeViewModel.addIngredientsToShoppingList(recipe, targetServings, onAdded)
            override fun addProposedShoppingItems(items: List<AiShoppingProposalItem>, onAdded: () -> Unit) =
                recipeViewModel.addProposedShoppingItems(items, onAdded)
            override fun toggleShoppingItem(item: ShoppingItem) = recipeViewModel.toggleShoppingItem(item)
            override fun deleteShoppingItem(item: ShoppingItem) = recipeViewModel.deleteShoppingItem(item)
            override fun clearCheckedShoppingItems() = recipeViewModel.clearCheckedShoppingItems()
            override fun logRecipeShared(recipe: Recipe) = recipeViewModel.logRecipeShared(recipe)
            override fun clearMessages() = recipeViewModel.clearMessages()
        }
    }

    FamilyFeastAppShell(
        uiState = uiState,
        recipeUiState = recipeUiState,
        aiViewModel = aiViewModel,
        smartKitchenViewModel = smartKitchenViewModel,
        cookModeViewModel = cookModeViewModel,
        workspaceActions = workspaceActions,
        recipeActions = recipeActions,
        isGuestMode = false,
        isSigningIn = false,
        onSignInWithGoogle = null,
        onSignOut = onSignOut,
        authProviderLabel = authProviderLabel,
        isEmailVerified = isEmailVerified,
        isEmailPasswordAccount = isEmailPasswordAccount,
        account = account,
    )
}

@Composable
private fun GuestAppShell(
    guestViewModel: GuestSessionViewModel,
    aiViewModel: AiAssistantViewModel,
    smartKitchenViewModel: SmartKitchenViewModel,
    cookModeViewModel: CookModeViewModel,
    isSigningIn: Boolean,
    onSignInWithGoogle: () -> Unit,
    onExitGuestMode: () -> Unit,
) {
    val uiState by guestViewModel.workspaceUiState.collectAsStateWithLifecycle()
    val recipeUiState by guestViewModel.recipeUiState.collectAsStateWithLifecycle()

    val workspaceActions = remember(guestViewModel) {
        object : WorkspaceShellActions {
            override fun switchWorkspace(familyId: String) = guestViewModel.switchWorkspace(familyId)
            override fun createFamily(name: String, description: String, avatarEmoji: String, accentColor: String, onSuccess: () -> Unit) =
                guestViewModel.createFamily(name, description, avatarEmoji, accentColor, onSuccess)
            override fun editActiveFamily(name: String, description: String, avatarEmoji: String, accentColor: String, onSuccess: () -> Unit) =
                guestViewModel.editActiveFamily(name, description, avatarEmoji, accentColor, onSuccess)
            override fun createInvitation(inviteeEmail: String, role: FamilyRole, onCreated: (FamilyInvitation) -> Unit) =
                guestViewModel.showCloudOnlyNotice()
            override fun revokeInvitation(invitation: FamilyInvitation) = guestViewModel.showCloudOnlyNotice()
            override fun lookupInvitationCode(code: String) = guestViewModel.showCloudOnlyNotice()
            override fun clearLookedUpInvitation() = guestViewModel.clearLookedUpInvitation()
            override fun acceptInvitation(invitation: FamilyInvitation, onJoined: () -> Unit) =
                guestViewModel.showCloudOnlyNotice()
            override fun rejectInvitation(invitation: FamilyInvitation) = guestViewModel.showCloudOnlyNotice()
            override fun changeMemberRole(member: FamilyMember, newRole: FamilyRole) =
                guestViewModel.showCloudOnlyNotice()
            override fun removeMember(member: FamilyMember) = guestViewModel.showCloudOnlyNotice()
            override fun leaveActiveWorkspace() = guestViewModel.showCloudOnlyNotice()
            override fun transferOwnership(newOwner: FamilyMember) = guestViewModel.showCloudOnlyNotice()
            override fun deleteSoleOwnerWorkspace() = guestViewModel.deleteSoleOwnerWorkspace()
            override fun savePreferences(displayName: String, unitSystem: String, themeMode: String) =
                guestViewModel.savePreferences(displayName, unitSystem, themeMode)
            override fun saveDietaryPreferences(
                dietaryTags: List<String>,
                allergens: List<String>,
                extendedPrefs: ExtendedUserPreferences,
            ) {
                val currentProfile = guestViewModel.workspaceUiState.value.profile
                guestViewModel.saveExtendedPreferences(extendedPrefs)
                guestViewModel.savePreferences(
                    displayName = currentProfile?.displayName?.ifBlank { "Guest Chef" } ?: "Guest Chef",
                    unitSystem = currentProfile?.unitSystem ?: "metric",
                    themeMode = currentProfile?.themeMode ?: "system",
                    dietaryTags = dietaryTags,
                    allergens = allergens,
                )
            }
            override fun saveExtendedPreferences(extendedPrefs: ExtendedUserPreferences) =
                guestViewModel.saveExtendedPreferences(extendedPrefs)
            override fun clearMessages() = guestViewModel.clearMessages()
        }
    }

    val recipeActions = remember(guestViewModel) {
        object : RecipeShellActions {
            override fun selectRecipe(recipeId: String?) = guestViewModel.selectRecipe(recipeId)
            override fun updateFilter(transform: (RecipeFilterState) -> RecipeFilterState) =
                guestViewModel.updateFilter(transform)
            override fun resetFilters() = guestViewModel.resetFilters()
            override fun setSortOption(option: RecipeSortOption) = guestViewModel.setSortOption(option)
            override fun toggleViewMode() = guestViewModel.toggleViewMode()
            override fun loadMoreRecipes() = guestViewModel.loadMoreRecipes()
            override fun saveRecipe(
                existingRecipe: Recipe?,
                input: RecipeDraftInput,
                pendingMedia: List<PendingMediaUpload>,
                removedMediaIds: List<String>,
                onSaved: (String) -> Unit,
            ) = guestViewModel.saveRecipe(existingRecipe, input, pendingMedia, removedMediaIds, onSaved)
            override fun deleteRecipe(recipe: Recipe) = guestViewModel.deleteRecipe(recipe)
            override fun restoreVersion(recipe: Recipe, version: RecipeVersion) =
                guestViewModel.restoreVersion(recipe, version)
            override fun toggleFavorite(recipe: Recipe) = guestViewModel.toggleFavorite(recipe)
            override fun createCollection(name: String, description: String, emoji: String, accentColor: String) =
                guestViewModel.createCollection(name, description, emoji, accentColor)
            override fun updateCollection(collection: RecipeCollection, name: String, description: String, emoji: String, accentColor: String) =
                guestViewModel.updateCollection(collection, name, description, emoji, accentColor)
            override fun deleteCollection(collection: RecipeCollection) = guestViewModel.deleteCollection(collection)
            override fun toggleRecipeInCollection(collection: RecipeCollection, recipeId: String) =
                guestViewModel.toggleRecipeInCollection(collection, recipeId)
            override fun reorderCollectionRecipe(collection: RecipeCollection, fromIndex: Int, toIndex: Int) =
                guestViewModel.reorderCollectionRecipe(collection, fromIndex, toIndex)
            override fun addIngredientsToShoppingList(recipe: Recipe, targetServings: Double, onAdded: () -> Unit) =
                guestViewModel.addIngredientsToShoppingList(recipe, targetServings, onAdded)
            override fun addProposedShoppingItems(items: List<AiShoppingProposalItem>, onAdded: () -> Unit) =
                guestViewModel.addProposedShoppingItems(items, onAdded)
            override fun toggleShoppingItem(item: ShoppingItem) = guestViewModel.toggleShoppingItem(item)
            override fun deleteShoppingItem(item: ShoppingItem) = guestViewModel.deleteShoppingItem(item)
            override fun clearCheckedShoppingItems() = guestViewModel.clearCheckedShoppingItems()
            override fun logRecipeShared(recipe: Recipe) = guestViewModel.logRecipeShared(recipe)
            override fun clearMessages() = guestViewModel.clearMessages()
        }
    }

    FamilyFeastAppShell(
        uiState = uiState,
        recipeUiState = recipeUiState,
        aiViewModel = aiViewModel,
        smartKitchenViewModel = smartKitchenViewModel,
        cookModeViewModel = cookModeViewModel,
        workspaceActions = workspaceActions,
        recipeActions = recipeActions,
        isGuestMode = true,
        isSigningIn = isSigningIn,
        onSignInWithGoogle = onSignInWithGoogle,
        onSignOut = onExitGuestMode,
    )
}
