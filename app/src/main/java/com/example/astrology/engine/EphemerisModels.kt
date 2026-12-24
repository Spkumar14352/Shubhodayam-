package com.example.astrology.engine

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Classical seven celestial bodies supported by the Phase 5B.2-A offline ephemeris foundation.
 * Lunar nodes (Rahu / Ketu) are computed separately in the Vedic layer.
 */
enum class EphemerisBody(val supportsRetrograde: Boolean) {
    SUN(supportsRetrograde = false),
    MOON(supportsRetrograde = false),
    MERCURY(supportsRetrograde = true),
    VENUS(supportsRetrograde = true),
    MARS(supportsRetrograde = true),
    JUPITER(supportsRetrograde = true),
    SATURN(supportsRetrograde = true),
}

/**
 * Apparent geocentric ecliptic position referred to the true equinox and ecliptic of date.
 * All angular values are normalized or bounded in degrees.
 */
data class BodyEphemerisPosition(
    val body: EphemerisBody,
    val tropicalLongitudeDeg: Double,
    val eclipticLatitudeDeg: Double,
    val distanceAu: Double,
    val speedDegPerDay: Double,
    val isRetrograde: Boolean,
)

/**
 * Deterministic astronomical snapshot for a single UTC instant.
 */
data class EphemerisSnapshot(
    val utcInstant: Instant,
    val julianDayUt: Double,
    val deltaTSeconds: Double,
    val julianDayTt: Double,
    val gastHours: Double,
    val positions: Map<EphemerisBody, BodyEphemerisPosition>,
    val engineId: String,
    val engineVersion: String,
)

/**
 * Actual astronomical rise/set events within a single local calendar day window
 * `[00:00 local, next-day 00:00 local)`. A `null` field genuinely means the event
 * does not occur on that calendar date at the specified coordinates (for example,
 * the ~1 day each lunar month with no moonrise or no moonset, or polar latitudes).
 */
data class LocalRiseSetResult(
    val localDate: LocalDate,
    val zoneId: ZoneId,
    val latitudeDeg: Double,
    val longitudeDeg: Double,
    val sunriseUtc: Instant?,
    val sunsetUtc: Instant?,
    val moonriseUtc: Instant?,
    val moonsetUtc: Instant?,
    val engineId: String,
    val engineVersion: String,
)

/**
 * Testable, swappable ephemeris provider abstraction.
 * Default offline implementation: [AstronomyEngineProvider] (`io.github.cosinekitty:astronomy:2.1.19`).
 */
interface EphemerisProvider {
    val engineId: String
    val engineVersion: String

    fun computeSnapshot(utcInstant: Instant): EphemerisSnapshot

    fun computeRiseSet(
        localDate: LocalDate,
        latitudeDeg: Double,
        longitudeDeg: Double,
        zoneId: ZoneId,
    ): LocalRiseSetResult
}
