# FAMILY FEAST — PHASE 6 IMPLEMENTATION PLAN
## Interactive Cooking Experience & Smart Cook Mode

> **Date:** November 28, 2026  
> **Scope:** Full-screen Interactive Cook Mode, Ingredient Preparation Checklist, Timestamp-Accurate Multi-Timer Engine, Persistent & Recoverable Cooking Sessions (anti-stale-device), Hands-Free Voice Control + Text Fallback, Contextual AI Cooking Assistant, Serving Adjustment with Nonlinear Warnings, Screen Wake Lock Lifecycle, Cooking History, Family Security & Automated Verification.  
> **Deployment Constraint:** Local emulator & unit/Robolectric verification ONLY (`Do not deploy.`).

---

## 1. Pre-Implementation Audit Findings (Phases 1–5)

| Phase | Audit Check | Result | Notes |
| :--- | :--- | :---: | :--- |
| **Phase 1** | Design System, `Lexend` font, dark/light themes, edge-to-edge insets | **PASS** | All Phase 6 screens inherit `FamilyFeastTheme` and `FamilyFeastThemeTokens`. |
| **Phase 2** | Auth (Google Sign-In + Guest Mode), Multi-Family Workspaces, RBAC | **PASS** | All family roles (`OWNER`, `EDITOR`, `VIEWER`) may cook published recipes and persist their own sessions; cross-family isolation strictly enforced. |
| **Phase 3** | Recipe CRUD, ingredients/steps/media, `RecipeEngine.scaleQuantity`, basic `CookModeScreen` | **PASS** | Existing basic single-timer `CookModeScreen` in `CollectionsAndCookModeScreens.kt` lacks entry overview, ingredient prep checklist, multi-timers, timestamp accuracy, session persistence, voice commands, AI assistant, and cooking history. Phase 6 upgrades it cleanly while preserving `CollectionsScreen` and `ShoppingListSheet`. |
| **Phase 4** | Firebase AI Logic (`FirebaseGeminiAiProvider`), `VoiceInputController`, `RECORD_AUDIO` permission | **PASS** | `VoiceInputController` and `FirebaseGeminiAiProvider` are modular and directly reusable for Cook Mode voice commands and contextual cooking Q&A. |
| **Phase 5** | Smart Kitchen Hub, Pantry Ledger, Shopping System, Meal Planner, 16/16 Rules & 46/46 Tests | **PASS** | Optional user-approved post-cook pantry consumption hooks cleanly into `SmartKitchenViewModel` without ever auto-deducting stock. |
| **Manifest** | Hardware permissions (`RECORD_AUDIO`, `VIBRATE`, `POST_NOTIFICATIONS`) | **ACTION** | `RECORD_AUDIO` is already declared. Add `VIBRATE` (normal) and `POST_NOTIFICATIONS` (optional runtime on Android 13+) for timer alerts; `FLAG_KEEP_SCREEN_ON` requires zero permissions. |

---

## 2. Database & Security Architecture (Track A Firestore + Track B PostgreSQL)

### 2.1 New Collections / Tables (Non-Destructive; Never Duplicates Recipes)
1. **`cookingSessions` (`cooking_sessions` + `cooking_session_progress`)**:
   - References `recipeId` and `familyId` without duplicating recipe records.
   - Tracks `status` (`preparing`, `cooking`, `paused`, `completed`, `abandoned`), `currentStepIndex`, `completedStepIndices`, `skippedStepIndices`, `totalSteps`, `baseServings`, `adjustedServings`, `startedAtEpochMs`, `pausedAtEpochMs`, `accumulatedPauseMs`, `completedAtEpochMs`, `preparedIngredientIds`, `unavailableIngredientIds`, `ingredientOverridesJson`, `revision` (monotonic counter), `deviceId`, `notesSummary`.
   - **Anti-Stale-Overwrite Protection:** Firestore rules enforce `incoming.revision >= existing.revision` and repository/engine merges reject incoming remote snapshots with lower revision or older timestamps.
2. **`cookingSessions/{sessionId}/timers/{timerId}` (`cooking_timers`)**:
   - Stores reliable epoch timestamps (`startedAtEpochMs`, `targetEndEpochMs`, `remainingSecondsAtPause`, `durationSeconds`, `status`) rather than continuously writing countdown ticks to the database.
3. **`cookingSessions/{sessionId}/notes/{noteId}` (`cooking_session_notes`)**:
   - Stores step-linked or session completion notes authored by the cooking member.

### 2.2 Authorization & RLS
- Unauthenticated access denied across all collections/tables.
- Family membership required (`isMemberOfThisFamily()`) to read family cooking history.
- Any family member (including `VIEWER`) may create, update, pause, resume, and complete **their own** cooking sessions (`userId == request.auth.uid`) for published recipes, manage their own timers, and append their own session notes.
- Cross-user tampering and cross-family moves (`familyId` mutation) are strictly rejected.

---

## 3. Core Engineering Modules

1. **`Phase6Models.kt`**: Typed models for `CookingSession`, `CookingTimer`, `CookingSessionNote`, `ScaledIngredientDisplay`, `CookVoiceCommand`, `CookAssistantMessage`, `WakeLockStatus`, `CookModeStage`.
2. **`CookModeEngine.kt`**:
   - Timestamp-accurate multi-timer math (resilient to background suspension).
   - Serving adjustment with original vs adjusted separation + nonlinear/ambiguous unit warnings.
   - Deterministic 9-command voice parser (`next`, `previous`, `repeat`, `start timer`, `pause timer`, `resume timer`, `read ingredients`, `time remaining`, `exit cook mode`) + AI question fallback.
   - Anti-stale-device session conflict resolver.
   - Contextual Cook Mode AI prompt & food-safety honesty guardrails.
3. **`CookingSessionRepository.kt` + `ActiveWorkspaceStore.kt`**:
   - Dual-layer persistence: Jetpack DataStore local snapshot for instant offline recovery + Cloud Firestore sync for multi-device family cooking history.
4. **`CookModeHardwareHelpers.kt`**:
   - Lifecycle-aware Android `TextToSpeech`, `ToneGenerator`/vibrator/optional notification timer alerts, and Activity `FLAG_KEEP_SCREEN_ON` wake lock manager with background release & resume reacquisition.
5. **`CookModeViewModel.kt`**:
   - End-to-end orchestration of Entry -> Prep -> Active Cooking -> Completion -> History, multi-timer ticker, voice commands, mic permission denial handling, AI cooking Q&A, and opt-in pantry consumption.
6. **Modular Jetpack Compose UI**:
   - `CookModeEntryAndPrepScreens.kt`: Entry overview + Ingredient Prep Checklist.
   - `CookModeActiveScreen.kt`: Immersive distraction-free full-screen Cook Mode with wet-hands-friendly `56.dp+` controls, step jumper, live multi-timer bar, wake lock status indicator, and accidental-exit guard.
   - `CookModeOverlaysAndHistory.kt`: Multi-Timer Panel, Voice Control Panel (with full text command fallback), AI Cooking Assistant Panel, Completion Screen, and Cooking History Screen.

---

## 4. Verification Plan (All 20 Scenarios)
- **Firestore Rules Emulator (`firestore.test.js`):** Add Tests 17–18 covering cooking sessions, monotonic `revision` anti-stale-overwrite guard, timers, notes, Viewer cooking access, cross-user tamper denial, and cross-family isolation.
- **JVM Unit Suite (`CookModePhase6EngineTest.kt`):** Verify serving math + nonlinear warnings, timestamp-based multi-timer accuracy across simulated suspension, all 9 voice commands, stale-device rejection, offline/local recovery, AI prompt grounding & safety, recipe immutability, and family isolation.
- **Robolectric Compose UI Suite (`Phase6UiRobolectricTest.kt`):** Verify Entry Overview, Ingredient Prep Checklist, Full-Screen Cook Mode navigation/skip/repeat/exit guard, Multi-Timer panel, Voice control & mic-denial fallback, AI Cooking Assistant, Wake Lock status badge, Completion screen, and Cooking History on compact mobile screen (`w411dp-h915dp`).
- **Build Gate:** `compile_applet` + `gradle :app:testDebugUnitTest` + `firestore.test.js` 100% green, with zero production deployment.
