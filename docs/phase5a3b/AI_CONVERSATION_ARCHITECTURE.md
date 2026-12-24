# Phase 5A.3-B — AI Conversation Architecture

## End-to-End Request Flow

```
AiPanditChatContent (Compose UI)
  └─> MainViewModel (single active panditRequestJob, duplicate-send guard)
        ├─ Builds PanchangPromptContext from current PanchangData + City + Language
        ├─ Collects bounded history (user + genuine PanditResponseSource.AI turns only)
        └─> AiPanditService.ask(...)
              ├─ Mutex serialization & 60s HTTP 429 cooldown
              ├─ Release builds: strictly authenticated HTTPS ai-proxy (never direct API key)
              ├─ 1x auth refresh retry on HTTP 401 (authRefreshProvider)
              └─> POST /functions/v1/ai-proxy (task="pandit")
                    ├─ authenticateRequest(req) (JWT verification)
                    ├─ ai_read rate limit check (before cache)
                    ├─ cacheTtlMs = 0 (personal Q&A never cached or persisted)
                    ├─ ai_upstream daily quota check
                    ├─ buildPanditSystemInstruction(...) -> system_instruction.parts
                    ├─ sanitizeConversationHistory(...) + question -> contents
                    └─ callGeminiWithOptionalFallback(...)
                          └─ Returns { text, model, finishReason } + X-AI-Model
```

## Conversation Context & Memory Rules

- **Allowed roles:** Strictly `"user"` and `"model"`. Any `system`, `developer`, `tool`, or `function` role is dropped both client-side (`AiPanditService.sanitizeHistory`) and server-side (`pandit.ts#sanitizeConversationHistory`).
- **Bounds:** Maximum `8` turns, `500` characters per turn, `3200` total characters across history, and `800` characters per new question. Oldest turns are dropped first so recent follow-up references stay intact.
- **No polluted history:** Welcome greetings, `VERIFIED_OFFLINE_INFO` cards, and `SERVICE_UNAVAILABLE` error messages are excluded from outgoing `history`.
- **Single-flight control:** Submitting while `isPanditThinking == true` is ignored. Users can cancel an in-flight turn (`cancelAiPanditRequest()`), retry a failed turn (`retryAiPanditMessage()`), regenerate an answer (`regenerateAiPanditMessage()`), or reset the thread (`clearAiPanditConversation()` with confirmation dialog).
- **Cancellation safety:** `CancellationException` is always rethrown so stopped requests do not emit fake error bubbles.

## Response Classification (`PanditResponseSource`)

| Source Kind | UI Badge | Meaning |
|---|---|---|
| `AI` | `AI Response` | Verified response from Gemini via `ai-proxy` (or debug direct key). |
| `VERIFIED_OFFLINE_INFO` | `Verified Offline Info` | Live calculated Panchangam data or narrow topic-specific cultural FAQ when AI is unavailable. |
| `SERVICE_UNAVAILABLE` | `AI Service Unavailable` | Honest bilingual error state (e.g., `404 model_not_found`, `429`, `504 timeout`, `401`, malformed JSON) with Retry. |

## Prompt Design & Safety Rules

`buildPanditSystemInstruction` enforces:
- Natural support for Telugu script, English, Roman Telugu, and mixed Telugu-English questions.
- Coverage of Vedas, Upanishads, Bhagavad Gita, Ramayana, Mahabharata, festivals, pooja procedures, vrathams, mantras, temple history, Panchangam, baby names, greetings, and pilgrimage preparation.
- Distinction between traditional beliefs and historical/scientific facts.
- Prohibition on fabricated scriptural verse numbers, fabricated daily timings, fear-based claims, supernatural guarantees, and medical/legal/financial advice.
- Strict separation of untrusted user input and resistance to prompt injection / secret disclosure.
