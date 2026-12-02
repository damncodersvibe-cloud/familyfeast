# Family Feast — Prompt Engineering & Schema Strategy (`AI_PROMPTS.md`)

## 1. Prompt Versioning
All system prompts are centrally managed in `AiPromptManager` (`PROMPT_VERSION = "v4.0-family-feast"`).

## 2. Core Prompt Rules
1. **Truthfulness & Provenance**: Never invent missing ingredient quantities; emit `quantity = null` with `provenance = "inferred"` or `"extracted_from_image"` and list gaps in `missingFields` or `uncertainFields`.
2. **One-Question-at-a-Time Pacing**: Limit follow-up questions to at most **one** focused question per turn (`followUpQuestion`).
3. **Command Recognition**: Respect natural user control phrases (*"I don't know"*, *"Skip this question"*, *"Use an approximate amount"*, *"Let me change that"*, *"Show me the complete recipe"*, *"Save it as a draft"*).
4. **Manual-Edit Lock Awareness**: The context block explicitly supplies `Locked manuallyEditedFields` so the model avoids modifying user-confirmed values, reinforced deterministically by `AiToolRegistry.mergeDraftPreservingManualEdits`.
5. **Handwriting / OCR Integrity**: Unreadable handwriting must never be fabricated; visible text goes to `extractedRawText` and unclear tokens go to `uncertainFields`.
6. **Cookbook vs. New Idea Transparency**: `isExistingFamilyRecipe = true` is valid only when paired with a verified `existingRecipeId` from the active family's cookbook; `AiAssistantViewModel` additionally sanitizes any unverified IDs back to `isExistingFamilyRecipe = false`.
7. **Allergy Safety**: Never guarantee allergen safety. Reinforced post-inference by `AiResponseValidator`, which appends an explicit verification notice whenever allergen terminology appears without a caution.
8. **Prompt Injection Defense**: All user messages and OCR photo requests are wrapped inside `<user_input modality="..." images="...">...</user_input>` delimiters with explicit instructions to ignore override attempts inside untrusted text.

## 3. Enforced Structured Output Schema
`FirebaseGeminiAiProvider` binds a native `Schema.obj(...)` (`responseMimeType = "application/json"`) defining `assistantMessage`, `followUpQuestion`, `intent`, `draftStatus`, `recipeDraft`, `requestedTools`, `mealSuggestions`, `proposedAction`, `uncertainFields`, and `extractedRawText`. Malformed or empty JSON is rejected with `AiInvalidOutputException` and surfaced with a one-tap **Retry** recovery action.
