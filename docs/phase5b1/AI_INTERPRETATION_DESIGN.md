# AI Interpretation Architecture Design (Phase 5B.1)

**Status:** PROPOSED DESIGN — does NOT modify `supabase/functions/ai-proxy/` in Phase 5B.1.

## 1. Three-Layer Separation (Hard Architectural Rule)

| Layer | Responsibility | Allowed to Invent Positions/Dates? | Execution |
|---|---|---|---|
| **Layer A — Deterministic Astronomy** | Compute JD, ΔT, GAST, true ecliptic-of-date longitudes (`io.github.cosinekitty:astronomy:2.1.19`). | **NO** | 100% on-device offline |
| **Layer B — Vedic Rule Engine** | Compute Ayanamsa, Lagna, Rashis, Nakshatras, Padas, D1/D9, Retrograde, Dasha/Antardasha, Ashta-Koota points, classical planetary dignity/yogas. | **NO** | 100% on-device offline |
| **Layer C — Gemini Narrative Layer** | Explain **already-computed** Layer B facts warmly and clearly in Telugu, English, or Roman Telugu; answer follow-up questions. | **STRICTLY FORBIDDEN** | Existing Supabase `ai-proxy` Edge Function (server-side Gemini API key, JWT, rate limit) |

## 2. Integration With Existing `ai-proxy` Contract
Inspected existing backend (`supabase/functions/ai-proxy/index.ts` and `pandit.ts`):
- Existing tasks: `pandit`, `baby_names`, `greeting`, `invitation`, `report`.
- Existing controls preserved: `authenticateRequest()` (JWT), `enforceRateAndQuota()`, `MAX_BODY_BYTES = 16_384`, `sanitizeConversationHistory()` (drops privileged roles, max 8 turns / 500 chars each), `cacheTtlMs: 0` for personal Q&A (never cached across users), and **strict coordinate stripping** (`latitude`, `longitude`, `lat`, `lon`, `gps`, `coordinates` are explicitly dropped in `pandit.ts:52-58`).
- **Default Gemini model:** `gemini-3.5-flash-lite` via server-side `GEMINI_API_KEY` (never shipped in APK).

**Proposed Future Task (Phase 5B.3, requires backend approval before modifying `ai-proxy`):**
- Add a dedicated `task: "kundali_explain"` (or pass a bounded `kundaliSummary` object through the same strict allowlist serializer) with:
  - **Explicit user consent gate** before sending derived chart summary to the server.
  - **Allowlisted derived facts ONLY:** `language` (`te` | `en` | `te-latn`), `convention` (`Lahiri / Whole Sign`), `lagnaRashi`, `moonRashi`, `moonNakshatra`, `pada`, `planets[]` (`body`, `rashi`, `house`, `retrograde`), `activeMahaDasha`, `activeAntarDasha`, `question` (bounded `≤ 800 chars`).
  - **Explicitly STRIPPED / NEVER sent:** `profileId`, `displayName`, `dateOfBirth`, `localBirthTime`, `birthPlaceName`, `latitude`, `longitude`, `historicalZoneId`, GPS coordinates.
  - **`cacheTtlMs: 0`** — personal chart interpretations are never cached or shared across users.

## 3. Language & Tone Guardrails
- Support **Telugu script (`te`)**, **English (`en`)**, and **Roman Telugu (`te-latn`)** matching existing AI Pandit UX.
- System prompt guardrails:
  1. Reference **only** the supplied planetary placements and Dasha periods; if asked about something not supplied (e.g., an uncomputed divisional chart), say clearly that it is not included.
  2. Frame everything as **traditional Vedic astrology interpretation / cultural guidance**, **never** as guaranteed predictions, medical diagnoses, legal/financial advice, or deterministic fate.
  3. **Zero fear-based claims** — never threaten severe harm, mandate expensive pujas/gemstones, or exploit anxiety (especially important for Kuja Dosha / Sade Sati / Rahu-Ketu topics).
  4. Re-use the existing in-app AI content reporting flow (`task: "report"`) so users can flag inaccurate or inappropriate interpretations.

## 4. Graceful Offline / Failure Behavior
- Layer A + Layer B charts, Dashas, Nakshatra details, and Ashta-Koota scores remain **100% usable offline** with zero AI calls.
- When offline or rate-limited, show pre-written original bilingual template descriptions for Lagna/Rashi/Nakshatra/Dasha alongside a clear "AI explanation requires internet" notice (never silently hallucinate AI text).
