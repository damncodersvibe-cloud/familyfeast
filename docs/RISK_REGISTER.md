# FAMILY FEAST — PROJECT RISK REGISTER

> **Document Status:** `Approved (Discovery Baseline)`  
> **Implementation Status:** `Planned`  
> **Review Cadence:** Re-evaluated at the end of every Phase and whenever scope or vendor pricing changes.

---

## Risk Matrix Summary

| Risk ID | Risk Category | Likelihood | Impact | Priority |
| :--- | :--- | :---: | :---: | :---: |
| `R-01` | AI API Cost Escalation | Medium | High | **High** |
| `R-02` | AI Recipe Extraction Hallucination / Accuracy | High | High | **Critical** |
| `R-03` | Poor Handwritten / Lighting Photo Quality | High | Medium | **High** |
| `R-04` | Voice Recognition Accuracy (Accents & Spice Names) | High | Medium | **High** |
| `R-05` | Incorrect Ingredient Unit Aggregation / Scaling | Medium | Medium–High | **High** |
| `R-06` | Allergy & Dietary Misinformation Liability | Medium | **Critical** | **Critical** |
| `R-07` | Concurrent Shopping List Update Conflicts | Medium | Medium | **Medium** |
| `R-08` | Multi-Family Permission / Data Isolation Bugs | Low–Med | **Critical** | **Critical** |
| `R-09` | Offline Synchronization & Cache Staleness | Medium | Medium | **Medium** |
| `R-10` | Media Storage & Bandwidth Cost Growth | Low–Med | Medium | **Medium** |
| `R-11` | App Performance Degradation on Large Cookbooks | Low | Medium | **Low–Med** |
| `R-12` | Scope Creep Across 14+ Modules (Solo Burnout) | **High** | High | **Critical** |
| `R-13` | Dual-Track / Third-Party Integration Complexity | Medium | High | **High** |

---

## Detailed Risk Analysis & Mitigations

### `R-01` — AI API Cost Escalation
- **Likelihood:** Medium | **Impact:** High
- **Description:** Heavy photo OCR scans, long unbounded chat histories, or misconfigured automation loops could spike OpenAI or Cloud AI bills.
- **Mitigation:** Use cost-efficient default models (`gemini-3.8-flash` / `gpt-4o-mini`), trim chat context to sliding 8–10 turns, cap `maxOutputTokens`, enforce strict per-user/family daily quotas (30 chat/hr, 15 vision scans/day), downscale images to ≤1.5 MB before inference, and enforce automation idempotency + daily caps.
- **Monitoring Method:** Token usage logged per turn in `ai_messages` + automated Cloud/OpenAI billing alerts at 50%, 80%, and 100% monthly thresholds.
- **Fallback Plan:** Throttle non-essential AI features gracefully (clear "Daily AI limit reached — manual editor remains fully available" banner) while keeping manual recipes and shopping lists 100% functional.

### `R-02` — AI Recipe Extraction Accuracy & Silent Fabrication
- **Likelihood:** High | **Impact:** High
- **Description:** LLMs naturally try to "be helpful" by guessing missing ingredient amounts (e.g., inventing `2 tbsp salt`), ruining heirloom family dishes.
- **Mitigation:** Strict `responseSchema` with mandatory `provenance` enum (`user_fact`, `ai_assumption`, `needs_verification`), prompt rules forbidding quantity invention, 1–3 clarifying questions, and mandatory **Human Approval Draft Card** before any write.
- **Monitoring Method:** 15-case golden AI regression suite + post-launch telemetry measuring % of AI drafts edited before saving.
- **Fallback Plan:** One-tap **"Open in Manual Recipe Editor"** pre-filled with the raw text so users never lose work if extraction misses the mark.

### `R-03` — Poor Image Quality on Handwritten Recipe Cards
- **Likelihood:** High | **Impact:** Medium
- **Description:** Old stained paper, cursive handwriting, folded corners, or dim kitchen lighting causes OCR errors.
- **Mitigation:** Pre-upload framing tips, explicit `image_quality` and `illegible_segments[]` fields in vision schema, and side-by-side thumbnail comparison in the Draft Review Card highlighting uncertain lines in Tangerine.
- **Monitoring Method:** Track rate of `image_quality = 'unreadable'` responses and user edits on OCR drafts.
- **Fallback Plan:** Attach the original photo directly as a `handwritten_scan` recipe media item and let the user dictate or type the tricky lines quickly.

### `R-04` — Voice Recognition Limitations (Accents, Kitchen Noise, Regional Dishes)
- **Likelihood:** High | **Impact:** Medium
- **Description:** Regional culinary terms (e.g., *asafoetida, hing, kasuri methi, gochujang, ras el hanout*) and sizzling stove noise cause mis-transcription.
- **Mitigation:** Display live editable transcript before drafting; use culinary-context LLM post-processing (`gemini-3.8-flash` / Whisper) to correct phonetic spice typos; flag low-confidence terms in amber.
- **Monitoring Method:** Track voice-turn abandonment vs. completion rate.
- **Fallback Plan:** Instant seamless switch to text typing inside the same conversation turn without losing prior context.

### `R-05` — Incorrect Ingredient Calculations & Unit Conversions
- **Likelihood:** Medium | **Impact:** Medium–High
- **Description:** Combining incompatible kitchen units (*"1 bunch cilantro"* + *"30 g cilantro"* or *"1 pinch"* × 4) produces absurd shopping quantities.
- **Mitigation:** Deterministic unit normalization engine converting only strictly compatible units (`g↔kg`, `ml↔L`, `tsp↔tbsp↔cup`); incompatible units are displayed side-by-side (`200 g + 1 bunch`) rather than estimated; preview screen before adding to shopping list.
- **Monitoring Method:** Comprehensive unit test suite covering 30+ culinary unit edge cases + user bug reports.
- **Fallback Plan:** Editable quantity text field on every shopping list item so users can adjust in one tap.

### `R-06` — Allergy & Dietary Safety Information Errors
- **Likelihood:** Medium | **Impact:** **Critical (Physical Health Safety)**
- **Description:** AI falsely tags a recipe containing hidden allergens (e.g., Worcestershire sauce with anchovies, soy sauce with wheat, pesto with pine nuts) as allergen-free.
- **Mitigation:** Hard system prompt prohibition against certifying allergen safety; `dietary_verified_by_user` always defaults to `false` on AI drafts; prominent persistent safety disclaimer on all AI-estimated dietary tags; require explicit manual toggle for user-verified allergen status.
- **Monitoring Method:** Mandatory allergen safety check in AI regression suite before any prompt deployment.
- **Fallback Plan:** Disable automatic dietary tagging entirely via feature flag if false-negative rates exceed 0% in safety testing, showing user-selected tags only.

### `R-07` — Concurrent Shopping List Updates
- **Likelihood:** Medium | **Impact:** Medium
- **Description:** Two family members shopping simultaneously check off or add items at the same second, potentially overwriting each other's list state.
- **Mitigation:** Model every grocery item as its own row/document (`shopping_list_items`) rather than an embedded JSON array inside the list; use atomic field-level updates (`is_checked`, `checked_by`, `checked_at`) + real-time subscriptions.
- **Monitoring Method:** Automated concurrent two-client integration tests.
- **Fallback Plan:** Pull-to-refresh force resync reconciling against authoritative server state.

### `R-08` — Family Permission & Multi-Tenant Isolation Errors
- **Likelihood:** Low–Medium | **Impact:** **Critical (Privacy Breach)**
- **Description:** A bug in workspace switching, invite redemption, or database query leaks Family A's private recipes or photos to Family B.
- **Mitigation:** Database-enforced PostgreSQL `FORCE ROW LEVEL SECURITY` and Firestore Security Rules checking `family_id` membership + role on every operation; mandatory automated rules/RLS test suite on every schema change; clean listener teardown (`key(uid)` + `activeFamilyId` cancellation) on switch/sign-out.
- **Monitoring Method:** Automated CI rules/RLS tests + Phase 9 manual cross-family penetration test.
- **Fallback Plan:** Immediate security rule rollback & session token revocation playbook.

### `R-09` — Offline Synchronization Complexity
- **Likelihood:** Medium | **Impact:** Medium
- **Description:** Conflicting edits made offline in a low-signal grocery store or kitchen fail to sync or overwrite newer cloud changes.
- **Mitigation:** Defer full offline write-queue reconciliation to Phase 6/9 (keeping MVP focused and stable); limit offline writes initially to idempotent item-level shopping checkoffs (last-write-wins timestamp) while keeping full cookbook reads cached locally.
- **Monitoring Method:** Airplane-mode sync integration tests + client sync-failure logs.
- **Fallback Plan:** Read-only offline mode with clear *"Reconnect to edit"* banner if write-queue edge cases arise.

### `R-10` — Media Storage & Egress Cost Growth
- **Likelihood:** Low–Medium | **Impact:** Medium
- **Description:** Uncompressed 12 MB smartphone photos and audio recordings inflate cloud storage and bandwidth bills.
- **Mitigation:** Mandatory client-side resize/compression to WebP/JPEG ≤1.5 MB before upload; hard 10 MB server upload limit; cap MVP to 5 photos/recipe and Phase 7 audio memories to 3 minutes; automated orphan file cleanup when recipes are deleted.
- **Monitoring Method:** Weekly storage bucket size & egress dashboard review.
- **Fallback Plan:** Tighten per-family photo/audio quotas or trigger thumbnail-only serving on list views.

### `R-11` — Application Performance Degradation
- **Likelihood:** Low | **Impact:** Medium
- **Description:** Slow recipe search, janky photo grids, or slow dashboard queries once a family stores 300+ recipes.
- **Mitigation:** Composite DB indexes (`(family_id, updated_at DESC)`), PostgreSQL GIN `search_vector` index, paginated list loading (25 items/page), Coil/Next Image lazy caching, and `remember`/`derivedStateOf` Compose recomposition discipline.
- **Monitoring Method:** Seeded 500-recipe performance benchmark in Phase 9.
- **Fallback Plan:** Server-side cursor pagination and lightweight summary projection documents.

### `R-12` — Scope Expansion & Solo Developer Burnout
- **Likelihood:** **High** | **Impact:** High
- **Description:** Attempting to build all 14+ modules (Meal Planner, Pantry, Cook Mode, Memories, Automation) simultaneously before shipping MVP causes infinite delay and burnout.
- **Mitigation:** Hard MVP gate locking Phases 1–4 to Auth, Multi-Family, Recipes, AI Kitchen Agent, and Shopping Manager; WIP limit of 2 Kanban tasks; mandatory weekly rest day; honest 8–10 week MVP schedule.
- **Monitoring Method:** Weekly Saturday milestone review comparing actual vs. planned velocity in `TASK_BACKLOG.md`.
- **Fallback Plan:** Cut Voice Capture (`FF-034`) or Recipe Versioning (`FF-021`) into Fast-Follow v1.1 if MVP slips past Week 10.

### `R-13` — Dual-Track Maintenance & External Integration Complexity
- **Likelihood:** Medium | **Impact:** High
- **Description:** Trying to code both the Native Android app and Next.js Web app simultaneously as a solo developer doubles engineering time.
- **Mitigation:** Share one unified domain model, schema contract, and UX system, but **execute sequentially** — deliver the primary track to MVP first (Track A Android inside this AI Studio workspace, or Track B Web if chosen), then port to the second track once the product loop is proven.
- **Monitoring Method:** Track decision explicitly in `DECISIONS_LOG.md` (`ADR-001`).
- **Fallback Plan:** Ship primary platform MVP first; publish web invite landing page as minimal companion if needed before full web parity.
