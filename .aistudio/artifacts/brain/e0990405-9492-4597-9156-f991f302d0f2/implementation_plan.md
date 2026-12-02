# Family Feast — Master Discovery & Architecture Plan

Family Feast is an AI-powered digital family cookbook and intelligent kitchen management platform built around one core promise: **families should spend time cooking and enjoying food together, not filling out complicated forms.** This discovery plan aligns the product vision, 14+ modules, 12 end-to-end user journeys, dual-platform technical architecture (Android native + Next.js web reference), AI Kitchen Agent guardrails, data model, security controls, and realistic phased roadmap prior to generating the full 18-document discovery suite.

---

## User Review & Critical Decisions

> [!IMPORTANT]
> **Confirmed Phase 1 Decisions** — These choices govern all discovery documents and future implementation phases:
> - **Target Architecture**: Dual-track specification covering both the **Native Android App** (Kotlin, Jetpack Compose, Material 3, Firebase Firestore, Credential Manager Google Sign-In, Firebase AI Logic with `gemini-3.8-flash`) and the **Next.js Web/PWA Reference** (Next.js App Router, TypeScript, Tailwind CSS, Motion, Supabase Auth + PostgreSQL RLS + Storage, OpenAI API).
> - **Approved Next Step Scope**: Produce **only the 18 discovery and planning documents** (16 structured markdown blueprints, project overview README, and environment variable template). Zero application screens, database migrations, cloud provisioning, or deployments will be executed until you explicitly approve Phase 1 implementation.
> - **Family Workspace Model**: **Multi-family membership** with an active workspace switcher so users can belong to multiple households (e.g., their own kitchen plus parents' or extended family's cookbook) while maintaining strict per-family data isolation.
> - **v1 MVP Release Scope**: **Authentication, Family Workspace, Recipe Management, AI Kitchen Agent (chat, photo extraction, voice-to-recipe draft with approval), and Shopping Manager** — plus a lightweight Home Dashboard entry point. Meal Planner, Pantry Manager, Cook Mode, Family Memories, Notifications, and Automation Engine are sequenced cleanly into post-MVP phases.

> [!NOTE]
> **Remaining Decisions with Recommended Defaults (Awaiting Your Confirmation or Override)**
> - **Supported Languages**: Start with **English (en-US / en-GB)** with full i18n string externalization and metric/imperial unit conversion from Day 1; add Spanish, Hindi, and French in Phase 8.
> - **Voice Input Provider**: Use **Android native SpeechRecognizer / Audio capture + Gemini multimodal audio** on Android, and **Web Speech API fallback + OpenAI Whisper / Realtime transcription** on the Next.js reference (keeps latency low and avoids storing raw audio unless explicitly opted in for Family Memories).
> - **AI Model Selection**:
>   - *Android Track*: `gemini-3.8-flash` (default conversational, vision, and structured JSON extraction via Firebase AI Logic with App Check; `gemini-3.5-flash-lite` for fast classification/unit normalization).
>   - *Web Reference Track*: `gpt-4o-mini` for fast structured extraction and chat turns, escalating to `gpt-4o` for dense handwritten recipe OCR and complex multi-day meal reasoning.
> - **Media Storage Limits**: Cap recipe photos at **10 MB per upload** (auto-compressed client-side to WebP/JPEG ≤ 1.5 MB, max 5 photos per recipe in MVP) and voice memos at **3 minutes** (Phase 7 Family Memories).
> - **Notification Channels**: **In-app notifications + Push (FCM on Android / Web Push on PWA)** for MVP+ invites and shopping updates; **Email** strictly for invitations and security alerts.
> - **Recipe Sharing & Editing Permissions**: Family roles of **Owner, Admin, Editor, and Viewer**. Any Editor+ can create recipes and edit their own; Admins/Owners can edit any family recipe and approve AI-published changes; sharing outside the family via read-only expiring links is deferred to P2.

---

## 1. Overview & Core Concept

### What It Does
Family Feast bridges two seamlessly connected kitchen workflows inside private, collaborative family spaces:
1. **Heirloom Cookbook & Kitchen Hub**: Structured recipe capture, multi-photo galleries, version history, collections, favorites, smart search, and real-time shared grocery checklists.
2. **AI Kitchen Agent**: A conversational, voice-capable, vision-enabled sous-chef that turns messy spoken descriptions or photos of grandmother's handwritten recipe cards into clean, validated recipe drafts — asking concise clarifying questions instead of guessing quantities or allergens, and always requiring human confirmation before saving.

### Target Audience & Personas
- **The Family Archivist (Primary)**: Preserves heirloom dishes, snaps photos of handwritten notebooks, and records stories behind family meals.
- **The Weekday Home Cook (Primary)**: Plans weekly dinners under time pressure, asks "what can I cook with what's in the fridge?", and converts plans into grouped grocery lists.
- **The Collaborative Household Member (Secondary)**: Checks off items live at the grocery store, scales servings, and uses hands-free Cook Mode while cooking.
- **The Occasional Guest / Viewer (Secondary)**: Extended family members who browse cherished recipes and add notes or memories without accidentally overwriting originals.

### Key Value & Measurable Success Indicators
Instead of static recipe bookmarks or complex blank forms, Family Feast cuts recipe entry time from 10+ minutes to under 60 seconds while turning family recipes into actionable shopping lists and weekly plans. Future post-launch KPIs to instrument include:
- **AI Draft Conversion Rate**: % of AI-assisted recipe conversations/photo scans saved as confirmed recipes.
- **Time-to-First-Recipe**: Median minutes from workspace creation to first saved family recipe.
- **Family Participation Depth**: Active members per workspace contributing recipes or checking off shopping items weekly.
- **Kitchen Utility Loop**: Weekly meal plans created, shopping lists generated from recipes/plans, and 30-day household retention.

### Complete Module Inventory & Gap Analysis
Beyond the 14 baseline modules (Authentication, Family Workspace, Home Dashboard, Recipe Management, AI Kitchen Agent, Meal Planner, Shopping Manager, Pantry Manager, Cook Mode, Family Memories, Notifications, Settings & Personalization, Automation Engine, Administration & Security), discovery identifies **4 essential supporting modules** required for a production-grade product:
- **Module 15 — Onboarding & Data Portability**: Guided first-family setup, starter walkthrough, and JSON/PDF cookbook export.
- **Module 16 — Search, Filtering & Tagging Engine**: Full-text search across titles, ingredients, tags, dietary markers, and prep time.
- **Module 17 — Media Processing Pipeline**: Client-side image compression, EXIF stripping (privacy), thumbnail generation, and zero-permission Android Photo Picker integration.
- **Module 18 — Offline Cache & Sync Reconciliation**: Read-only offline cookbook access in low-signal kitchens/grocery aisles and conflict-safe shopping list checkoffs.

---

## 2. User Experience & Visual Design

### Key User Flows (Mapping All 12 Core Journeys)
- **Onboarding & Family Collaboration (Journeys A & J)**: Sign in → create or join a family workspace via secure time-limited invite token → switch between households anytime via the top Workspace Switcher pill.
- **Recipe Capture Triad (Journeys B, C, D, E)**:
  - *Manual*: Structured editor with inline ingredient parsing (quantity, unit, name, prep note) and drag-to-reorder steps.
  - *Conversational AI*: Describe a dish naturally → Agent extracts structured fields, highlights missing items in amber badges, asks 1–2 focused questions, and renders a live Preview Card → user approves to save.
  - *Photo OCR*: Pick or snap a handwritten recipe card → Agent extracts legible fields, explicitly flags unreadable smudges as `[Needs Verification]`, never silently invents measurements → user reviews and confirms.
  - *Voice Dictation*: Tap-and-hold mic → live transcript streams → Agent structures ingredients and steps into a reviewable draft.
- **Planning, Shopping & Pantry Loop (Journeys F, G, H, I)**: Assign recipes to a 7-day meal grid (adjusting servings) → one-tap "Generate Shopping List" aggregates and normalizes units across recipes, subtracts confirmed Pantry stock, and groups items by grocery aisle → Pantry query asks AI "What can I cook tonight?" grounded strictly in family recipes + pantry items.
- **Hands-Free Cook Mode & Automation (Journeys K & L)**: High-contrast, wake-lock step-by-step cards with tappable inline timers and voice "next step / repeat" navigation; user-controlled weekly automation rules (e.g., Sunday 10 AM meal plan draft proposal) with clear execution logs and instant pause/revoke controls.

### Visual Identity & Theme
- **Aesthetic Direction**: **Bold Editorial Kitchen Pop** — playful, appetizing, high-contrast, and tactile, avoiding muted gray templates or generic sterile grids. Food photography takes center stage framed by warm surfaces and vivid, purposeful accents.
- **Color Palette & Semantic Tokens** (aligned across Material 3 `ColorScheme` and Tailwind CSS variables):
  - **Warm Cream** (`#FFF9F0` / `--background`): Primary light canvas — inviting like heavy cookbook paper.
  - **Deep Ink** (`#141218` / `--foreground` & dark canvas): Crisp high-contrast typography and Cook Mode dark surface.
  - **Hot Coral** (`#FF4D4F` / `--primary`): Primary CTAs, active kitchen actions, love/favorites.
  - **Electric Lime** (`#B8F227` / `--accent`): High-energy completion states, checked groceries, fresh pantry badges (always paired with Deep Ink text for WCAG AAA contrast).
  - **Neon Violet** (`#7C3AED` / `--ai-accent`): Dedicated exclusively to the **AI Kitchen Agent** (chat bubbles, draft sparkles, confidence pills) so users immediately distinguish AI suggestions from confirmed family facts.
  - **Tangerine** (`#FF8A2B` / `--secondary`): Warm secondary highlights, cooking timers, and amber "needs verification" indicators.
- **Typography & Hierarchy**: Expressive editorial display serif/sans pairing — **Fraunces** (or **Outfit Bold**) for appetizing recipe titles and hero greetings paired with **Plus Jakarta Sans** for crisp ingredient tables, fractions, and UI controls, plus **JetBrains Mono** for timers and measurements.
- **Component Styling & Adaptive Ergonomics**:
  - Generous 16–24dp rounded cards with subtle tonal elevation and 48dp+ minimum touch targets (essential for flour-dusted fingers in the kitchen).
  - Adaptive layouts: Bottom `NavigationBar` (Home, Recipes, AI Chef center FAB, Shopping, Family/More) on phones transitioning to a side `NavigationRail` and List-Detail split views on tablets/desktops.
  - Edge-to-edge safe-area insets on Android and PWA safe-area CSS padding on mobile web.

### Interactive Feedback & Motion
- **Micro-Interactions**: Tactile spring transitions (< 300ms) for shopping checkoffs, staggered recipe card reveals, and pulsing Neon Violet waveform during voice capture.
- **Trustworthy AI States**: Streaming token responses with clear visual badges separating **User Fact** (Deep Ink), **AI Suggestion** (Neon Violet), and **Needs Verification** (Tangerine).
- **Resilient States**: Warm illustrated empty states with one-tap "Tell AI a Recipe" or "Scan Handwritten Card" prompts; skeleton loaders for galleries; explicit retryable error banners (never silent failures or fake data).

---

## 3. Key Product Decisions & Trade-Offs

### Decision 1: Dual-Track Architecture (Android Native + Next.js Web Reference)
- **Chosen Approach**: Document a **Modular Monolith** reference architecture for Next.js + Supabase + OpenAI alongside a **Native Android MVVM + Clean Architecture** blueprint using Jetpack Compose, Firebase Firestore, Credential Manager Google Sign-In, and Firebase AI Logic (`gemini-3.8-flash`). Both share an identical conceptual domain model, permission matrix, and AI safety contract.
- **Why**: Honors both the native Android workspace in AI Studio (ready for real compilation and Firebase provisioning when Phase 1 begins) and your long-term web/PWA specification without introducing premature microservices.
- **Alternatives Considered**: Cross-platform wrapper or separate microservice fleet — rejected due to operational overhead for a solo developer and worse native ergonomics in Cook Mode and offline kitchens.

### Decision 2: Multi-Family Workspace Model from Day 1
- **Chosen Approach**: Every domain record (`recipes`, `shopping_lists`, `meal_plans`, `pantry_items`, `ai_conversations`, etc.) carries a mandatory `family_id` partition key, with a `family_members` join table mapping users to roles across multiple families.
- **Why**: Retrofitting multi-tenancy onto a single-family schema requires painful database migrations later. Adding `family_id` and a workspace switcher in Phase 2 keeps early complexity modest while unlocking extended-family sharing natively.

### Decision 3: Scoped MVP & Realistic Phased Timeline
- **Chosen Approach**: Split delivery into **10 phases (Phase 0–10)** across **P0–P3** priorities. MVP (Phases 1–4 + Shopping slice of Phase 6 + Phase 9 hardening) ships Auth, Multi-Family Workspace, Recipe CRUD + Photos, AI Kitchen Agent (chat/photo/voice drafts), and Real-Time Shopping Lists.
- **Realistic Effort Assessment**: At 4–6 focused solo developer hours/day, **30 calendar days is sufficient to reach a solid Alpha (Phases 1–3 + early Phase 4 AI foundations), NOT a hardened production MVP.** Honest solo delivery of the full scoped MVP requires **~8–10 weeks (40–50 dev days)**, while the complete 14+ module vision requires **~18–22 weeks solo** (or **~8–10 weeks with a 3-person team**: 1 Frontend/Mobile, 1 Backend/AI, 1 Full-Stack/QA). The 30-day execution calendar will state this transparently and extend cleanly through Phase 10.

### Decision 4: Strict AI Truthfulness & Bounded Action Contract
- **Chosen Approach**: The AI Kitchen Agent operates exclusively via **typed, schema-validated Draft objects and authorized Tool Calls**. It distinguishes *User-Provided Facts*, *AI Assumptions*, *AI Suggestions*, and *Confirmed Records*. It never directly mutates the database, never invents missing quantities silently, and displays explicit allergen/dietary verification disclaimers.
- **Why**: Hallucinated salt amounts ruin dishes; hallucinated nut-free guarantees endanger family members.

---

## 4. Technical Architecture & Data Strategy *(Technical Reference)*

### Dual-Track System Architecture Diagram

```
┌────────────────────────────────────────────────────────────────────────────┐
│                           CLIENT APPLICATIONS                              │
├─────────────────────────────────────┬──────────────────────────────────────┤
│  ANDROID APP (AI Studio Workspace)  │  NEXT.JS WEB / PWA (Reference Track) │
│  • Kotlin + Jetpack Compose (M3)    │  • Next.js App Router + TypeScript   │
│  • MVVM + StateFlow + Nav Compose   │  • Tailwind CSS + Motion + PWA Cache │
│  • Photo Picker / Camera / Speech   │  • Server Actions + Route Handlers   │
└──────────────────┬──────────────────┴──────────────────┬───────────────────┘
                   │                                     │
      ┌────────────▼─────────────┐          ┌────────────▼─────────────┐
      │   FIREBASE BACKEND       │          │   SUPABASE + NEXT API    │
      │ • Google Sign-In (Cred   │          │ • Supabase Auth (JWT)    │
      │   Manager) + Auth Gate   │          │ • PostgreSQL + Strict    │
      │ • Named Firestore DB +   │          │   Row Level Security     │
      │   Family Security Rules  │          │ • Private Storage Bucket │
      │ • App Check Attestation  │          │   (Signed URLs)          │
      └────────────┬─────────────┘          └────────────┬─────────────┘
                   │                                     │
      ┌────────────▼─────────────┐          ┌────────────▼─────────────┐
      │   FIREBASE AI LOGIC      │          │  SERVER AI ORCHESTRATOR  │
      │ • gemini-3.8-flash       │          │ • OpenAI API (Server-    │
      │ • Schema.obj JSON Output │          │   side only, rate-limit) │
      │ • Streaming + Vision     │          │ • Validated Tool Runner  │
      └────────────┬─────────────┘          └────────────┬─────────────┘
                   └──────────────────┬──────────────────┘
                                      ▼
        ┌──────────────────────────────────────────────────────────┐
        │         BOUNDED AI DRAFT & APPROVAL WORKFLOW             │
        │  Input (Text/Voice/Photo) ─► Structured Draft + Missing  │
        │  Field Flags ─► Clarifying Qs ─► Human Approval ─► Save  │
        └──────────────────────────────────────────────────────────┘
```

### Data Model & Family-Level Isolation
All 23 normalized entities (`profiles`, `families`, `family_members`, `invitations`, `recipes`, `recipe_ingredients`, `recipe_steps`, `recipe_media`, `recipe_versions`, `collections`, `favourites`, `meal_plans`, `meal_plan_items`, `pantry_items`, `shopping_lists`, `shopping_list_items`, `ai_conversations`, `ai_messages`, `automation_rules`, `automation_executions`, `notifications`, `user_preferences`, `activity_logs`) are designed cleanly in relational PostgreSQL (with `family_id` foreign keys, composite indexes, and RLS policies verifying active membership via a helper `is_family_member(family_id)`) and mapped 1:1 to a denormalized Firestore hierarchy (`/families/{familyId}/...` with `memberUids` and role maps for zero-`get()` security rules and named database initialization).

### Interactive Component & State Mapping
- **Auth & Workspace Switcher**: Unauthenticated users are strictly gated at the entry boundary; signing in loads `profiles` and `family_members`, setting `activeFamilyId` and scoping all reactive snapshot/realtime listeners cleanly (tearing down previous listeners on switch or sign-out).
- **Recipe Editor & Versioning**: Form state validates required fields (title, servings, ≥1 ingredient/step), performs optimistic media compression, writes atomically, and snapshots immutable `recipe_versions` on every significant edit.
- **AI Kitchen Agent Drawer**: Streams model output into an observable state machine (`Idle → Listening/Uploading → Streaming → NeedsClarification → DraftReady → Saving → Saved / Error`), preserving coroutine/request cancellation and explicit timeout recovery (30–60s). Every proposed write action renders a diffable Draft Card requiring explicit user tap ("Save to Family Cookbook").
- **Real-Time Shopping Checklist**: List items support concurrent checkoffs via item-level atomic updates (last-write-wins on `checked` boolean + `checked_by` + timestamp) and aisle-grouped rendering without clobbering concurrent additions.

### Key Security & Privacy Safeguards
- **Strict Family Isolation**: Every query and mutation is enforced at the database layer (PostgreSQL Row Level Security / Firestore Security Rules) checking authenticated identity, family membership, and role — client UI checks are never trusted alone.
- **Zero Exposed Secrets & Bounded AI**: OpenAI/service keys remain strictly server-side (Next.js) and Android Gemini calls use App Check attestation through Firebase AI Logic with no embedded client API keys; AI tool calls pass through validated, rate-limited, role-checked functions and never get raw database access.
- **Private Media, Invites & Privacy Controls**: Recipe photos use private storage with signed/authorized access, MIME/magic-byte validation, EXIF metadata stripping, and zero-permission Android Photo Picker; invites use single-use hashed expiring tokens; users control voice retention, full family data export, and account deletion.

### Planned Discovery Documentation Deliverable Suite (Upon Approval)
Once you approve this plan, the next turn will create all **18 cross-consistent discovery and planning documents** inside the project (`docs/` 16 core specifications covering Product Overview, Requirements, Modules, User Journeys with Mermaid diagrams, Technical Architecture, Database Plan, AI Agent Plan, Automation Plan, UI/UX Plan, Security Plan, Development Roadmap, Daily Routine + 30-Day Calendar, Task Backlog with Task IDs/dependencies, Testing Strategy, Risk Register, and Decisions Log — plus root `README.md` and `.env.example` with non-secret placeholders), keeping every item honestly tagged as `Planned` or `Awaiting Approval` and touching zero application code.
