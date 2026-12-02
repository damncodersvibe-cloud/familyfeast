# Family Feast

**Family Feast** is an AI-powered digital family cookbook and collaborative kitchen management platform designed so families spend their time cooking and enjoying food together — never filling out complicated forms.

> **Current Project Stage:** `Phase 0 — Discovery & Architecture Complete` (`Awaiting Phase 1 Implementation Approval`)  
> **Application Code Status:** `Planned` (No production screens, databases, or cloud services provisioned yet)

---

## Core Philosophy

1. **Zero-Form Recipe Capture**: Capture family dishes naturally through conversation, voice dictation, or photographs of handwritten recipe cards — alongside a clean traditional recipe editor.
2. **Truthful, Human-Approved AI**: The AI Kitchen Agent explicitly separates *User Facts*, *AI Assumptions*, *AI Suggestions*, and *Needs Verification* fields. It never silently fabricates quantities or allergen safety claims, and never writes to the database without explicit human confirmation.
3. **Private Multi-Family Collaboration**: Users can belong to multiple private family workspaces (e.g., their own household and extended family) with an instant Workspace Switcher and strict database-layer isolation.

---

## Dual-Track Architecture Blueprint

Family Feast specifies one unified domain model, permission matrix, AI safety contract, and visual design system across two tracks:

- **Track A — Native Android App (Active Workspace Target)**: Kotlin, Jetpack Compose, Material 3, MVVM + Navigation Compose, Firebase Auth (Credential Manager Google Sign-In), Cloud Firestore (Named DB + Family Security Rules), and Firebase AI Logic (`gemini-3.8-flash` + App Check).
- **Track B — Next.js Web / PWA Reference**: Next.js App Router, TypeScript, Tailwind CSS, Motion, Supabase Auth, PostgreSQL with strict Row Level Security (23 normalized tables), Supabase Storage (private buckets), server-side OpenAI orchestration, Vitest, and Playwright.

---

## Scoped v1 MVP Release

The initial release focuses tightly on high-frequency household value:
- **Authentication & Multi-Family Workspaces** (Workspace Switcher, RBAC roles, secure expiring invites)
- **Recipe Management** (CRUD, structured ingredients/steps, dynamic serving scaler, compressed private photos, version history, favorites, collections, instant search)
- **AI Kitchen Agent** (conversational drafting, handwritten photo OCR, voice-to-recipe capture, clarifying questions, approval-gated draft cards)
- **Real-Time Shopping Manager** (aisle-grouped collaborative checklists + one-tap Recipe-to-Shopping List)
- **Lightweight Home Dashboard, Essential Settings & Foundational Security**

Post-MVP phases expand sequentially into **Meal Planner (Phase 5)**, **Pantry Manager & Plan-to-Shopping Intelligence (Phase 6)**, **Hands-Free Cook Mode & Family Memories (Phase 7)**, **Automation Engine & Notifications (Phase 8)**, and **Offline Sync, Data Export & GA Hardening (Phases 9–10)**.

---

## Project Documentation Index (`docs/`)

All 16 planning documents are cross-consistent and serve as the single source of truth for implementation:

| # | Document | Purpose | Status |
| :---: | :--- | :--- | :---: |
| 1 | [`docs/PROJECT_OVERVIEW.md`](docs/PROJECT_OVERVIEW.md) | Executive summary, vision, architecture diagram, MVP & 1-year vision | `Approved` |
| 2 | [`docs/PRODUCT_REQUIREMENTS.md`](docs/PRODUCT_REQUIREMENTS.md) | Problem analysis, future KPIs, P0–P3 prioritization matrix, NFRs | `Approved` |
| 3 | [`docs/PRODUCT_MODULES.md`](docs/PRODUCT_MODULES.md) | Detailed inventory of all 14 core + 4 essential supporting modules | `Approved` |
| 4 | [`docs/USER_JOURNEYS.md`](docs/USER_JOURNEYS.md) | Step-by-step Journeys A–L with Mermaid diagrams, DB writes & failure modes | `Approved` |
| 5 | [`docs/TECHNICAL_ARCHITECTURE.md`](docs/TECHNICAL_ARCHITECTURE.md) | Dual-track system design, API contracts, storage, sync & scaling | `Approved` |
| 6 | [`docs/DATABASE_PLAN.md`](docs/DATABASE_PLAN.md) | 23 normalized PostgreSQL tables, RLS policies & Firestore parity map | `Approved` |
| 7 | [`docs/AI_AGENT_PLAN.md`](docs/AI_AGENT_PLAN.md) | Epistemic truthfulness model, JSON schemas, tools, voice/photo & cost caps | `Approved` |
| 8 | [`docs/AUTOMATION_PLAN.md`](docs/AUTOMATION_PLAN.md) | Phase 8 opt-in rules, idempotent cron runner, circuit breakers & logs | `Approved` |
| 9 | [`docs/UI_UX_PLAN.md`](docs/UI_UX_PLAN.md) | Bold Editorial Kitchen Pop tokens, typography, adaptive layouts & screens | `Approved` |
| 10 | [`docs/SECURITY_PLAN.md`](docs/SECURITY_PLAN.md) | Zero-trust security checklist, RBAC matrix, threat model & Play compliance | `Approved` |
| 11 | [`docs/DEVELOPMENT_ROADMAP.md`](docs/DEVELOPMENT_ROADMAP.md) | Phases 0–10 with honest solo (8–10 wk MVP) vs. 3-person team timelines | `Approved` |
| 12 | [`docs/DAILY_ROUTINE.md`](docs/DAILY_ROUTINE.md) | Daily 4–6h routine, weekly cadence & Day 1–30 execution calendar | `Approved` |
| 13 | [`docs/TASK_BACKLOG.md`](docs/TASK_BACKLOG.md) | Kanban status policy, Mermaid critical path & tasks `FF-000`–`FF-072` | `Approved` |
| 14 | [`docs/TESTING_STRATEGY.md`](docs/TESTING_STRATEGY.md) | Unit, RLS/Firestore Rules, AI safety regression, E2E & release gates | `Approved` |
| 15 | [`docs/RISK_REGISTER.md`](docs/RISK_REGISTER.md) | 13 technical, culinary safety, AI cost & scope risks with mitigations | `Approved` |
| 16 | [`docs/DECISIONS_LOG.md`](docs/DECISIONS_LOG.md) | Architecture Decision Records (`ADR-001`–`ADR-013`), approved & open items | `Active` |

---

## Next Step

Review `docs/DECISIONS_LOG.md` (`ADR-007` through `ADR-013`) and approve starting **Phase 1 (`FF-001`: Project Identity & Build Config)** when ready to begin implementation.
