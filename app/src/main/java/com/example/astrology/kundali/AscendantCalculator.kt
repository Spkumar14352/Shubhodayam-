package com.example.astrology.kundali

import com.example.astrology.vedic.LahiriAyanamsaCalculator
import com.example.astrology.vedic.VedicAngleMath
import com.example.astrology.vedic.VedicClassifier
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Deterministic Ascendant (Lagna) calculator using standard spherical astronomy
 * (Meeus *Astronomical Algorithms* Ch. 13 & Ch. 22).
 *
 * Sign conventions:
 * - Geographic **latitude**: North positive (`+`), South negative (`-`).
 * - Geographic **longitude**: East positive (`+`), West negative (`-`).
 * - **GAST**: Greenwich Apparent Sidereal Time in `[0, 24)` hours (includes equation of equinoxes).
 * - **RAMC**: `normalizeDegrees(gastHours * 15.0 + longitudeDeg)`.
 * - **True Obliquity `ε`**: Meeus Ch. 22 mean polynomial + dominant nutation in obliquity terms.
 * - **Tropical Ascendant**: `atan2(cos(θ), -(sin(ε)·tan(φ) + cos(ε)·sin(θ)))` normalized to `[0, 360)`.
 *
 * Never fabricates a Lagna for polar/degenerate latitudes (`|lat| >= 89.9°`) or non-finite inputs.
 */
object AscendantCalculator {
    const val HIGH_LATITUDE_WARNING_DEG = 66.5
    const val POLAR_UNDEFINED_DEG = 89.9

    /**
     * Computes true obliquity of the ecliptic `ε` (degrees) for a given Julian Day (TT)
     * per Meeus *Astronomical Algorithms* (2nd ed.) Ch. 22.
     */
    fun trueObliquityDegrees(julianDayTt: Double): Double {
        require(julianDayTt.isFinite()) { "JD_TT must be finite: $julianDayTt" }
        val t = (julianDayTt - LahiriAyanamsaCalculator.J2000_JD_TT) /
            LahiriAyanamsaCalculator.DAYS_PER_JULIAN_CENTURY

        // Mean obliquity (arcseconds -> degrees)
        val eps0Arcsec = (23.0 * 3600.0 + 26.0 * 60.0 + 21.448) -
            46.8150 * t -
            0.00059 * t * t +
            0.001813 * t * t * t

        // Dominant nutation in obliquity Δε (Meeus Ch. 22, accurate to ~0.5″)
        val omega = Math.toRadians(125.04452 - 1934.136261 * t)
        val sunL = Math.toRadians(280.4665 + 36000.7698 * t)
        val moonL = Math.toRadians(218.3165 + 481267.8813 * t)
        val deltaEpsArcsec =
            9.20 * cos(omega) +
                0.57 * cos(2.0 * sunL) +
                0.10 * cos(2.0 * moonL) -
                0.09 * cos(2.0 * omega)

        return (eps0Arcsec + deltaEpsArcsec) / 3600.0
    }

    /** Computes dominant nutation in longitude `Δψ` (degrees), useful for Ayanamsa diagnostics. */
    fun nutationInLongitudeDegrees(julianDayTt: Double): Double {
        require(julianDayTt.isFinite()) { "JD_TT must be finite: $julianDayTt" }
        val t = (julianDayTt - LahiriAyanamsaCalculator.J2000_JD_TT) /
            LahiriAyanamsaCalculator.DAYS_PER_JULIAN_CENTURY
        val omega = Math.toRadians(125.04452 - 1934.136261 * t)
        val sunL = Math.toRadians(280.4665 + 36000.7698 * t)
        val moonL = Math.toRadians(218.3165 + 481267.8813 * t)
        val deltaPsiArcsec =
            -17.20 * sin(omega) -
                1.32 * sin(2.0 * sunL) -
                0.23 * sin(2.0 * moonL) +
                0.21 * sin(2.0 * omega)
        return deltaPsiArcsec / 3600.0
    }

    fun calculate(
        gastHours: Double,
        julianDayTt: Double,
        latitudeDeg: Double,
        longitudeDeg: Double,
        ayanamsaDeg: Double,
    ): AscendantCalculationResult {
        if (!gastHours.isFinite() || !julianDayTt.isFinite() || !ayanamsaDeg.isFinite()) {
            return AscendantCalculationResult.Undefined(
                reasonEn = "Astronomical time inputs are invalid or non-finite.",
                reasonTe = "ఖగోళ సమయ గణన విలువలు చెల్లుబాటు కావు.",
            )
        }
        if (!latitudeDeg.isFinite() || !longitudeDeg.isFinite() ||
            latitudeDeg !in -90.0..90.0 || longitudeDeg !in -180.0..180.0
        ) {
            return AscendantCalculationResult.Undefined(
                reasonEn = "Geographic coordinates are out of range.",
                reasonTe = "భౌగోళిక అక్షాంశ/రేఖాంశాలు చెల్లుబాటు కావు.",
            )
        }
        if (abs(latitudeDeg) >= POLAR_UNDEFINED_DEG) {
            return AscendantCalculationResult.Undefined(
                reasonEn = "Ascendant is geometrically undefined at exact polar latitudes (≥ 89.9°).",
                reasonTe = "ధ్రువ ప్రాంతాలలో (≥ 89.9°) లగ్నాన్ని నిర్వచించడం సాధ్యం కాదు.",
            )
        }

        val obliquityDeg = trueObliquityDegrees(julianDayTt)
        val ramcDeg = VedicAngleMath.normalizeDegrees(gastHours * 15.0 + longitudeDeg)

        val theta = Math.toRadians(ramcDeg)
        val phi = Math.toRadians(latitudeDeg)
        val eps = Math.toRadians(obliquityDeg)

        val numerator = cos(theta)
        val denominator = -(sin(eps) * tan(phi) + cos(eps) * sin(theta))
        if (!numerator.isFinite() || !denominator.isFinite() || (abs(numerator) < 1e-12 && abs(denominator) < 1e-12)) {
            return AscendantCalculationResult.Undefined(
                reasonEn = "Horizon and ecliptic intersection is degenerate for these coordinates and time.",
                reasonTe = "ఈ సమయం మరియు స్థానానికి క్షితిజ-క్రాంతివృత్త ఖండన నిర్వచించబడలేదు.",
            )
        }

        var tropicalAsc = VedicAngleMath.normalizeDegrees(Math.toDegrees(atan2(numerator, denominator)))

        // Disambiguate rising (Ascendant) vs setting (Descendant) ecliptic-horizon intersection.
        // Inside the Arctic/Antarctic circles (|φ| > 90° - ε), atan2() can select the western
        // setting branch (180° off). For a rising point, dh/dt = -cos(φ)cos(δ)sin(H) > 0, so
        // sin(RAMC - RA(λ)) must be negative. Flip by +180° if the candidate is setting.
        val ascRad = Math.toRadians(tropicalAsc)
        val raRad = atan2(sin(ascRad) * cos(eps), cos(ascRad))
        val sinHourAngle = sin(theta - raRad)
        if (!sinHourAngle.isFinite() || abs(sinHourAngle) < 1e-12) {
            return AscendantCalculationResult.Undefined(
                reasonEn = "Horizon and ecliptic are nearly tangent or coplanar at this moment and latitude.",
                reasonTe = "ఈ సమయం మరియు అక్షాంశం వద్ద క్షితిజం మరియు క్రాంతివృత్తం దాదాపు ఏకీభవించి ఉన్నాయి.",
            )
        }
        if (sinHourAngle > 0.0) {
            tropicalAsc = VedicAngleMath.normalizeDegrees(tropicalAsc + 180.0)
        }

        val siderealAsc = LahiriAyanamsaCalculator.tropicalToSidereal(tropicalAsc, ayanamsaDeg)
        val rashi = VedicClassifier.classifyRashi(siderealAsc)
        val nakshatra = VedicClassifier.classifyNakshatra(siderealAsc)

        return AscendantCalculationResult.Computed(
            tropicalAscendantDeg = tropicalAsc,
            siderealAscendantDeg = siderealAsc,
            rashi = rashi,
            nakshatra = nakshatra,
            nakshatraLord = NakshatraLords.lordForNakshatraNumber(nakshatra.number),
            ramcDeg = ramcDeg,
            obliquityDeg = obliquityDeg,
            gastHours = gastHours,
            isHighLatitude = abs(latitudeDeg) >= HIGH_LATITUDE_WARNING_DEG,
            boundaryUncertainty = VedicClassifier.detectBoundaryUncertainty(siderealAsc),
        )
    }
}
