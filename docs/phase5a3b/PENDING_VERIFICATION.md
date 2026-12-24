# Phase 5A.3-B — Pending Live & Physical-Device Verification

This build container does not have access to the production `GEMINI_API_KEY`, Supabase CLI credentials for `vdumcpaxmdgjzmfxeplu`, or a physical Android device. Complete the checklist below after pushing to GitHub and deploying `ai-proxy`.

## 1. Live Gemini Model Discovery & Secrets

- [ ] Query `GET https://generativelanguage.googleapis.com/v1beta/models` using the production `GEMINI_API_KEY` (see `MODEL_CONFIGURATION_GUIDE.md`) and confirm `gemini-3.5-flash-lite` (or choose another verified `generateContent` model).
- [ ] Optionally select a verified second model for `GEMINI_FALLBACK_MODEL` only if confirmed active in `models.list`.
- [ ] Verify Supabase secrets are set on `vdumcpaxmdgjzmfxeplu` (names only): `GEMINI_API_KEY`, optional `GEMINI_API_VERSION`, `GEMINI_MODEL`, `GEMINI_FALLBACK_MODEL`, `AI_PANDIT_MAX_OUTPUT_TOKENS`, `GEMINI_TIMEOUT_MS`.

## 2. Deploy & Smoke-Test `ai-proxy`

- [ ] Deploy: `supabase functions deploy ai-proxy --project-ref vdumcpaxmdgjzmfxeplu`.
- [ ] Verify authenticated `POST /functions/v1/ai-proxy` (`task: "pandit"`) returns HTTP `200`, `X-AI-Model`, and distinct natural responses for:
  - `ఈ రోజు పంచాంగం ఏమిటి?` (matches calculated date/city/IST timings)
  - `రాహుకాలం ఎందుకు నివారిస్తారు?`
  - `ఏకాదశి అంటే ఏమిటి?`
  - `భగవద్గీతలో కర్మయోగం అంటే ఏమిటి?`
  - `Explain the significance of Maha Shivaratri.`
  - `What items are needed for Satyanarayana Vratham?`
  - `Intlo simple pooja ela cheyyali?`
  - `Tirumala temple గురించి చెప్పు`
- [ ] Verify follow-up turn resolution (e.g., asking `"Why is it avoided?"` after asking about Rahu Kalam).
- [ ] Inspect Supabase Edge Function logs and confirm zero HTTP `404` model errors and zero leaked keys/prompts/tokens.
- [ ] Verify `baby_names`, `greeting`, `invitation`, and `report` tasks still succeed with zero regressions.

## 3. Connected Physical-Device QA Checklist

- [ ] Install connected debug APK (`com.spk.shubhodaya`, `1.0.0-rc1`).
- [ ] Open `More > AI Vedic Pandit` in both Telugu and English.
- [ ] Confirm active Panchangam context strip (`date • city • IST`) matches the Panchangam tab for the selected city.
- [ ] Confirm real answers show the **`AI Response`** badge (not `Verified Offline Info`).
- [ ] Enable Airplane Mode and confirm:
  - Rahu/Abhijit/Panchangam questions show **`Verified Offline Info`** with live calculated timings.
  - Unmatched questions (e.g., Maha Shivaratri) show **`AI Service Unavailable`** with a working **Retry** button (never the old generic paragraph).
- [ ] Verify **Stop/Cancel**, **Regenerate**, **Copy**, **Share**, **Report**, and **New conversation** confirmation dialog all work cleanly with `48.dp` touch targets and keyboard `imePadding()`.
- [ ] Confirm zero ads appear on the AI Pandit screen.
- [ ] Confirm Phase 5A.3-A Live TV tabs and playback remain healthy.

## 4. GitHub CI Verification

- [ ] Sync changes to GitHub and verify the `Android CI` workflow passes all steps including the expanded `Run Backend Contract & Discovery Tests` step (`backend_contracts.test.mjs`, `live_status_discovery.test.mjs`, `ai_proxy_pandit.test.mjs`).
