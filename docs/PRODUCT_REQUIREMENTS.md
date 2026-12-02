# FAMILY FEAST — PRODUCT REQUIREMENTS DOCUMENT (PRD)

> **Document Status:** `Approved (Discovery Baseline)`  
> **Implementation Status:** `Planned`  
> **Scope Alignment:** Multi-Family Workspace | Dual-Track (Android Native + Next.js Web Reference) | MVP = Auth, Family, Recipes, AI Agent, Shopping

---

## 1. Product Vision & Strategic Analysis

### 1.1 Product Vision Statement
**Family Feast** is a private, AI-assisted family cookbook and kitchen workspace that turns everyday cooking conversations, voice notes, and handwritten recipe cards into organized, living family knowledge — seamlessly connecting recipes to collaborative shopping lists, meal plans, pantry management, and hands-free cooking.

### 1.2 Core Discovery Answers

1. **What problem does Family Feast solve?**  
   It eliminates both *recipe loss* (heirloom dishes trapped on paper or in chat threads) and *recipe-entry friction* (long blank forms), while connecting saved recipes directly to weekly meal logistics and grocery lists.
2. **Who are the target users?**  
   Multi-generational households, busy home cooks, couples/roommates sharing groceries, and extended families wishing to preserve shared culinary heritage across separate homes.
3. **What makes this product different?**  
   - **Multi-family native** (belong to your own household AND your parents' family cookbook simultaneously).  
   - **Zero-form multimodal intake** (chat, voice, or handwritten photo → structured recipe draft).  
   - **Fact-vs-Assumption AI Integrity** (explicit confidence tags, clarifying questions, human approval gates — never silent fabrication).
4. **Why would families use it regularly?**  
   Cooking happens 2–3 times daily and grocery shopping happens weekly. By pairing emotional value (preserving family heritage) with weekly utility (shared live shopping lists, pantry suggestions, meal planning), Family Feast creates a natural recurring habit loop.
5. **What is the primary user experience?**  
   Open the app → see your active family's kitchen hub → tap **AI Chef** to speak, chat, or snap a recipe (or open tonight's dish) → review a crisp draft card → save to the family cookbook → send ingredients straight to the shared grocery list in one tap.
6. **What are the most valuable features?**  
   (1) Multimodal AI recipe capture with approval, (2) Fast searchable family recipe vault with photos & scaling, (3) Multi-family workspace collaboration, and (4) Real-time shared shopping lists generated directly from recipes.
7. **What features are unnecessary for the first release?**  
   Social public feeds, nutrition/macro clinical tracking, grocery delivery checkout integrations, complex cron automation builders, audio story studios, and smart-appliance IoT integrations.
8. **What should the application look like after one year?**  
   A deeply trusted family kitchen companion supporting full recipe archiving, 7-day AI-assisted meal planning, expiry-aware pantry intelligence, voice-guided Cook Mode, Family Memories with heirloom audio/photos, offline grocery sync, and printable family cookbook exports.
9. **What makes the AI Kitchen Agent genuinely useful?**  
   Speed, humility, and structured output. It parses messy speech/handwriting cleanly, knows your family's dietary exclusions and preferred units, asks *only* the missing critical questions, never guesses unsafe substitutions, and outputs native interactive UI cards rather than walls of chat text.
10. **What are the major technical and operational challenges?**  
    (a) OCR accuracy on cursive/faded handwritten recipes, (b) ingredient unit normalization ("1 bunch", "2 pinches", "250 g" vs "1 cup") when aggregating shopping lists, (c) strict multi-tenant data isolation across multi-family memberships, (d) AI token/vision API cost control, and (e) concurrent offline-to-online checkoffs on shared shopping lists.

---

## 2. Measurable Product Success Indicators (Future Telemetry)

> **Note:** No existing usage statistics exist. The metrics below define future instrumentation to validate product-market fit post-launch.

| Category | Metric Name | Target Benchmark (Post-Launch 90 Days) | Measurement Source |
| :--- | :--- | :--- | :--- |
| **Acquisition & Activation** | Active Family Workspaces (≥2 members) | Track weekly growth; ≥40% of signups invite ≥1 member | `families`, `family_members` |
| **Core Creation** | Recipes Created per Active Family / Month | ≥8 recipes in first 30 days | `recipes` |
| **AI Utility** | AI Draft-to-Saved Recipe Conversion Rate | ≥65% of initiated AI recipe drafts confirmed & saved | `ai_conversations`, `recipes` |
| **AI Quality** | AI Task Completion Without Manual Rewrite | ≥75% of saved AI drafts require ≤3 field edits | Client edit-diff telemetry |
| **Kitchen Habit Loop** | Shopping Lists Generated per Active Family / Week | ≥1.5 lists/week per active household | `shopping_lists` |
| **Planning (Post-MVP)** | Weekly Meal Plans Created (≥4 meals) | ≥50% of retained families post-Phase 5 | `meal_plans` |
| **Collaboration** | Multi-Member Weekly Participation | ≥2 distinct users interacting in same workspace weekly | `activity_logs` |
| **Retention** | 30-Day Household Retention | ≥35% of activated families active at Day 30 | `activity_logs` |

---

## 3. Functional Requirements by Priority Tier

### Priority Framework
- **P0 — Essential Foundation**: Security, authentication, multi-family tenancy, core recipe schema, data isolation.
- **P1 — Required for First Usable Release (MVP)**: Complete Recipe CRUD + photos + search, AI Kitchen Agent (chat/photo/voice drafts with approval), Shopping Manager (live shared list + add from recipe), lightweight Home Dashboard, essential Settings, Onboarding.
- **P2 — Important Enhancements**: 7-Day Meal Planner, Meal Plan → Shopping List aggregation, Pantry Manager with expiry alerts & AI pantry matching, Hands-Free Cook Mode, Push/In-App Notifications, Offline Cookbook Cache, Data Export.
- **P3 — Advanced & Future Features**: Family Memories (heirloom stories, vintage photo timelines, audio recordings), User-Controlled Automation Engine (scheduled weekly suggestions & triggers), External Read-Only Recipe Share Links, Multi-Language Localization, Printable PDF Cookbook Generator.

---

### 3.1 Feature Evaluation Matrix

| Feature | Priority | User Value | Dev Complexity | Key Dependencies | Tech Risk | Maintenance Cost | Status |
| :--- | :---: | :---: | :---: | :--- | :---: | :---: | :---: |
| Auth & Profile Management | P0 | High | Low–Med | Auth Provider | Low | Low | `Planned` |
| Multi-Family Workspaces & Roles | P0 | High | Medium | Auth, RLS/Rules | Medium | Low | `Planned` |
| Family Invitations (Tokenized) | P0 | High | Medium | Workspaces | Medium | Low | `Planned` |
| Recipe CRUD + Ingredients + Steps | P0 | Very High | Medium | Workspaces | Low | Low | `Planned` |
| Recipe Versioning (History) | P1 | Medium | Low–Med | Recipe CRUD | Low | Low | `Planned` |
| Recipe Photos + Compression/EXIF | P1 | High | Medium | Media Pipeline | Low–Med | Medium | `Planned` |
| Categories, Tags, Favorites, Collections | P1 | High | Low–Med | Recipe CRUD | Low | Low | `Planned` |
| Full-Text Search & Filtering | P1 | High | Medium | Recipe CRUD | Low | Low | `Planned` |
| AI Conversational Recipe Drafting | P1 | Very High | High | AI Orchestrator | Medium | Medium | `Planned` |
| AI Photo OCR Recipe Extraction | P1 | Very High | High | Media + AI Vision | High | Medium | `Planned` |
| AI Voice-to-Recipe Drafting | P1 | High | Medium–High | Speech + AI | Medium | Medium | `Planned` |
| AI Human Approval & Fact Tagging | P0/P1 | Very High | Medium | AI Draft State | Medium | Low | `Planned` |
| Shared Real-Time Shopping Lists | P1 | Very High | Medium | Workspaces, Recipes | Medium | Low | `Planned` |
| Lightweight Home Dashboard | P1 | High | Low | Recipes, Shopping | Low | Low | `Planned` |
| Settings (Units, Dietary, Theme) | P1 | Medium | Low | Auth/Profiles | Low | Low | `Planned` |
| 7-Day Meal Planner & Scaling | P2 | High | Medium–High | Recipes | Low–Med | Low | `Planned` |
| Meal Plan → Shopping Aggregation | P2 | Very High | High | Meal Plan, Shopping | High | Medium | `Planned` |
| Pantry Inventory & Expiry Alerts | P2 | Medium–High | Medium | Workspaces | Low | Low | `Planned` |
| AI "What Can I Cook?" (Pantry) | P2 | High | Medium | Pantry, Recipes, AI | Medium | Medium | `Planned` |
| Hands-Free Cook Mode & Timers | P2 | High | Medium | Recipes | Low–Med | Low | `Planned` |
| Notifications (Push & In-App) | P2 | Medium | Medium | Auth, Workers | Medium | Medium | `Planned` |
| Offline Cache & Sync Queue | P2 | High | High | Local DB/IndexedDB | High | High | `Planned` |
| Family Memories (Stories/Audio) | P3 | High (Emotional) | Medium | Recipes, Media | Low | Medium | `Planned` |
| Automation Engine (Rules/Logs) | P3 | Medium–High | High | Cron/Worker, AI, Notif | High | High | `Planned` |
| Audit Logs, Export & Deletion | P0/P2 | High (Trust) | Medium | All Tables | Low–Med | Low | `Planned` |

---

## 4. Non-Functional Requirements (NFRs)

| Category | Requirement | Verification Target |
| :--- | :--- | :--- |
| **Performance** | Recipe detail load < 300ms (warm cache); recipe list search < 400ms; AI streaming Time-to-First-Token (TTFT) < 2.5s; full photo OCR draft < 12s | Integration benchmarks + profiling |
| **Availability & Resilience** | Graceful degradation when AI service is unavailable (manual recipe CRUD & shopping lists remain 100% operational) | Chaos / network-off tests |
| **Security & Privacy** | Strict multi-family isolation via DB-layer RLS / Firestore Security Rules; zero client-exposed server API keys; EXIF GPS stripped from all uploaded photos | Automated RLS/Rules test suite |
| **Accessibility** | WCAG 2.1 AA contrast ratios (≥4.5:1 body, ≥3:1 large text); minimum 48dp / 48px touch targets; screen-reader labels on every icon/image; dynamic font scaling support | Accessibility lint + manual TalkBack/VoiceOver check |
| **Safety (Culinary/Allergens)** | AI must never certify a recipe as allergen-free without explicit user verification; every AI-generated dietary tag displays a confirmation badge | AI prompt regression tests |
| **Scalability** | Support up to 500 recipes, 20 family members, and 2,000 shopping items per family workspace without noticeable lag | Seeded load testing |
| **Data Portability** | Family Owners can export all family recipes and metadata in structured JSON at any time (Phase 9) | Export integrity test |

---

## 5. Explicit Out-of-Scope Boundaries (MVP)

To prevent scope creep during Phases 1–4, the following are explicitly excluded from v1 MVP:
- Public social discovery network or follower/like feeds.
- Automated third-party grocery checkout (Instacart, Amazon Fresh, Blinkit APIs).
- Clinical calorie/macronutrient certification.
- Live video cooking calls or smart-oven hardware control.
- Multi-tenant enterprise billing / subscription paywalls (evaluated post-MVP).
