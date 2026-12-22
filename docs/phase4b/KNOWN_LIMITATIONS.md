# Known Limitations — Phase 4B

1. **Pending Festival Rules (`isRuleBacked = false`):**
   - `guru_purnima`, `navaratri`, and `ratha_saptami` do not yet have standalone rule definitions in `data/festivalRules.ts`. `FestivalCompanionCatalog` transparently flags them with `isRuleBacked = false` and instructs users to confirm exact dates in the Panchangam/Festival calendar.
2. **No Licensed Devotional Audio Streams Bundled:**
   - The Media3 audio player, queue builder, replay, sleep timer, and HTTPS/authorization enforcement are implemented and unit-tested, but zero third-party audio stream URLs are shipped in the offline catalog until explicit licensing is obtained.
3. **No Emulator / Device / TalkBack Execution in Container:**
   - Automated JVM + Robolectric tests, Debug APK assembly, Android Lint, and Supabase contract tests all ran and passed. Manual visual inspection, TalkBack focus-order checks, dark/light contrast inspection, font-scale `2.0x` checks, WorkManager background delivery across Doze/reboot, and `FLAG_KEEP_SCREEN_ON` behavior require verification on a physical Android device or streaming emulator.
4. **Local-Only Persistence for Phase 4A/4B:**
   - Favorites, reading history, Samagri checklists, custom items, guided pooja sessions, and opt-in reminder settings are stored strictly in versioned `SharedPreferences` on-device (zero new Supabase tables or cloud sync in Phase 4B).
5. **Minor Non-Blocking Lint Style Warnings:**
   - Phase 4B introduces 16 non-blocking lint warnings (`15 UseKtx` `SharedPreferences.edit {}` suggestions and `1 ModifierParameter` suggestion). Zero lint errors exist.
6. **Git Sync Required From Workspace UI:**
   - The build container has no `.git` directory; commits and pushes to `Spkumar14352/Shubhodayam-` must be triggered via the AI Studio GitHub action panel.
