# FAMILY FEAST — COMPLETE USER JOURNEYS

> **Document Status:** `Approved (Discovery Baseline)`  
> **Implementation Status:** `Planned`  
> **Coverage:** All 12 Core Journeys (A–L), including Mermaid sequence/flow diagrams, database mutations, permissions, and failure recovery.

---

## Journey A: New Family Joins Family Feast (`MVP` | `Planned`)

- **Starting Point**: Unauthenticated user opens Family Feast for the first time.
- **User Actions**:
  1. Taps **Sign in with Google** (Android Credential Manager) or **Create Account** (Web Email/OAuth).
  2. Completes authentication and enters display name (pre-filled from provider).
  3. Chooses **Create a New Family** (or **Have an Invite Code?**).
  4. Enters family name (e.g., *"The Sharma Kitchen"*), default measurement unit (`metric`/`imperial`), and optional dietary notes.
  5. Lands on the Home Dashboard with guided empty-state prompts (*Tell AI a Recipe*, *Scan Handwritten Card*, *Add Manually*).
- **System Response**: Provisions `profiles` & `user_preferences`, atomically creates `families` + `family_members` (`role = owner`), sets `active_family_id`, logs `family_created`.
- **AI Involvement**: None during signup; offers optional first-recipe AI welcome prompt afterward.
- **Database Changes**: `INSERT profiles`, `INSERT user_preferences`, `INSERT families`, `INSERT family_members (role='owner')`, `INSERT activity_logs`.
- **Permissions**: Authenticated user creating own workspace.
- **Success State**: User is signed in as `owner` inside their isolated active family workspace.
- **Possible Failure Cases**:
  - User cancels Google Sign-In sheet → return cleanly to Auth Screen (`isLoading = false`), no error crash.
  - Network drop mid-family creation → transactional rollback; retry button preserves form input.

```mermaid
sequenceDiagram
    actor User
    participant App as Client App (Android / Web)
    participant Auth as Auth Provider (Firebase / Supabase)
    participant DB as Database (Firestore / Postgres RLS)

    User->>App: Tap "Sign in with Google" / "Sign Up"
    App->>Auth: Authenticate user
    Auth-->>App: Verified UID + Session Token
    App->>DB: Check existing profile & family_members
    DB-->>App: No memberships found
    App->>User: Show "Create or Join Family" Onboarding
    User->>App: Submit Family Name + Unit Preference
    App->>DB: Atomic Transaction: INSERT family + member(owner) + prefs
    DB-->>App: Active Family Workspace Ready
    App->>User: Render Home Dashboard (Empty State CTAs)
```

---

## Journey B: User Manually Adds a Family Recipe (`MVP` | `Planned`)

- **Starting Point**: Home Dashboard or Recipes tab inside an active family workspace.
- **User Actions**:
  1. Taps **+ Add Recipe → Create Manually**.
  2. Enters title, category, servings, prep/cook times, and optional family story note.
  3. Selects 1–3 photos via Android Photo Picker / web file picker.
  4. Adds structured ingredients (quantity, unit, name, prep note) and ordered steps (with optional step timers).
  5. Assigns tags/collections and taps **Save Recipe**.
- **System Response**: Validates inputs, strips EXIF & compresses photos client-side, uploads photos to private storage, atomically persists recipe + ingredients + steps + `recipe_versions (v1)` + `activity_logs`.
- **AI Involvement**: None.
- **Database Changes**: `INSERT recipes`, `INSERT recipe_ingredients[]`, `INSERT recipe_steps[]`, `INSERT recipe_media[]`, `INSERT recipe_versions (version=1)`, `INSERT activity_logs`.
- **Permissions**: Active family member with role `owner`, `admin`, or `editor` (`viewer` cannot see create button and is blocked at DB rules).
- **Success State**: Recipe appears immediately in the family cookbook and Home Dashboard.
- **Possible Failure Cases**:
  - Photo exceeds 10 MB or invalid file type → inline validation error before upload.
  - Partial upload failure → recipe draft preserved locally; retry upload without losing typed ingredients.

---

## Journey C: User Describes a Dish to the AI Agent & Gets a Recipe Draft (`MVP` | `Planned`)

- **Starting Point**: Home Dashboard or Recipes tab → taps **AI Chef** FAB.
- **User Actions**:
  1. Types naturally: *"Save my mom's spicy tomato chutney — we roast tomatoes, garlic, dry red chilies, blend with tamarind and salt, then temper with mustard seeds and curry leaves."*
  2. Reviews AI's streaming response and 2 short clarifying questions (*"Roughly how many tomatoes and red chilies for a standard batch? And how long do you roast them?"*).
  3. Replies: *"4 medium tomatoes, 5 chilies, roast 10 minutes."*
  4. Inspects the live **Recipe Draft Card** (with `User Fact` vs `AI Assumption` badges), adjusts servings to `6`, and taps **Approve & Save to Cookbook**.
- **System Response**: Streams structured extraction, tracks `missing_fields`, updates draft JSON in conversation state, and only upon explicit button tap executes validated `saveRecipeFromDraft` backend/repository mutation.
- **AI Involvement**: Conversational extraction, missing-field detection, structured JSON schema generation, follow-up dialogue.
- **Database Changes**: `INSERT ai_conversations`, `INSERT ai_messages` (turns); upon approval only: `INSERT recipes`, `recipe_ingredients`, `recipe_steps`, `recipe_versions (v1)`, `activity_logs`.
- **Permissions**: `editor`+ to approve/save into family cookbook (`viewer` can chat for info only; save action disabled and denied server-side).
- **Success State**: Complete structured recipe saved with `source = 'ai_chat'` and linked `ai_conversation_id`.
- **Possible Failure Cases**:
  - AI timeout (>60s) or quota limit → display clear error banner with **Retry** and **Edit Manually** fallback (never lose user's text).
  - Malformed model output → caught by schema validator; retries once silently, then falls back to manual editor pre-filled with raw text.

```mermaid
sequenceDiagram
    actor User
    participant UI as AI Chef UI
    participant Agent as AI Orchestrator (Gemini / OpenAI)
    participant Validator as Schema & Auth Validator
    participant DB as Family Database

    User->>UI: Describes dish in natural language
    UI->>Agent: Prompt + Family Unit/Dietary Prefs + JSON Schema
    Agent-->>UI: Streamed Reply + Partial Draft + Missing Fields (2 Qs)
    UI->>User: Shows Draft Preview + Amber Missing Badges + Follow-up Qs
    User->>UI: Answers missing quantities & roast time
    UI->>Agent: Updated context turn
    Agent-->>UI: Complete Validated Recipe Draft (status=draft_ready)
    UI->>User: Interactive Draft Card ("Review & Approve")
    User->>UI: Taps "Approve & Save"
    UI->>Validator: Verify role >= editor & validate payload
    Validator->>DB: Atomic Save (recipe + ingredients + steps + version 1)
    DB-->>UI: Saved Recipe ID
    UI->>User: Toast "Saved to Family Cookbook!" + Open Recipe
```

---

## Journey D: User Uploads a Handwritten Recipe Photograph (`MVP` | `Planned`)

- **Starting Point**: AI Chef screen or Add Recipe menu → taps **Scan Handwritten Recipe**.
- **User Actions**:
  1. Picks an image from Photo Picker or captures photo with Camera.
  2. Crops/rotates if needed and taps **Extract Recipe**.
  3. Reviews extracted Draft Card alongside a split/collapsible thumbnail of the original photo.
  4. Corrects two amber `[Needs Verification]` items where cursive handwriting was smudged (e.g., *"1 tsp or 1 tbsp?"*).
  5. Chooses whether to keep the original handwritten card attached as a Family Memory photo and taps **Save Recipe**.
- **System Response**: Compresses image, strips EXIF, sends multimodal vision prompt enforcing strict no-hallucination rules (`illegible_segments[]`), maps extracted text into typed draft.
- **AI Involvement**: Multimodal Vision OCR + structured recipe parsing + ambiguity flagging.
- **Database Changes**: Private upload to `recipe_media` (optional keep), `ai_conversations`/`ai_messages` log, and on approval `INSERT recipes` + child tables (`source = 'ai_photo'`).
- **Permissions**: `editor`+ for saving; Android zero-permission Photo Picker (or runtime `CAMERA` permission only if taking a new photo).
- **Success State**: Digitized recipe saved cleanly with original handwritten card preserved alongside it.
- **Possible Failure Cases**:
  - Blurry/dark photo → AI returns `image_quality = 'unreadable'`, prompts user to retake with lighting tips.
  - Non-recipe photo uploaded → politely informs user no recipe was detected and offers retry.

---

## Journey E: User Speaks a Recipe Instead of Typing (`MVP` | `Planned`)

- **Starting Point**: AI Chef screen → taps and holds (or toggles) **Speak Recipe** microphone button.
- **User Actions**:
  1. Grants runtime `RECORD_AUDIO` / browser mic permission when first prompted.
  2. Speaks casually for 45 seconds describing ingredients and method while cooking.
  3. Taps **Stop**; sees live/final transcript appear cleanly.
  4. Edits any misheard spice name if needed, answers one clarifying question on cooking time, and taps **Approve & Save**.
- **System Response**: Captures audio stream, transcribes via SpeechRecognizer / Whisper / Gemini multimodal audio, discards raw audio immediately unless user opted into saving voice memory, and feeds transcript into the structured recipe extractor.
- **AI Involvement**: Audio transcription + noisy speech cleanup + structured JSON extraction.
- **Database Changes**: `ai_conversations`, `ai_messages`; on approval `INSERT recipes` (`source = 'ai_voice'`) + child tables.
- **Permissions**: Runtime microphone permission + family `editor`+ role.
- **Success State**: Hands-free spoken recipe converted into clean structured format in under 60 seconds.
- **Possible Failure Cases**:
  - Mic permission denied → explain why mic is needed and offer instant fallback to typing.
  - Background kitchen noise garbles words → highlight low-confidence terms in amber for quick tap-to-fix.

---

## Journey F: User Plans Seven Days of Meals (`Post-MVP — Phase 5` | `Planned`)

- **Starting Point**: Bottom/side nav → **Meal Planner**.
- **User Actions**:
  1. Views the 7-day weekly grid (Mon–Sun: Breakfast, Lunch, Dinner).
  2. Assigns family recipes manually to 4 nights, adjusting Friday dinner from `4` to `8` servings for guests.
  3. Taps **Suggest Remaining Dinners** to let AI propose 3 balanced family recipes based on dietary rules and pantry stock.
  4. Swaps one suggestion and taps **Confirm Week Plan**.
- **System Response**: Persists weekly plan and slot items with serving overrides.
- **AI Involvement**: Optional gap-filling suggestion tool grounded strictly in family recipes + dietary preferences.
- **Database Changes**: `UPSERT meal_plans`, `INSERT/UPDATE meal_plan_items[]`, `INSERT activity_logs`.
- **Permissions**: `editor`+ (`viewer` sees read-only weekly schedule).
- **Success State**: Entire household sees the confirmed 7-day menu on Home Dashboard and Meal Planner.
- **Possible Failure Cases**:
  - Family has <3 saved recipes → AI transparently notes limited library and offers to draft new recipe ideas separately.

---

## Journey G: User Converts a Meal Plan (or Recipe) into a Shopping List (`Recipe→List MVP` | `Plan→List Phase 6` | `Planned`)

- **Starting Point**: Recipe Detail Screen (*MVP*) or Meal Planner Screen (*Phase 6*) → taps **Generate Shopping List**.
- **User Actions**:
  1. Selects date range (e.g., Mon–Fri) or target recipe servings.
  2. Toggles **"Subtract Pantry Stock"** (Phase 6) and previews the aggregated ingredient list (e.g., *2 onions + 3 onions = 5 onions*, *200g paneer* flagged as "In Pantry — unchecked").
  3. Unchecks staples already owned and taps **Add to Shopping List** (new or existing list).
- **System Response**: Runs deterministic ingredient aggregation + unit normalization engine, groups items by grocery aisle, inserts/merges `shopping_list_items`, broadcasts live updates to family members.
- **AI Involvement**: Optional fallback for ambiguous unit normalization (e.g., converting *"1 clove"* vs *"1 head garlic"* flagged clearly as estimate) and unknown aisle classification.
- **Database Changes**: `INSERT/UPDATE shopping_lists`, `INSERT/UPSERT shopping_list_items[]`, `INSERT activity_logs`.
- **Permissions**: `editor`+.
- **Success State**: Clean, deduplicated, aisle-grouped checklist synced across all family devices.
- **Possible Failure Cases**:
  - Incompatible units (e.g., *"200 g spinach"* + *"1 bunch spinach"*) → display both quantities cleanly (`200 g + 1 bunch`) rather than fabricating an inaccurate conversion.

```mermaid
flowchart LR
    MP["Selected Meal Plan Items<br/>(or Recipe + Servings)"] --> SCALE["Deterministic Scaling<br/>qty × (planned / base)"]
    SCALE --> NORM["Unit Normalization<br/>(g↔kg, ml↔L, tsp↔tbsp)"]
    NORM --> MERGE["Ingredient Deduplication<br/>& Compatible Sum"]
    MERGE --> PANTRY{"Subtract Confirmed<br/>Pantry Stock? (P2)"}
    PANTRY -- Yes --> DIFF["Highlight Covered Items<br/>(User Can Override)"]
    PANTRY -- No --> AISLE["Group by Grocery Aisle"]
    DIFF --> AISLE
    AISLE --> PREVIEW["User Preview & Confirm"]
    PREVIEW --> WRITE["Atomic Write to<br/>shopping_list_items"]
    WRITE --> SYNC["Realtime Sync to All<br/>Family Devices"]
```

---

## Journey H: User Adds Ingredients to the Pantry (`Post-MVP — Phase 6` | `Planned`)

- **Starting Point**: **Pantry** tab or **Shopping List** completion banner.
- **User Actions**:
  1. Adds items manually (*"Basmati Rice — 2 kg — Pantry"*), speaks a batch list to AI (*"I bought milk expiring Dec 5, 12 eggs, and spinach"*), or taps **"Move Checked Items to Pantry"** after grocery shopping.
  2. Reviews parsed quantities, storage locations, and expiry dates; taps **Save to Pantry**.
- **System Response**: Upserts pantry inventory, computes freshness status, schedules expiry check eligibility.
- **AI Involvement**: Optional natural-language batch pantry parser (with user preview before saving).
- **Database Changes**: `UPSERT pantry_items[]`, `INSERT activity_logs`.
- **Permissions**: `editor`+.
- **Success State**: Pantry reflects current home inventory with clear expiring-soon highlights.
- **Possible Failure Cases**:
  - Missing expiry date → stored as nullable (never guesses an unsafe expiry date for perishable dairy/meat).

---

## Journey I: User Asks What Can Be Cooked with Available Ingredients (`Post-MVP — Phase 6` | `Planned`)

- **Starting Point**: Pantry tab (*"What can I cook?"*) or AI Chef screen.
- **User Actions**:
  1. Taps **Cook from Pantry** or asks *"What dinner can I make tonight using the spinach and paneer expiring soon?"*
  2. Views ranked results split clearly into: (a) **Family Recipes You Can Make Now** (matched against family cookbook), (b) **Almost Ready** (missing 1–2 items with one-tap add to shopping list), and (c) **New AI Idea** (clearly marked as AI suggestion).
  3. Selects a family recipe to open Cook Mode or adds missing item to shopping list.
- **System Response**: Queries family `pantry_items` + `recipes`/`recipe_ingredients` first (deterministic match), then passes ranked context + dietary constraints to AI for helpful phrasing and substitution ideas.
- **AI Involvement**: Contextual ranking explanation, substitution suggestions, optional new dish ideation (strictly labeled).
- **Database Changes**: `INSERT ai_conversations`/`ai_messages` (read-only against pantry & recipes unless user confirms adding missing item to shopping list).
- **Permissions**: Any family member (`viewer` can browse suggestions, cannot mutate shopping list).
- **Success State**: Actionable dinner decision in under 15 seconds while reducing food waste.
- **Possible Failure Cases**:
  - Empty pantry → AI prompts user to quickly type 3–5 ingredients on hand instead.

---

## Journey J: User Invites Another Family Member (`MVP` | `Planned`)

- **Starting Point**: Family Settings → **Members & Invites**.
- **User Actions**:
  1. Owner/Admin taps **Invite Member**, enters invitee's email (or selects shareable invite link), chooses role (`admin`, `editor`, or `viewer`), and taps **Send Invite**.
  2. Shares secure link/code via email or messaging app.
  3. Invitee opens link, signs in, sees family name + assigned role, and taps **Join Family**.
  4. Invitee's Workspace Switcher now shows the new family alongside any existing family they belong to.
- **System Response**: Generates cryptographically random token, stores SHA-256 hash in `invitations` with 72-hour expiry, verifies token + single-use status on acceptance, inserts `family_members`, marks invite `accepted`, logs `member_joined`.
- **AI Involvement**: None.
- **Database Changes**: `INSERT invitations`; on accept: `UPDATE invitations (status='accepted')`, `INSERT family_members`, `INSERT activity_logs`, `INSERT notifications` (P2).
- **Permissions**: Only `owner` or `admin` can create/revoke invites; only `owner` can invite another `admin`.
- **Success State**: Invitee seamlessly accesses family recipes according to their assigned role.
- **Possible Failure Cases**:
  - Expired or already-used invite → clear message prompting invitee to request a fresh link.
  - Invitee already a member → gracefully switches them into that family workspace without duplicating membership rows.

---

## Journey K: User Starts Cook Mode and Follows Instructions (`Post-MVP — Phase 7` | `Planned`)

- **Starting Point**: Recipe Detail Screen → taps **Start Cook Mode**.
- **User Actions**:
  1. Enters distraction-free high-contrast step view with screen wake lock active.
  2. Checks off prepped ingredients in collapsible side/bottom sheet.
  3. Swipes or says *"Next step"*; taps highlighted **`12 min` timer pill** inside Step 3 to start a countdown timer.
  4. Asks AI quick question (*"Can I use Greek yogurt instead of cream here?"*) without losing current step or running timers.
  5. Completes final step, optionally logs a quick family memory note, and exits Cook Mode.
- **System Response**: Keeps screen awake, manages concurrent local timers with chime alerts, preserves step state across orientation changes, releases wake lock cleanly on exit.
- **AI Involvement**: Optional step-grounded substitution/technique Q&A.
- **Database Changes**: Read-only during cooking; optional `INSERT activity_logs` (`recipe_cooked`) or family memory note upon completion.
- **Permissions**: Any family member (`viewer`+).
- **Success State**: Smooth hands-free meal execution with zero screen-timeout frustration.
- **Possible Failure Cases**:
  - App backgrounded mid-timer → local timer uses system clock delta / Android notification alarm so countdown never drifts.

---

## Journey L: User Configures an Automatic Weekly Meal Suggestion (`Post-MVP — Phase 8` | `Planned`)

- **Starting Point**: Automations tab → taps **+ New Automation** → selects **Weekly Meal Plan Suggestion**.
- **User Actions**:
  1. Configures schedule (e.g., *Every Sunday at 10:00 AM local timezone*), target slots (*Dinners Mon–Fri*), constraints (*Respect family vegetarian rule, prioritize expiring pantry items*).
  2. Enables the rule and optionally clicks **Test Run**.
  3. On Sunday at 10:00 AM, receives a notification: *"Your weekly dinner draft is ready to review."*
  4. Opens the draft, tweaks Tuesday's meal, and taps **Approve into Meal Planner**.
- **System Response**: Stores rule in `automation_rules`; background scheduler fires idempotently at scheduled window, executes bounded AI planner to generate a *pending draft* (never overwrites an existing confirmed meal plan silently), records `automation_executions`, and sends notification.
- **AI Involvement**: Headless draft generation respecting family preferences and token caps.
- **Database Changes**: `INSERT automation_rules`; on run: `INSERT automation_executions`, `INSERT notifications`, `INSERT meal_plans (status='draft')`; on user approval: `UPDATE meal_plans (status='active')`.
- **Permissions**: Only `owner` or `admin` can create/edit/pause automation rules.
- **Success State**: Recurring kitchen planning happens effortlessly while keeping humans firmly in control.
- **Possible Failure Cases**:
  - AI service failure at scheduled time → execution logged as `failed` with reason, retried once with backoff; after 3 consecutive failures, rule auto-pauses and notifies Owner to prevent silent loop errors.

```mermaid
flowchart TD
    CRON["Scheduler Checks Due Rules<br/>(Idempotent Window Lock)"] --> CHECK{"Rule Enabled &<br/>Under Daily Quota?"}
    CHECK -- No --> SKIP["Log Skipped / Quota Reached"]
    CHECK -- Yes --> FETCH["Load Family Recipes, Prefs<br/>& Expiring Pantry Items"]
    FETCH --> AI["Invoke AI Planner<br/>(Strict JSON Draft Schema)"]
    AI -- Success --> DRAFT["Save as Pending Draft<br/>(Never Overwrites Active Plan)"]
    DRAFT --> LOGOK["Log automation_executions = success"]
    LOGOK --> NOTIF["Notify Family Admins/Editors<br/>to Review & Approve"]
    AI -- Failure --> LOGERR["Log automation_executions = failed"]
    LOGERR --> CB{"3 Consecutive<br/>Failures?"}
    CB -- Yes --> PAUSE["Auto-Pause Rule & Alert Owner"]
    CB -- No --> RETRY["Schedule Single Backoff Retry"]
```
