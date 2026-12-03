# Family Feast — Authentication Architecture

## 1. Platform Alignment & Honesty Note

This workspace is an **Android (Kotlin + Jetpack Compose)** project provisioned with dedicated **Firebase Authentication + Cloud Firestore Enterprise + Firebase App Check** (`project_id: gen-lang-client-0029371436`).

- **Live Android app** supports email/password accounts and Google Sign-In. Guest mode keeps data on the device.
- **Web Reference Track (Next.js + Supabase)**: The database schema and PostgreSQL Row Level Security policies in `supabase/migrations/0001_phase2_auth_workspaces.sql` are designed for `auth.users` / Supabase Auth (email/password signup, login, forgot password, password reset, and OAuth) when implementing the companion web client in a dedicated Supabase project.

---

## 2. Android Authentication Flows

### 2.1 Silent Auto Sign-In & Session Persistence
- On app launch (`MainActivity.kt`), `FirebaseAuth.AuthStateListener` observes the persisted Firebase session immediately.
- If no active session exists, `attemptAutoSignIn()` (`app/src/main/java/com/example/data/auth/GoogleAuthHelper.kt`) issues a single `GetGoogleIdOption` request (`filterByAuthorizedAccounts = true`, `autoSelectEnabled = true`) to Android Credential Manager to silently restore an authorized Google account without blocking the user.

### 2.2 Interactive Sign-In / Sign-Up
- Tapping **Continue with Google** on `AuthScreen.kt` invokes `onGoogleSignInClicked()` using `GetSignInWithGoogleOption` with `R.string.default_web_client_id` (generated automatically from `app/google-services.json`, never hardcoded).
- On first sign-in, `FamilyWorkspaceRepository.ensureUserProfile()` automatically provisions `/users/{uid}` with default kitchen preferences (`unitSystem = "metric"`, `themeMode = "dark"`, `activeFamilyId = ""`).

### 2.3 Email Accounts and Password Recovery

- In the Firebase console, enable **Authentication → Sign-in method → Email/Password** for the project configured in `app/google-services.json`.
- Register with an email address and password, open the verification link, and select **I've verified my email** in FamilyFeast. The app refreshes the Firebase session before opening workspace onboarding. The verification screen supports resending the email and signing out.
- **Forgot password?** requests a reset email. The link opens Firebase's hosted password reset page. Return to FamilyFeast and sign in with the new password.
- **Google Account Recovery** remains available for Google Sign-In.

### 2.4 Protected Routes & User-Scoped Isolation
- `MainActivity.kt` routes signed-out users to sign-in or guest mode, unverified password accounts to email verification, and authenticated users to their account workspace.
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
