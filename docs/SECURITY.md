# Family Feast — Security & Authorization Controls

## 1. Zero-Trust Default-Deny Architecture

- **Global Catch-All**: `firestore.rules` declares `match /{document=**} { allow read, write: if false; }` so any undeclared collection or path is denied by default.
- **PostgreSQL Equivalent**: Every table in `supabase/migrations/0001_phase2_auth_workspaces.sql` enables `ENABLE ROW LEVEL SECURITY` and `FORCE ROW LEVEL SECURITY` with explicit least-privilege policies.
- **No Hardcoded Secrets**: `app/google-services.json` and Android `BuildConfig` are isolated; `.env.example` contains only commented placeholders for the web reference track.

---

## 2. Threat Model & Verified Controls

| Threat | Mitigation Implemented | Verification |
|---|---|---|
| Unauthenticated reads/writes | Every rule requires `request.auth != null`; UI gates authenticated shell behind `Firebase.auth.currentUser != null` | Verified in `firestore.test.js` Test 1 |
| Cross-user PII / profile exposure | `/users/{uid}` denies `list` completely (`allow list: if false`) and restricts `get/create/update/delete` strictly to `request.auth.uid == userId` | Verified in `firestore.test.js` Test 2 |
| Cross-family data leakage | `/families/{familyId}` restricts reads to `request.auth.uid in existing().memberUids`; unfiltered `collection("families").get()` fails; Workspace Switcher wipes scoped `StateFlow` lists before loading new family | Verified in `firestore.test.js` Test 3 & `WorkspaceViewModel.kt` |
| Self-privilege escalation via invite | `members` create rule cross-verifies `get(/invitations/{inviteId}).data.role == incoming().role` and restricts invite roles to `['editor', 'viewer']` (never `'owner'`) | Verified in `firestore.test.js` Test 5 |
| Invitation replay or post-expiry reuse | Terminal State Lock requires `existing().status == 'pending'`; acceptance requires `existing().expiresAt > request.time` and atomically transitions status to `'accepted'` | Verified in `firestore.test.js` Tests 5 & 6 |
| Email spoofing on targeted invitations | Targeted invites require `request.auth.token.email_verified == true` and case-insensitive match on `request.auth.token.email` | Verified in `firestore.test.js` Test 5 |
| Unauthorized RBAC mutations (Editor/Viewer acting as Owner) | Family edits, role changes, member removals, ownership transfers, and invite creation/revocation require `ownerId == request.auth.uid` on the server | Verified in `firestore.test.js` Test 7 |
| Audit log tampering | `/families/{familyId}/activityLogs` sets `allow update, delete: if false` | Verified in `firestore.test.js` Test 8 |
| Timestamp spoofing & schema pollution | Strict `keys().hasOnly(...)`, `diff().affectedKeys().hasOnly(...)`, immutable `createdAt`/`userId`, and `<= request.time` timestamp checks | Verified in `firestore.test.js` Test 2 |
| Query cost amplification (Pillar 8) | Zero `get()`/`exists()` calls inside any `allow list` rule | Static audit of `firestore.rules` |
| Client credential / token leakage | `Prohibited Pattern Scan` verified 0 occurrences of `signInAnonymously`, `signInWithEmailAndPassword`, hardcoded OAuth client IDs, or parameterless `Firebase.firestore` | Executed via `grep` across `app/src/main` |
| Play Integrity / App Check | `configureAppCheck(this, intent)` runs before any Firebase call in `MainActivity.onCreate()` | `AppCheckInit.kt` + `MainActivity.kt` |
| Phase 5 Pantry negative-stock corruption | Standard adjustments reject `quantity < 0` in Repository, Firestore Rules, and PostgreSQL CHECK; only Owner with explicit `adminNegativeOverride == true` can record an audited negative correction | Verified in `firestore.test.js` Test 16 & `SmartKitchenPhase5EngineTest.kt` |
| Phase 5 Viewer write escalation & cross-family access | `mealPlans`, `mealPlanItems`, `shoppingLists`, `shoppingLists/items`, `pantryItems`, and `leftoverItems` enforce `isEditorOrOwnerOfThisFamily()` on write and `isMemberOfThisFamily()` on read | Verified in `firestore.test.js` Test 15 |
| Phase 5 Audit ledger tampering | `pantryTransactions`, `shoppingHistory`, and `automationEvents` enforce `allow update, delete: if false` | Verified in `firestore.test.js` Test 16 |
| Phase 5 Private notification preferences exposure | `/notificationPreferences/{targetUid}` enforces `targetUid == request.auth.uid` and `allow list: if false` (even Owners cannot read another member's private alert prefs) | Verified in `firestore.test.js` Test 16 |

