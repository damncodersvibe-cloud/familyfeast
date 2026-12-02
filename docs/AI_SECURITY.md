# Family Feast — AI Security & Privacy Architecture (`AI_SECURITY.md`)

## 1. Zero Client Secrets
- Live Android inference runs via **Firebase AI Logic (`Firebase.ai`)** authenticated by **Firebase App Check** (`configureAppCheck` in `MainActivity.onCreate`).
- Zero Gemini or OpenAI API keys are embedded in Android source code, Gradle files, or APK artifacts.

## 2. Workspace & User Isolation
- **Firestore Zero-Trust Rules (`/firestore.rules`)**:
  - `aiConversations` and nested `messages` are strictly readable and writable **only** when the caller is a member of `familyId` AND `userId == request.auth.uid`.
  - `aiDraftRecipes` require `Editor` or `Owner` role for writes and `userId == request.auth.uid`.
  - `aiUsageLogs` and `aiActionLogs` are strictly **append-only** (`allow update, delete: if false`) and readable only by the actor or family `Owner`.
  - `pantryItems` are readable by family members and writable only by `Owner` / `Editor`.
  - Verified by 14/14 passing automated rules tests in `firestore.test.js` and deployed live.
- **PostgreSQL / Supabase Reference (`supabase/migrations/0003_phase4_ai_agent.sql`)**:
  - Enforces `FORCE ROW LEVEL SECURITY`, foreign keys, immutable `family_id` triggers, and append-only audit policies.
- **Client Memory Wipe on Workspace Switch**:
  - `AiAssistantViewModel.bindWorkspace(...)` immediately drops prior conversations, messages, active drafts, and pantry items whenever `familyId` changes.

## 3. RBAC & Forbidden Action Guards
- `Viewer` accounts cannot read unpublished drafts, create/save drafts, publish recipes, or add shopping items.
- Destructive and privileged operations (deleting recipes, modifying member roles, auto-publishing, arbitrary database queries, cross-family reads) are explicitly blocked in `AiToolRegistry`.
- Every recipe save/publish, shopping list addition, and preference update requires explicit user confirmation.

## 4. Privacy & Media Hygiene
- Context payloads exclude user email addresses, auth tokens, and other families' data.
- Uploaded recipe photos are picked with zero storage permissions (`PickMultipleVisualMedia`) and re-encoded via `ImageProcessor` to strip EXIF/GPS metadata.
