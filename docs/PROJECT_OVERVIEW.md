# FAMILY FEAST — PROJECT OVERVIEW

> **Document Status:** `Approved (Discovery Baseline)`  
> **Implementation Status:** `Planned` (Discovery Phase — zero production code deployed)  
> **Project Identity:** Independent product (`FAMILY FEAST`)  
> **Target Platforms:** Native Android App (Kotlin / Jetpack Compose / Firebase) + Next.js Web/PWA Reference (TypeScript / Supabase / OpenAI)

---

## Executive Summary

**Family Feast** is an AI-powered digital family cookbook and collaborative kitchen management platform designed to preserve heirloom recipes while eliminating the daily friction of meal planning and grocery coordination. Families can organize recipes across one or more private household workspaces and capture dishes effortlessly via traditional forms, natural conversation, voice dictation, or photographs of handwritten recipe cards.

Unlike generic recipe clippers or unstructured chat apps, Family Feast separates **confirmed family facts** from **AI-generated suggestions**, asks concise clarifying questions when key ingredients or measurements are missing, and requires explicit human approval before writing to a family's cookbook. Built with strict multi-family data isolation, the platform starts with a focused, high-value MVP (**Authentication, Multi-Family Workspace, Recipe Management, AI Kitchen Agent, and Real-Time Shopping Manager**) and expands methodically across ten phases into Meal Planning, Pantry Intelligence, Hands-Free Cook Mode, Family Memories, and User-Controlled Kitchen Automation.

---

## 1. Product Name

**Family Feast**

---

## 2. Product Vision

> *"Preserve every generation's kitchen wisdom and automate everyday meal logistics so families spend their time cooking and enjoying food together — never filling out complicated forms."*

Within 12 months of launch, Family Feast aims to become the trusted living cookbook and weekly operating system for households: a place where a grandparent can speak a cherished curry recipe aloud, a parent can photograph a stained index card and save it in 45 seconds, and the household can turn a week's dinners into a live aisle-sorted grocery checklist automatically adjusted for what is already in the pantry.

---

## 3. Problem Statement

Modern families face four persistent kitchen problems that existing tools fail to solve together:

1. **Fragile Heritage Recipes**: Treasured family dishes live on deteriorating paper cards, scattered WhatsApp threads, or inside relatives' memories, risking permanent loss.
2. **High Data-Entry Friction**: Traditional recipe apps demand tedious multi-field form entry (title, 15 ingredients, quantities, units, steps, tags), causing users to abandon digitization after two or three recipes.
3. **Disconnected Kitchen Workflows**: Recipes, weekly meal plans, pantry stock, and grocery lists sit in separate apps, forcing manual copying and causing duplicate purchases or wasted groceries.
4. **Untrustworthy Generic AI**: Off-the-shelf AI chatbots hallucinate exact salt/spice quantities, fabricate allergen safety claims, and cannot safely persist structured drafts into a shared family workspace.

---

## 4. Target Users

| Persona | Role in Family | Primary Needs | Frequency |
| :--- | :--- | :--- | :--- |
| **The Family Archivist** | Parent, Aunt/Uncle, Grandparent | Digitize handwritten cards & spoken recipes; preserve family stories and original photos without technical friction | Weekly / Seasonal |
| **The Weekday Home Cook** | Primary meal preparer | Fast recipe search, pantry-based dinner ideas, 7-day meal planning, scaling servings, hands-free Cook Mode | Daily |
| **The Grocery Runner** | Partner / Household adult | Live shared shopping list grouped by aisle, instant checkoffs, offline access inside stores | 2–3x / Week |
| **The Extended Family Viewer** | Relatives, College kids | Browse multiple family cookbooks (e.g., own home + parents' kitchen), save favorites, read family memories without accidentally overwriting originals | Weekly |

---

## 5. Core Value Proposition

- **Zero-Form Recipe Capture**: Turn a 30-second voice memo, casual chat description, or photo of a handwritten card into a clean, structured recipe draft ready for one-tap review.
- **Truthful, Guardrailed AI**: Explicitly labels *User Facts*, *AI Assumptions*, *AI Suggestions*, and *Needs Verification* fields; never silently fabricates measurements or unverified dietary/allergen safety claims.
- **Multi-Family Collaboration with Privacy**: Users can belong to multiple private family workspaces (with an instant workspace switcher) enforced by strict database-level authorization.
- **Connected Kitchen Loop**: Recipes feed directly into Meal Plans, Meal Plans generate normalized Shopping Lists subtracting Pantry stock, and Cook Mode guides execution hands-free.

---

## 6. Main Features

### A. Traditional Cookbook & Kitchen Operations
- Structured recipe editor (ingredients with parsed quantities/units, ordered steps, multi-photo gallery, categories, tags, prep/cook times, servings, version history).
- Multi-family workspace creation, role-based invitations (`owner`, `admin`, `editor`, `viewer`), collections, favorites, and full-text search.
- Shared real-time shopping lists grouped by grocery aisle with concurrent checkoff support.
- Post-MVP: 7-day Meal Planner, Pantry inventory with expiry alerts, Hands-Free Cook Mode with inline timers, Family Memories (stories & audio), and Automation Rules.

### B. AI Kitchen Agent
- Conversational recipe drafting with automatic missing-field detection and targeted follow-up questions.
- Multimodal extraction from handwritten/printed recipe photographs (flagging illegible segments instead of guessing).
- Voice-to-recipe structured capture.
- Pantry-grounded dish suggestions, ingredient substitutions, meal plan drafting, and validated tool-calling actions gated behind explicit user approval.

---

## 7. Application Structure

Family Feast follows a dual-track specification sharing one unified domain model, permission model, and AI safety contract:

```mermaid
flowchart TB
    subgraph Clients["Client Applications (Unified UX & Design System)"]
        AND["Native Android App<br/>Kotlin + Jetpack Compose + Material 3<br/>MVVM + Navigation Compose"]
        WEB["Next.js Web / PWA Reference<br/>Next.js App Router + TypeScript<br/>Tailwind CSS + Motion"]
    end

    subgraph AndroidBackend["Android Backend (Firebase Track)"]
        FAUTH["Firebase Auth<br/>Credential Manager Google Sign-In"]
        FDB["Cloud Firestore (Named DB)<br/>Family Security Rules + Real-Time Snapshots"]
        FAILOGIC["Firebase AI Logic + App Check<br/>gemini-3.8-flash (Streaming, Vision, Schema.obj)"]
    end

    subgraph WebBackend["Web Reference Backend (Modular Monolith)"]
        API["Next.js Route Handlers & Server Actions<br/>Zod Validation + Rate Limiter + RBAC"]
        SAUTH["Supabase Auth (JWT)"]
        PG["PostgreSQL + Row Level Security<br/>23 Normalized Tables"]
        STOR["Supabase Storage (Private Buckets)<br/>Signed URLs + EXIF Stripping"]
        OAI["Server-Side AI Orchestrator<br/>OpenAI API (Structured Outputs + Tool Runner)"]
        JOBS["Scheduled Automation Worker<br/>Cron / Queue + Execution Logs"]
    end

    AND --> FAUTH
    AND --> FDB
    AND --> FAILOGIC

    WEB --> API
    API --> SAUTH
    API --> PG
    API --> STOR
    API --> OAI
    API --> JOBS
```

---

## 8. Complete Module Inventory (14 Core + 4 Supporting)

| # | Module | Priority | MVP Scope | Status |
| :--- | :--- | :---: | :---: | :---: |
| 1 | Authentication | P0 | **Yes (MVP)** | `Planned` |
| 2 | Family Workspace (Multi-Family) | P0 | **Yes (MVP)** | `Planned` |
| 3 | Home Dashboard | P1 | **Yes (Lightweight MVP)** | `Planned` |
| 4 | Recipe Management | P0 | **Yes (MVP)** | `Planned` |
| 5 | AI Kitchen Agent | P1 | **Yes (MVP Core)** | `Planned` |
| 6 | Meal Planner | P2 | Post-MVP (Phase 5) | `Planned` |
| 7 | Shopping Manager | P1 | **Yes (MVP)** | `Planned` |
| 8 | Pantry Manager | P2 | Post-MVP (Phase 6) | `Planned` |
| 9 | Cook Mode | P2 | Post-MVP (Phase 7) | `Planned` |
| 10 | Family Memories | P3 | Post-MVP (Phase 7) | `Planned` |
| 11 | Notifications | P2 | Post-MVP (Phase 8) | `Planned` |
| 12 | Settings & Personalization | P1 | **Yes (Essential MVP)** | `Planned` |
| 13 | Automation Engine | P3 | Post-MVP (Phase 8) | `Planned` |
| 14 | Administration & Security | P0 | **Yes (Foundational)** | `Planned` |
| 15 | Onboarding & Data Portability *(Added)* | P1 | **Yes (Onboarding)** / P2 Export | `Planned` |
| 16 | Search, Filtering & Tagging *(Added)* | P1 | **Yes (MVP)** | `Planned` |
| 17 | Media Processing Pipeline *(Added)* | P1 | **Yes (MVP)** | `Planned` |
| 18 | Offline Cache & Sync *(Added)* | P2 | Post-MVP (Phase 6/9) | `Planned` |

See `docs/PRODUCT_MODULES.md` for full per-module specifications.

---

## 9. How the AI Kitchen Agent Works

1. **Multimodal Intake**: Accepts typed chat, voice dictation, or handwritten/printed recipe photos.
2. **Structured Extraction**: Converts unstructured input into a typed JSON draft (`title`, `ingredients[]`, `steps[]`, `servings`, `prep_time`, `dietary_notes`, `missing_fields[]`, `confidence_markers[]`).
3. **Truthfulness Classification**: Tags every extracted datum as `USER_FACT`, `AI_ASSUMPTION`, `AI_SUGGESTION`, or `NEEDS_VERIFICATION`.
4. **Targeted Clarification**: Asks at most 1–3 high-impact follow-up questions (e.g., *"How much salt and oil do you usually add?"*) instead of overwhelming forms.
5. **Validated Tool Calls & Human Approval Gate**: The AI never has direct database credentials. To save a recipe or add shopping items, it emits a structured action proposal displayed as a reviewable Draft Card; only after the user taps **Approve & Save** does an authorized backend/repository function persist the data.

See `docs/AI_AGENT_PLAN.md` for full schemas, prompts, and cost controls.

---

## 10. Main User Journeys

All 12 end-to-end journeys (A–L) are documented with step-by-step triggers, database writes, permissions, failure recovery, and Mermaid sequence/flow diagrams in `docs/USER_JOURNEYS.md`:
- **MVP Journeys**: Join & Create Family (A), Manual Recipe Entry (B), Conversational AI Recipe Draft (C), Handwritten Photo OCR Recipe (D), Voice-to-Recipe Capture (E), Invite Family Member (J), Recipe-to-Shopping List (subset of G).
- **Post-MVP Journeys**: 7-Day Meal Planning (F), Meal Plan → Shopping List (G), Pantry Inventory Logging (H), Pantry-Based "What Can I Cook?" (I), Hands-Free Cook Mode (K), Weekly Automated Meal Suggestion Rule (L).

---

## 11. Technology Stack

| Layer | Android App Track (Active Workspace) | Next.js Web/PWA Track (Reference Blueprint) |
| :--- | :--- | :--- |
| **UI & Styling** | Kotlin, Jetpack Compose, Material 3, Custom Display Typography | Next.js (App Router), TypeScript, Tailwind CSS, Motion |
| **State & Routing** | MVVM, `ViewModel`, `StateFlow`, Navigation Compose | React Server Components, Server Actions, TanStack Query / URL State |
| **Authentication** | Firebase Auth + Jetpack Credential Manager (Google Sign-In) | Supabase Auth (Email/Password, Magic Link, OAuth, JWT Sessions) |
| **Database** | Cloud Firestore (Named DB) + Family Security Rules | PostgreSQL (Supabase) + Strict Row Level Security (RLS) |
| **Media Storage** | Private Firebase/Cloud Media + Android Photo Picker | Supabase Storage (Private Buckets, Signed URLs) |
| **AI Engine** | Firebase AI Logic (`gemini-3.8-flash` / `gemini-3.5-flash-lite`) + App Check | Server-Side OpenAI API (`gpt-4o-mini` / `gpt-4o`, Whisper) |
| **Testing** | JUnit, Coroutines Test, Robolectric, Firestore Rules JS Tests | Vitest (Unit/Integration), Playwright (E2E), pgTAP/RLS Tests |

See `docs/TECHNICAL_ARCHITECTURE.md` for rationale and trade-offs.

---

## 12. Database Overview

The relational schema defines **23 normalized PostgreSQL tables** partitioned by `family_id` with composite indexes, immutable recipe version snapshots, soft-delete/retention policies, and PostgreSQL Row Level Security (`is_family_member(family_id)` + role checks). A parallel denormalized **Firestore Collection Blueprint** (`/families/{familyId}/...`) preserves 1:1 domain parity for the Android track. See `docs/DATABASE_PLAN.md`.

---

## 13. Security Overview

- **Zero-Trust Family Isolation**: Every read and write is enforced at the database layer (PostgreSQL RLS / Firestore Security Rules); UI role checks are purely cosmetic aids.
- **No Exposed AI Secrets**: Web OpenAI keys reside strictly server-side; Android Gemini inference is protected by Firebase App Check attestation with zero hardcoded client keys.
- **Safe Invitations & Media**: Invite tokens are hashed, single-use, and time-limited; uploaded photos undergo MIME/magic-byte validation, size caps (≤10 MB), EXIF location stripping, and private signed access.
- **Privacy & Compliance**: Voice clips are discarded immediately after transcription unless saved to Family Memories; users can export family data and delete accounts cleanly.

See `docs/SECURITY_PLAN.md`.

---

## 14. Development Phases & Realistic Timeline

Family Feast is structured into **11 phases (Phase 0 through Phase 10)**:
- **Phase 0**: Product Discovery & Architecture *(Current Phase — Complete upon approval of these documents)*
- **Phase 1**: Project Setup, CI/Testing Harness & Design System
- **Phase 2**: Authentication & Multi-Family Workspaces
- **Phase 3**: Recipe Management, Photos & Search
- **Phase 4**: AI Kitchen Agent (Chat, Photo OCR, Voice Drafts & Approval)
- **Phase 5**: Meal Planner (7-Day Grid & Scaling)
- **Phase 6**: Shopping Manager (MVP Slice pulled into Phase 4B) & Pantry Manager
- **Phase 7**: Cook Mode & Family Memories
- **Phase 8**: Automation Engine, Notifications & Localization
- **Phase 9**: Security Hardening, Performance & Offline Polish
- **Phase 10**: Release Readiness, Store/PWA Launch & Monitoring

**Honest Effort Estimate (Solo Developer, 4–6 focused hrs/day):**
- **Alpha Milestone (Phases 1–3 + AI Core Skeleton)**: ~30 calendar days (~22–26 active dev days).
- **Production-Ready Scoped MVP (Auth + Multi-Family + Recipes + AI Agent + Shopping + Hardening)**: **8–10 weeks (42–50 dev days)**.
- **Full 18-Module Vision (Phases 1–10)**: **18–22 weeks solo** (or **8–10 weeks** with a 3-person team).

See `docs/DEVELOPMENT_ROADMAP.md` and `docs/DAILY_ROUTINE.md`.

---

## 15. First Release (MVP) Scope

The v1 MVP deliberately excludes Meal Planner, Pantry, Cook Mode, Family Memories, and Automation to reach real family utility rapidly:
1. Google/Email Authentication & Profile setup.
2. Multi-Family Workspace creation, Workspace Switcher, and role-based invite flow.
3. Lightweight Home Dashboard (active family greeting, recent recipes, favorites, quick AI/manual actions).
4. Complete Recipe CRUD, structured ingredients/steps, photo upload (compressed, EXIF-stripped), categories/tags, favorites, collections, search, and version snapshots.
5. AI Kitchen Agent supporting conversational drafting, handwritten recipe photo extraction, voice-to-recipe drafting, clarifying questions, and explicit approval-to-save.
6. Real-Time Shared Shopping Lists (manual add + one-tap "Add Recipe Ingredients" with aisle grouping and live checkoffs).
7. Essential Settings (units metric/imperial, dietary notes, theme) & foundational Security/Audit logging.

---

## 16. Future Vision (12 Months Post-Launch)

- **Smart Seasonal Pantry & Waste Reduction**: Receipt scanning to stock the pantry automatically and proactive "use before it expires" meal suggestions.
- **Living Heritage Audio Cookbooks**: One-click printable PDF heirloom family cookbooks combining recipes, historical photos, and QR codes linking to recorded relatives' voice stories.
- **Hands-Free Kitchen Companion**: Ambient tablet/phone Cook Mode with multi-dish synchronized timers so turkey, gravy, and sides finish simultaneously.
- **Cross-Family Recipe Exchanges**: Opt-in read-only recipe sharing links between extended families and friends with attribution preserved.
