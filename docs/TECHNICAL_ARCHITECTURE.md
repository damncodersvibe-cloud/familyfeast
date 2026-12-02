# FAMILY FEAST — TECHNICAL ARCHITECTURE

> **Document Status:** `Approved (Discovery Baseline)`  
> **Implementation Status:** `Planned`  
> **Architectural Style:** Dual-Track Unified Domain — **Native Android MVVM + Clean Architecture (Firebase)** & **Next.js Modular Monolith Reference (Supabase + PostgreSQL + OpenAI)**

---

## 1. Architecture Philosophy & Style Decision

### Evaluation: Modular Monolith vs. Microservices
We explicitly **reject microservices** for Family Feast. Introducing distributed service meshes, message brokers, and independent deployment pipelines for a solo developer (or small 3-person team) creates massive operational drag with zero product benefit at household scale.

Instead, we adopt:
1. **Android Track (Active AI Studio Workspace)**: **Single-module Clean MVVM Architecture** organized strictly by feature domain (`auth`, `family`, `recipes`, `ai_agent`, `shopping`, `planner`, `pantry`, `cook_mode`, `settings`) backed by managed serverless Firebase services (Auth, Named Firestore DB, Firebase AI Logic + App Check).
2. **Next.js Web/PWA Track (Reference Architecture)**: **Modular Monolith** inside a single Next.js (App Router) TypeScript repository with strict domain service boundaries (`src/modules/*`), Server Actions / Route Handlers for validated backend logic, Supabase (Auth + PostgreSQL RLS + Storage + Realtime), server-side OpenAI orchestration, and lightweight cron-triggered background jobs.

Both tracks share an **identical domain schema, role permission matrix, AI safety contract, and UX system**.

---

## 2. High-Level System Architecture

```mermaid
flowchart TB
    subgraph AndroidTrack["Track A: Native Android App (Jetpack Compose + Material 3)"]
        AUI["Compose UI Layer<br/>Adaptive NavBar/Rail + Edge-to-Edge"]
        AVM["ViewModels + StateFlow<br/>UiState Sealed Interfaces"]
        AREP["Domain Repositories<br/>Strict Family Scoping & Validation"]
        AUI --> AVM --> AREP
    end

    subgraph FirebaseCloud["Firebase Serverless Backend (Track A)"]
        FAUTH["Firebase Auth<br/>Credential Manager Google Sign-In"]
        FFIRE["Named Cloud Firestore DB<br/>Family Rules + Offline Persistence"]
        FAI["Firebase AI Logic + App Check<br/>gemini-3.8-flash (Streaming + Vision + Schema.obj)"]
        AREP --> FAUTH
        AREP --> FFIRE
        AREP --> FAI
    end

    subgraph WebTrack["Track B: Next.js Web / PWA Modular Monolith (Reference)"]
        WUI["Next.js App Router (RSC + Client Islands)<br/>Tailwind CSS + Motion + PWA Service Worker"]
        WAPI["Next.js Server Actions & Route Handlers<br/>Zod Validation + Auth Middleware + Rate Limit"]
        WSVC["Domain Services<br/>Family / Recipe / Shopping / AI Orchestrator / Automation"]
        WUI --> WAPI --> WSVC
    end

    subgraph SupabaseOpenAI["Supabase + OpenAI Backend (Track B)"]
        SAUTH["Supabase Auth (JWT)"]
        SPG["PostgreSQL + Row Level Security<br/>23 Normalized Tables"]
        SSTOR["Supabase Storage (Private Bucket)<br/>Signed URLs"]
        SRT["Supabase Realtime<br/>Shopping List Sync"]
        SOAI["OpenAI API (Server-Side Only)<br/>gpt-4o-mini / gpt-4o / Whisper"]
        SCRON["Scheduled Job Trigger<br/>Automation Worker"]
        WSVC --> SAUTH
        WSVC --> SPG
        WSVC --> SSTOR
        WUI -.-> SRT
        WSVC --> SOAI
        SCRON --> WSVC
    end
```

---

## 3. Technology Stack Evaluation & Rationale

| Concern | Track A: Native Android | Track B: Next.js Web/PWA Reference | Rationale |
| :--- | :--- | :--- | :--- |
| **UI Framework** | Kotlin + Jetpack Compose + Material 3 | Next.js (App Router) + React + TypeScript | Type-safe declarative UI on both platforms; Compose excels for native kitchen ergonomics (WakeLock, haptic checkoffs, Photo Picker); Next.js excels for instant shareable invite links and desktop meal planning. |
| **Styling & Motion** | Custom M3 `ColorScheme`, bundled Google Fonts, Compose `spring()` | Tailwind CSS + Motion | Shared design tokens (Warm Cream, Deep Ink, Hot Coral, Electric Lime, Neon Violet, Tangerine) guarantee visual consistency. |
| **Authentication** | Firebase Auth + Jetpack Credential Manager (`GetSignInWithGoogleOption`) | Supabase Auth (Email/Pass, Magic Link, Google OAuth) | Managed, audited authentication with zero custom password hashing risk; no anonymous auth fallback permitted. |
| **Database** | Cloud Firestore (Named DB via `R.string.firestore_database_id`) | PostgreSQL (Supabase) + Row Level Security | PostgreSQL delivers relational integrity, full-text search, and SQL RLS for the web monolith; Firestore delivers instant real-time snapshots and built-in offline persistence for Android. |
| **Media & Photos** | Zero-permission Android Photo Picker (`PickVisualMedia`) + private cloud storage | HTML5 Capture + Supabase Private Storage + Signed URLs | Avoids intrusive storage permissions (Play Policy compliant) and protects family photos from public URL scraping. |
| **AI Engine** | Firebase AI Logic (`gemini-3.8-flash` default; `gemini-3.5-flash-lite` fast tasks) + App Check | OpenAI API (`gpt-4o-mini` fast/structured; `gpt-4o` dense handwritten OCR; Whisper audio) | Zero client-exposed API keys on both platforms (App Check attestation on Android; server-only `process.env` on Next.js). |
| **Testing** | JUnit 4, Coroutines Test, Robolectric, `@firebase/rules-unit-testing` (Node) | Vitest (unit/integration), Playwright (E2E), PostgreSQL RLS SQL tests | Fast local feedback loops + automated security rule verification before every deployment. |

---

## 4. Layer-by-Layer Architecture Design

### 4.1 Frontend Architecture
- **Android (Jetpack Compose)**:
  - Single-Activity (`MainActivity`) initializing `configureAppCheck(this, intent)` strictly before `setContent` or ViewModels, calling `enableEdgeToEdge()`, and gating the entire navigation graph behind authenticated state (`if (user == null) AuthScreen() else key(user.uid) { MainNavHost(...) }`).
  - Type-safe `@Serializable` routes in Navigation Compose.
  - Adaptive navigation: `NavigationBar` on Compact screens, `NavigationRail` + List-Detail split panes on Medium/Expanded tablets and foldables.
  - Strict unidirectional data flow: UI renders `StateFlow<UiState>` collected via `collectAsStateWithLifecycle()`.
- **Web/PWA (Next.js App Router)**:
  - React Server Components (RSC) fetch initial family-scoped data with authenticated server Supabase client (minimal client JS bundle).
  - Interactive islands (AI Chef Drawer, Shopping Checklist, Recipe Editor, Cook Mode) use client state synced via Server Actions and Supabase Realtime channels.
  - PWA manifest + Service Worker (`next-pwa` / Serwist) caching app shell and viewed recipes in IndexedDB for offline kitchen and grocery-store reading (Phase 6/9).

### 4.2 Backend Architecture
- **Web Modular Monolith Service Boundaries**:
  - `AuthService`: Session verification, profile bootstrapping.
  - `FamilyService`: Transactional family creation, hashed invite lifecycle, RBAC guard helper (`requireFamilyRole(userId, familyId, minRole)`).
  - `RecipeService`: Atomic recipe + ingredients + steps + immutable version snapshot creation, full-text search, serving scaler.
  - `ShoppingService`: Recipe/meal-plan deterministic ingredient aggregator, unit normalizer, aisle classifier, item-level atomic checkoff.
  - `AiOrchestratorService`: Prompt assembly, context window trimming, OpenAI structured output enforcement, validated tool executor (never raw SQL).
  - `AutomationService`: Idempotent cron runner, circuit-breaker failure handling, execution logging.
- **Android Repository & Security Boundary**:
  - Repositories receive the named `FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))` instance via constructor injection.
  - Fail-fast `requireUserId()` on every write; client-side pre-validation mirrors `firestore.rules` 1:1; all mutations wrapped in `try/catch` returning `Result<T>` while re-throwing `CancellationException`.

### 4.3 Database & Storage Architecture
- **PostgreSQL (Web Track)**: 23 normalized tables partitioned by `family_id`, strict Row Level Security enabled on every table (`FORCE ROW LEVEL SECURITY`), composite indexes on `(family_id, created_at)`, `(family_id, status)`, and GIN full-text search index on recipe titles/ingredients/tags.
- **Firestore (Android Track)**: `/families/{familyId}/...` subcollection tree with denormalized `memberUids` and `memberRoles` maps for zero-`get()` high-frequency rule evaluation, paired with `/users/{uid}` private profile/preferences and `/invitations/{tokenHash}`.
- **Media Storage**: Private bucket organized as `families/{family_id}/recipes/{recipe_id}/{media_id}.webp`. Client compresses to ≤1.5 MB and strips EXIF GPS data prior to upload. Server validates MIME type + magic bytes + size ≤10 MB and serves 15-minute signed URLs only to verified family members.

### 4.4 Real-Time & Offline Capabilities
- **Real-Time Subscriptions**:
  - *MVP*: Shopping list items subscribe to real-time changes (Firestore `snapshots()` / Supabase Realtime `postgres_changes` filtered by `shopping_list_id`). Updates operate at individual item granularity (`checked`, `checked_by`, `checked_at`) so two shoppers checking different items simultaneously never overwrite each other.
- **Offline-First Strategy (Phased)**:
  - *MVP*: Native Firestore local cache on Android + clean offline banners on Web.
  - *Phase 6/9*: Full read-only offline cookbook + Cook Mode + queued shopping list checkoffs with deterministic last-write-wins replay on reconnect.

### 4.5 API Design (Next.js Web Reference)
Consistent REST + Server Action conventions using Zod schemas and uniform error envelopes:

```json
{
  "error": {
    "code": "FORBIDDEN_ROLE",
    "message": "Only family editors, admins, or owners can save recipes.",
    "requestId": "req_01J..."
  }
}
```

Core Resource Endpoints:
- `POST /api/families` | `GET /api/families` | `POST /api/families/:familyId/invitations` | `POST /api/invitations/accept`
- `GET/POST /api/families/:familyId/recipes` | `GET/PATCH/DELETE /api/families/:familyId/recipes/:recipeId` | `GET /api/families/:familyId/recipes/:recipeId/versions`
- `GET/POST /api/families/:familyId/shopping-lists` | `POST /api/families/:familyId/shopping-lists/:listId/from-recipe` | `PATCH /api/families/:familyId/shopping-items/:itemId`
- `POST /api/ai/chat` (SSE streaming) | `POST /api/ai/extract-image` | `POST /api/ai/transcribe` | `POST /api/ai/actions/confirm`
- `GET/POST /api/families/:familyId/meal-plans` (P2) | `GET/POST /api/families/:familyId/pantry` (P2) | `GET/POST /api/families/:familyId/automations` (P3)
- `POST /api/internal/cron/automations` (HMAC-verified internal trigger only, P3)

---

## 5. Error Handling, Observability & Recovery

### Error Handling Strategy
- **Typed UI States**: Every async flow uses explicit `Idle | Loading | Streaming | Success | Error(message, retryable)` states. Never swallow exceptions or render fake placeholder recipes on failure.
- **Timeout Policy**: All AI inference calls enforce 30–60s timeouts (`withTimeout(60_000L)` on Android; `AbortSignal.timeout(45_000)` on Web) with friendly retry + "Continue Manually" fallbacks.
- **Structured Database Error Logging**: Android wraps Firestore exceptions via `handleFirestoreError(e, op, path)` JSON diagnostics; Web logs structured JSON with `requestId`, `userId` (hashed/UID only, no PII), `familyId`, and `latencyMs`.

### Observability & Monitoring
- **Application Metrics**: Error rate by endpoint/module, AI latency & token usage per family, photo upload failure rate, automation job success/failure counts.
- **Audit Trail**: All sensitive mutations (`member_invited`, `role_changed`, `recipe_deleted`, `ai_action_confirmed`, `export_requested`) persisted in append-only `activity_logs`.

### Backup, Recovery & Future Scalability
- **Backups**: Automated daily Point-in-Time Recovery (PITR) snapshots in Supabase PostgreSQL / scheduled Cloud Firestore managed exports to a separate backup bucket; quarterly restore drills before GA.
- **Scalability Path**:
  - *0 → 5,000 families*: Single Modular Monolith + Managed Supabase / Firebase handles load effortlessly.
  - *5,000 → 50,000 families*: Add read replicas for full-text search, move media thumbnails to CDN edge transforms, offload heavy batch automations to a dedicated job queue (e.g., Trigger.dev / BullMQ / Cloud Tasks) without rewriting domain services.
