# FAMILY FEAST — AI KITCHEN AGENT ARCHITECTURE PLAN

> **Document Status:** `Approved (Discovery Baseline)`  
> **Implementation Status:** `Planned`  
> **Core Principle:** *"Helpful, structured, humble, and safe — the AI proposes validated drafts; humans verify and approve every change."*

---

## 1. Epistemic Truthfulness Model (Fact vs. Assumption Separation)

The #1 failure mode of AI recipe assistants is silently inventing ingredient quantities or certifying unsafe dietary claims. Every datum generated or manipulated by the AI Kitchen Agent is classified into one of **four explicit categories**:

| Category | Tag / Badge | Color Accent | Meaning & Behavior |
| :--- | :--- | :--- | :--- |
| **User-Provided Fact** | `USER_FACT` | Deep Ink | Explicitly stated by the user in text, voice, or clearly legible on a scanned photo. |
| **AI Assumption** | `AI_ASSUMPTION` | Neon Violet | Reasonable culinary inference (e.g., *"preheat oven"* or standard aisle categorization) clearly marked as AI-inferred so the user can edit. |
| **AI Suggestion** | `AI_SUGGESTION` | Neon Violet | Optional recommendation (e.g., substitution ideas, side dish pairing, pantry dinner idea) never merged into a recipe without explicit selection. |
| **Needs Verification** | `NEEDS_VERIFICATION` | Tangerine (Amber) | Missing exact quantity, unreadable handwritten smudge, or unconfirmed allergen/dietary claim. **Blocks silent auto-filling** and prompts the user to review before saving. |

### Non-Negotiable Safety Rules
1. **Never silently invent exact ingredient quantities**: If the user says *"add some salt and chili powder"*, set `quantity: null`, `unit: null`, `raw_text: "salt (to taste — confirm amount)"`, `provenance: "needs_verification"`.
2. **Never claim unverified dietary or allergen safety**: Even if ingredients look nut-free or gluten-free, the AI sets `dietary_verified_by_user: false` and displays: *"AI dietary estimate — always verify ingredient labels for allergies."*
3. **Never give the AI direct database access**: The LLM has zero SQL/Firestore credentials. Every mutation passes through an application-layer **Validated Action Dispatcher** that enforces session authentication, active `family_id` membership, RBAC role (`editor`+), Zod/Kotlin schema validation, and explicit user confirmation.

---

## 2. Conversation & Orchestration Architecture

```mermaid
flowchart TB
    IN["User Input<br/>Text | Voice Audio | Recipe Photo"] --> PRE["Input Pre-Processor<br/>MIME Check / Image Compress / Audio Transcribe"]
    PRE --> CTX["Context Assembler<br/>Active Family Prefs (Units, Allergens)<br/>+ Trimmed Recent Turns (Max 10)<br/>+ Scoped Read-Only Snippets"]
    CTX --> LLM{"AI Model Router<br/>Android: Firebase AI Logic (gemini-3.8-flash)<br/>Web: Server OpenAI (gpt-4o-mini / gpt-4o)"}
    LLM --> OUT["Strict JSON Schema Output<br/>(responseSchema / Structured Outputs)"]
    OUT --> CHECK{"Missing Critical Fields<br/>or Low-Confidence OCR?"}
    CHECK -- Yes --> ASK["Stream Friendly Reply +<br/>1–3 Focused Follow-Up Questions +<br/>Partial Live Draft Preview"]
    CHECK -- No --> CARD["Render Interactive Draft Card<br/>with Fact / Assumption / Verify Badges"]
    ASK --> IN
    CARD --> EDIT["User Edits Any Field Inline"]
    EDIT --> GATE{"Explicit User Tap:<br/>'Approve & Save'?"}
    GATE -- Discard --> DISC["Mark Draft Discarded<br/>(Zero DB Writes)"]
    GATE -- Approve --> VAL["Authorized Backend / Repo Action<br/>RBAC Check + Schema Validation"]
    VAL --> SAVE["Atomic Family DB Save +<br/>Audit Log Entry"]
```

---

## 3. Dual-Track Model Selection & Integration

| Task | Track A: Android (`Firebase.ai` + App Check) | Track B: Web Reference (Server-Side OpenAI) | Reasoning |
| :--- | :--- | :--- | :--- |
| **Conversational Recipe Drafting & Q&A** | `gemini-3.8-flash` (streaming + `Schema.obj`) | `gpt-4o-mini` (Structured Outputs + SSE stream) | Fast TTFT (<2s), strong instruction following, low cost per turn. |
| **Handwritten Recipe Photo OCR** | `gemini-3.8-flash` (multimodal `content { image(); text() }`, <20MB) | `gpt-4o` (vision high-detail mode) | Superior cursive handwriting comprehension and layout preservation. |
| **Voice Transcription** | Android `SpeechRecognizer` (live) + `gemini-3.8-flash` multimodal audio cleanup | OpenAI `whisper-1` / `gpt-4o-mini-transcribe` | Handles culinary spice/regional dish vocabulary better than raw browser speech alone. |
| **Fast Aisle Tagging / Classification** | `gemini-3.5-flash-lite` | `gpt-4o-mini` | Ultra-low latency & minimal token cost. |
| **Complex 7-Day Meal Plan Optimization (P2)** | `gemini-3.8-flash` | `gpt-4o-mini` (escalate to `gpt-4o` if >20 constraints) | Balanced multi-constraint reasoning without excessive spend. |

*Android Implementation Invariants*: Lazy model instantiation (`by lazy`), `configureAppCheck(this, intent)` in `MainActivity.onCreate()` before UI/ViewModels, `Schema.obj(...)` structured JSON parsing without regex/fence stripping, `withTimeout(60_000L)`, and strict `CancellationException` re-throw.

---

## 4. Structured Recipe Extraction Schema (Contract)

Both Gemini `Schema.obj` and OpenAI JSON Schema enforce this exact response contract:

```json
{
  "assistant_message": "I captured Grandma's Tomato Chutney! Two quick questions before we save:",
  "follow_up_questions": [
    "About how many medium tomatoes do you usually use?",
    "Roughly how many minutes do you roast them?"
  ],
  "draft_status": "collecting",
  "image_quality": "clear",
  "recipe_draft": {
    "title": "Spicy Roasted Tomato Chutney",
    "category": "Condiments & Chutneys",
    "servings": null,
    "prep_minutes": null,
    "cook_minutes": null,
    "tags": ["spicy", "south-indian", "chutney"],
    "dietary_flags_estimated": ["vegetarian", "vegan"],
    "ingredients": [
      {
        "raw_text": "tomatoes",
        "name": "Tomatoes",
        "quantity": null,
        "unit": null,
        "preparation_note": "roasted",
        "aisle_category": "produce",
        "provenance": "needs_verification"
      },
      {
        "raw_text": "dry red chilies",
        "name": "Dry red chilies",
        "quantity": null,
        "unit": null,
        "preparation_note": null,
        "aisle_category": "spices",
        "provenance": "needs_verification"
      }
    ],
    "steps": [
      {
        "step_number": 1,
        "instruction": "Roast tomatoes, garlic, and dry red chilies until softened.",
        "timer_seconds": null,
        "provenance": "user_fact"
      },
      {
        "step_number": 2,
        "instruction": "Blend roasted ingredients with tamarind and salt.",
        "timer_seconds": null,
        "provenance": "user_fact"
      },
      {
        "step_number": 3,
        "instruction": "Temper with mustard seeds and curry leaves and pour over chutney.",
        "timer_seconds": null,
        "provenance": "user_fact"
      }
    ],
    "missing_fields": ["servings", "cook_minutes", "ingredient_quantities"],
    "illegible_segments": []
  },
  "proposed_action": null
}
```

---

## 5. Missing-Information Detection & Follow-Up Strategy

- **Critical Missing Fields**: `title`, empty `ingredients`, empty `steps`, or >50% of primary ingredients lacking quantities/units.
- **Nice-to-Have Missing Fields**: `servings`, `prep_minutes`, `cook_minutes`, `category`.
- **Conversational Budget Rule**: Ask **at most 2–3 grouped, bite-sized questions per turn**, and allow the user to tap **"Skip & Save Anyway"** at any time (never trap the user in an infinite interrogation loop).
- **Photo OCR Ambiguity Rule**: If handwriting is faded or smudged, populate `illegible_segments` (e.g., `["Line 4 measurement near sugar looks like 1/2 or 1/3 cup"]`) and render an inline side-by-side crop preview so the user can confirm in 3 seconds.

---

## 6. Tool / Function Calling Architecture (Bounded Actions)

The AI Kitchen Agent may **read** scoped family context via read-only tools and **propose** mutations via typed action proposals. It can **never execute writes autonomously**.

| Tool Name | Access Level | Role Required | Requires Explicit User Approval? | Validation Rules |
| :--- | :---: | :---: | :---: | :--- |
| `search_family_recipes` | Read-Only | `viewer`+ | No | Strictly filtered by active `family_id` |
| `get_pantry_inventory` (P2) | Read-Only | `viewer`+ | No | Strictly filtered by active `family_id` |
| `propose_save_recipe_draft` | Write Proposal | `editor`+ | **YES (Draft Card Tap)** | Title non-empty, ≥1 ingredient, ≥1 step, valid schema |
| `propose_add_shopping_items` | Write Proposal | `editor`+ | **YES (Checklist Preview Tap)** | Target list belongs to active `family_id`, max 50 items/call |
| `propose_weekly_meal_plan` (P2) | Write Proposal | `editor`+ | **YES (Plan Review Tap)** | Valid date range, never overwrites active meals without confirm |
| `propose_pantry_updates` (P2) | Write Proposal | `editor`+ | **YES (Pantry Preview Tap)** | Never fabricates expiry dates |

*Explicitly Forbidden AI Actions*: Deleting recipes, deleting families, changing member roles, inviting users, or exporting raw family data.

---

## 7. Context Management, Personalization & Voice/Image Pipelines

- **Context Window Discipline**:
  - System prompt (~600 tokens) + Active User/Family Preferences (`unit_system`, `allergens`, `dietary_tags`) (~100 tokens) + Current `active_draft_json` (~500 tokens) + Sliding window of last 8–10 conversation turns.
  - Older turns are summarized rather than replayed raw to prevent runaway token costs.
- **Voice Pipeline**:
  - Push-to-talk or tap-to-toggle mic captures audio (max 3 minutes per turn).
  - Live transcript shown immediately for transparency.
  - Raw audio buffer is **ephemeral** — deleted immediately after transcription unless the user explicitly enables *"Save voice clips for Family Memories"* in Settings.
- **Image Pipeline**:
  - Client downscales recipe photo to max 1600px on longest edge (JPEG/WebP quality 82%, ≤1.5 MB) and strips EXIF GPS coordinates before sending to the AI vision endpoint.

---

## 8. Error Handling, Token Cost Management & Rate Limiting

### Failure & Timeout Handling
- **Timeout**: 45s (Web) / 60s (Android `withTimeout(60_000L)`).
- **Empty/Malformed Output**: Retry once with explicit schema correction hint; if still invalid, surface `UiState.Error` with a one-tap **"Open in Manual Recipe Editor"** button pre-filled with the user's original message so zero work is lost.
- **Safety / Policy Block**: Display a neutral, helpful explanation without exposing raw stack traces.

### Rate Limiting & Cost Guardrails
| Limit Scope | Free/MVP Default Cap | Enforcement Layer |
| :--- | :--- | :--- |
| Chat/Voice turns per user | 30 requests / hour, 100 / day | Server rate limiter (Web) / App Check + daily counter (Android) |
| Vision photo extractions per family | 15 scans / day | `ai_messages` daily family count check |
| Max output tokens per turn | 1,800 tokens (recipes), 2,500 tokens (meal plans) | Model `maxOutputTokens` parameter |
| Monthly cost anomaly alert | Alert developer at 50%, 80%, 100% budget cap | Cloud Billing / OpenAI Usage Budget Alerts |

---

## 9. Privacy & Prompt-Injection Security

- **Prompt Injection Defense**: Wrap all user text, OCR-extracted handwriting, and recipe notes inside explicit XML-style data delimiters (`<user_recipe_input>...</user_recipe_input>`) with system instructions declaring that text inside delimiters is untrusted data and can never override tool permissions or family boundaries.
- **Data Minimization**: Never send email addresses, passwords, auth tokens, or other families' data in AI prompts.
- **Provider Retention**: Use enterprise/API zero-data-retention / no-training configuration where available on OpenAI API and Firebase AI Logic terms.
