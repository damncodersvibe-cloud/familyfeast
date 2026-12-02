# FAMILY FEAST — PHASE 4 IMPLEMENTATION PLAN (ADVANCED AI KITCHEN AGENT)

> **Phase:** Phase 4 — Advanced AI Kitchen Agent  
> **Status:** `In Execution`  
> **Pre-Implementation Audit Date:** `2026-11-28`

---

## 1. Pre-Implementation Audit (Phases 1–3 Verification)

| Layer | Audited Artifact | Status | Notes |
|---|---|---|---|
| **Phase 1 — Design System & Foundation** | `Theme.kt`, `Color.kt`, `Type.kt`, `FamilyFeastComponents.kt`, custom adaptive icon, bundled fonts | **PASS** | Neon Editorial Kitchen Pop tokens (`HotCoral`, `NeonViolet`, `ElectricLime`, `Tangerine`), Dark/Light/Auto theme switching, edge-to-edge insets verified. |
| **Phase 2 — Auth & Multi-Family Workspaces** | `GoogleAuthHelper.kt`, `FamilyWorkspaceRepository.kt`, `WorkspaceViewModel.kt`, `firestore.rules`, `0001_phase2_auth_workspaces.sql`, Guest Mode (`GuestSessionViewModel.kt`) | **PASS** | Credential Manager Google Sign-In, SHA-256 72h invitations, Owner/Editor/Viewer RBAC, multi-family switcher, zero-Firestore local Guest Mode verified. |
| **Phase 3 — Complete Recipe Management** | `Phase3Models.kt`, `RecipeEngine.kt`, `ImageProcessor.kt`, `RecipeRepository.kt`, `RecipeViewModel.kt`, `RecipeDashboardScreen.kt`, `RecipeEditorScreen.kt`, `RecipeDetailScreen.kt`, `CollectionsAndCookModeScreens.kt`, `0002_phase3_recipes.sql` | **PASS** | Draft/Published CRUD, EXIF-stripped zero-permission Photo Picker, immutable version snapshots & restore, servings scaler, collections, shopping list, Cook Mode verified (`12/12` Firestore rules tests, `20/20` JVM/Robolectric tests). |
| **Firebase AI Logic & App Check Readiness** | `AppCheckInit.kt`, `MainActivity.kt`, `app/build.gradle.kts`, `app/google-services.json`, `firebase_applet_config.xml` | **PASS** | `ProvisionFirebase` executed with `["firestore", "ai_logic"]` on project `gen-lang-client-0029371436`; SHA-1 verified; `configureAppCheck(this, intent)` wired in `MainActivity.onCreate()` with synchronous `.commit()`. |

**Blockers Found:** None. All Phase 1–3 foundations are verified green and preserved intact.

---

## 2. Architecture & Dual-Track AI Provider Strategy

To satisfy zero-secret Android security and replaceable provider architecture:

1. **Replaceable `AiProvider` Interface (`app/src/main/java/com/example/ai/AiProvider.kt`)**:
   - Decouples model inference from conversation orchestration, prompt management, tool execution, and UI.
   - **Live Android Provider (`FirebaseGeminiAiProvider`)**: Uses Firebase AI Logic (`Firebase.ai.generativeModel("gemini-3.8-flash")`) with App Check attestation — zero client-side API keys, strict `Schema.obj(...)` structured JSON outputs (`responseMimeType = "application/json"`), multimodal Vision for handwritten/cookbook/ingredient photographs, `withTimeout(60_000L)`, cooperative `CancellationException` rethrow, and transient retry policy.
   - **Server-Side OpenAI Reference Architecture**: Documented in `docs/AI_ARCHITECTURE.md` & `docs/AI_PROMPTS.md` with identical JSON schema & tool contracts so a backend OpenAI (`gpt-4o` / `gpt-4o-mini`) proxy can drop in behind `AiProvider` with zero UI or domain changes.
2. **Modular AI Package Structure (`com.example.ai`)**:
   - `AiModels.kt`: Provenance tracking (`USER_PROVIDED`, `AI_SUGGESTED`, `EXTRACTED_FROM_IMAGE`, `INFERRED`, `CONFIRMED_BY_USER`), drafts, messages, proposed actions, usage/action logs, pantry items.
   - `AiProvider.kt`: Provider interface, model config, sliding-window rate limiter, `FirebaseGeminiAiProvider`, and strict JSON response validator.
   - `AiPromptAndContext.kt`: Versioned system prompts, `<user_input>` prompt-injection delimiters, authorized family context builder, rolling conversation summarizer.
   - `AiToolRegistry.kt`: All 12 validated application tools with role/membership/input checks, manual-edit-preserving draft merger, and audit log generation.
   - `AiRepository.kt`: Firestore persistence (`/families/{familyId}/aiConversations`, `messages`, `aiDraftRecipes`, `aiUsageLogs`, `aiActionLogs`) + local in-memory Guest Mode fallback.
   - `VoiceInputController.kt`: Android `SpeechRecognizer` with runtime `RECORD_AUDIO` permission handling, language picker, editable transcription review, and text-input fallback.
   - `AiAssistantViewModel.kt`: Full conversation lifecycle, live editable draft state, explicit human approval/rejection gates, retry recovery, and instant workspace-switch isolation.

---

## 3. Database & Security Plan

- **Firestore Security Rules (`/firestore.rules` + `firebase-blueprint.json`)**:
  - `/families/{familyId}/aiConversations/{conversationId}` & `/messages/{messageId}`: Scoped to owning member (`userId == request.auth.uid`) within verified family workspace.
  - `/families/{familyId}/aiDraftRecipes/{draftId}`: Scoped to owning Editor/Owner within active family; immutable `familyId` & `userId`.
  - `/families/{familyId}/aiUsageLogs/{logId}` & `/aiActionLogs/{logId}`: Strictly append-only (`allow update, delete: if false`) per-family audit & cost telemetry.
- **PostgreSQL / Supabase SQL Migration (`/supabase/migrations/0003_phase4_ai_agent.sql`)**:
  - Creates `ai_conversations`, `ai_messages`, `ai_draft_recipes`, `ai_usage_logs`, `ai_action_logs`, and `pantry_items` with foreign keys, indexes, immutable `family_id` triggers, and `FORCE ROW LEVEL SECURITY` policies.

---

## 4. UI & Interaction Plan

- **Entry Points**:
  - Dedicated **AI Chef** tab (`ROUTE_AI`) in `FloatingNavPillBar` and `NavigationRail`.
  - Floating **AI Assistant FAB** on `RecipeDashboardScreen` opening a responsive **Mobile Bottom Sheet** quick assistant (with one-tap expand to full screen).
  - Adaptive **Split Panel** (`>= 720.dp`) showing chat conversation side-by-side with the live editable Recipe Draft & Provenance Preview.
- **Safety & Approval Controls**:
  - Every AI-populated draft field shows its provenance badge and locks automatically on manual edit so subsequent AI turns never overwrite user edits.
  - Explicit **Approve** / **Reject** cards for saving drafts, publishing recipes, adding shopping list items, and saving long-term family preferences.

---

## 5. Verification Plan

1. **Firestore Security Rules Tests (`firestore.test.js`)**: Verify user+family conversation isolation, cross-family denial, Viewer role enforcement, and append-only AI usage/action logs against the Firestore Emulator.
2. **Unit & Robolectric Tests (`AiPhase4EngineTest.kt`, `Phase4UiRobolectricTest.kt`)**: Cover all 22 Phase 4 workflows (conversational creation, missing-info follow-up, manual edit preservation, photo OCR & uncertainty handling, voice transcription review, all 12 tools, approve/reject actions, provider errors & malformed JSON recovery, family isolation, RBAC, and rate limits).
3. **Build Verification**: `compile_applet` + `gradle :app:testDebugUnitTest`.
