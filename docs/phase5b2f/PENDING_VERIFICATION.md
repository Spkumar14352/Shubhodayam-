# Phase 5B.2-F — Pending Verification & Limitations

1. **Authoritative printed IAE Lahiri tables:** Sidereal calculations continue using the preliminary Mean Lahiri polynomial with an explicit `±0.05°` margin. Comparison against official printed Indian Astronomical Ephemeris tables remains pending.
2. **Physical Android device QA & screenshots:** Container environment has no emulator/ADB; physical-device testing of Telugu typography rendering, TalkBack announcements, dark/light themes, and tablet layouts remains pending.
3. **Traditional scholar / Panchangam review:** Regional Telugu Dasa Porutham rules (`TELUGU_DASA_PORUTHAM_REF_V1`) and Kuja cancellation notes should undergo independent domain review before any public marketing claims.
4. **Git & CI:** Local workspace is not a `.git` repository and `gh` CLI is unavailable; commit/push and GitHub Actions CI run must be performed externally.
5. **Pre-1906 India offsets:** Historical local-mean-time verification remains pending and guarded.
