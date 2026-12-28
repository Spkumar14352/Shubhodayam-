# Phase 6A — Release Blocker Register

## P0 Blockers (Must Close Before Google Play Production Upload)
| ID | Area | Blocker | Owner | Status |
|---|---|---|---|---|
| **P0-01** | Release Signing | No upload keystore (`my-upload-key.jks` / `UPLOAD_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) present in container. Cannot generate a signed release AAB or release testing APK. | Release Owner | **BLOCKED** |
| **P0-02** | AdMob Production IDs | `.env` is absent in container; production `ADMOB_APP_ID`, `ADMOB_BANNER_UNIT_ID`, `ADMOB_NATIVE_UNIT_ID`, and `ADMOB_INTERSTITIAL_UNIT_ID` are not configured locally. Must be supplied via GitHub Secrets / CI before building production AAB. | Product / Monetization Owner | **BLOCKED** |
| **P0-03** | Supabase Backend & `ai-proxy` | Phase 5B.3 `ai-proxy` updates (and prior Phase 5A.1 migration/functions if not yet pushed externally) are **NOT deployed** or live-verified against `vdumcpaxmdgjzmfxeplu`. | Backend Owner | **OPEN / NOT DEPLOYED** |
| **P0-04** | Connected Backend Key | `SUPABASE_ANON_KEY` (public publishable/anon key) is not configured in the build container; connected QA and signed RC builds require it via CI Secrets. | Backend / Release Owner | **BLOCKED** |
| **P0-05** | Play Console `versionCode` History | Proposed `versionCode = 3` (`versionName = "1.0.0"`) must be confirmed strictly greater than every artifact ever uploaded to Google Play Console. | Release Owner | **OPEN / CONFIRMATION REQUIRED** |
| **P0-06** | Physical Device UAT | Zero physical device or emulator runtime tests/screenshots executed in container. | QA Lead | **NOT EXECUTED** |
| **P0-07** | Website & `app-ads.txt` Verification | Must publish and HTTP-verify `https://shubhodayam.prodxstore.com/app-ads.txt` with the real AdMob publisher ID (do not invent) and confirm live policy/deletion URLs match app disclosures. | Web / Product Owner | **OPEN / UNVERIFIED** |

## P1 Blockers / Pre-Launch Conditions
| ID | Area | Item | Owner | Status |
|---|---|---|---|---|
| **P1-01** | GitHub CI Execution | `.github/workflows/android.yml` was fixed locally, but container has no `.git` repo or `gh` CLI; must push and confirm green remote CI. | Release Owner | **PENDING PUSH** |
| **P1-02** | R8 Shrinking / Mapping | `isMinifyEnabled = false` in `app/build.gradle.kts` pending physical-device regression QA of a shrunk release build (`proguard-rules.pro` is prepared). Confirm whether to launch with R8 off or run QA on R8-enabled build. | Android Lead | **OPEN / DECISION REQUIRED** |
| **P1-03** | Content & Stream Rights Review | Verify publishing/redistribution rights for curated devotional audio URLs, Radio Browser third-party streams, RSS news links, and YouTube Live TV channels (4 blank IDs remain safely disabled). | Product / Legal | **OPEN** |
| **P1-04** | Authoritative Ephemeris Validation | Mean Lahiri Ayanamsa remains marked `isPreliminaryLahiri = true` pending printed IAE table verification; Sripati cusps and sampled Dasha bounds remain transparently disclosed. | Astrology Lead | **OPEN / DISCLOSED** |
| **P1-05** | Gemini Provider Retention | Verify exact API tier retention terms for Google Gemini called via `ai-proxy` and finalize Play Console Data Safety entries. | Legal / Backend Owner | **OPEN** |

## Resolved in Phase 6A
- CI missing `supabase/tests/ai_proxy_personalized.test.mjs` (**FIXED**).
- CI silent exit `0` when release signing secrets were missing (**FIXED — now fails closed**).
- CI missing fail-closed validation for production AdMob secrets and test-ID blocking (**FIXED**).
- Hardcoded `1.0.0-rc1` / `2` in CI `build-manifest.json` and Gradle release version (**FIXED — `1.0.0` / `3` dynamic**).
- Unbounded `BitmapFactory.decodeFile` for saved greeting list thumbnails (**FIXED — `inSampleSize` capped at ~720 px**).
