# Timezone Validation Report — Phase 5B.2-B

## 1. Engine Reuse

Birth profile UTC resolution directly reuses Phase 5B.2-A's `HistoricalTimeZoneConverter` (`java.time.ZoneId` / `ZoneRules` via `desugar_jdk_libs:2.1.5`, API 24+). No fixed `-05:30` offset assumptions exist anywhere in the birth profile layer.

## 2. Verified Birth Profile Timezone Cases (`Phase5B2BBirthProfileTest`)

| Scenario | Zone | Local Input | Explicit Offset | Result | Status |
|---|---|---|---|---|---|
| Modern IST leap day | `Asia/Kolkata` | `2024-02-29T06:30` | None | `Ready` (`2024-02-29T01:00:00Z`) | PASS |
| India War Time (1942–1945) | `Asia/Kolkata` | `1943-08-15T12:00` | None | `Ready`, offset `+06:30` (`23,400 s`) | PASS |
| Pre-1906 India | `Asia/Kolkata` | `1900-06-15T10:00` | None | `HistoricalVerificationRequired` | PASS |
| Ambiguous DST fall-back (unresolved) | `America/New_York` | `2024-11-03T01:30` | None | `UnresolvedTimeZone(isAmbiguous = true)` | PASS |
| Ambiguous DST fall-back (explicit) | `America/New_York` | `2024-11-03T01:30` | `-05:00` | `Ready` (`2024-11-03T06:30:00Z`) | PASS |
| Invalid DST spring-forward gap | `America/New_York` | `2024-03-10T02:30` | None | `UnresolvedTimeZone(isGap = true)` | PASS |
| Invalid timezone ID | `Invalid/Zone` | Manual entry | None | Rejected by `BirthplaceInputValidator` | PASS |

## 3. Historical Limitation Disclosure

- For Indian birth dates prior to `1906-01-01` (IST standardization), `BirthChartReadinessValidator` explicitly returns `CalculationReadiness.HistoricalVerificationRequired` rather than claiming exact historical local mean time accuracy (e.g., Madras, Bombay, Calcutta regional mean times).
- Ambiguous DST fall-back times never resolve silently: the editor displays explicit UTC offset selector chips (`earlierOffset` vs. `laterOffset`) and stores `explicitUtcOffsetSeconds`.
- Spring-forward non-existent times remain blocked with an explanatory bilingual message.
