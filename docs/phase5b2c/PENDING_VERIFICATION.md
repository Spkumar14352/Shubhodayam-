# Phase 5B.2-C — Pending Verification Items

The following items could **not** be executed inside this headless cloud container and remain **PENDING** prior to declaring full production verification:

## External Astronomical Cross-Checks
1. **Printed Indian Astronomical Ephemeris (IAE) Lahiri Ayanamsa Comparison:** Compare `LahiriAyanamsaCalculator` (Mean Lahiri polynomial) against official printed IAE tables across 1950–2030, and decide whether to upgrade to True Lahiri (adding nutation in longitude `Δψ`).
2. **Independent Ascendant (Lagna) Table Comparison:** Cross-check `AscendantCalculator` output against published sidereal Lagna tables / independent reference software (e.g., Swiss Ephemeris) across AP/TS, India, southern hemisphere, and high-latitude epochs.
3. **Mean Lunar Node Cross-Check:** Cross-check Meeus Ch. 47 Mean Rahu/Ketu against printed ephemeris node columns (and document whether future phases should offer True Node option).

## Device / Emulator Runtime Checks (No ADB / Emulator in Container)
4. **Hardware Android Keystore Lifecycle:** Verify AES-256-GCM encryption/decryption, retry after temporary lock/screen-state changes, invalidated-key recovery UI, and alias removal on account deletion on physical Android devices (API 24–36).
5. **Visual Screenshots & Responsive Layout:** Capture light & dark mode screenshots in English & Telugu for `BirthProfilesScreen` (normal, locked, retry/reset dialog), `JanmaKundaliScreen` (full chart, approximate warnings, unknown-time summary, blocked state), and `SouthIndianRashiChart` (compact phone & tablet widths, 4+ planet stacking).
6. **Accessibility & TalkBack Audit:** Verify focus order, Rashi cell `contentDescription` announcements, contrast ratios, large font scaling (200%), and `48.dp` touch targets on device.

## Repository / CI Verification
7. **GitHub Sync & CI:** This container workspace is not a `.git` repository; verify commit push, diff review, and GitHub Actions CI externally.
