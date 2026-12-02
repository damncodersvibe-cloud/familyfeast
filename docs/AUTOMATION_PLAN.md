# FAMILY FEAST — AUTOMATION ENGINE PLAN

> **Document Status:** `Approved (Discovery Baseline)`  
> **Implementation Status:** `Planned` (Scheduled for **Phase 8 — Post-MVP**, Priority `P3`)  
> **Design Philosophy:** *"Assistive, transparent, user-controlled, and non-destructive — automations prepare helpful drafts and reminders; humans remain in charge."*

---

## 1. Objectives & Guardrails

The Automation Engine removes recurring weekly kitchen chores (e.g., Sunday meal planning, checking what is about to expire in the fridge, nudging low pantry staples) without ever surprising users or silently overwriting family data.

### Non-Negotiable Automation Rules
1. **Opt-In Only**: Zero automated rules are active by default until a family `owner` or `admin` explicitly enables them.
2. **Draft-Only Mutations**: Automations **never** overwrite an active confirmed meal plan, delete recipes, or modify existing shopping items destructively. They create **Drafts** or **Notifications** for human approval.
3. **Full Auditability**: Every scheduled or event-triggered run writes an immutable row in `automation_executions` visible to family Admins/Owners.
4. **Hard Cost & Loop Protection**: Every rule enforces idempotency keys, per-family run quotas, and a circuit breaker that auto-pauses after 3 consecutive failures.

---

## 2. Supported Automation Rule Catalog (Phase 8)

| Rule Type | Trigger Mode | Description | Output Produced | AI Involved? |
| :--- | :--- | :--- | :--- | :---: |
| `weekly_meal_draft` | **Schedule** (e.g., Sun 10:00 AM family local time) | Reviews family recipes, dietary preferences, recent meal history (avoiding repeats), and expiring pantry items to propose next week's dinner slots. | Creates `meal_plans (status='draft')` + notifies Admins/Editors to review & approve. | Yes (Bounded JSON) |
| `expiring_pantry_digest` | **Schedule** (e.g., Wed 5:00 PM) | Scans `pantry_items` expiring within the next 3 days and matches them against saved family recipes. | Creates in-app/push digest notification linking directly to matching recipes. | Optional (ranking summary) |
| `low_stock_prompt` | **Event** (Pantry item drops below `low_stock_threshold`) | Detects when a marked staple (e.g., Rice, Olive Oil) is flagged low/out. | Sends one-tap notification: *"Add Olive Oil to Weekly Groceries?"* (user confirms). | No |
| `shopping_trip_reminder` | **Schedule** (e.g., Sat 9:00 AM) | If the active shopping list has unchecked items, reminds opted-in shoppers. | Push/In-app reminder with unchecked item count. | No |

---

## 3. Technical Execution Architecture

```mermaid
flowchart LR
    SCHED["Cron Scheduler (Every 15 min)<br/>Vercel Cron / Cloud Scheduler"] --> AUTH["HMAC / Secret Auth Check<br/>(Rejects Public Requests)"]
    AUTH --> QUERY["Query Due Enabled Rules<br/>next_run_at <= now()"]
    QUERY --> LOCK["Compute Idempotency Key<br/>hash(rule_id + window_iso)"]
    LOCK --> DEDUP{"Already Executed<br/>for Window?"}
    DEDUP -- Yes --> SKIP["Skip Cleanly"]
    DEDUP -- No --> QUOTA{"Family Daily<br/>Automation Cap OK?"}
    QUOTA -- Exceeded --> LOGSKIP["Log status='skipped'"]
    QUOTA -- OK --> EXEC["Execute Rule Handler<br/>(Timeout 45s)"]
    EXEC -- Success --> DRAFT["Persist Draft / Notification<br/>Reset consecutive_failures = 0<br/>Compute next_run_at"]
    EXEC -- Failure --> ERR["Log Error + Increment<br/>consecutive_failures"]
    ERR --> CB{"Failures >= 3?"}
    CB -- Yes --> PAUSE["Set is_enabled = false<br/>Notify Family Owner"]
    CB -- No --> RETRY["Retry Next Window / Backoff"]
```

### Key Architectural Details
- **Idempotency**: Every execution inserts a unique `idempotency_key` (`{rule_id}:{scheduled_window_utc}`) into `automation_executions`. Duplicate cron triggers fail harmlessly on the unique constraint, preventing duplicate meal drafts or spam notifications.
- **Timezone Correctness**: Rules store an IANA timezone string (e.g., `Asia/Kolkata`, `America/Los_Angeles`) and compute `next_run_at` in UTC using timezone-aware cron parsing so daylight saving shifts never fire at 3 AM.
- **Event-Triggered Debouncing**: Event triggers like `low_stock_prompt` coalesce bursts (e.g., updating 5 pantry items in 2 minutes sends **one** grouped digest notification after a 5-minute quiet window, not 5 separate pings).

---

## 4. Quotas, Permissions & Failure Handling

- **Role Matrix**:
  - `owner` / `admin`: Create, edit, pause/resume, manual "Run Now" test, delete rules, inspect execution logs.
  - `editor`: View active rules and approve resulting drafts.
  - `viewer`: No access to automation controls.
- **Execution Quotas**:
  - Maximum **5 active rules** per family workspace.
  - Maximum **1 manual "Run Now" test** per rule every 15 minutes.
  - Maximum **2,500 AI tokens** per automated run.
- **Failure Modes & Recovery**:
  - *AI provider outage*: Logged in `automation_executions`, retried once after 15 minutes; never crashes other families' jobs (strict per-rule error isolation).
  - *Empty cookbook / empty pantry*: Rule completes cleanly with `status = 'skipped'` and a friendly tip (*"Add at least 5 family recipes to enable weekly meal suggestions"*).
  - *Circuit breaker*: 3 consecutive failures disable the rule automatically and alert the Family Owner with a one-tap re-enable button.

---

## 5. User Control UI Requirements (Phase 8)

- **Automations Hub**: Clean toggle cards showing each rule's plain-English schedule (*"Every Sunday at 10:00 AM"*), last run badge (`Success` / `Paused` / `Failed`), and instant Pause switch.
- **Execution History Drawer**: Chronological list showing timestamp, status, summary (*"Generated 5 dinner suggestions"*), and expandable error details if failed.
- **Global Kill Switch**: Family Owner can pause all family automations in a single toggle.
