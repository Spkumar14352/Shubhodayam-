package com.example.astrology.dasha

import com.example.astrology.kundali.GrahaId
import com.example.astrology.kundali.NakshatraLords
import com.example.astrology.vedic.VedicAngleMath
import com.example.astrology.vedic.VedicClassifier
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.Instant

/**
 * Deterministic, offline Vimshottari Dasha calculator (Mahadasha, Antardasha, Pratyantardasha).
 *
 * Guarantees:
 * - Zero silent mixing of year conventions; every duration uses [DashaYearConvention.secondsPerYear].
 * - Exact `BigDecimal` fractional arithmetic rounded to integer seconds with rounding residual
 *   absorbed strictly on the final segment so child durations sum exactly to parent duration.
 * - Half-open `[startUtc, endUtc)` intervals with zero gaps and zero overlaps.
 * - Partial birth Mahadasha retains its unclamped `theoreticalFullStartUtc = birthUtc - elapsedSeconds`;
 *   Antardashas and Pratyantardashas partition the FULL theoretical parent period and are then
 *   trimmed at `birthUtc` (never restarted at birth!).
 * - Mahadasha timeline spans **exact 120 years from birth** (adding a 10th closing segment
 *   whenever the birth Mahadasha is partial).
 */
object VimshottariDashaCalculator {
    private val MC = MathContext(24, RoundingMode.HALF_UP)
    private val BD_120 = BigDecimal(VimshottariSequence.TOTAL_YEARS)
    private val BD_NAK_SPAN = BigDecimal(40).divide(BigDecimal(3), MC)

    /** Computes exact Mahadasha balance at birth from normalized sidereal Moon longitude `[0, 360)`. */
    fun computeBirthBalance(
        birthUtc: Instant,
        moonSiderealDeg: Double,
        yearConvention: DashaYearConvention = DashaYearConvention.MEAN_JULIAN_365_25,
    ): BirthDashaBalance {
        val normMoon = VedicAngleMath.normalizeDegrees(moonSiderealDeg)
        val nak = VedicClassifier.classifyNakshatra(normMoon)
        val lord = NakshatraLords.lordForNakshatraNumber(nak.number)
        val fullYears = VimshottariSequence.yearsFor(lord)

        // Exact angular position within the Nakshatra [0, 40/3°)
        val startDeg = BigDecimal(nak.number - 1).multiply(BD_NAK_SPAN, MC)
        val elapsedDeg = BigDecimal.valueOf(normMoon).subtract(startDeg, MC)
            .max(BigDecimal.ZERO)
            .min(BD_NAK_SPAN)
        val elapsedFraction = elapsedDeg.divide(BD_NAK_SPAN, MC)
            .max(BigDecimal.ZERO)
            .min(BigDecimal.ONE)
        val remainingFraction = BigDecimal.ONE.subtract(elapsedFraction, MC)
            .max(BigDecimal.ZERO)
            .min(BigDecimal.ONE)

        val secPerYear = BigDecimal(yearConvention.secondsPerYear)
        val fullSeconds = BigDecimal(fullYears).multiply(secPerYear, MC)
        val elapsedSeconds = fullSeconds.multiply(elapsedFraction, MC)
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()
            .coerceIn(0L, fullSeconds.toLong())
        val remainingSeconds = (fullSeconds.toLong() - elapsedSeconds).coerceAtLeast(0L)
        val remainingYears = BigDecimal(fullYears).multiply(remainingFraction, MC)

        val theoreticalFullStart = birthUtc.minusSeconds(elapsedSeconds)
        val firstEnd = birthUtc.plusSeconds(remainingSeconds)

        return BirthDashaBalance(
            birthUtc = birthUtc,
            moonSiderealDeg = normMoon,
            birthNakshatra = nak,
            birthNakshatraLord = lord,
            elapsedAngularFraction = elapsedFraction,
            remainingAngularFraction = remainingFraction,
            fullMahadashaYears = fullYears,
            remainingYears = remainingYears,
            elapsedDurationSeconds = elapsedSeconds,
            remainingDurationSeconds = remainingSeconds,
            theoreticalFullStartUtc = theoreticalFullStart,
            firstMahadashaEndUtc = firstEnd,
            yearConvention = yearConvention,
        )
    }

    /**
     * Generates the full Mahadasha timeline spanning exactly 120 years from [birthUtc]
     * under [yearConvention]. When the birth Mahadasha is partially elapsed, appends
     * a 10th closing segment for the elapsed fraction of the starting lord so total
     * coverage equals exactly `120 * secondsPerYear`.
     */
    fun buildTimeline(
        profileId: String,
        birthUtc: Instant,
        moonSiderealDeg: Double,
        referenceInstantUtc: Instant,
        displayTimeZoneId: String,
        yearConvention: DashaYearConvention = DashaYearConvention.MEAN_JULIAN_365_25,
        markFirstPeriodUncertain: Boolean = false,
        markAllPeriodsUncertain: Boolean = false,
    ): DashaTimeline {
        val balance = computeBirthBalance(birthUtc, moonSiderealDeg, yearConvention)
        val secPerYear = yearConvention.secondsPerYear
        val cycle = VimshottariSequence.cycleStartingFrom(balance.birthNakshatraLord)

        val mahadashas = mutableListOf<DashaPeriod>()
        var cursorUtc = balance.firstMahadashaEndUtc

        // 1. Birth Mahadasha (may be partial if Moon is past Nakshatra start)
        val firstFullSec = balance.fullMahadashaYears * secPerYear
        val isFirstPartial = balance.elapsedDurationSeconds > 0L
        mahadashas.add(
            buildPeriod(
                level = DashaLevel.MAHADASHA,
                lord = balance.birthNakshatraLord,
                parentLord = null,
                grandParentLord = null,
                startUtc = birthUtc,
                endUtc = balance.firstMahadashaEndUtc,
                theoreticalFullStartUtc = balance.theoreticalFullStartUtc,
                theoreticalFullEndUtc = balance.firstMahadashaEndUtc,
                nominalDurationSeconds = firstFullSec,
                isPartialBirthPeriod = isFirstPartial,
                birthUtc = birthUtc,
                referenceInstantUtc = referenceInstantUtc,
                secPerYear = secPerYear,
                isUncertain = markAllPeriodsUncertain || markFirstPeriodUncertain,
            ),
        )

        // 2. Remaining 8 full Mahadashas of the 120-year cycle
        for (i in 1 until cycle.size) {
            val spec = cycle[i]
            val durSec = spec.years * secPerYear
            val endUtc = cursorUtc.plusSeconds(durSec)
            mahadashas.add(
                buildPeriod(
                    level = DashaLevel.MAHADASHA,
                    lord = spec.lord,
                    parentLord = null,
                    grandParentLord = null,
                    startUtc = cursorUtc,
                    endUtc = endUtc,
                    theoreticalFullStartUtc = cursorUtc,
                    theoreticalFullEndUtc = endUtc,
                    nominalDurationSeconds = durSec,
                    isPartialBirthPeriod = false,
                    birthUtc = birthUtc,
                    referenceInstantUtc = referenceInstantUtc,
                    secPerYear = secPerYear,
                    isUncertain = markAllPeriodsUncertain,
                ),
            )
            cursorUtc = endUtc
        }

        // 3. Closing remainder so timeline covers exact 120 years from birth
        if (isFirstPartial) {
            val closingEnd = cursorUtc.plusSeconds(balance.elapsedDurationSeconds)
            mahadashas.add(
                buildPeriod(
                    level = DashaLevel.MAHADASHA,
                    lord = balance.birthNakshatraLord,
                    parentLord = null,
                    grandParentLord = null,
                    startUtc = cursorUtc,
                    endUtc = closingEnd,
                    theoreticalFullStartUtc = cursorUtc,
                    theoreticalFullEndUtc = cursorUtc.plusSeconds(firstFullSec),
                    nominalDurationSeconds = firstFullSec,
                    isPartialBirthPeriod = false,
                    birthUtc = birthUtc,
                    referenceInstantUtc = referenceInstantUtc,
                    secPerYear = secPerYear,
                    isUncertain = markAllPeriodsUncertain,
                ),
            )
        }

        return DashaTimeline(
            profileId = profileId,
            birthUtc = birthUtc,
            referenceInstantUtc = referenceInstantUtc,
            displayTimeZoneId = displayTimeZoneId,
            yearConvention = yearConvention,
            balance = balance,
            mahadashas = mahadashas,
        )
    }

    /**
     * Generates the 9 Antardashas belonging to [mahadasha], partitioning its **unclamped**
     * theoretical parent interval `[theoreticalFullStartUtc, theoreticalFullEndUtc)`.
     * Any Antardasha ending at or before `birthUtc` is omitted; the one straddling `birthUtc`
     * keeps its theoretical start and clamps displayed `startUtc = birthUtc`.
     */
    fun antardashasFor(
        mahadasha: DashaPeriod,
        birthUtc: Instant,
        referenceInstantUtc: Instant,
        yearConvention: DashaYearConvention = DashaYearConvention.MEAN_JULIAN_365_25,
    ): List<DashaPeriod> {
        require(mahadasha.level == DashaLevel.MAHADASHA) { "Expected MAHADASHA parent" }
        val secPerYear = yearConvention.secondsPerYear
        val parentFullSec = (mahadasha.theoreticalFullEndUtc.epochSecond - mahadasha.theoreticalFullStartUtc.epochSecond).coerceAtLeast(0L)
        val specs = VimshottariSequence.cycleStartingFrom(mahadasha.lord)
        val children = mutableListOf<DashaPeriod>()

        var cursor = mahadasha.theoreticalFullStartUtc
        var allocated = 0L
        for (i in specs.indices) {
            val spec = specs[i]
            val durSec = if (i == specs.lastIndex) {
                (parentFullSec - allocated).coerceAtLeast(0L)
            } else {
                BigDecimal(parentFullSec)
                    .multiply(BigDecimal(spec.years), MC)
                    .divide(BD_120, MC)
                    .setScale(0, RoundingMode.HALF_UP)
                    .toLong()
                    .coerceIn(0L, parentFullSec - allocated)
            }
            allocated += durSec
            val fullEnd = cursor.plusSeconds(durSec)

            // Clip against birthUtc for the post-birth display timeline while keeping exact theoretical bounds.
            if (fullEnd.isAfter(birthUtc)) {
                val isPartial = cursor.isBefore(birthUtc)
                val displayStart = if (isPartial) birthUtc else cursor
                val displayEnd = fullEnd.let { if (it.isAfter(mahadasha.endUtc)) mahadasha.endUtc else it }
                if (displayEnd.isAfter(displayStart)) {
                    children.add(
                        buildPeriod(
                            level = DashaLevel.ANTARDASHA,
                            lord = spec.lord,
                            parentLord = mahadasha.lord,
                            grandParentLord = null,
                            startUtc = displayStart,
                            endUtc = displayEnd,
                            theoreticalFullStartUtc = cursor,
                            theoreticalFullEndUtc = fullEnd,
                            nominalDurationSeconds = durSec,
                            isPartialBirthPeriod = isPartial,
                            birthUtc = birthUtc,
                            referenceInstantUtc = referenceInstantUtc,
                            secPerYear = secPerYear,
                            isUncertain = mahadasha.isUncertain,
                        ),
                    )
                }
            }
            cursor = fullEnd
        }
        return children
    }

    /**
     * Generates the 9 Pratyantardashas belonging to [antardasha], partitioning its **unclamped**
     * theoretical interval `[theoreticalFullStartUtc, theoreticalFullEndUtc)`.
     */
    fun pratyantardashasFor(
        antardasha: DashaPeriod,
        birthUtc: Instant,
        referenceInstantUtc: Instant,
        yearConvention: DashaYearConvention = DashaYearConvention.MEAN_JULIAN_365_25,
    ): List<DashaPeriod> {
        require(antardasha.level == DashaLevel.ANTARDASHA) { "Expected ANTARDASHA parent" }
        val secPerYear = yearConvention.secondsPerYear
        val parentFullSec = (antardasha.theoreticalFullEndUtc.epochSecond - antardasha.theoreticalFullStartUtc.epochSecond).coerceAtLeast(0L)
        val specs = VimshottariSequence.cycleStartingFrom(antardasha.lord)
        val children = mutableListOf<DashaPeriod>()

        var cursor = antardasha.theoreticalFullStartUtc
        var allocated = 0L
        for (i in specs.indices) {
            val spec = specs[i]
            val durSec = if (i == specs.lastIndex) {
                (parentFullSec - allocated).coerceAtLeast(0L)
            } else {
                BigDecimal(parentFullSec)
                    .multiply(BigDecimal(spec.years), MC)
                    .divide(BD_120, MC)
                    .setScale(0, RoundingMode.HALF_UP)
                    .toLong()
                    .coerceIn(0L, parentFullSec - allocated)
            }
            allocated += durSec
            val fullEnd = cursor.plusSeconds(durSec)

            if (fullEnd.isAfter(birthUtc)) {
                val isPartial = cursor.isBefore(birthUtc)
                val displayStart = if (isPartial) birthUtc else cursor
                val displayEnd = fullEnd.let { if (it.isAfter(antardasha.endUtc)) antardasha.endUtc else it }
                if (displayEnd.isAfter(displayStart)) {
                    children.add(
                        buildPeriod(
                            level = DashaLevel.PRATYANTARDASHA,
                            lord = spec.lord,
                            parentLord = antardasha.lord,
                            grandParentLord = antardasha.parentLord,
                            startUtc = displayStart,
                            endUtc = displayEnd,
                            theoreticalFullStartUtc = cursor,
                            theoreticalFullEndUtc = fullEnd,
                            nominalDurationSeconds = durSec,
                            isPartialBirthPeriod = isPartial,
                            birthUtc = birthUtc,
                            referenceInstantUtc = referenceInstantUtc,
                            secPerYear = secPerYear,
                            isUncertain = antardasha.isUncertain,
                        ),
                    )
                }
            }
            cursor = fullEnd
        }
        return children
    }

    /** Resolves active Mahadasha, Antardasha, and Pratyantardasha at [referenceInstantUtc]. */
    fun findActiveHierarchy(
        timeline: DashaTimeline,
        referenceInstantUtc: Instant = timeline.referenceInstantUtc,
    ): Triple<DashaPeriod?, DashaPeriod?, DashaPeriod?> {
        val maha = timeline.mahadashas.firstOrNull { it.contains(referenceInstantUtc) }
            ?: return Triple(null, null, null)
        val antar = antardashasFor(maha, timeline.birthUtc, referenceInstantUtc, timeline.yearConvention)
            .firstOrNull { it.contains(referenceInstantUtc) }
            ?: return Triple(maha, null, null)
        val pratyantar = pratyantardashasFor(antar, timeline.birthUtc, referenceInstantUtc, timeline.yearConvention)
            .firstOrNull { it.contains(referenceInstantUtc) }
        return Triple(maha, antar, pratyantar)
    }

    private fun buildPeriod(
        level: DashaLevel,
        lord: GrahaId,
        parentLord: GrahaId?,
        grandParentLord: GrahaId?,
        startUtc: Instant,
        endUtc: Instant,
        theoreticalFullStartUtc: Instant,
        theoreticalFullEndUtc: Instant,
        nominalDurationSeconds: Long,
        isPartialBirthPeriod: Boolean,
        birthUtc: Instant,
        referenceInstantUtc: Instant,
        secPerYear: Long,
        isUncertain: Boolean,
    ): DashaPeriod {
        val status = when {
            !referenceInstantUtc.isBefore(endUtc) -> DashaStatus.PAST
            referenceInstantUtc.isBefore(startUtc) -> DashaStatus.UPCOMING
            else -> DashaStatus.ACTIVE
        }
        val span = (endUtc.epochSecond - startUtc.epochSecond).coerceAtLeast(1L).toDouble()
        val elapsedFrac = when (status) {
            DashaStatus.PAST -> 1.0
            DashaStatus.UPCOMING -> 0.0
            DashaStatus.ACTIVE -> ((referenceInstantUtc.epochSecond - startUtc.epochSecond).toDouble() / span).coerceIn(0.0, 1.0)
        }
        val ageStart = (startUtc.epochSecond - birthUtc.epochSecond).toDouble() / secPerYear.toDouble()
        val ageEnd = (endUtc.epochSecond - birthUtc.epochSecond).toDouble() / secPerYear.toDouble()

        return DashaPeriod(
            level = level,
            lord = lord,
            parentLord = parentLord,
            grandParentLord = grandParentLord,
            startUtc = startUtc,
            endUtc = endUtc,
            theoreticalFullStartUtc = theoreticalFullStartUtc,
            theoreticalFullEndUtc = theoreticalFullEndUtc,
            nominalDurationSeconds = nominalDurationSeconds,
            isPartialBirthPeriod = isPartialBirthPeriod,
            ageStartYears = ageStart,
            ageEndYears = ageEnd,
            status = status,
            elapsedFraction = elapsedFrac,
            isUncertain = isUncertain,
        )
    }
}
