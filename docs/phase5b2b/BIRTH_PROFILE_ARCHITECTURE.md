# Birth Profile Architecture — Phase 5B.2-B

## 1. Module Structure

```text
app/src/main/java/com/example/
├── astrology/
│   ├── birthplace/
│   │   ├── BirthplaceModels.kt      # CoordinatePrecision, BirthplaceEntry, SelectedBirthplace, validator
│   │   └── BirthplaceCatalog.kt     # 47 verified AP/TS/IN centroids + offline bilingual search
│   └── birthprofile/
│       ├── BirthProfileModels.kt    # BirthTimeAccuracy, BirthProfile, CalculationReadiness, BirthChartInput
│       ├── BirthChartReadinessValidator.kt # Timezone + date + coord + Julian Day UT readiness checks
│       └── BirthProfilesRepository.kt      # AES-256-GCM encrypted atomic storage + schema migrations
└── screens/
    └── birthprofiles/
        ├── BirthplacePickerDialog.kt   # Search + AP/TS filter chips + Manual Entry tab
        ├── BirthProfileEditorDialog.kt # Bilingual create/edit dialog + DST disambiguation + readiness preview
        └── BirthProfilesScreen.kt      # Branded list screen, empty/loading/error states, confirm dialogs
```

## 2. Data Model (`BirthProfile`, schema v1)

| Field | Type | Required | Notes |
|---|---|---|---|
| `id` | `String` (UUID) | Yes | Unique profile identifier |
| `displayName` | `String` | Yes | Trimmed user label |
| `relationship` | `String?` | No | Optional relationship preset/custom label |
| `linkedFamilyProfileId` | `String?` | No | Optional read-only reference to `FamilyProfile.id` |
| `birthDate` | `LocalDate` | Yes | Future dates & out-of-range epochs rejected |
| `birthTime` | `LocalTime?` | Conditional | Strictly `null` when `birthTimeAccuracy == UNKNOWN` |
| `birthTimeAccuracy` | `BirthTimeAccuracy` | Yes | `EXACT`, `APPROXIMATE`, or `UNKNOWN` |
| `uncertaintyMinutes` | `Int?` | Conditional | Retained when `APPROXIMATE` (clamped `1..720`, default `30`) |
| `birthplace` | `SelectedBirthplace` | Yes | Catalog ID (optional), name (EN/TE), district, state, country, WGS-84 lat/lon, IANA timezone, precision tier, source ref, `isManual` |
| `explicitUtcOffsetSeconds` | `Int?` | No | Only set when resolving ambiguous DST fall-back times |
| `resolvedUtcInstant` | `Instant?` | Derived | Populated only when timezone resolves cleanly |
| `resolvedOffsetSeconds` | `Int?` | Derived | Applied historical offset at birth instant |
| `createdAtMs` / `updatedAtMs` | `Long` | Yes | Epoch millis timestamps |
| `schemaVersion` | `Int` | Yes | Currently `1` |

Explicitly excluded: gender, phone number, email, Aadhaar/ID numbers, and current GPS coordinates.

## 3. Strict Separation of Location Contexts

| Context | Source / Storage | Affected by Birthplace Selection? |
|---|---|---|
| A. Current GPS location | Foreground-only `AndroidLocationProvider` (Temple Discovery) | **No** (zero permission requested) |
| B. Panchangam selected city | `UserPreferencesRepository.selectedCity` | **No** |
| C. Birthplace | `BirthProfilesRepository` (`shubhodaya_birth_profiles_enc`) | Yes (isolated per profile) |
| D. Temple Directory origin | `TempleLocationCoordinator` / `templeOriginCityId` | **No** |

## 4. Integration With Existing Modules

- **`MainViewModel`:** Owns `birthProfilesRepository`, exposes `birthProfilesState` in `MainUiState`, unlinks `linkedFamilyProfileId` on `deleteFamilyProfile`, and clears in-memory state when `AccountDeletionRepository.clearAllLocalData` fires.
- **`MoreScreen` / `MainActivity`:** Accessible via `MoreDestination.BIRTH_PROFILES` and marked protected against interstitial ads.
- **Phase 5B.2-A Reuse:** Directly calls `HistoricalTimeZoneConverter.resolve(...)` and `EphemerisProvider.computeSnapshot(utcInstant).julianDayUt` without duplicating astronomical logic.
