# Family Feast — Automation Events & Scheduled Notification Architecture (`AUTOMATION_EVENTS.md`)

## 1. Event Catalog & Idempotency
Family Feast emits structured, strictly append-only domain events to `/families/{familyId}/automationEvents/{eventId}` (Firestore) and `automation_events` (PostgreSQL):

| Event Type | Trigger | Idempotency Key Basis |
|---|---|---|
| `meal_plan_finalized` | User explicitly approves a meal plan proposal | `SHA-256(familyId \| eventType \| planStart \| dateBucket)` |
| `shopping_list_generated` | User commits a shopping list proposal | `SHA-256(familyId \| eventType \| listId \| dateBucket)` |
| `pantry_quantity_updated` | Pantry item saved or adjusted via atomic transaction | `SHA-256(familyId \| eventType \| itemId_txId \| dateBucket)` |
| `ingredient_approaching_expiry` | Pantry/leftover item enters lead-day window or expires | `SHA-256(familyId \| eventType \| itemId_status \| dateBucket)` |
| `ingredient_below_threshold` | Pantry quantity drops to `<= minStockThreshold` | `SHA-256(familyId \| eventType \| itemId \| dateBucket)` |
| `leftover_recorded` | New cooked leftover logged | `SHA-256(familyId \| eventType \| leftoverId \| dateBucket)` |

Because the deterministic `idempotencyKey` is used as the Firestore document ID (and enforced via `UNIQUE (family_id, idempotency_key)` in PostgreSQL), retries or overlapping workers **never create duplicate notifications or events**.

## 2. Server-Side Scheduled Execution (Not Browser-Tab Dependent)
To guarantee that expiry reminders, low-stock notices, and meal-plan digests run reliably even when no family member has the app or a browser tab open:
- **Firebase Deployment Path**: Deploy a scheduled Cloud Function (`onSchedule("every 60 minutes")` in Firebase Functions v2) that iterates families with active pantry/leftover items, evaluates `evaluateExpiryStatus` against each member's `notificationPreferences/{uid}` (respecting `expiryLeadDays` and `quietHoursStart`–`quietHoursEnd`), writes idempotent `notifications` + `automationEvents`, and dispatches FCM push messages.
- **Supabase / PostgreSQL Path**: Run a scheduled `pg_cron` job invoking a Supabase Edge Function (`smart-kitchen-alerts-worker`) using the `service_role` key against `pantry_items`, `leftover_items`, and `notification_preferences`, leveraging `ON CONFLICT (family_id, idempotency_key) DO NOTHING`.
- **Client Sync Path (Active Today)**: On workspace load and pantry/leftover updates, the Android app also runs the same deterministic idempotent evaluator (`SmartKitchenEngine.evaluateAlertCandidates`) so in-app alerts stay immediately up to date offline/online without duplicating server-emitted events.

## 3. Member Notification Preferences
Stored per-member at `/families/{familyId}/notificationPreferences/{uid}` (strictly self-scoped in Firestore Rules and PostgreSQL RLS):
- Configurable `expiryLeadDays` (`1..30`, default `3`).
- Individual category toggles (`notifyExpiringSoon`, `notifyExpired`, `notifyLowStock`, `notifyShoppingUpdates`, `notifyMealPlanReminders`).
- Quiet hours (`quietHoursStart`, `quietHoursEnd`).
