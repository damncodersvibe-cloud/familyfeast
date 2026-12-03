# Family Feast authentication

The Android app uses Jetpack Compose for account screens and Firebase Authentication for account credentials and sessions. The app creates the Firestore profile through the existing workspace repository after sign-in and email verification.

## Firebase setup

- In Firebase Authentication, enable Email/Password for the project in `app/google-services.json`. Firebase applies the project password policy and detects duplicate accounts. Family Feast passes only the registration display name to Firebase's profile update.
- Google uses Credential Manager and the generated `default_web_client_id`. Register the signing certificate fingerprints of each build that will use Google Sign-In in the Firebase project and download the updated Android config.
- Apple uses Firebase's `apple.com` OAuth provider, including recovery of a pending response when Android recreates the activity. Configure Apple and enable the Firebase provider before building with `-Pfamilyfeast.appleSignIn=true`. The button shows an unavailable state in other builds.
- The Email Verification and Password Reset email templates must point to the Firebase-hosted action handler or an equivalent handler configured for the same Firebase project. Use the Firebase password reset template to send the link. The hosted handler verifies the expiring action code and consumes it when the user commits a new password. Family Feast displays the same reset-request confirmation for registered and unknown addresses.
- App Check uses debug attestation for debug builds and the project's production provider for release builds. Register debug tokens only in the Firebase console.

## Android navigation and session behavior

- Signed-out users land on Get Started. **Get Started** opens Create Account, and **Login** opens sign-in. **Continue as Guest** opens the local recipe workspace from Login.
- Verified password accounts and social accounts go to the established family workspace. New users can create a workspace, join with a code, or accept an invitation.
- With **Remember Me** checked, Firebase restores the email account session across app restarts. With it unchecked, Family Feast clears the restored session before opening protected screens on the next fresh process start. The session stays active during activity recreation. This preference never stores the password.
- Settings opens the Logout confirmation. Confirming clears the local active-workspace selection, clears Credential Manager state, and signs out of Firebase on this device. Other devices keep their own sessions.
- The standalone app targets Android. The auth layout caps its width for Android tablets and wide Android windows. The Supabase schemas in this repository are a companion web reference track.

Provider setup and action links are documented in the [Firebase Android password guide](https://firebase.google.com/docs/auth/android/password-auth), [Apple OAuth guide](https://firebase.google.com/docs/auth/android/apple), and [email action handler guide](https://firebase.google.com/docs/auth/custom-email-handler).
