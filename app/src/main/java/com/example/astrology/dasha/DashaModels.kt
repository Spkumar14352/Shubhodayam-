package com.example.astrology.dasha

import com.example.astrology.birthprofile.BirthTimeAccuracy
import com.example.astrology.birthprofile.CalculationReadiness
import com.example.astrology.kundali.BoundaryStability
import com.example.astrology.kundali.GrahaId
import com.example.astrology.vedic.NakshatraClassification
import com.example.data.model.Language
import java.math.BigDecimal
import java.time.Instant

/**
 * Explicit Vimshottari Dasha year-length convention.
 * Callers must never silently mix 360-day, 365.2422-day, or 365.25-day years.
 */
enum class DashaYearConvention(
    val id: String,
    val labelEn: String,
    val labelTe: String,
    val secondsPerYear: Long,
    val daysPerYear: Double,
    val noteEn: String,
    val noteTe: String,
) {
    MEAN_JULIAN_365_25(
        id = "MEAN_JULIAN_365_25",
        labelEn = "Julian Year (365.25 days)",
        labelTe = "జూలియన్ సంవత్సరం (365.25 రోజులు)",
        secondsPerYear = 31_557_600L, // 365.25 * 86400 exact integer seconds
        daysPerYear = 365.25,
        noteEn = "Default deterministic astronomical year (31,557,600 s/year). Matches standard modern Jyotish software fixed-year option; exact day dates can differ by several months from 360-day Savana tables.",
        noteTe = "డిఫాల్ట్ స్థిర ఖగోళ సంవత్సరం (365.25 రోజులు / 31,557,600 సె.). 360-రోజుల సావన పట్టికలతో పోలిస్తే తేదీలలో కొంత తేడా ఉండవచ్చు.",
    ),
    SAVANA_360(
        id = "SAVANA_360",
        labelEn = "Savana Year (360 days)",
        labelTe = "సావన సంవత్సరం (360 రోజులు)",
        secondsPerYear = 31_104_000L, // 360 * 86400 exact integer seconds
        daysPerYear = 360.0,
        noteEn = "Traditional 360-day Savana year (12 × 30-day months = 31,104,000 s/year). Over 120 years this spans 43,200 days (~118.28 Gregorian years).",
        noteTe = "సంప్రదాయ 360-రోజుల సావన సంవత్సరం (12 × 30 రోజులు). 120 సావన సంవత్సరాలు ≈ 118.28 గ్రెగోరియన్ సంవత్సరాలు.",
    ),
    MEAN_TROPICAL_365_2422(
        id = "MEAN_TROPICAL_365_2422",
        labelEn = "Mean Solar Year (365.2422 days)",
        labelTe = "సగటు సౌర సంవత్సరం (365.2422 రోజులు)",
        secondsPerYear = 31_556_926L, // rounded mean tropical year in seconds
        daysPerYear = 365.2422,
        noteEn = "Mean tropical solar year (31,556,926 s/year). Closely tracks calendar dates over a century (within ~2 days of Julian 365.25 over 120 years).",
        noteTe = "సగటు సౌర సంవత్సరం (365.2422 రోజులు / 31,556,926 సె.).",
    );

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

enum class DashaLevel(val labelEn: String, val labelTe: String) {
    MAHADASHA("Mahadasha", "మహాదశ"),
    ANTARDASHA("Antardasha", "అంతర్దశ"),
    PRATYANTARDASHA("Pratyantardasha", "ప్రత్యంతర్దశ");

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

enum class DashaStatus(val labelEn: String, val labelTe: String) {
    PAST("Past", "గతం"),
    ACTIVE("Active", "ప్రస్తుతం"),
    UPCOMING("Upcoming", "రాబోయేది");

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

/**
 * Traditional Vimshottari Dasha lord order and nominal years (total = 120).
 */
object VimshottariSequence {
    const val TOTAL_YEARS = 120
    const val NAKSHATRA_SPAN_DEG_NUM = 40.0
    const val NAKSHATRA_SPAN_DEG_DEN = 3.0 // 40/3 = 13°20′ exact

    data class LordSpec(val lord: GrahaId, val years: Int)

    val CYCLE: List<LordSpec> = listOf(
        LordSpec(GrahaId.KETU, 7),
        LordSpec(GrahaId.VENUS, 20),
        LordSpec(GrahaId.SUN, 6),
        LordSpec(GrahaId.MOON, 10),
        LordSpec(GrahaId.MARS, 7),
        LordSpec(GrahaId.RAHU, 18),
        LordSpec(GrahaId.JUPITER, 16),
        LordSpec(GrahaId.SATURN, 19),
        LordSpec(GrahaId.MERCURY, 17),
    )

    private val YEARS_BY_LORD: Map<GrahaId, Int> = CYCLE.associate { it.lord to it.years }
    private val INDEX_BY_LORD: Map<GrahaId, Int> = CYCLE.mapIndexed { idx, spec -> spec.lord to idx }.toMap()

    fun yearsFor(lord: GrahaId): Int =
        YEARS_BY_LORD[lord] ?: error("Not a Vimshottari lord: $lord")

    fun indexOf(lord: GrahaId): Int =
        INDEX_BY_LORD[lord] ?: error("Not a Vimshottari lord: $lord")

    /** Returns the 9-lord sequence rotated to start at [startingLord]. */
    fun cycleStartingFrom(startingLord: GrahaId): List<LordSpec> {
        val start = indexOf(startingLord)
        return (0 until CYCLE.size).map { offset -> CYCLE[(start + offset) % CYCLE.size] }
    }
}

/**
 * Single planetary period at Mahadasha, Antardasha, or Pratyantardasha level.
 * Uses half-open UTC intervals `[startUtc, endUtc)` for gap-free, overlap-free arithmetic.
 */
data class DashaPeriod(
    val level: DashaLevel,
    val lord: GrahaId,
    val parentLord: GrahaId? = null,
    val grandParentLord: GrahaId? = null,
    /** Effective post-birth start instant (clamped to `birthUtc` when [isPartialBirthPeriod] is true). */
    val startUtc: Instant,
    val endUtc: Instant,
    /** Unclamped theoretical parent-cycle start instant (equals [startUtc] except for partial birth period). */
    val theoreticalFullStartUtc: Instant,
    /** Unclamped theoretical parent-cycle end instant. */
    val theoreticalFullEndUtc: Instant,
    val nominalDurationSeconds: Long,
    val isPartialBirthPeriod: Boolean,
    val ageStartYears: Double,
    val ageEndYears: Double,
    val status: DashaStatus,
    val elapsedFraction: Double,
    val isUncertain: Boolean = false,
) {
    val effectiveDurationSeconds: Long
        get() = (endUtc.epochSecond - startUtc.epochSecond).coerceAtLeast(0L)

    fun contains(instant: Instant): Boolean =
        !instant.isBefore(startUtc) && instant.isBefore(endUtc)
}

/**
 * Detailed Mahadasha balance at birth computed from sidereal birth Moon longitude.
 */
data class BirthDashaBalance(
    val birthUtc: Instant,
    val moonSiderealDeg: Double,
    val birthNakshatra: NakshatraClassification,
    val birthNakshatraLord: GrahaId,
    val elapsedAngularFraction: BigDecimal,
    val remainingAngularFraction: BigDecimal,
    val fullMahadashaYears: Int,
    val remainingYears: BigDecimal,
    val elapsedDurationSeconds: Long,
    val remainingDurationSeconds: Long,
    val theoreticalFullStartUtc: Instant,
    val firstMahadashaEndUtc: Instant,
    val yearConvention: DashaYearConvention,
)

/**
 * Date-range bounds for a Mahadasha when birth time or Ayanamsa is uncertain.
 * Only guaranteed as a strict mathematical envelope when [isMonotonicEnvelopeProven] is `true`.
 */
data class MahadashaUncertaintyRange(
    val lord: GrahaId,
    val orderIndex: Int,
    val earliestStartUtc: Instant,
    val latestStartUtc: Instant,
    val earliestEndUtc: Instant,
    val latestEndUtc: Instant,
    val isMonotonicEnvelopeProven: Boolean = false,
    val ayanamsaMarginDeg: Double = 0.0,
    val noteEn: String = "Approximate bound (not a guaranteed exact date prediction).",
    val noteTe: String = "సుమారు తేదీ పరిధి (ఖచ్చితమైన తేదీ హామీ కాదు).",
)

data class DashaUncertaintyReport(
    val accuracyMode: BirthTimeAccuracy,
    val startingLordStability: BoundaryStability,
    val candidateStartingLords: List<GrahaId>,
    val mahadashaRanges: List<MahadashaUncertaintyRange> = emptyList(),
    val warningsEn: List<String> = emptyList(),
    val warningsTe: List<String> = emptyList(),
    val isPreliminaryLahiri: Boolean = true,
    val ayanamsaUncertaintyDeg: Double = AYANAMSA_UNCERTAINTY_MARGIN_DEG,
    val areRangesProvenEnvelopes: Boolean = false,
) {
    val hasUncertainty: Boolean
        get() = accuracyMode != BirthTimeAccuracy.EXACT ||
            startingLordStability != BoundaryStability.STABLE ||
            candidateStartingLords.size > 1

    companion object {
        /** Conservative margin covering ±17″ nutation + Mean Lahiri anchor convention (~180″). */
        const val AYANAMSA_UNCERTAINTY_MARGIN_DEG = 0.05
    }
}

/**
 * Complete Vimshottari Mahadasha timeline spanning exactly 120 years from [birthUtc]
 * (under [yearConvention]). Child Antardashas and Pratyantardashas are derived lazily
 * or on demand from the unclamped theoretical parent period so birth-balance offsets
 * never restart nested periods at birth.
 */
data class DashaTimeline(
    val profileId: String,
    val birthUtc: Instant,
    val referenceInstantUtc: Instant,
    val displayTimeZoneId: String,
    val yearConvention: DashaYearConvention,
    val balance: BirthDashaBalance,
    val mahadashas: List<DashaPeriod>,
    val conventionVersion: String = CONVENTION_VERSION,
) {
    companion object {
        const val CONVENTION_VERSION = "5b2f-vimshottari-v1"
    }
}

sealed interface VimshottariDashaResult {
    data class Computed(
        val timeline: DashaTimeline,
        val activeMahadasha: DashaPeriod?,
        val activeAntardasha: DashaPeriod?,
        val activePratyantardasha: DashaPeriod?,
        val uncertainty: DashaUncertaintyReport,
    ) : VimshottariDashaResult

    data class UnknownTimeSummary(
        val profileId: String,
        val localDateLabel: String,
        val timeZoneId: String,
        val stableNakshatra: NakshatraClassification?,
        val stableStartingLord: GrahaId?,
        val uncertainty: DashaUncertaintyReport,
    ) : VimshottariDashaResult

    data class Blocked(
        val readiness: CalculationReadiness,
    ) : VimshottariDashaResult
}
