# Commercial Licence & Compliance Review (Phase 5B.1)

**Disclaimer:** This document is an engineering licensing assessment, **not formal legal advice**. Before commercial launch with paid subscriptions, have legal counsel confirm final attribution and contract terms.

## 1. Licence Evaluation by Candidate

| Library / Asset | Licence | Commercial Closed-Source Compatible? | Key Obligations | Fees | Verdict |
|---|---|---|---|---|---|
| **`io.github.cosinekitty:astronomy:2.1.19`** | **MIT License** | **Yes** | Include copyright notice and MIT licence text in app open-source notices / licences screen. | **$0** (no royalties, no recurring fees) | **APPROVED (Primary Engine)** |
| **`com.android.tools:desugar_jdk_libs:2.1.5`** | GPLv2 + Classpath Exception | **Yes** (already bundled) | Standard linking under Classpath Exception. | **$0** | **APPROVED (Already bundled)** |
| **Swiss Ephemeris (Free / Open Source)** | **AGPL-3.0** | **No** (for closed-source commercial app or SaaS backend) | **Section 13 Network Interaction:** must publish complete source code of any app/server linked to or serving results from AGPL Swiss Ephemeris. | $0 | **REJECTED** |
| **Swiss Ephemeris Professional Edition** | Commercial Proprietary (Astrodienst AG) | **Yes** (with executed contract) | Direct contract with Astrodienst AG (`order@astro.com`); non-transferable single licence (up to 99 years, unlimited projects, no per-chart royalties per official terms). | **CHF 700 one-time** | **DEFERRED (Owner approval required before purchase)** |
| **Orekit** | Apache License 2.0 | Yes | Retain copyright, LICENSE, and NOTICE files; document modifications. | $0 | Not selected (heavy footprint) |
| **NASA JPL Ephemeris Kernels (`.bsp`, Horizons)** | Public Domain (US Gov / Caltech JPL policy) | Yes | Appropriate credit/attribution; note JPL does not endorse commercial apps. | $0 | **APPROVED (CI/test validation reference only)** |
| **Skyfield (Python)** | MIT License | Yes | Used **offline only** in dev/CI to generate reference validation vectors; never bundled in APK. | $0 | **APPROVED (Offline validation tool only)** |
| **TZDB (`java.time.ZoneId`)** | Public Domain (IANA Time Zone Database) | Yes | None. Included via Android / `desugar_jdk_libs`. | $0 | **APPROVED** |

## 2. Existing Third-Party Dependencies Notice Check
- `io.github.cosinekitty:astronomy:2.1.19` is already declared in `gradle/libs.versions.toml:82` and compiled into `app/build.gradle.kts:452`.
- **Action for Phase 5B.2:** Ensure the app's existing Open Source Licences / Legal Info screen explicitly lists **Astronomy Engine (Don Cross) — MIT License** along with its required copyright notice.

## 3. Licence & Purchasing Decisions Requiring Owner Approval

| Decision | Default Recommendation | Owner Action Required |
|---|---|---|
| **Use `io.github.cosinekitty:astronomy:2.1.19` (MIT)** | Adopt as primary offline engine ($0) | Confirm acceptance of MIT attribution requirement |
| **Purchase Swiss Ephemeris Pro (CHF 700)** | **Do NOT purchase now.** Revisit only if Phase 5B.2 accuracy testing reveals unacceptable boundary errors vs JPL Horizons / Indian Astronomical Ephemeris. | Explicit budget/contract approval only if ever requested |
| **Subscribe to paid Astrology API** | **Do NOT subscribe.** Avoids recurring fees and off-device birth data sharing. | Explicit approval only if product strategy changes |
| **Vedic rule definitions / interpretations** | Write original Shubhodayam Kotlin rules and original bilingual copy (no scraping/copying copyrighted astrology texts or commercial software outputs). | Content review by qualified Vedic domain SME before production launch |
| **Geographic dataset for Birthplace picker** | Reuse existing verified `CityData` register (`docs/phase5a3c/GEOGRAPHIC_DATA_SOURCE_REGISTER.md`). Any future GeoNames/OpenStreetMap expansion requires its own licence check (CC BY 4.0 / ODbL attribution). | Approve before importing external birthplace datasets |

## 4. Prohibited Actions Confirmed Not Taken in Phase 5B.1
- No licence purchased.
- No API subscription created.
- No AGPL library added to Gradle or backend.
- No copyrighted planetary tables or proprietary astrology text copied.
