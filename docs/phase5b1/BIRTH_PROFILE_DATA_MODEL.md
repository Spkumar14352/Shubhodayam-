# Birth Profile Data Model & Storage Design (Phase 5B.1)

**Status:** PROPOSED DESIGN (not yet implemented in Phase 5B.1).

## 1. Privacy Principles
1. **Data minimization:** Collect only inputs mathematically required for chart generation. **Never collect** Aadhaar, phone numbers, email, street address, contacts, photos, or gender unless strictly needed by a specific optional feature.
2. **Strict separation from live GPS:** Birthplace coordinates are user-entered historical coordinates (e.g., "Vijayawada, born 1995"). **Changing live GPS Temple Discovery location MUST NEVER alter any birth profile**, and viewing a birth chart **MUST NEVER trigger a location permission prompt**.
3. **Multiple family profiles:** Support arbitrary profiles (Self, Spouse, Child, Parent, etc.). Keep optionally linkable to existing `FamilyProfile` (`Phase4CModels.kt:21`) via `linkedFamilyProfileId` without mutating existing persisted records.
4. **Local-only default:** Store exclusively on-device in Phase 5B.2. **No cloud table, no Supabase sync, and no backup migration** without a separate explicit user requirement and privacy review.

## 2. Proposed Kotlin Data Model

```kotlin
package com.example.astrology.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

enum class BirthTimeAccuracy {
    /** Exact clock time from birth certificate/hospital record (±1–2 min). */
    EXACT,
    /** Approximate time (±15–30 min); warn user near Lagna/Navamsa cusps. */
    APPROXIMATE,
    /** Time window unknown or noon-chart default; suppress Lagna, Bhavas, and D9 claims. */
    UNKNOWN
}

enum class AyanamsaSystem {
    LAHIRI_CHITRAPAKSHA, // Proposed default (Government of India Calendar Reform Committee)
    RAMAN,               // Optional future selection
    KP                   // Optional future selection (Krishnamurti Paddhati)
}

enum class HouseSystem {
    WHOLE_SIGN,          // Proposed default (traditional Parashari Rashi-as-Bhava)
    EQUAL_FROM_ASC,      // Optional
    SRIPATHI             // Optional (Bhava Chalit, pending Phase 5B.2 verification)
}

enum class NodeMode {
    MEAN,                // Proposed default (widely used in traditional Telugu/South Indian Panchangams)
    TRUE                 // Optional (osculating node)
}

data class CalculationConvention(
    val ayanamsa: AyanamsaSystem = AyanamsaSystem.LAHIRI_CHITRAPAKSHA,
    val houseSystem: HouseSystem = HouseSystem.WHOLE_SIGN,
    val nodeMode: NodeMode = NodeMode.MEAN,
    val chartStyle: String = "SOUTH_INDIAN" // Regional default for Telugu users; option for NORTH_INDIAN
)

data class BirthProfile(
    val profileId: String = UUID.randomUUID().toString(),
    val linkedFamilyProfileId: String? = null,   // Optional FK to local Phase4C FamilyProfile.id
    val displayName: String? = null,             // Strictly optional (allow "Profile 1" / blank)
    val dateOfBirth: LocalDate,
    val localBirthTime: LocalTime? = null,       // Null when timeAccuracy == UNKNOWN
    val timeAccuracy: BirthTimeAccuracy = BirthTimeAccuracy.EXACT,
    val birthPlaceName: String,                  // Human-readable city/town/district
    val birthPlaceSource: String,                // e.g. "OFFLINE_CITY_DATA", "MANUAL_COORDINATES"
    val latitude: Double,                        // Validated [-90.0, 90.0]
    val longitude: Double,                       // Validated [-180.0, 180.0]
    val historicalZoneId: String,                // IANA ID, e.g. "Asia/Kolkata"
    val resolvedUtcOffsetSeconds: Int,           // Snapshot of historical offset at DOB/time
    val utcInstant: Instant,                     // Canonical UTC moment (null/noon sentinel if UNKNOWN)
    val convention: CalculationConvention = CalculationConvention(),
    val schemaVersion: Int = 1,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
)
```

## 3. Historical Time Zone & DST Handling Rules

- Always convert `(dateOfBirth, localBirthTime, historicalZoneId)` using `ZonedDateTime.ofLocal(ldt, ZoneId.of(zoneId), preferredOffset)` so:
  - **India War Time** (1942-09-01 to 1945-10-15, `+06:30`) and **pre-1906 offsets** resolve correctly rather than silently subtracting `5:30`.
  - **Ambiguous DST fall-back times** prompt user or record exact `resolvedUtcOffsetSeconds`.
  - **Non-existent DST spring-forward gaps** show a clear validation error instead of silently shifting.
  - **International birthplaces** (e.g., `America/New_York`, `Europe/London`) compute accurate UTC instants.
- When `timeAccuracy == BirthTimeAccuracy.UNKNOWN`:
  - Use `12:00` local time strictly for coarse Moon/Sun sign display **with a prominent disclaimer**.
  - **Suppress** Ascendant (Lagna), Bhavas, Navamsa (D9), and exact Dasha birth-balance dates where Moon shifts across a Nakshatra boundary during the birth day.

## 4. Local Storage Strategy (Phase 5B.2)
- Persist locally inside app-private storage (e.g., `EncryptedSharedPreferences`/Keystore-wrapped JSON or dedicated app-private file excluded from unencrypted Android Auto Backup if containing personal profiles).
- **Backup rule review:** Inspect `app/src/main/res/xml/backup_rules.xml` and `data_extraction_rules.xml` in Phase 5B.2 before enabling persistence so birth profiles are excluded from accidental cloud device backups unless explicitly opted in.
- **Delete Controls:** Provide one-tap single-profile delete and "Delete All Birth Profiles" right inside Astrology Settings.
- **Validation Limits:** Reject out-of-range coordinates (`abs(lat) > 90` or `abs(lon) > 180`), dates outside engine validated span (initially proposed `1900-01-01` to `2100-12-31`), and empty birthplace labels.
