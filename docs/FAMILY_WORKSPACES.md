# Family Feast — Multi-Family Workspace System

## 1. Multi-Family Membership Model

A single authenticated user can create or join **multiple independent family workspaces** (for example, *Immediate Household*, *Parents' Kitchen*, and *Holiday Baking Club*) without logging out or creating separate accounts.

- **Workspace Membership**: Stored in `/families/{familyId}` (with bounded `memberUids` array `<= 50` and `memberCount`) paired with detailed per-member records at `/families/{familyId}/members/{memberUid}`.
- **Active Workspace Context**: Persisted per user both locally in Jetpack Preferences DataStore (`ActiveWorkspaceStore.kt`) and in the cloud user profile (`/users/{uid}.activeFamilyId`) so the selected kitchen follows the user across restarts and devices.

---

## 2. Implemented Workspace Capabilities

| Capability | Authorized Role | Implementation |
|---|---|---|
| Create family workspace | Any signed-in user | Atomic batch creates `/families/{id}`, owner `/members/{uid}`, `/activityLogs/{logId}`, and updates `/users/{uid}.activeFamilyId` |
| Edit family details (name, tagline, emoji, accent) | **Owner** | Atomic batch updates `/families/{id}` + appends audit log |
| Invite family members (email or secret code) | **Owner** | Generates 60-bit `SecureRandom` code (`FF-XXXX-XXXX-XXXX`), hashes via SHA-256 (`inv_<32hex>`), sets 72h expiry |
| Accept invitation | Targeted verified email or code holder | Atomic batch locks invite (`status = 'accepted'`), creates `/members/{uid}` with exact server-locked role, updates `memberUids` via `FieldValue.arrayUnion` + `FieldValue.increment(1)`, logs join, switches active family |
| Reject invitation | Targeted verified email or code holder | Transitions pending invite to terminal `'rejected'` state |
| Revoke invitation | **Owner** | Transitions pending invite to terminal `'revoked'` state |
| Change member role (`Editor` ↔ `Viewer`) | **Owner** | Updates member role atomically + logs change |
| Remove member | **Owner** | Deletes `/members/{targetUid}` + atomic `arrayRemove` / `increment(-1)` + audit log |
| Switch active workspace | Any member | Clears active workspace-scoped collections (`activeMembers`, `activityLogs`) immediately before subscribing to target workspace, eliminating stale cross-workspace data bleed |
| Leave workspace | **Editor / Viewer** | Atomically deletes own member record and removes self from `memberUids` |
| Transfer ownership | **Owner** | Atomically swaps `ownerId`, promotes target to `'owner'`, demotes previous owner to `'editor'`, syncs `ownerId` across remaining member docs, logs transfer |
| Delete workspace | **Sole Owner** (`memberCount == 1`) | Atomically deletes owner member record and family workspace |

---

## 3. Roles & Server-Enforced Permissions

| Permission | Owner | Editor | Viewer |
|---|:---:|:---:|:---:|
| View workspace dashboard, members & permitted content | Yes | Yes | Yes |
| Edit workspace name, tagline, emblem & accent | Yes | No | No |
| Create & revoke invitations | Yes | No | No |
| Change member roles (`Editor` ↔ `Viewer`) | Yes | No | No |
| Remove members | Yes | No | No |
| Transfer ownership / Delete sole-owner workspace | Yes | No | No |
| Leave workspace | After transfer | Yes | Yes |
| Create/edit recipes, meal plans & shopping (Phase 3+) | Yes | Yes | No |

All authorization rules are enforced on the server via `/firestore.rules` (and PostgreSQL RLS in `/supabase/migrations/0001_phase2_auth_workspaces.sql`), never solely in UI visibility checks.

---

## 4. Workspace Switcher & Stale-Data Prevention

1. `WorkspaceSwitcherPill` sits in the persistent top header and opens `WorkspaceSwitcherBottomSheet` listing all accessible workspaces with emoji emblem, accent ring, member count, role summary, and active check indicator.
2. Calling `WorkspaceViewModel.switchWorkspace(familyId)` immediately empties `activeMembers` and `activityLogs` in `StateFlow` before `collectLatest` / `flatMapLatest` cancels prior workspace listeners and loads the new family's data.
3. No logout is required and stale records from the previously selected family cannot flash onto the new workspace view.
