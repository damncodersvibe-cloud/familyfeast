# Family Feast — Modular AI Architecture (`AI_ARCHITECTURE.md`)

## 1. Dual-Track Execution Architecture
- **Track A (Live Native Android)**: Powered by **Firebase AI Logic (`Firebase.ai`)** with `gemini-3.8-flash` and Firebase **App Check** (`configureAppCheck`). Zero client API keys exist in the APK.
- **Track B (Web / Server Reference)**: Replaceable via the `AiProvider` interface to target a server-side OpenAI proxy backed by PostgreSQL/Supabase (`supabase/migrations/0003_phase4_ai_agent.sql`).

## 2. Module Separation (`/app/src/main/java/com/example/ai/`)
| File | Responsibility |
| --- | --- |
| `AiModels.kt` | Strict domain models (`FieldProvenance`, `AiRecipeDraft`, `AiProposedAction`, `AiMealSuggestion`, `AiToolCallRequest`, `AiConversationRecord`, `AiMessageRecord`, `AiUsageLogRecord`, `AiActionLogRecord`, `PantryItem`, `AiStructuredTurnOutput`). |
| `AiPromptAndContext.kt` | `AiPromptManager` (versioned prompt `v4.0-family-feast`, untrusted input delimiters, allergy rules, tool specs) and `AiContextBuilder` (active-family RBAC scoping + rolling 10-turn context window & condensation). |
| `AiProvider.kt` | Replaceable `AiProvider` interface, `AiModelConfig`, `AiRateLimiter`, `AiResponseValidator` (strict JSON parser + automatic allergy disclaimer safety net), and live `FirebaseGeminiAiProvider` with enforced `Schema.obj(...)` JSON response schema, 60s timeout, cooperative cancellation, and 1 transient retry. |
| `AiToolRegistry.kt` | Allow-listed 12-tool execution engine with role checks, active-family filtering, explicit confirmation gates, `mergeDraftPreservingManualEdits`, and immutable audit log emission. |
| `AiRepository.kt` | Dual-mode persistence: Cloud Firestore (bound to the provisioned named database ID `R.string.firestore_database_id`) and zero-Firestore local in-memory Guest Mode. |
| `VoiceInputController.kt` | Lifecycle-aware Android `SpeechRecognizer` controller with language selector, partial results, and error-to-fallback mapping. |
| `AiAssistantViewModel.kt` | End-to-end turn orchestrator connecting context binding, rate limiting, provider inference, tool execution, draft lock merging, usage/action logging, and approval callbacks. |

## 3. Data Flow per Turn
1. User enters text, edits a voice transcript, or attaches up to 4 stripped/resized photos.
2. `AiRateLimiter` verifies per-user hourly (30), daily (100), and vision (15) quotas.
3. `AiContextBuilder` assembles an `AuthorizedFamilyContext` strictly scoped to the active `familyId` and `FamilyRole` (filtering out drafts for `Viewer` accounts and excluding PII such as emails/tokens).
4. `AiProvider.generateStructuredTurn` calls `Firebase.ai.generativeModel("gemini-3.8-flash")` with enforced `responseSchema` (`application/json`).
5. `AiResponseValidator` validates the JSON output and guarantees allergy disclaimers whenever allergen keywords appear.
6. `AiToolRegistry` executes any requested allow-listed tools, emitting `AiActionLogRecord` entries.
7. `mergeDraftPreservingManualEdits` updates the live draft without touching locked fields.
8. Messages, conversation metadata, draft JSON, usage logs, and action logs are persisted via `AiRepository`.
