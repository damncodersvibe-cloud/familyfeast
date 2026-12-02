# Family Feast — Authentication Architecture

## 1. Platform Alignment & Honesty Note

This workspace is an **Android (Kotlin + Jetpack Compose)** project provisioned with dedicated **Firebase Authentication + Cloud Firestore Enterprise + Firebase App Check** (`project_id: gen-lang-client-0029371436`).

- **Live Android App**: Uses passwordless **Google Sign-In via Android Jetpack Credential Manager** (`GetSignInWithGoogleOption` for interactive sign-in and `GetGoogleIdOption` for silent session restoration) authenticated against Firebase Auth. Anonymous authentication (`signInAnonymously`) and email/password authentication (`signInWithEmailAndPassword`) are deliberately excluded to match platform Firebase Auth provisioning and maintain zero stored passwords.
- **Web Reference Track (Next.js + Supabase)**: The database schema and PostgreSQL Row Level Security policies in `supabase/migrations/0001_phase2_auth_workspaces.sql` are designed for `auth.users` / Supabase Auth (email/password signup, login, forgot password, password reset, and OAuth) when implementing the companion web client in a dedicated Supabase project.

---

## 2. Android Authentication Flows

### 2.1 Silent Auto Sign-In & Session Persistence
- On app launch (`MainActivity.kt`), `FirebaseAuth.AuthStateListener` observes the persisted Firebase session immediately.
- If no active session exists, `attemptAutoSignIn()` (`app/src/main/java/com/example/data/auth/GoogleAuthHelper.kt`) issues a single `GetGoogleIdOption` request (`filterByAuthorizedAccounts = true`, `autoSelectEnabled = true`) to Android Credential Manager to silently restore an authorized Google account without blocking the user.

### 2.2 Interactive Sign-In / Sign-Up
- Tapping **Continue with Google** on `AuthScreen.kt` invokes `onGoogleSignInClicked()` using `GetSignInWithGoogleOption` with `R.string.default_web_client_id` (generated automatically from `app/google-services.json`, never hardcoded).
- On first sign-in, `FamilyWorkspaceRepository.ensureUserProfile()` automatically provisions `/users/{uid}` with default kitchen preferences (`unitSystem = "metric"`, `themeMode = "dark"`, `activeFamilyId = ""`).

### 2.3 Account & Password Recovery
- Because Google Sign-In delegates credential custody to Google Identity Services, Family Feast never handles or stores raw passwords.
- `AuthScreen.kt` includes an **Account & Password Recovery Help** bottom sheet explaining passwordless sign-in and providing a direct link to Google Account Recovery (`https://accounts.google.com/signin/recovery`).

### 2.4 Protected Routes & User-Scoped Isolation
- `MainActivity.kt` strictly gates all authenticated screens behind `if (currentUser == null) AuthScreen(...) else key(signedInUser.uid) { ... }`.
- `WorkspaceViewModel` is keyed by `uid` (`viewModel(key = signedInUser.uid, factory = ...)`), guaranteeing that switching accounts or signing out disposes prior Firestore listeners and never leaks cross-account state.

### 2.5 Safe Sign-Out (`NonCancellable`)
- `signOutUser()` executes inside `withContext(NonCancellable)` so UI unmounting cannot interrupt teardown:
  1. Clears user-scoped local `ActiveWorkspaceStore` DataStore keys.
  2. Calls `credentialManager.clearCredentialState(ClearCredentialStateRequest())`.
  3. Calls `Firebase.auth.signOut()` and returns to `AuthScreen`.

### 2.6 App Check & Attestation
- `AppCheckInit.kt` invokes `configureAppCheck(this, intent)` as the very first step in `MainActivity.onCreate()` (before `enableEdgeToEdge()`, `setContent`, or any Firebase access), using `PlayIntegrityAppCheckProviderFactory` in production and `DebugAppCheckProviderFactory` only for debug/verification builds.

---

## 3. Error Handling

- `GetCredentialCancellationException` is treated gracefully as user dismissal without alarming error banners.
- Network, token, or Firestore rule errors flow through `FirestoreErrorHandler.kt` (`handleFirestoreError` structured JSON logs + `toFriendlyFirestoreMessage`) and surface in `ErrorBanner` with one-tap dismissal.
