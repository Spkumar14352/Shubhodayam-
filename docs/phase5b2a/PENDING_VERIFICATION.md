# Pending Verification & Deferred Scope — Phase 5B.2-A

## 1. Astronomical & Traditional Calculations Pending Authoritative Verification

| Item | Current Status in Phase 5B.2-A | Reason / Required Next Verification |
|---|---|---|
| **Mean vs. True Lahiri Ayanamsa** | Mean Lahiri (`23°51′25.532″` at J2000.0 + IAU 1976 precession polynomial) implemented and checked at J2000.0 and 1956-03-21. | Cross-check directly against printed *Indian Astronomical Ephemeris* tables; nutation in longitude introduces up to `±17″` difference between mean and true ayanamsa. |
| **True (Osculating) Rahu / Ketu** | Mean lunar node (Meeus Ch. 47) with exact `180°` opposition implemented. | Osculating True Node option is not yet implemented or cross-checked; document convention clearly before exposing a toggle. |
| **Amrit Kalam & Varjyam** | Marked honestly unavailable (`"Unavailable"` / `"అందుబాటులో లేదు"`); `isAmritKalamAvailable = false`; omitted from AI Pandit context. | Classical sources diverge on Ghati offsets (e.g., *Prashnamarga* / *Madhaveeya* vs. Telugu *Siddhanta* +24 Ghati). Requires domain SME sign-off against reference Telugu Panchangams before enabling. |
| **Tuesday Night-Time Durmuhurtham Variant** | Daytime 15-part weekday table implemented (Sun: 14; Mon: 9, 12; Tue: 4; Wed: 8; Thu: 6, 12; Fri: 4, 12; Sat: 1–2 double block). | Some Telugu almanacs also list a second night-time window on Tuesday; verify regional convention with SME. |
| **Ugadi & Adhika Chaitra Edge Cases** | 60-year Ugadi-anchored Samvatsaram cycle implemented (`SAMVATSARAMS_60`). | Verify multi-decade boundary behavior specifically during *Adhika* (intercalary) Chaitra and *Kshaya* masa years against authoritative Telugu *Panchangam* records. |
| **Elevation & Atmospheric Refraction** | Topocentric rise/set assumes `0.0 m` sea-level elevation and standard Astronomy Engine refraction. | High-altitude birthplaces and extreme-latitude polar days/nights (no sunrise/sunset) should be tested if added to the product scope. |
| **Pre-1906 Indian Local Mean Time** | Delegates to `java.time.ZoneId` / `desugar_jdk_libs:2.1.5` IANA TZDB. | Verify historical birthplaces outside modern TZDB coverage if historical genealogy charts are requested. |

---

## 2. Manual On-Device Runtime Checks Pending

Because this environment does not provide interactive ADB access to a physical Android device or emulator:
- Visually inspect the updated **Panchangam** screen on device to confirm:
  - Amrit Kalam renders `"Unavailable"` / `"అందుబాటులో లేదు"` clearly.
  - Real `durmuhurtham` windows display correctly and differ from `yamagandam`.
  - Days without moonrise/moonset display `"—"` cleanly without layout clipping.
  - Yoga #24 displays `"Shukla"` / `"శుక్ల"`.
- Open **More → About → Open Source Notices** and confirm the verbatim **Astronomy Engine MIT License** notice renders cleanly and scrolls properly.

---

## 3. Deferred Features (Out of Scope for Phase 5B.2-A)

The following remain intentionally deferred to Phase 5B.2-B and later phases:
- Ascendant (**Lagna**) and **Bhava** (house) calculation engine & validation.
- **Janma Kundali** D1 (Rashi) and D9 (Navamsha) chart calculations and UI.
- **Vimshottari Dasha** and **Antardasha** timelines.
- **Ashta-Koota** marriage compatibility scoring.
- Privacy-conscious local birth profile storage and multi-profile management UI.
- Ambiguous/invalid local time disambiguation UX (`Ambiguous` / `InvalidGap` prompts).
- AI-powered Vedic interpretations & personalized PDF report generation.
- Subscription/entitlement billing and any Supabase schema changes.
