# Phase 5B.3 — Privacy & Security Report

## Core Controls Implemented
1. **Zero-PII Outbound Context:**
   - Derived astrology context (`5b3-astro-ctx-v1`) is validated on the Android client (`hasForbiddenPiiKeys`) and strictly allowlisted on the server (`validateAstrologyContext`).
   - Verified by Robolectric tests (`personalizedRequestWithConsentSendsZeroPiiAndReturnsAiWithHoroscopeBadge`) and Node backend tests (`ai_proxy_personalized.test.mjs`) that names, profile IDs, DOBs, birth times, coordinates, timezones, and partner/family records never leave the device.
2. **Default-Off, Ephemeral Session Consent:**
   - `panditConsentGranted` defaults to `false` in `MainUiState` and is never written to SharedPreferences or cloud storage.
   - Before sending personalized context, `PanditConsentPreviewDialog` displays the exact derived lines (`toPreviewLines()`).
   - Consent is revoked automatically when switching profiles, clearing/invalidating Kundali, or explicitly tapping revoke.
3. **No Cross-User Caching or Server-Side Chat Persistence:**
   - `ai-proxy` sets `cacheTtlMs: 0, cacheInput: null` for all Pandit calls.
   - Personalized conversations exist strictly in ephemeral memory in `MainViewModel`, isolated per `(PanditMode, profileId)`.
4. **Privacy-Safe AI Reporting:**
   - `AiReportService` and `AiReportDialog` mark personalized reports with `isPersonalized = true` and replace the excerpt client-side with `"[personalized_astrology_response_redacted]"`.
   - `ai-proxy` independently enforces defense-in-depth server-side excerpt redaction when `isPersonalized === true`.
5. **Debug Key Isolation & Prompt-Injection Hardening:**
   - Client debug direct API key path is disabled for personalized modes.
   - Validated astrology context is wrapped inside `<CALCULATED_ASTROLOGY_DATA_READ_ONLY>` with instructions treating it strictly as untrusted read-only reference data.
   - No `GEMINI_API_KEY`, `service_role` keys, or secret values are committed or included in the APK.
6. **Static Hygiene & Permissions:**
   - `node .github/scripts/check_static_hygiene.mjs` passed with 0 findings.
   - No new Android permissions were requested.
   - Privacy policy copy (`Translations.kt`, EN + TE) was updated with opt-in personalized AI disclosure without making unverified claims about third-party Gemini provider retention windows.

## Residual Risks & Unverified Items
- Live `ai-proxy` edge function is **NOT deployed**; production HTTP security posture and Gemini provider terms/retention must be verified manually before public launch.
- Existing `AiReportService.kt` contains 7 pre-existing `UseKtx` lint warnings (style-only, non-security).
