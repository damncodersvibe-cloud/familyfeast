# FAMILY FEAST — ARCHITECTURE & PRODUCT DECISIONS LOG (ADR)

> **Document Status:** `Active`  
> **Purpose:** Record every significant product, architecture, and policy decision transparently — separating **Approved** decisions from items **Awaiting Approval** with recommended defaults and reversibility impact.

---

## Decision Status Legend
- **`Approved`**: Confirmed by project owner during Phase 0 Discovery.
- **`Awaiting Approval (Recommended Default)`**: Sensible default documented so planning stays unblocked; owner may approve as-is or override before Phase 1 starts.

---

## Approved Decisions (Confirmed in Phase 0)

### `ADR-001` — Dual-Track Architecture Specification (Android Native + Next.js Web Reference)
- **Status:** `Approved`
- **Options Considered:**
  1. Native Android (Kotlin / Jetpack Compose / Firebase) only.
  2. Next.js + Supabase + OpenAI Web/PWA only.
  3. **Both Android app plan and Next.js web reference sharing one unified domain model (Selected).**
- **Reason:** Matches the active Android AI Studio workspace ready for native builds and Firebase provisioning while preserving the complete Next.js + PostgreSQL + OpenAI modular monolith blueprint for web/PWA deployment.
- **Execution Guardrail:** To protect solo velocity, execute **one track to MVP first** (Android in this workspace), then port cleanly to the second track using the shared contracts.
- **Impact if Changed Later:** Moderate — domain logic and JSON schemas stay identical; only client UI/SDK bindings differ.

### `ADR-002` — Multi-Family Workspace Model with Active Switcher
- **Status:** `Approved`
- **Options Considered:**
  1. Single family per user account.
  2. **Multi-family membership via `family_members` join table + active workspace switcher (Selected).**
- **Reason:** Real families span multiple households (e.g., own home + parents' kitchen). Retrofitting multi-tenancy onto a single-family schema later requires breaking database migrations.
- **Impact if Changed Later:** High if downgrading/upgrading schema after launch — solving cleanly in Phase 2 avoids future migration pain.

### `ADR-003` — Scoped v1 MVP Module Boundary
- **Status:** `Approved`
- **Options Considered:**
  1. Core Recipes + AI Agent only.
  2. **Auth + Multi-Family Workspace + Recipes + AI Kitchen Agent + Shopping Manager (+ Lightweight Home & Settings) (Selected).**
  3. Full suite including Meal Planner, Pantry, and Cook Mode in v1.
- **Reason:** Delivers both the emotional hook (effortless AI family recipe capture) and weekly recurring utility (collaborative shopping lists) within a realistic 8–10 week solo window.
- **Impact if Changed Later:** Low — Phases 5–8 layer cleanly on top of the MVP schema.

### `ADR-004` — Modular Monolith Over Microservices
- **Status:** `Approved`
- **Options Considered:**
  1. **Modular Monolith (Next.js) / Clean MVVM Serverless (Android + Firebase) (Selected).**
  2. Separate backend microservices (Auth service, Recipe service, AI service, Automation service).
- **Reason:** Simplest maintainable architecture for a solo developer or small team; zero distributed-systems overhead while preserving clean module boundaries that can extract workers later if scale demands.
- **Impact if Changed Later:** Low — clean service interfaces allow extracting heavy workers (e.g., cron automations) seamlessly at scale.

### `ADR-005` — Strict AI Epistemic Truthfulness & Human Approval Gate
- **Status:** `Approved`
- **Options Considered:**
  1. Autonomous AI writing recipes/lists directly to database.
  2. **AI produces schema-validated Drafts with Fact/Assumption/Needs-Verification tags; human approves every write (Selected).**
- **Reason:** Prevents ruined heirloom recipes from invented measurements and protects families from false allergen safety claims.
- **Impact if Changed Later:** Low — optional "quick confirm" shortcuts can be added later without compromising safety.

### `ADR-006` — Strict Discovery-First Scope Boundary
- **Status:** `Approved`
- **Decision:** Phase 0 produces exclusively the 18 discovery & planning documents (`docs/*.md`, `README.md`, `.env.example`). No application screens, databases, paid services, or deployments occur until explicit Phase 1 approval.

---

## Decisions Awaiting User Approval (With Recommended Defaults)

### `ADR-007` — Primary Implementation Track for Phase 1 Kickoff
- **Status:** `Awaiting Approval`
- **Options:**
  1. **Build Track A (Native Android App in this workspace) first to MVP**, using Track B docs as Web blueprint *(Recommended)*.
  2. Export docs and initialize Track B (Next.js Web/PWA) in a separate web repo first.
- **Reason:** This workspace is already pre-configured as an Android Jetpack Compose + Firebase environment with instant streaming emulator preview.
- **Impact if Changed Later:** Determines which Phase 1 repository tasks (`FF-001`–`FF-005`) run first.

### `ADR-008` — Supported Languages (i18n Scope)
- **Status:** `Awaiting Approval`
- **Options:**
  1. **English (`en-US` / `en-GB`) for MVP with all strings externalized for i18n; add Spanish, Hindi, and French in Phase 8 *(Recommended)***.
  2. Multi-language launch in MVP (adds +1–2 weeks translation & QA overhead).
- **Reason:** Externalizing strings (`strings.xml` / i18n JSON) from Day 1 costs almost nothing and enables regional dishes in English immediately while keeping MVP focused. Note: The AI Kitchen Agent can already understand spoken/written recipes in multiple languages and structure them cleanly.
- **Impact if Changed Later:** Low — adding new locale resource files in Phase 8 is additive.

### `ADR-009` — Voice Input & Transcription Strategy
- **Status:** `Awaiting Approval`
- **Options:**
  1. **Android `SpeechRecognizer` live preview + Gemini multimodal audio cleanup; Web Speech API + OpenAI Whisper server transcription; raw audio deleted immediately by default *(Recommended)***.
  2. Store all voice recordings permanently for playback.
  3. Text-only in MVP, defer voice to Phase 5.
- **Reason:** Gives high culinary accuracy (spice/dish names) with zero unexpected audio storage costs and maximum family privacy; opt-in voice preservation arrives cleanly in Phase 7 (Family Memories).
- **Impact if Changed Later:** Low — toggling audio retention is a user preference flag (`retain_voice_clips`).

### `ADR-010` — AI Model Tiering Strategy
- **Status:** `Awaiting Approval`
- **Options:**
  1. **Tiered Models: Android `gemini-3.8-flash` (chat/vision/JSON) + `gemini-3.5-flash-lite` (classification); Web `gpt-4o-mini` (chat/JSON) + `gpt-4o` (dense handwritten OCR) *(Recommended)***.
  2. Frontier flagship model (`gemini-4-argon` / `gpt-4o`) for every single turn (3x–10x higher cost & slower latency).
- **Reason:** Optimizes speed (TTFT <2s) and keeps per-family monthly AI spend sustainable while reserving heavy vision reasoning strictly for difficult handwritten cards.
- **Impact if Changed Later:** Trivial — model IDs are centralized in one configuration constant per track.

### `ADR-011` — Media & Photo Storage Limits
- **Status:** `Awaiting Approval`
- **Options:**
  1. **Client compress to ≤1.5 MB WebP/JPEG (hard upload cap 10 MB), max 5 photos/recipe in MVP, EXIF GPS stripped; Phase 7 voice memories capped at 3 minutes *(Recommended)***.
  2. Unlimited full-resolution RAW/HEIC uploads.
- **Reason:** Prevents runaway cloud storage/bandwidth bills and keeps recipe galleries fast on mobile networks while preserving crisp visual quality.
- **Impact if Changed Later:** Low — quota constants can be increased anytime for paid/pro tiers later.

### `ADR-012` — Notification Channels Strategy
- **Status:** `Awaiting Approval`
- **Options:**
  1. **MVP: Email/Share-link invites only; Phase 8: In-App Inbox + Push (FCM / Web Push) with quiet hours; Email reserved for invites & security alerts *(Recommended)***.
  2. Add SMS / WhatsApp notifications (high per-message cost & compliance burden).
- **Reason:** Avoids notification fatigue, third-party SMS costs, and premature FCM complexity during MVP while delivering timely push alerts once Meal Planner, Pantry Expiry, and Automations land.
- **Impact if Changed Later:** Low — `notifications` table is channel-agnostic.

### `ADR-013` — External Recipe Sharing Permissions
- **Status:** `Awaiting Approval`
- **Options:**
  1. **MVP: Strictly private within invited family members (`owner/admin/editor/viewer`); Post-MVP (P2): Opt-in read-only expiring public share links for individual recipes *(Recommended)***.
  2. Public shareable links enabled in MVP.
- **Reason:** Guarantees zero accidental exposure of private family photos or heirloom notes during early releases; read-only external links add cleanly later via a signed share token table.
- **Impact if Changed Later:** Low — purely additive feature.
