# Family Feast — AI Usage, Quotas & Cost Controls (`AI_USAGE_AND_COSTS.md`)

## 1. Explicit Model Configuration (`AiModelConfig`)
- **Primary Chat & Multimodal Vision Model**: `gemini-3.8-flash` (via Firebase AI Logic).
- **Fast Utility Tier Reference**: `gemini-3.5-flash-lite` (explicitly configured; never silently switches across cost or privacy tiers).
- **Hard Execution Bounds**:
  - Timeout: `60,000 ms` per request.
  - Max Output Tokens: `2,048` per turn.
  - Transient Retries: `1` retry with `700 ms` backoff (cooperative `CancellationException` always rethrown).
  - Max Photos per Turn: `4` resized/compressed JPEG images (`<= 960px`, `<= 250 KB` each).

## 2. Per-User Rate Limiting (`AiRateLimiter`)
Sliding-window limits enforced prior to provider invocation:
- **Hourly Request Cap**: `30` requests / user / hour.
- **Daily Request Cap**: `100` requests / user / day.
- **Daily Vision Extraction Cap**: `15` photo scans / user / day.

When a cap is reached, the UI shows a friendly notice explaining when to retry while preserving manual recipe creation and editing without interruption.

## 3. Context Window Cost Control
- `AiContextBuilder.buildAuthorizedContext` bounds the injected cookbook catalog to at most 25 recipes (title, category, time, servings, top 6 ingredients) and 30 pantry items.
- `AiContextBuilder.buildWindowedHistory` maintains a sliding window of the latest 10 turns while condensing older messages into a bounded `contextSummary` (`<= 1,600` chars).

## 4. Telemetry & Audit Persistence
Every AI request records an append-only `AiUsageLogRecord` (`provider`, `modelName`, `requestType`, `promptTokens`, `completionTokens`, `totalTokens`, `estimatedCostUsd`, `latencyMs`, `success`, `errorCode`) in `/families/{familyId}/aiUsageLogs` (Cloud Mode) or session memory (Guest Mode), and the live session token count and remaining hourly quota are displayed directly in the AI Chef header.
