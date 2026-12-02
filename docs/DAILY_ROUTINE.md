# FAMILY FEAST — DAILY DEVELOPMENT ROUTINE & FIRST 30-DAY EXECUTION CALENDAR

> **Document Status:** `Approved (Discovery Baseline)`  
> **Implementation Status:** `Planned`  
> **Capacity Assumption:** Solo developer, **4–6 focused hours/day**, **5–6 days/week** (Sunday reserved as adaptable rest/optional backlog review).  
> **Honest Timeline Callout:** 30 days delivers **Phases 1–3 + AI Kitchen Agent Core (Alpha Milestone)**. Completing the full **Scoped v1 MVP** (including Photo OCR, Voice Capture, Shopping Lists, and MVP Hardening) extends through **Day 48–50 (Weeks 8–10)**.

---

## 1. Practical Daily Development Routine (4–6 Focused Hours)

### Block 1 — Morning Alignment (20–30 min)
- Review yesterday's commit log and open issues in `TASK_BACKLOG.md`.
- Check for technical blockers or dependency changes.
- Pick **one primary deliverable** for today (never juggle 3 unrelated modules).

### Block 2 — Main Deep-Work Session (2.5–3 hours)
- Build one vertical slice end-to-end (Domain model → Repository/API + Security Rules → Interactive UI).
- Connect real database/backend functionality (no mock placeholders).
- Manually walk through the actual user journey on emulator/browser.

### Block 3 — Refinement, Validation & Testing Session (1–1.5 hours)
- Fix edge-case bugs discovered during manual walkthrough.
- Polish spacing, typography, empty/loading/error states, and accessibility labels.
- Add input validation and run unit/rules tests (`gradle :app:testDebugUnitTest` / `node --test firestore.test.js` / `vitest`).

### Block 4 — End-of-Day Closeout (20–30 min)
- Move completed tasks in `TASK_BACKLOG.md` to `Completed` or `Testing`.
- Log any architectural adjustments in `DECISIONS_LOG.md`.
- Record unresolved bugs clearly, commit clean atomic changes, and queue tomorrow's first task.

---

## 2. Adaptable Weekly Cadence

| Day | Primary Focus | Goal |
| :--- | :--- | :--- |
| **Monday** | Planning, Task Breakdown & Vertical Slice Kickoff | Confirm weekly milestone, unblock dependencies, start first core task |
| **Tuesday** | Core Feature Development | Deep-work vertical feature implementation |
| **Wednesday** | Backend, Database & Security Rules | Schema parity, RLS / Firestore rules, transactions, API contracts |
| **Thursday** | Frontend Polish & UX Ergonomics | Visual hierarchy, responsive tablet layout, motion, empty/error states |
| **Friday** | Testing, Debugging & Security Review | Automated unit/rules/E2E tests, edge cases, bug fixes |
| **Saturday** | Integration, Documentation & Milestone Review | Cross-feature smoke testing, update docs, demo milestone *(optional light day)* |
| **Sunday** | Rest / Recharge *(Optional 30-min backlog review)* | Sustainable pace — zero burnout mandatory rule |

---

## 3. First 30-Day Execution Calendar (Phases 1 → Early Phase 4)

> *Note: Days 7, 14, 21, and 28 are scheduled Rest/Buffer days to maintain sustainable solo velocity and absorb real-world debugging surprises.*

### Week 1: Phase 1 — Setup, Branding & Design System
| Day | Main Objective | Specific Tasks | Expected Deliverable | Testing Requirement | Definition of Done |
| :---: | :--- | :--- | :--- | :--- | :--- |
| **Day 1** | Project Identity & Clean Baseline (`FF-001`, `FF-002`) | Set unique `applicationId`, update app name & project name, generate custom adaptive launcher icon, verify clean build. | Branded compiling project skeleton | Build compiles with 0 errors | App launches with Family Feast branding & icon |
| **Day 2** | Design System Tokens & Typography (`FF-003`) | Bundle Fraunces, Plus Jakarta Sans, JetBrains Mono; define Warm Cream, Deep Ink, Hot Coral, Electric Lime, Neon Violet, Tangerine light/dark themes. | Centralized `Theme.kt` / Tailwind tokens | Visual contrast audit (WCAG AA) | Zero hardcoded colors; dark/light themes toggle cleanly |
| **Day 3** | Reusable UI Component Kit (`FF-004`) | Build primary/AI/secondary buttons, recipe card shell, provenance badges, empty/loading/error state components (all ≥48dp targets). | Core UI component library | Compose/Vitest component smoke tests | All interactive elements have `testTag` & content descriptions |
| **Day 4** | Adaptive Navigation Shell (`FF-005`) | Implement type-safe routes, bottom `NavigationBar` (phone) & `NavigationRail` (tablet), edge-to-edge safe-area insets. | Navigable 5-tab app shell | Navigation route & BackHandler test | Smooth switching across tabs on compact & expanded screens |
| **Day 5** | Backend Provisioning & Auth Foundation (`FF-006`) | Provision Firebase (`firestore` + `ai_logic`) / Supabase dev project; wire `configureAppCheck` in `MainActivity.onCreate()`. | Connected dev backend + App Check wired | Build & App Check init verification | Zero hardcoded secrets; backend config verified |
| **Day 6** | Auth Flow & Auth Gate (`FF-007`, `FF-008`) | Implement Credential Manager Google Sign-In + AuthScreen + `key(uid)` Auth Gate + `profiles`/`user_preferences` bootstrap. | Working sign-in & sign-out flow | Cancel sign-in, valid login, sign-out teardown test | Unauthenticated users strictly blocked from app tabs |
| **Day 7** | **Rest / Buffer Day** | Rest or optional Week 1 retrospective. | Sustainable energy reset | — | Ready for Week 2 |

### Week 2: Phase 2 — Multi-Family Workspaces, RBAC & Invitations
| Day | Main Objective | Specific Tasks | Expected Deliverable | Testing Requirement | Definition of Done |
| :---: | :--- | :--- | :--- | :--- | :--- |
| **Day 8** | Family Data Blueprint & Security Rules (`FF-009`) | Author `firebase-blueprint.json`, `firestore.rules` (and/or Postgres RLS migration SQL) for `profiles`, `families`, `family_members`, `invitations`. | Hardened DB security rules | Start local emulator & verify rule syntax | Deny-by-default rules enforce family membership & roles |
| **Day 9** | Create Family & Onboarding Wizard (`FF-010`) | Build 3-step *Create or Join Family* flow; transactional family + `owner` member creation; default unit preferences. | Working new-family onboarding | Atomic creation & empty-input validation test | New user lands in isolated active family workspace |
| **Day 10** | Multi-Family Workspace Switcher (`FF-011`) | Implement active `familyId` state store, top bar Switcher sheet, reactive listener teardown/rebind on switch. | Live multi-family switching | Switch between 2 families with zero stale state | Switching families cleanly swaps all scoped views |
| **Day 11** | Tokenized Family Invitations (`FF-012`) | Implement SHA-256 hashed 72h single-use invite generation, share sheet, and atomic invite redemption flow. | Working invite & join flow | Expired, reused, and valid invite tests | Invitee joins with exact assigned role |
| **Day 12** | Member & Role Management + Audit Logs (`FF-013`, `FF-014`) | Build Members screen (promote/demote, remove, leave, sole-owner guard) + append-only `activity_logs` helper. | Family administration screen | Role escalation denial & sole-owner guard tests | Only Owner/Admin can manage members; events logged |
| **Day 13** | Phase 2 Security Rules Test Suite & Deploy (`FF-015`) | Write comprehensive `firestore.test.js` (or pgTAP RLS tests) covering cross-family isolation & RBAC; run parity audit; deploy rules. | Verified Phase 2 security baseline | 100% passing rules suite | Zero cross-family read/write leaks |
| **Day 14** | **Rest / Buffer Day** | Rest or optional Phase 2 milestone review. | Phase 2 signed off | — | Ready for Phase 3 |

### Week 3: Phase 3 — Core Recipe Management & Photos
| Day | Main Objective | Specific Tasks | Expected Deliverable | Testing Requirement | Definition of Done |
| :---: | :--- | :--- | :--- | :--- | :--- |
| **Day 15** | Recipe Domain Models & Security Rules (`FF-016`) | Extend rules/migrations for `recipes`, `recipe_ingredients`, `recipe_steps`, `recipe_versions`, `collections`, `favourites`. | Recipe DB layer & rules | Rules test for Editor-own vs Admin-any edit | Viewer strictly read-only; rules passing |
| **Day 16** | Recipe Library Grid & Detail Screen (`FF-017`, `FF-018`) | Build responsive Recipe Library grid and rich Recipe Detail view (hero image, metadata pills, tabbed ingredients/steps). | Browsable cookbook UI | Empty state & populated detail render tests | Smooth scrolling; clear visual hierarchy |
| **Day 17** | Manual Recipe Editor & Ingredient Parser (`FF-019`) | Build structured Recipe Create/Edit form with inline `"2 tbsp oil"` smart parser, step reordering, and validation. | Full manual recipe creation | Parser unit tests + empty/max-length validation | Saves atomic recipe + v1 version snapshot |
| **Day 18** | Dynamic Serving Scaler & Version History (`FF-020`, `FF-021`) | Implement live `- 4 +` serving multiplier with clean fraction display; build Version History viewer & restore action. | Serving scaling + recipe versioning | Scaling math edge-case unit tests (`1/3 × 2`, `0.5x`) | Editing creates v2/v3; restore creates new version cleanly |
| **Day 19** | Media Processing Pipeline & Galleries (`FF-022`) | Integrate zero-permission Photo Picker, client ≤1.5 MB compression, EXIF GPS stripping, private upload, multi-photo gallery. | Secure private photo uploads | Oversized/invalid MIME rejection & EXIF-strip tests | Photos load fast via authorized access; zero storage perms requested |
| **Day 20** | Search, Filters, Favorites & Collections (`FF-023`, `FF-024`) | Implement instant title/ingredient search, tag/time filter chips, personal favorites toggle, and family collections CRUD. | Fast recipe discovery | Search accuracy & filter combination tests | Sub-400ms filtering; favorites persist per user |
| **Day 21** | **Rest / Buffer Day** | Rest or optional Phase 3 catch-up. | — | — | Ready for Week 4 |

### Week 4: Lightweight Home Dashboard & Phase 4A — AI Kitchen Agent Core
| Day | Main Objective | Specific Tasks | Expected Deliverable | Testing Requirement | Definition of Done |
| :---: | :--- | :--- | :--- | :--- | :--- |
| **Day 22** | Lightweight Home Dashboard & Settings (`FF-025`, `FF-026`) | Build Home Dashboard (greeting, quick actions, recent/favorite carousels, activity) + Essential Settings (units, allergens, theme). | Daily kitchen landing screen | Workspace switch refreshes dashboard; settings persist | Real family data wired; zero dead-end buttons |
| **Day 23** | Phase 3 Integration QA & Bug Fix Sprint (`FF-027`) | End-to-end walkthrough of Journeys A, B, J; fix layout, validation, or caching glitches; update docs. | Solid Phase 3 Cookbook Milestone | All unit + rules tests green | Complete manual cookbook works seamlessly across 2 families |
| **Day 24** | AI Orchestrator & Strict JSON Schema (`FF-028`) | Configure `gemini-3.8-flash` (`Schema.obj`) / server OpenAI Structured Outputs; build system prompt with epistemic truthfulness rules & 60s timeout. | Typed AI extraction engine | Schema parsing + timeout/cancellation unit tests | Raw JSON parses cleanly; missing quantities tagged `needs_verification` |
| **Day 25** | AI Kitchen Agent Chat UI & Streaming (`FF-029`) | Build Neon Violet AI Chef screen with streaming responses, conversation persistence (`ai_conversations`/`ai_messages`), and context window trimming. | Conversational AI Chef screen | Streaming TTFT & error-recovery tests | User sees live response + retryable errors on network loss |
| **Day 26** | Interactive Draft Card & Approval Gate (`FF-030`) | Build Draft Review Card with Fact/Assumption/Verify badges, inline field edit, allergen disclaimer, and authorized **Approve & Save** action. | End-to-end Journey C (Chat → Saved Recipe) | Viewer blocked from saving; approved draft saves v1 recipe | Zero unapproved DB writes; saved recipe links to conversation |
| **Day 27** | Missing-Info Clarifying Loop & Rate Limits (`FF-031`) | Refine 1–3 follow-up question loop + "Skip & Save Anyway"; enforce per-user/family daily AI rate limits & token logging. | Polished conversational drafting | Multi-turn clarification & quota-exceeded tests | User turns vague dish description into saved recipe in <60s |
| **Day 28** | **Rest / Buffer Day** | Rest or optional Alpha milestone reflection. | — | — | Ready for Days 29–30 |
| **Day 29** | Handwritten Photo OCR Extraction (`FF-032`) | Wire Photo Picker/Camera into multimodal vision prompt; surface `illegible_segments` with thumbnail compare & optional keep-scan toggle. | End-to-end Journey D (Photo → Recipe) | Clear, cursive, blurry, and non-recipe photo tests | Blurry photos fail gracefully; illegible text never silently guessed |
| **Day 30** | **Day 30 Alpha Review & Polish** (`FF-033`) | End-to-end Alpha verification of Journeys A, B, C, D, J; performance check; update backlog & prepare Weeks 5–10 MVP sprint. | **Functional Core Alpha Release** | Full regression test pass | Alpha stable; clear handoff into Day 31 |

---

## 4. Roadmap Extension Beyond Day 30 (Completing the Scoped MVP & Beyond)

Because 30 days reaches Core Alpha rather than a hardened production MVP, execution continues transparently:

- **Days 31–34 (Week 5)**: Voice-to-Recipe capture (Journey E, `FF-034`), AI ingredient substitution Q&A (`FF-035`), and AI prompt regression suite (`FF-036`).
- **Days 35–40 (Week 6)**: Phase 4B — Real-Time Shopping Manager (`FF-037`–`FF-041`): multiple lists, Recipe → Shopping List deterministic aggregation & aisle grouping, concurrent atomic checkoffs, offline indicator.
- **Days 41–48 (Weeks 7–8)**: MVP Hardening & Launch (`FF-042`–`FF-046`): Onboarding polish, full Security & RLS/Rules penetration audit, accessibility/TalkBack pass, family dogfooding bug fixes, backup/monitoring setup → **v1 MVP Release**.
- **Weeks 9–22 (Phases 5–10)**: Sequential post-MVP iterations for Meal Planner (Phase 5), Pantry Manager + Plan-to-Shopping diff (Phase 6), Cook Mode + Family Memories (Phase 7), Automation Engine + Notifications (Phase 8), Offline Sync + Data Export + GA Release (Phases 9–10).
