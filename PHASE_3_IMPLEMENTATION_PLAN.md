# FAMILY FEAST — PHASE 3 IMPLEMENTATION PLAN (RECIPE MANAGEMENT SYSTEM)

> **Date:** 2026-11-28  
> **Phase:** Phase 3 — Complete Recipe Management System  
> **Status:** Audit Passed → Implementing Phase 3

---

## 1. Pre-Implementation Audit of Phases 1 & 2

Before writing any Phase 3 code, all core project documents (`PROJECT_OVERVIEW.md`, `PRODUCT_REQUIREMENTS.md`, `TECHNICAL_ARCHITECTURE.md`, `DATABASE_PLAN.md`, `FAMILY_WORKSPACES.md`, `AUTHENTICATION.md`, `PHASE_1_VERIFICATION.md`, `PHASE_2_COMPLETION_REPORT.md`), existing migrations (`supabase/migrations/0001_phase2_auth_workspaces.sql`), live rules (`firestore.rules`), and Android source files were inspected directly.

### Live Verification Executed
- **Firestore Security Rules Emulator Suite** (`FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js`): **8/8 PASSED** (unauth default-deny, private user profile isolation, multi-family atomic creation, cross-family denial, single-use expiring invite anti-escalation, Owner/Editor/Viewer RBAC, atomic leave/transfer/delete, append-only audit logs).
- **Phase 2 Blocker Assessment**: **0 blockers found.** Authentication, multi-family workspace switching, role enforcement, and existing migrations are intact and verified.

### Platform & Storage Alignment Note
- **Live Runnable Android App**: Uses the provisioned Firebase project (`gen-lang-client-0029371436`), named Cloud Firestore database (`ai-studio-android-familyfe-e0990405-9492-4597-9156-f991f302d0f2`), Firebase Auth (Credential Manager Google Sign-In), Firebase App Check, and zero-permission Android Photo Picker (`PickVisualMedia` / `PickMultipleVisualMedia`). Compressed, EXIF-stripped recipe images are validated (MIME & size limits) and stored privately inside family-scoped Firestore `/families/{familyId}/recipes/{recipeId}/media/{mediaId}` documents under strict RBAC rules (since external Supabase Storage buckets cannot be provisioned from this Android container).
- **Web Reference Track (PostgreSQL / Supabase)**: Full normalized SQL migration (`supabase/migrations/0002_phase3_recipes.sql`) covering all 9 required tables (`recipes`, `recipe_ingredients`, `recipe_steps`, `recipe_media`, `recipe_tags`, `recipe_favorites`, `recipe_collections`, `collection_recipes`, `recipe_versions`), private Supabase Storage bucket & `storage.objects` RLS policies, indexes, foreign keys, workspace-ID immutability trigger, and `FORCE ROW LEVEL SECURITY`.

---

## 2. Database & Security Rules Architecture

### 2.1 Firestore Collections (Scoped Under `/families/{familyId}`)
1. `/families/{familyId}/recipes/{recipeId}` — Full recipe document (title, shortDescription, cuisine, mealCategory, prepMinutes, cookMinutes, totalMinutes, servings, difficulty, structured `ingredients[]`, structured `steps[]`, `tags[]`, `dietaryLabels[]`, contributorUid, contributorName, familyStory, sourceInfo, `status` (`draft` | `published`), `coverImageData`, `currentVersion`, `favoriteCount`, timestamps).
2. `/families/{familyId}/recipes/{recipeId}/media/{mediaId}` — Private EXIF-stripped compressed photographs (`main`, `additional`, `step`), MIME type, byte size, caption, sortOrder, uploadedByUid.
3. `/families/{familyId}/recipes/{recipeId}/versions/{versionId}` — Immutable snapshots (`allow update, delete: if false`) tracking changes to ingredients, quantities, instructions, photos, and description with contributor metadata and timestamps.
4. `/families/{familyId}/favorites/{favId}` — Per-user favorites (`{uid}_{recipeId}`), readable by family members and writable strictly by `userId == request.auth.uid`.
5. `/families/{familyId}/collections/{collectionId}` — Named family collections with ordered `recipeIds[]`, description, emoji, accent color.
6. `/families/{familyId}/shoppingItems/{itemId}` — Family-scoped grocery items populated directly from recipe detail with incompatible-unit preservation.

### 2.2 Server-Side Authorization Matrix
- **Owner**: Full read/write/delete on all workspace recipes (draft & published), media, collections, shopping items, and version restores.
- **Editor**: Read all workspace recipes; create & edit recipes, media, collections, shopping items, and version restores; delete own recipes.
- **Viewer**: Read-only access to `published` recipes, media, versions, collections, and shopping items; may favorite/unfavorite published recipes for themselves; strictly denied from creating/editing/deleting recipes, media, or collections.
- **Outsiders / Unauthenticated**: Zero read/write access; `familyId` field is strictly immutable on update so a recipe can never be moved across workspaces.

---

## 3. Modular Android Implementation Plan

1. **Models & Culinary Engine (`data/model/Phase3Models.kt`, `core/RecipeEngine.kt`, `core/ImageProcessor.kt`)**:
   - Structured `Recipe`, `RecipeIngredient` (`quantity: Double?`, `unit`, `prepNote`, `groupName`, `optional`, `sortOrder`), `RecipeStep` (`stepNumber`, `instruction`, `durationMinutes`, `note`, `photoMediaId`), `RecipeMedia`, `RecipeVersion`, `RecipeCollection`, `RecipeFavorite`, `ShoppingItem`.
   - `RecipeEngine`: Dynamic serving scaler with clean culinary fractions (`¼`, `⅓`, `½`, `⅔`, `¾`), incompatible-unit preservation when exporting to shopping lists, multi-facet combined search/filter/sort engine, and meaningful version-change detector + change summary builder.
   - `ImageProcessor`: Zero-permission URI reader, MIME & 10 MB input validation, Bitmap downscaling + EXIF stripping, WebP/JPEG compression with byte budget enforcement.
2. **Repository & ViewModel (`data/repository/RecipeRepository.kt`, `ui/viewmodel/RecipeViewModel.kt`)**:
   - Real-time Firestore `snapshots()` streams scoped to `activeFamilyId` (automatically cleared on workspace switch via `flatMapLatest` for zero stale cross-family data).
   - Atomic batch writes for recipe create/edit + automatic immutable `recipe_versions` snapshot + `activityLogs` audit entry; atomic version restore; favorite toggle + `favoriteCount` increment; collection CRUD & recipe reordering; recipe-to-shopping-list export with incompatible-unit safety.
   - Paginated display window (`pageSize = 12` with "Load More") for large collections.
3. **UI Screens (`ui/screens/` — Modular, <500 lines/file, Neon Editorial Design System)**:
   - `RecipeDashboardScreen.kt`: Welcome heading, real DB statistics (recipe count, favorites count, collections count, family contributor breakdown), category strip, combined search/filter/sort bar, grid & list view toggle, recently added & favorite highlights, quick collection pills, Add Recipe button, empty & loading states.
   - `RecipeEditorScreen.kt`: Complete recipe creation & editing form with Draft & Publish actions, main/additional/step photo picker + preview/replace/remove, interactive Ingredient Editor (groups, structured numeric quantity, standard unit selector, prep notes, optional toggle, reorder up/down), interactive Step Editor (add/edit/delete/reorder, duration minutes, cooking notes, optional step photo), tags, dietary labels, contributor, family story, source info.
   - `RecipeDetailScreen.kt`: Responsive phone & tablet layout, full-bleed hero photo + gallery strip, metadata pills, live servings scaler, grouped ingredients, numbered steps with durations/notes/step photos, tags & family story, Edit, Delete with confirmation, Favorite toggle, Add to Collection sheet, Add to Shopping List action, Start Cook Mode, Share within workspace, and Version History inspector with safe Restore confirmation.
   - `CollectionsAndCookModeScreens.kt`: Collections & Favourites manager (create/edit/delete collections, add/remove/reorder recipes), live Shopping List sheet (view & check off ingredients added from recipes), and distraction-free Cook Mode (keep-screen-on, large steps, live step countdown timer, ingredients drawer).
4. **Testing & Verification**:
   - Expand `firestore.test.js` with full Phase 3 RBAC, cross-family isolation, immutable `familyId`, Viewer draft blocking, immutable `recipe_versions`, media/collection/favorite authorization tests, and execute on emulator port `8085`.
   - Write comprehensive JVM + Robolectric tests (`RecipeEngineTest.kt`, `Phase3UiRobolectricTest.kt`) covering all 22 requested test scenarios and execute via `gradle :app:testDebugUnitTest`.
   - Deploy verified rules via `rpc_action` (`fax.DeployRules`) and verify clean build via `compile_applet`.
