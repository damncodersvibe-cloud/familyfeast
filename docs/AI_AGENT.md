# Family Feast — AI Kitchen Agent Guide (`AI_AGENT.md`)

## 1. Product Role
The **Family Feast AI Kitchen Agent** is a production-oriented, multimodal kitchen companion tightly integrated into each family's cookbook, pantry, and shopping workflow. It operates in two connected surfaces:
- **Floating AI Assistant Button + Quick Bottom Sheet** on Recipes and Collections screens for rapid kitchen questions.
- **Dedicated AI Chef Screen (`ROUTE_AI`)** with adaptive layouts:
  - **Mobile (`< 720dp`)**: Tabbed `Assistant Chat` / `Live Draft` switcher with a live draft summary banner.
  - **Tablet / Foldable / Desktop (`>= 720dp`)**: Side-by-side Split Panel (55% conversation stream + 45% live editable recipe draft preview).

## 2. Core Capabilities
1. **Conversational Recipe Creation**:
   - Turns casual family descriptions ("Add Mom's spicy paneer") into structured recipe drafts.
   - Asks at most **one clear follow-up question** per turn.
   - Never fabricates missing quantities (`quantity = null` + uncertainty highlight).
   - Supports natural commands: *"I don't know"*, *"Skip this question"*, *"Use an approximate amount"*, *"Let me change that"*, *"Show me the complete recipe"*, and *"Save it as a draft"*.
2. **Dynamic Editable Recipe Preview & Manual-Edit Locks**:
   - Every field (title, description, cuisine, category, prep/cook time, servings, difficulty, ingredients, steps, tags, dietary labels, family story, source) is immediately editable.
   - Each field displays a provenance badge (`User`, `AI Suggested`, `From Photo`, `Inferred`, `Confirmed`).
   - Manually edited fields are locked (`manuallyEditedFields`) so subsequent AI turns **never** silently overwrite user edits.
3. **Photo-to-Recipe Extraction**:
   - Uses Android's zero-permission `PickMultipleVisualMedia` (up to 4 photos per turn), processed through `ImageProcessor` (MIME validation, downscaling, EXIF/GPS stripping).
   - Extracts handwritten recipe cards, cookbook pages, screenshots, and ingredients while preserving legible raw OCR text (`extractedRawText`) and explicitly flagging uncertain handwriting (`uncertainFields`) without guessing.
4. **Voice-to-Recipe Dictation**:
   - Requests `RECORD_AUDIO` at runtime and uses Android `SpeechRecognizer` with multi-language selection (`en-US`, `en-IN`, `en-GB`, `hi-IN`, `es-ES`, `fr-FR`, `it-IT`, `de-DE`).
   - Displays an editable transcript box before submission and falls back gracefully to text input when microphone permission is denied or speech services are unavailable.
5. **Cookbook Search, Pantry Matching & Meal Suggestions**:
   - Distinguishes existing saved cookbook dishes (**`IN YOUR COOKBOOK`**, tappable to open directly) from newly suggested AI ideas (**`NEW AI IDEA`**).
6. **Human-in-the-Loop Approvals**:
   - Recipes are saved or published **only** after clicking **Save Draft** or **Approve & Publish**.
   - Shopping list additions and long-term preference updates appear as interactive **Approve / Reject** proposal cards.
