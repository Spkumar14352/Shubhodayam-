# Cost & Monetization Architecture Plan (Phase 5B.1)

**Status:** PLANNING DOCUMENT ONLY — **NO payment gateway (Play Billing / Razorpay), NO subscription SKUs, and NO paywall UI** implemented in Phase 5B.1.

## 1. Calculation & Infrastructure Cost Breakdown

| Cost Item | Recommended Architecture | One-Time Cost | Recurring Monthly Cost |
|---|---|---|---|
| **Ephemeris Engine** | `io.github.cosinekitty:astronomy:2.1.19` (MIT) | **$0** | **$0** |
| **Vedic Layer (Lagna, D1/D9, Dashas, Gun Milan)** | On-device pure Kotlin | **$0** | **$0** |
| **Historical Time Zones** | `java.time` + `desugar_jdk_libs` (already bundled) | **$0** | **$0** |
| **Birth Profile Storage** | Local on-device storage | **$0** | **$0** |
| **PDF Report Generation** | On-device Android `PdfDocument` | **$0** | **$0** |
| **AI Interpretations (Gemini via `ai-proxy`)** | Existing `gemini-3.5-flash-lite` server-side key | $0 | **Usage-based** (bounded by token caps & daily quotas; verify exact current Gemini pricing before launch) |
| **Optional Future Upgrade: Swiss Ephemeris Pro** | Deferred unless accuracy gap warrants it | **CHF 700** (optional, owner approval required) | $0 |

### Illustrative AI Token Budget (Per Interpretation Call)
- **Estimated input:** ~450–700 tokens (system instruction + allowlisted derived chart summary + user question).
- **Estimated output:** ~350–700 tokens (bounded via `maxOutputTokens`, matching `ai-proxy` clamp `128..1024`).
- **Key cost lever:** Because deterministic chart calculation costs **$0** on-device, only **opt-in AI narrative calls** consume cloud budget. Daily quotas/credits prevent surprise spikes even on the free tier.

## 2. Proposed Free vs Premium Feature Tiers

| Feature | Free Tier | Premium Tier (Future) |
|---|---|---|
| **Offline Birth Profiles** | Up to 2 local profiles | Unlimited family profiles |
| **Basic Janma Kundali (D1 Rashi, Lagna, Moon Sign, Nakshatra, Pada, 9 Grahas)** | Included (100% offline) | Included |
| **D9 Navamsa & Full Vimshottari Dasha/Antardasha** | Summary (current Mahadasha/Antardasha) | Full expandable timeline + Pratyantardasha |
| **Basic Compatibility (Ashta-Koota / 36-point summary)** | Basic score & breakdown | Detailed Koota analysis + Kuja Dosha nuance |
| **AI Kundali Interpretations (Gemini)** | Limited daily/monthly credits (e.g., 1–3/day) | Higher monthly credit allowance + multi-turn follow-up |
| **Personalized PDF Report Export** | Basic 1–2 page summary chart PDF (watermarked/standard) | Full styled bilingual D1/D9 + Dasha + interpretation PDF |
| **Core App (Panchangam, Temples, Live TV, Festivals, Poojas)** | **Always free & preserved** | Ad-free experience option (if policy-approved) |

## 3. Clean Future Entitlement Interface (Design Only)

```kotlin
enum class SubscriptionTier { FREE, PREMIUM }

data class AstrologyEntitlement(
    val tier: SubscriptionTier,
    val remainingAiCreditsToday: Int,
    val maxBirthProfiles: Int,
    val canExportDetailedPdf: Boolean,
    val canViewFullDashaTimeline: Boolean,
    val source: String, // e.g. "LOCAL_DEFAULT", "PLAY_BILLING_VERIFIED"
)
```

## 4. Google Play Billing & Policy Compliance Note
- When monetizing digital features/AI credits/PDF exports on Google Play, **Google Play Billing Library** must be used for in-app digital goods (verify applicable Play policy & regional rules in India before choosing any alternative billing option).
- Do **not** integrate payment SDKs or charge users until Phase 5B.4+ after legal/Play Console setup and explicit owner sign-off.
