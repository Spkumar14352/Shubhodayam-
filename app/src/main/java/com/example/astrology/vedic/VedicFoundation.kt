package com.example.astrology.vedic

import com.example.data.LunarCalendar
import com.example.data.PanchangNames
import kotlin.math.abs
import kotlin.math.floor

/**
 * Pure angular normalization utilities shared across ephemeris and Vedic calculations.
 */
object VedicAngleMath {
    const val FULL_CIRCLE_DEG = 360.0
    const val RASHI_SPAN_DEG = 30.0
    const val NAKSHATRA_SPAN_DEG = 360.0 / 27.0 // 13°20′ = 13.333333...°
    const val PADA_SPAN_DEG = 360.0 / 108.0    // 3°20′  = 3.333333...°

    /** Normalizes any finite angle to `[0.0, 360.0)`. */
    fun normalizeDegrees(deg: Double): Double {
        require(deg.isFinite()) { "Angle must be finite: $deg" }
        val rem = deg % FULL_CIRCLE_DEG
        val normalized = if (rem < 0.0) rem + FULL_CIRCLE_DEG else rem
        return if (normalized >= FULL_CIRCLE_DEG) 0.0 else normalized
    }

    /** Signed shortest angular difference `toDeg - fromDeg` in `(-180.0, 180.0]`. */
    fun signedDeltaDegrees(fromDeg: Double, toDeg: Double): Double {
        var delta = normalizeDegrees(toDeg) - normalizeDegrees(fromDeg)
        if (delta > 180.0) delta -= FULL_CIRCLE_DEG
        if (delta <= -180.0) delta += FULL_CIRCLE_DEG
        return delta
    }

    /** Unsigned shortest angular separation in `[0.0, 180.0]`. */
    fun absoluteSeparationDegrees(aDeg: Double, bDeg: Double): Double =
        abs(signedDeltaDegrees(aDeg, bDeg))
}

enum class AyanamsaSystem {
    /**
     * Mean Lahiri (Chitrapaksha) Ayanamsa aligned with the J2000.0 reference value
     * `23° 51′ 25.532″` (Swiss Ephemeris `SE_SIDM_LAHIRI` / Indian Astronomical Ephemeris
     * Calendar Reform Committee baseline; omits short-period nutation terms).
     *
     * Status: IAU 1976 precession polynomial implemented; direct printed IAE table
     * cross-check remains listed in `docs/phase5b2a/PENDING_VERIFICATION.md`.
     */
    LAHIRI_CHITRAPAKSHA,
}

/**
 * Lahiri (Chitrapaksha) Ayanamsa and tropical-to-sidereal conversion.
 *
 * Uses J2000.0 TT (`JD 2451545.0`) epoch anchor `23.8570922°` (`23°51′25.532″`) plus
 * the IAU 1976 general precession in longitude polynomial:
 * `p(T) = (5029.0966*T + 1.11113*T^2 - 0.000006*T^3) / 3600.0` degrees,
 * where `T = (JD_TT - 2451545.0) / 36525.0`.
 */
object LahiriAyanamsaCalculator {
    const val J2000_JD_TT = 2451545.0
    const val DAYS_PER_JULIAN_CENTURY = 36525.0
    const val LAHIRI_J2000_DEG = 23.0 + 51.0 / 60.0 + 25.532 / 3600.0 // 23.85709222...°

    fun calculateDegrees(
        julianDayTt: Double,
        system: AyanamsaSystem = AyanamsaSystem.LAHIRI_CHITRAPAKSHA,
    ): Double {
        require(julianDayTt.isFinite()) { "Julian Day TT must be finite: $julianDayTt" }
        val t = (julianDayTt - J2000_JD_TT) / DAYS_PER_JULIAN_CENTURY
        return when (system) {
            AyanamsaSystem.LAHIRI_CHITRAPAKSHA -> {
                val precessionDeg =
                    (5029.0966 * t + 1.11113 * t * t - 0.000006 * t * t * t) / 3600.0
                LAHIRI_J2000_DEG + precessionDeg
            }
        }
    }

    fun tropicalToSidereal(tropicalDeg: Double, ayanamsaDeg: Double): Double =
        VedicAngleMath.normalizeDegrees(tropicalDeg - ayanamsaDeg)
}

/**
 * Mean lunar ascending/descending nodes (Rahu / Ketu).
 *
 * Uses Jean Meeus *Astronomical Algorithms* Ch. 47 (2nd ed.) mean ascending node polynomial:
 * `Omega = 125.04452 - 1934.136261*T + 0.0020708*T^2 + T^3/450000` degrees
 * where `T = (JD_TT - 2451545.0) / 36525.0`.
 *
 * Convention: Mean Rahu/Ketu is the proposed traditional default for Telugu/South Indian
 * Panchangams. Always retrograde. Ketu is exactly `180°` opposite Rahu.
 */
data class LunarNodePositions(
    val rahuTropicalDeg: Double,
    val ketuTropicalDeg: Double,
    val rahuSiderealDeg: Double,
    val ketuSiderealDeg: Double,
    val mode: String = "MEAN",
)

object MeanLunarNodeCalculator {
    fun calculate(julianDayTt: Double, ayanamsaDeg: Double): LunarNodePositions {
        require(julianDayTt.isFinite()) { "Julian Day TT must be finite: $julianDayTt" }
        val t = (julianDayTt - LahiriAyanamsaCalculator.J2000_JD_TT) /
            LahiriAyanamsaCalculator.DAYS_PER_JULIAN_CENTURY
        val rahuTropical = VedicAngleMath.normalizeDegrees(
            125.04452 -
                1934.136261 * t +
                0.0020708 * t * t +
                (t * t * t) / 450_000.0,
        )
        val ketuTropical = VedicAngleMath.normalizeDegrees(rahuTropical + 180.0)
        val rahuSidereal = LahiriAyanamsaCalculator.tropicalToSidereal(rahuTropical, ayanamsaDeg)
        val ketuSidereal = VedicAngleMath.normalizeDegrees(rahuSidereal + 180.0)
        return LunarNodePositions(
            rahuTropicalDeg = rahuTropical,
            ketuTropicalDeg = ketuTropical,
            rahuSiderealDeg = rahuSidereal,
            ketuSiderealDeg = ketuSidereal,
        )
    }
}

data class RashiClassification(
    val index: Int,          // 0 = Mesha .. 11 = Meena
    val nameEn: String,
    val nameTe: String,
    val degreeInRashi: Double,
)

data class NakshatraClassification(
    val number: Int,         // 1 = Ashwini .. 27 = Revati
    val nameEn: String,
    val nameTe: String,
    val pada: Int,           // 1..4
    val degreeInNakshatra: Double,
    val fractionElapsed: Double,
)

data class BoundaryUncertainty(
    val nearRashiBoundary: Boolean,
    val distanceToRashiBoundaryDeg: Double,
    val nearNakshatraBoundary: Boolean,
    val distanceToNakshatraBoundaryDeg: Double,
    val nearPadaBoundary: Boolean,
    val distanceToPadaBoundaryDeg: Double,
    val thresholdDeg: Double,
) {
    val isAnyBoundaryUncertain: Boolean
        get() = nearRashiBoundary || nearNakshatraBoundary || nearPadaBoundary
}

object VedicClassifier {

    const val DEFAULT_BOUNDARY_THRESHOLD_DEG = 0.1 // 6 arcminutes

    fun classifyRashi(siderealDeg: Double): RashiClassification {
        val norm = VedicAngleMath.normalizeDegrees(siderealDeg)
        val idx = floor(norm / VedicAngleMath.RASHI_SPAN_DEG).toInt().coerceIn(0, 11)
        val degInRashi = norm - idx * VedicAngleMath.RASHI_SPAN_DEG
        return RashiClassification(
            index = idx,
            nameEn = LunarCalendar.SIGN_NAMES_EN[idx],
            nameTe = LunarCalendar.SIGN_NAMES_TE[idx],
            degreeInRashi = degInRashi,
        )
    }

    fun classifyNakshatra(siderealDeg: Double): NakshatraClassification {
        val norm = VedicAngleMath.normalizeDegrees(siderealDeg)
        val idx = floor(norm / VedicAngleMath.NAKSHATRA_SPAN_DEG).toInt().coerceIn(0, 26)
        val degInNakshatra = norm - idx * VedicAngleMath.NAKSHATRA_SPAN_DEG
        val fraction = (degInNakshatra / VedicAngleMath.NAKSHATRA_SPAN_DEG).coerceIn(0.0, 1.0)
        val padaIndex = floor(norm / VedicAngleMath.PADA_SPAN_DEG).toInt()
        val pada = (padaIndex % 4) + 1
        val entry = PanchangNames.getNakshatra(idx + 1)
        return NakshatraClassification(
            number = idx + 1,
            nameEn = entry.nameEn,
            nameTe = entry.nameTe,
            pada = pada,
            degreeInNakshatra = degInNakshatra,
            fractionElapsed = fraction,
        )
    }

    fun detectBoundaryUncertainty(
        siderealDeg: Double,
        thresholdDeg: Double = DEFAULT_BOUNDARY_THRESHOLD_DEG,
    ): BoundaryUncertainty {
        val norm = VedicAngleMath.normalizeDegrees(siderealDeg)
        val rashiDist = distanceToSpanBoundary(norm, VedicAngleMath.RASHI_SPAN_DEG)
        val nakDist = distanceToSpanBoundary(norm, VedicAngleMath.NAKSHATRA_SPAN_DEG)
        val padaDist = distanceToSpanBoundary(norm, VedicAngleMath.PADA_SPAN_DEG)
        return BoundaryUncertainty(
            nearRashiBoundary = rashiDist <= thresholdDeg,
            distanceToRashiBoundaryDeg = rashiDist,
            nearNakshatraBoundary = nakDist <= thresholdDeg,
            distanceToNakshatraBoundaryDeg = nakDist,
            nearPadaBoundary = padaDist <= thresholdDeg,
            distanceToPadaBoundaryDeg = padaDist,
            thresholdDeg = thresholdDeg,
        )
    }

    private fun distanceToSpanBoundary(normalizedDeg: Double, spanDeg: Double): Double {
        val offset = normalizedDeg % spanDeg
        return minOf(offset, spanDeg - offset)
    }
}
