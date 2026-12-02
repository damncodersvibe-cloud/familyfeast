# FAMILY FEAST — UI/UX DESIGN DIRECTION & COMPONENT SYSTEM

> **Document Status:** `Approved (Discovery Baseline)`  
> **Implementation Status:** `Planned`  
> **Design Philosophy:** **Bold Editorial Kitchen Pop** — playful, premium, colorful, mobile-first, and food-focused, prioritizing kitchen usability and readability over decorative clutter.

---

## 1. Visual Identity & Design Tokens

### 1.1 Color Palette (Aligned Across Material 3 & Tailwind CSS)

| Token Name | Hex (Light) | Hex (Dark) | Semantic Role | Contrast Pairing Rule |
| :--- | :--- | :--- | :--- | :--- |
| **Warm Cream** (`--bg-canvas`) | `#FFF9F0` | `#141218` | Primary app canvas (heavy cookbook paper feel in light; rich Deep Ink in dark) | Deep Ink text (`#141218`) / Warm Cream text (`#FFF9F0`) |
| **Card Surface** (`--bg-surface`) | `#FFFFFF` | `#1E1B24` | Elevated recipe cards, sheets, modals | Subtle `1dp` warm border `#EFE6D8` (light) / `#2E2A38` (dark) |
| **Deep Ink** (`--fg-primary`) | `#141218` | `#FFF9F0` | Primary typography, high-contrast headers, confirmed user facts | WCAG AAA (>14:1 on Warm Cream) |
| **Muted Plum** (`--fg-secondary`) | `#5C5566` | `#B8B0C4` | Secondary metadata (cook time, servings, timestamps) | WCAG AA (>5.5:1) |
| **Hot Coral** (`--color-primary`) | `#FF4D4F` | `#FF6466` | Primary CTAs (*Save Recipe, Start Cook Mode*), favorites, active nav accents | White (`#FFFFFF`) bold text ≥14sp (or Deep Ink on soft coral tint `#FFE8E8`) |
| **Electric Lime** (`--color-accent`) | `#B8F227` | `#C7FF3D` | Checked shopping items, completion pills, fresh pantry badges | **ALWAYS** paired with Deep Ink (`#141218`) text — never white text! |
| **Neon Violet** (`--color-ai`) | `#7C3AED` | `#9F6BFF` | **Dedicated exclusively to AI Kitchen Agent** (AI FAB, sparkle badges, AI suggestions) | White (`#FFFFFF`) text; soft surface `#F3ECFF` (light) / `#2A1F42` (dark) |
| **Tangerine** (`--color-secondary`) | `#FF8A2B` | `#FFA04D` | Active kitchen timers, category pills, `[Needs Verification]` amber badges | Deep Ink (`#141218`) text for high legibility |
| **Danger Red** (`--color-danger`) | `#D92D20` | `#F97066` | Destructive actions (delete recipe, revoke invite) & allergen warnings | White text on solid; deep red text on `#FEE4E2` tint |

### 1.2 Typography Pairing
- **Display & Headings**: **Fraunces** (soft editorial serif with playful warmth, 600–700 weight) for dish titles, screen heroes, and family workspace banners. *(Bundled locally via `font-util` in Android `res/font/` and `next/font/google` on Web).*
- **UI & Body**: **Plus Jakarta Sans** (400/500/600/700) for crystal-clear ingredient rows, chips, navigation, and forms.
- **Measurements & Timers**: **JetBrains Mono** (500/700, `tabular-nums`) for aligned ingredient quantities (`1.5 cups`, `250 g`) and Cook Mode countdown timers (`12:45`).

### 1.3 Spacing, Radii & Elevation Tokens
- **Grid**: Strict **8dp / 8px** baseline grid (`4`, `8`, `12`, `16`, `24`, `32`).
- **Screen Gutters**: `16dp` on phones, `24dp–32dp` on tablets/desktops, `max-width: 600dp` centered single-column forms on wide screens.
- **Border Radii**: Cards `20dp`, Buttons/Inputs `14dp`, Pills/Chips `999dp`, Bottom Sheets `28dp` top radius.
- **Touch Targets**: **Minimum `48dp × 48dp`** (`minimumInteractiveComponentSize()`) on every button, checkbox, chip, and stepper for wet or flour-dusted kitchen hands.

---

## 2. Navigation & Responsive Layout System

### Mobile-First Navigation (Compact Width < 600dp)
Bottom `NavigationBar` respecting `WindowInsets.navigationBars` (and PWA `env(safe-area-inset-bottom)`):
1. **Home** — Daily hub, active family switcher, quick actions, recent dishes.
2. **Recipes** — Searchable cookbook grid, collections, favorites.
3. **AI Chef** *(Elevated Neon Violet center FAB / prominent tab)* — Chat, Voice, and Photo Scanner.
4. **Shopping** — Live collaborative aisle-grouped grocery checklist (with unchecked count badge).
5. **Kitchen / More** — Meal Planner (P2), Pantry (P2), Family Members, Automations (P3), Settings.

### Tablet & Desktop Adaptive Layouts (Medium ≥ 600dp / Expanded ≥ 840dp)
- Replaces bottom bar with a sleek **NavigationRail** on the left featuring the Workspace Switcher at the top.
- **Canonical List-Detail Split**: On Recipe Library and Shopping Lists, the list occupies the left pane (`360dp`) while the selected Recipe Detail or AI Draft Review renders live on the right pane.
- **Cook Mode on Tablet**: Split screen showing the large active cooking step + timers on the right (`65%`) and the checkable scaled ingredients list pinned on the left (`35%`).

---

## 3. Core Component Specifications

- **Workspace Switcher Pill (Top Bar)**: Displays active family badge + chevron (*"The Sharma Kitchen ▾"*). Tapping opens a quick bottom sheet listing all families the user belongs to, their role pill, and a **+ Create / Join Family** button.
- **Buttons**:
  - *Primary*: Hot Coral fill, bold Plus Jakarta Sans, subtle spring scale on press, tactile ripple.
  - *AI Action*: Neon Violet fill/gradient tint with sparkle icon.
  - *Secondary*: Warm Cream / Card surface with crisp `1.5dp` Deep Ink outline.
  - *Destructive*: Outlined Danger Red (requires confirmation dialog for deletions).
- **Recipe Card**: Full-bleed `4:3` appetizing food photo (or warm editorial illustrated fallback with category icon — never ugly gray boxes), floating prep-time & favorite pills, Fraunces title (max 2 lines), contributor avatar, and compact dietary tags.
- **Form Components**: Outlined rounded fields with generous vertical spacing, quick-add ingredient row parser (type `"2 tbsp olive oil"` → auto-splits into `qty: 2`, `unit: tbsp`, `name: olive oil` with editable chips), and drag handles for reordering steps.
- **Photo Gallery**: Swipeable horizontal pager with aspect-preserved zoom viewer, cover-photo selector badge, and explicit *"Original Handwritten Card"* label for scanned heritage photos.
- **AI Kitchen Agent Interface**:
  - Soft Neon Violet atmospheric header; streaming chat bubbles; sticky bottom composer bar with **Text Input**, **Camera/Photo Scan**, and **Hold-to-Speak Mic** (with animated Neon Violet waveform).
  - **Interactive Draft Card**: Embedded directly in the conversation stream showing parsed title, ingredients, and steps with color-coded provenance badges (**Deep Ink** = User Fact, **Neon Violet** = AI Assumption, **Tangerine** = Needs Verification), inline quick-edit pencil icons, and sticky bottom bar (**Discard** | **Edit Full Form** | **Approve & Save**).

---

## 4. Major Screen Blueprints

1. **Auth & Onboarding Screen**: Warm Cream editorial welcome hero featuring appetizing custom artwork, concise tagline (*"Your family's living cookbook"*), prominent **Sign in with Google** (Android) / **Sign In & Sign Up** (Web) controls, leading directly into the 3-step *Create or Join Family* wizard.
2. **Home Dashboard**: Top Workspace Switcher + Notification bell; bold editorial greeting (*"What's cooking, Vivek?"*); 3-tile colorful Quick Action strip (*Tell AI a Recipe* in Neon Violet, *Scan Card* in Tangerine, *Shopping List* in Electric Lime); Today's Planned Meals strip (P2); horizontal *Recently Added* & *Family Favorites* carousels; compact *Recent Family Activity* card.
3. **Recipe Library & Detail**: Sticky search bar + horizontal scrollable filter chips (*All, Favorites, <30 min, Collections*); responsive 2-column (mobile) / 3–4 column (tablet) recipe grid. Detail screen features full-bleed hero image, servings stepper (`- 4 +` dynamically scaling all ingredient numbers), one-tap **Add to Shopping List** and **Start Cook Mode** buttons, tabbed *Ingredients / Steps / Memories & History* view.
4. **Recipe Editor**: Clean tabbed or sectioned vertical layout (*Basics & Photos*, *Ingredients*, *Steps*, *Tags & Notes*) with persistent bottom Save bar and unsaved-changes confirmation guard.
5. **Meal Planner (P2)**: Horizontal 7-day date ribbon with colored meal-slot cards (Breakfast, Lunch, Dinner), servings badge, floating **Ask AI to Fill Week** (Neon Violet) and **Generate Shopping List** (Electric Lime) actions.
6. **Shopping List**: Top list switcher + progress bar (`8 of 14 items in cart` in Electric Lime); collapsible aisle groups (*Produce, Dairy, Spices...*); oversized 48dp circular checkboxes that strike through with a crisp spring animation and show small collaborator initials (*"Checked by Mom"*); sticky bottom quick-add input.
7. **Cook Mode (P2)**: Intentional Deep Ink dark surface for glare-free kitchen readability; oversized step number + `24sp` high-contrast instruction text; tappable Tangerine duration pills spawning a docked multi-timer bar; bottom Previous / Voice Mic / Next bar with oversized touch areas.

---

## 5. Empty, Loading, Error States & Accessibility

- **Empty States**: Warm custom food illustrations with one clear action (e.g., empty cookbook → *"Preserve your first family dish in 60 seconds"* + **Ask AI Chef** & **Add Manually** buttons; empty shopping list → *"All stocked up! Add ingredients from any recipe."*).
- **Loading States**: Shimmering Warm Cream skeleton cards matching final layout geometry (no jarring layout shifts); streaming text cursor during AI turns.
- **Error States**: Inline non-destructive banners with clear plain-English cause and a single **Retry** button (AI errors always offer **Continue in Manual Editor**).
- **Accessibility Checklist**:
  - All color pairings verified to WCAG 2.1 AA (Electric Lime strictly with Deep Ink text).
  - Non-null descriptive `contentDescription` / `aria-label` on every icon and photo.
  - Full `sp` / `rem` dynamic font scaling without clipping buttons or ingredient tables.
  - Motion respects `prefers-reduced-motion` (Web) and Android Animator Duration Scale.
