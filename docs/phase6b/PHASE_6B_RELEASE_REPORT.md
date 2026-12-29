# SHUBHODAYAM — PHASE 6B FINAL MONETIZATION & RELEASE CANDIDATE REPORT

- **Application ID:** `com.spk.shubhodaya`
- **Version:** `1.0.0` (`versionCode = 3`)
- **SDK:** `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36.1`
- **Supabase Project:** `https://vdumcpaxmdgjzmfxeplu.supabase.co` (`vdumcpaxmdgjzmfxeplu`)
- **Baseline Commit:** `f903eade30af0acc50afa62d420e35adf90c8abc` *(final billing corrections continuing from Phase 6B hotfix and Billing Library `9.2.1`)*
- **Final Release Verdict:** **`BLOCKED`** *(external production prerequisites remain unconfigured in this build environment: upload keystore / signed AAB, Supabase migrations & Edge Function deployments, production AdMob IDs, Google Play Console `shubhodayam_gold` product setup + `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON`, `BILLING_CHECKOUT_ENABLED` kept `false` until verified, GitHub commit/push/CI sync, and physical device UAT / live Play Billing license-tester validation)*

---

## 1. Completed Implementation Checklist

- [x] **Centralized Entitlement & Access Control** (`app/src/main/java/com/example/billing/SubscriptionModels.kt`, `FeatureAccessPolicy.kt`, `EntitlementManager.kt`)
  - States: `FREE`, `GOLD`, `PENDING`, `VERIFICATION_UNAVAILABLE`, `EXPIRED_OR_REVOKED`.
  - Strict invariant: `GOLD` unlocks **only** when `isServerVerified == true`, `tier == GOLD`, `status == GOLD`, and expiry is null or in the future. Expired records downgrade automatically on restart.
  - Existing birth profiles and user data are preserved on expiry (creation cap drops to `1`; never deletes saved records).
- [x] **Google Play Billing Library (`com.android.billingclient:billing-ktx:9.2.1`)** (`PlayBillingManager.kt`, `SubscriptionVerificationClient.kt`)
  - Verified in merged manifest: `com.google.android.play.billingclient.version = 9.2.1`, `package="com.spk.shubhodaya"`.
  - Product ID: `shubhodayam_gold`, base plans: `monthly` (proposed INR 49) and `yearly` (proposed INR 299).
  - Localized `ProductDetails` pricing, purchase flow, pending, cancel, item-already-owned reconciliation, restore purchases, manage subscription deep link.
  - Server-side verification **before** `acknowledgePurchase`.
  - Enforces server-provided `obfuscatedAccountId` on `launchPurchase(...)` (refuses checkout with bilingual `account_binding_unavailable` if missing) and maps HTTP `409 account_binding_mismatch` bilingually.
  - Real checkout strictly gated on live Play API authorization **and** `BILLING_CHECKOUT_ENABLED === "true"` (defaults to `false` pending live verification) **and** non-blank `obfuscatedAccountId`.
  - Zero Razorpay / external checkout for digital subscriptions.
- [x] **Supabase Subscription Backend & Additive Migrations**
  - `supabase/migrations/20261229000000_phase6b_subscriptions_and_quotas.sql`: `subscription_entitlements` (unique `purchase_token_hash`), `subscription_events_audit` (idempotent `event_key`), `subscription_deletion_tombstones` (minimal non-PII retention marker), RLS enabled with zero public policies, `service_role`-only RPCs.
  - `supabase/migrations/20261229120000_phase6b_hotfix_atomic_billing.sql`: atomic `verify_and_upsert_subscription(...)` transaction (`pg_advisory_xact_lock`, `for update`, `service_role`-only) and recovery code rotation.
  - `supabase/migrations/20261229140000_phase6b_final_binding_and_recovery.sql`: separates immutable `original_play_account_binding_hash` from mutable current owner `account_binding_hash` (both in `subscription_entitlements` and `subscription_deletion_tombstones`). Enforces `p_external_account_id_hash = p_account_binding_hash` on first-time claim (`FIRST_CLAIM_BINDING_MISMATCH`), verifies original Play binding on same-owner refresh (`SAME_OWNER_BINDING_MISMATCH`), and keeps `original_play_account_binding_hash` immutable across repeated A → B → C recoveries requiring single-use rotated recovery code + matching Play binding.
  - `supabase/functions/_shared/billing.ts`: pure `evaluateOwnershipClaim(...)`, live `verifyPlayApiAuthorization(...)` probing `androidpublisher` v3 with OAuth2 token exchange (6s timeout; HTTP 200 required), and `resolveBillingReadiness(...)` requiring both `playApiCheck.authorized === true` and `checkoutEnabledEnv === "true"`.
  - `supabase/functions/billing-verify/index.ts`: JWT-authenticated token verification, atomic RPC invocation, HTTP `409` on `account_binding_mismatch` with sanitized logging, cross-user replay rejection, restore/reinstall recovery.
  - `supabase/functions/billing-status/index.ts`: JWT-authenticated entitlement + daily AI Pandit quota status; cached live `verifyPlayApiAuthorization` check (5-min success / 60s failure TTL keyed by credential fingerprint) + `BILLING_CHECKOUT_ENABLED` gate (defaults `false`); returns `billingReady`, `playApiAuthorized`, `checkoutEnabled`, `billingReadinessReason`.
  - `supabase/functions/billing-rtdn/index.ts`: Google Pub/Sub OIDC-authenticated webhook reconciling renewals, cancellations, grace periods, pauses, expirations, and revocations via Play API v2.
  - `supabase/functions/delete-account/index.ts`: Added `subscriptionNote` reminding subscribers that deleting an app account does not cancel recurring Google Play billing.
- [x] **Plan-Based AI Pandit Daily Quotas** (`supabase/functions/ai-proxy/index.ts`, `AiPanditService.kt`, `AiPanditChatUi.kt`)
  - FREE: `3/day`, GOLD: `30/day` (server-verified entitlement check + configurable env vars `AI_PANDIT_FREE_DAILY_LIMIT`, `AI_PANDIT_GOLD_DAILY_LIMIT`, `AI_PANDIT_IP_DAILY_LIMIT`).
  - Atomic reservation via `try_consume_ai_pandit_quota`; automatic refund via `refund_ai_pandit_quota` on missing API key, global capacity rejection, timeout, empty reply, or upstream error.
  - `task === "report"` excluded from question quota.
  - Distinct bilingual EN/TE messages for `daily_quota_exceeded` vs `global_capacity_reached`.
  - Subtle remaining question counter strip in `AiPanditChatUi.kt`.
- [x] **AdMob Suppression for Verified Gold Users** (`AdsManager.kt`, `AdComponents.kt`)
  - `setGoldAdSuppression(Boolean)` immediately clears cached `interstitialAd` and gates banner, native, and interstitial resolution/presentation.
  - Preserves Free placements, UMP consent, protected screens, debug test IDs, and release non-test guard.
  - Explicitly notes third-party media ads (YouTube/radio streams) are excluded.
- [x] **Contextual Premium UI** (`PremiumUiComponents.kt`, `MoreSubScreens.kt`, `BirthProfilesScreen.kt`, `JanmaKundaliScreen.kt`, `CompatibilityScreen.kt`, `PrivacyAndDataDialogs.kt`)
  - Reuses `PremiumSubScreen`, bilingual EN/TE, light/dark themes, teal/gold branding, `48.dp` touch targets.
  - Free basics remain accessible (`Overview`, `D1` basic summary, basic compatibility score, 1 birth profile, 3 AI questions/day); Gold previews route cleanly to `PremiumSubScreen`.
- [x] **Phase 6A.1 Regression Preservation**
  - All Live TV YouTube error classification, client identification, restriction tracking, retry/external playback, and city-specific Panchangam timezone fixes preserved intact.

---

## 2. GitHub Commit ID & Changed Files

- **Baseline Commit:** `f903eade30af0acc50afa62d420e35adf90c8abc`
- **Container Git Status:** No `.git` repository and no `gh` CLI exist inside this cloud build container; therefore **no git commit, branch push, or remote GitHub Actions CI run was performed from this environment**.

### Files Added
- `app/src/main/java/com/example/billing/SubscriptionModels.kt`
- `app/src/main/java/com/example/billing/FeatureAccessPolicy.kt`
- `app/src/main/java/com/example/billing/SubscriptionVerificationClient.kt`
- `app/src/main/java/com/example/billing/EntitlementManager.kt`
- `app/src/main/java/com/example/billing/PlayBillingManager.kt`
- `app/src/main/java/com/example/ui/components/PremiumUiComponents.kt`
- `app/src/test/java/com/example/Phase6BMonetizationTest.kt`
- `supabase/migrations/20261229000000_phase6b_subscriptions_and_quotas.sql`
- `supabase/migrations/20261229120000_phase6b_hotfix_atomic_billing.sql`
- `supabase/migrations/20261229140000_phase6b_final_binding_and_recovery.sql`
- `supabase/functions/_shared/billing.ts`
- `supabase/functions/billing-verify/index.ts`
- `supabase/functions/billing-status/index.ts`
- `supabase/functions/billing-rtdn/index.ts`
- `supabase/tests/billing_and_quota.test.mjs`
- `docs/phase6b/PHASE_6B_RELEASE_REPORT.md`

### Files Modified
- `gradle/libs.versions.toml`
- `app/build.gradle.kts`
- `app/src/main/java/com/example/data/repository/BackendConfigValidator.kt`
- `app/src/main/java/com/example/ads/AdsManager.kt`
- `app/src/main/java/com/example/ads/AdComponents.kt`
- `app/src/main/java/com/example/services/AiPanditService.kt`
- `app/src/main/java/com/example/screens/AiPanditChatUi.kt`
- `app/src/main/java/com/example/screens/MoreSubScreens.kt`
- `app/src/main/java/com/example/screens/MoreScreen.kt`
- `app/src/main/java/com/example/screens/birthprofiles/BirthProfilesScreen.kt`
- `app/src/main/java/com/example/screens/kundali/JanmaKundaliScreen.kt`
- `app/src/main/java/com/example/screens/compatibility/CompatibilityScreen.kt`
- `app/src/main/java/com/example/screens/PrivacyAndDataDialogs.kt`
- `app/src/main/java/com/example/MainActivity.kt`
- `supabase/functions/ai-proxy/index.ts`
- `supabase/functions/delete-account/index.ts`
- `.github/workflows/android.yml`
- `README.md`

---

## 3. Actual Test & Verification Results

| Check | Command / Scope | Result |
|---|---|---|
| Static Secret & Permission Hygiene | `node .github/scripts/check_static_hygiene.mjs` | **PASS** (0 findings) |
| Backend Contract & Billing Tests | `node --test supabase/tests/backend_contracts.test.mjs supabase/tests/live_status_discovery.test.mjs supabase/tests/ai_proxy_pandit.test.mjs supabase/tests/ai_proxy_personalized.test.mjs supabase/tests/billing_and_quota.test.mjs .github/scripts/check_static_hygiene.test.mjs` | **PASS** (53 / 53 passed, 0 failed, 0 skipped) |
| Android Unit & Robolectric Tests (Full Suite) | `:app:testDebugUnitTest` (incl. `Phase6BMonetizationTest` & `EntitlementManager` `nowEpochMs` fix) | **PASS** (**60 suites / 383 tests passed, 0 failures, 0 errors, 0 skipped**) |
| Debug APK Assembly | `:app:assembleDebug` | **PASS** (`app-debug.apk`, 35,458,159 bytes) |
| Merged Manifest Verification | `processDebugManifest/AndroidManifest.xml` | **PASS** (`package="com.spk.shubhodaya"`, `com.google.android.play.billingclient.version="9.2.1"`) |
| Android Lint (Debug) | `:app:lintDebug` | **PASS** (0 Errors, 0 Fatal, 153 Warnings, 2 Hints) |
| `targetSdk` Compliance | `app/build.gradle.kts` | `targetSdk = 36`, `compileSdk = 36.1` |

*(Initial `check_static_hygiene.mjs` flagged a literal PEM header regex inside `supabase/functions/_shared/billing.ts`; refactored to filter lines starting with `-----` and re-verified 0 findings.)*

---

## 4. APK & Signed AAB Artifact Locations

| Artifact | Path | Size / SHA-256 | Status |
|---|---|---|---|
| Debug APK | `app/build/outputs/apk/debug/app-debug.apk` | `35,458,159` bytes / `c4141c9493d03c67d7ef93cc009c9631d2cb31f876b5d93e704cdcf53b70f5ca` | Built (offline-capable debug; official Google test AdMob IDs; Billing Library `9.2.1`) |
| Checksum File | `app/build/outputs/apk/debug/SHA256SUMS.txt` | Matches above | Updated |
| Signed Release AAB | *(not generated)* | — | **BLOCKED** — upload keystore & release secrets (`UPLOAD_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`, `SUPABASE_ANON_KEY`, production AdMob IDs) are not present in this container |

---

## 5. Supabase Migrations & Edge Functions Requiring Deployment

Target project: `https://vdumcpaxmdgjzmfxeplu.supabase.co` (`vdumcpaxmdgjzmfxeplu`). **None have been deployed from this container.**

### SQL Migrations (apply in order via Supabase Dashboard SQL Editor or `supabase db push`)
1. Prior pending check: confirm `20261218000000_proxy_cache_and_rate_limits.sql`, `20261221000000_phase3_security_hardening_and_reports.sql`, `20261222000000_phase3_1_report_idempotency_and_maintenance.sql`, `20261223000000_phase5a1_account_deletion.sql` are applied.
2. **Phase 6B migrations (apply in exact order):**
   - `supabase/migrations/20261229000000_phase6b_subscriptions_and_quotas.sql`
   - `supabase/migrations/20261229120000_phase6b_hotfix_atomic_billing.sql`
   - `supabase/migrations/20261229140000_phase6b_final_binding_and_recovery.sql`

### Edge Functions Requiring Deploy
- **New:** `billing-verify` (`--no-verify-jwt` optional only if handled internally; function strictly verifies Supabase Auth JWT in code)
- **New:** `billing-status`
- **New:** `billing-rtdn` (requires Pub/Sub OIDC verification; `--no-verify-jwt` at gateway because sender is Google Cloud Pub/Sub, NOT a Supabase user JWT)
- **Updated:** `ai-proxy`
- **Updated:** `delete-account`

---

## 6. Exact Required Secret Names (NO secret values)

### GitHub Actions / CI / Release Build Secrets
- `UPLOAD_KEYSTORE_BASE64`
- `STORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`
- `SUPABASE_URL`
- `SUPABASE_ANON_KEY`
- `ADMOB_APP_ID`
- `ADMOB_BANNER_UNIT_ID`
- `ADMOB_INTERSTITIAL_UNIT_ID`
- `ADMOB_NATIVE_UNIT_ID`
- *(Optional overrides with approved defaults: `LIVE_STATUS_URL`, `AI_PROXY_URL`, `CRICKET_PROXY_URL`, `DELETE_ACCOUNT_URL`, `BILLING_VERIFY_URL`, `BILLING_STATUS_URL`, `PRIVACY_POLICY_URL`, `TERMS_URL`, `SUPPORT_URL`, `DATA_DELETION_URL`, `SUPPORT_EMAIL`)*

### Supabase Edge Function Secrets (`vdumcpaxmdgjzmfxeplu`)
- `SUPABASE_URL` *(auto-injected)*
- `SUPABASE_SERVICE_ROLE_KEY` *(auto-injected)*
- `GEMINI_API_KEY`
- `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON` *(Google Cloud service account granted Play Console `View financial data` / `Manage orders and subscriptions`)*
- `BILLING_CHECKOUT_ENABLED` *(defaults to `false`; set to `"true"` **only** after live Play API authorization and license-tester purchases are verified)*
- `BILLING_ACCOUNT_BINDING_PEPPER` *(recommended strong secret pepper for HMAC `obfuscatedAccountId` derivation)*
- `GOOGLE_PLAY_RTDN_AUDIENCE` *(HTTPS URL of `billing-rtdn` Edge Function)*
- `GOOGLE_PLAY_RTDN_SERVICE_ACCOUNT_EMAIL` *(Pub/Sub push subscription service account email)*
- *(Existing media/cricket secrets from Phase 6A: `YOUTUBE_API_KEY`, `CRICKET_API_KEY`)*
- *(Optional configurable limits: `AI_PANDIT_FREE_DAILY_LIMIT`, `AI_PANDIT_GOLD_DAILY_LIMIT`, `AI_PANDIT_IP_DAILY_LIMIT`, `AI_DAILY_GLOBAL_LIMIT`, `GEMINI_MODEL`, `GEMINI_FALLBACK_MODEL`)*

---

## 7. Google Play Console Subscription Setup Instructions

1. In **Google Play Console → Shubhodayam (`com.spk.shubhodaya`) → Monetize → Products → Subscriptions**, create:
   - **Product ID:** `shubhodayam_gold`
   - **Name:** `Shubhodayam Gold`
   - **Base plan 1:** ID `monthly`, Auto-renewing, 1 month, proposed India price **INR 49** (review Play taxes/currency equivalents).
   - **Base plan 2:** ID `yearly`, Auto-renewing, 1 year, proposed India price **INR 299**.
   - Activate both base plans after confirming billing policies & grace period settings.
2. In **Google Cloud Console → IAM & Admin → Service Accounts**, create a service account with JSON key, enable **Google Play Android Developer API**, link it under **Play Console → Users and permissions** with `View financial data` and `Manage orders and subscriptions`, and upload the JSON content to Supabase secret `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON`.
3. Configure **Real-Time Developer Notifications (RTDN)**:
   - Create a Cloud Pub/Sub topic and push subscription pointing to `https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/billing-rtdn` with OIDC authentication enabled.
   - Grant `google-play-developer-notifications@system.gserviceaccount.com` Pub/Sub Publisher role on the topic.
   - Set topic name in **Play Console → Monetization setup**.
4. Add license tester Gmail accounts under **Play Console → Setup → License testing** before running closed-testing purchases.
5. Verify **Data Safety** form includes **Purchase history** (via Google Play Billing — collected for app functionality/fraud prevention, encrypted in transit, not sold) and confirm **Account deletion** URL (`https://shubhodayam.prodxstore.com/data-deletion`) mentions canceling recurring Play subscriptions.
6. Host `app-ads.txt` at `https://shubhodayam.prodxstore.com/app-ads.txt` matching your AdMob publisher ID.

---

## 8. Remaining Manual Owner Actions

1. Commit and push Phase 6B final billing corrections to `Spkumar14352/Shubhodayam-` and confirm GitHub Actions CI passes (not possible from this container: no `.git` repo or `gh` CLI).
2. Apply `20261229000000_phase6b_subscriptions_and_quotas.sql`, `20261229120000_phase6b_hotfix_atomic_billing.sql`, and `20261229140000_phase6b_final_binding_and_recovery.sql` in order on Supabase project `vdumcpaxmdgjzmfxeplu`.
3. Configure `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON`, `BILLING_CHECKOUT_ENABLED` (keep `false` initially), recommended `BILLING_ACCOUNT_BINDING_PEPPER`, `GOOGLE_PLAY_RTDN_AUDIENCE`, `GOOGLE_PLAY_RTDN_SERVICE_ACCOUNT_EMAIL`, and verify `GEMINI_API_KEY` in Supabase Secrets.
4. Deploy `billing-verify`, `billing-status`, `billing-rtdn`, `ai-proxy`, and `delete-account`.
5. Configure `shubhodayam_gold` (`monthly`, `yearly`) and RTDN Pub/Sub in Google Play Console.
6. Populate GitHub Actions release secrets (upload keystore + `SUPABASE_ANON_KEY` + real production AdMob IDs) and trigger the `release-candidate` workflow to generate the **signed AAB** (`versionCode >= 4` if Play Console already holds `3`).
7. Complete physical device testing checklist below on real Android hardware before promoting from Closed Testing to Production.
8. Confirm Phase 6A open non-code items (reconciled against `docs/phase6a/RELEASE_BLOCKER_REGISTER.md` and `docs/phase6a1/LIVE_TV_STABILIZATION_REPORT.md`): live `app-ads.txt`, Privacy Policy / Terms / Data Deletion pages live over HTTPS, and authoritative Lahiri ephemeris spot-check disclosure if desired.

---

## 9. Physical Device Testing Checklist

- [ ] Install connected build (`REQUIRE_CONNECTED_BACKEND=true`) on Android 12–16 physical device.
- [ ] Verify Live TV playback (Bhakthi TV, TV9 Telugu, external YouTube fallback, error codes) and city-specific Panchangam timezone display.
- [ ] Open `More → Shubhodayam Gold` and confirm real localized Google Play pricing (`monthly` & `yearly`) loads from Play Console.
- [ ] Complete license-tester **Pending** purchase → verify Gold stays locked until cleared.
- [ ] Complete license-tester **Purchase** → verify server verification completes **before** acknowledgement, Gold badge activates, D9/Bhava/Dasha/detailed Compatibility unlock, profile cap becomes `10`, AI Pandit limit becomes `30/day`, and AdMob banner/interstitial ads disappear immediately.
- [ ] Kill and reopen app → verify Gold persists securely via server-verified cache and refreshes cleanly.
- [ ] Test **Restore Purchases** after clearing app data / reinstalling.
- [ ] Attempt to redeem same subscription token on a different Supabase Auth user → verify HTTP `409` rejection.
- [ ] Cancel subscription in Play Store test flow → verify access continues until paid period ends, then downgrades cleanly without deleting existing saved birth profiles (`>1` remain readable, creating another is blocked).
- [ ] Verify Free user hits `3/day` AI Pandit limit with bilingual message, failed/offline request does **not** consume quota, and reporting content does **not** consume quota.
- [ ] Verify Telugu and English UI layouts in both Light and Dark themes.
- [ ] Verify `Delete Account & Data` displays Google Play subscription cancellation reminder and clears local entitlement cache.

---

## 10. Final Release Verdict

**`BLOCKED`**

All Phase 6B final billing corrections (Play Billing Library `9.2.1` verified in merged manifest, strict first-claim `obfuscatedExternalAccountId` binding, immutable `original_play_account_binding_hash` enabling repeated A → B → C recovery without unauthorized transfers, live `verifyPlayApiAuthorization` readiness probe, and default-disabled `BILLING_CHECKOUT_ENABLED` gate), static hygiene checks (0 findings), Node backend tests (`53/53`), Android unit/Robolectric tests (`60 suites / 383 tests, 0 failures`), debug APK assembly (`app-debug.apk`), and zero-error Android lint (`0 Errors, 0 Fatal, 153 Warnings, 2 Hints`) are verified locally. Public release and closed-testing checkout remain **blocked** strictly on the external owner actions listed in Section 8 (git commit/push/CI sync, Supabase migration/function deployments, live Google Play Console configuration & license-tester purchases, and signed release AAB).
