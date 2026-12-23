# Shubhodayam — Phase 4E Performance & APK Report

## Debug APK Artifact Metrics (Measured)

| Metric | Phase 4D Baseline | Phase 4E Measured | Delta |
|---|---:|---:|---:|
| APK Size (bytes) | `34,610,601` | **`34,639,212`** | `+28,611` (+0.08%) |
| APK Size (MiB) | `33.01 MiB` | **`33.03 MiB`** | `+0.02 MiB` |
| DEX File Count | `17` | **`17`** | `0` |
| SHA-256 | `c7f7c78dd9fa...` | **`0fec0a9097981b908259846c61dbcbc1ffae3fe2f8c1d4d2220a7e07f7d0a3df`** | Updated |

### Uncompressed Entry Breakdown (`app-debug.apk`)
- DEX (`classes*.dex`): `89,266,124` bytes (uncompressed)
- Resources (`res/`): `2,166,272` bytes (uncompressed)
- Native libs (`lib/`): `60,292` bytes (uncompressed)
- Assets (`assets/`): `47,024` bytes (uncompressed)

## Code-Level Performance Optimizations Implemented
- Eliminated boxed primitive `mutableStateOf` allocations on `PanchangScreen.kt` (`mutableIntStateOf`, `mutableFloatStateOf`), lowering `AutoboxingStateCreation` hints from **4 → 1**.
- `TempleCatalog.enrichmentById` is applied once during catalog object initialization; runtime searches, district lists, and linked devotional/pooja lookups use `remember(...)` keyed strictly on inputs in Compose screens.
- `TempleUserRepository.recentlyViewedIds` is strictly bounded to `MAX_RECENT_HISTORY = 20` to prevent unbounded `SharedPreferences` growth.
- `Phase4CReminderWorker` prunes dedup keys older than 7 days using safe ISO date extraction so scheduler preferences remain compact.

## Runtime Benchmarks Not Executed
- Cold-start time, frame drop / jank rate, heap profiling, battery drain, and release R8-shrunk APK/AAB size were **Not Executed** because no physical device, emulator, ADB, or release keystore is accessible in this container. No synthetic timings are fabricated.
