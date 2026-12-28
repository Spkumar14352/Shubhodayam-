package com.example.astrology.dasha

import com.example.astrology.birthprofile.BirthChartReadinessValidator
import com.example.astrology.birthprofile.BirthProfile
import com.example.astrology.birthprofile.BirthTimeAccuracy
import com.example.astrology.birthprofile.CalculationReadiness
import com.example.astrology.engine.AstronomyEngineProvider
import com.example.astrology.engine.EphemerisBody
import com.example.astrology.engine.EphemerisProvider
import com.example.astrology.engine.HistoricalTimeZoneConverter
import com.example.astrology.kundali.BoundaryStability
import com.example.astrology.kundali.GrahaId
import com.example.astrology.kundali.IntervalBoundaryAnalyzer
import com.example.astrology.kundali.NakshatraLords
import com.example.astrology.vedic.LahiriAyanamsaCalculator
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * High-level Dasha service integrating [BirthChartReadinessValidator],
 * [IntervalBoundaryAnalyzer], and [VimshottariDashaCalculator] with full
 * exact / approximate / unknown birth-time uncertainty guarantees.
 */
class DashaUncertaintyEvaluator(
    private val ephemerisProvider: EphemerisProvider = AstronomyEngineProvider,
    private val readinessValidator: BirthChartReadinessValidator = BirthChartReadinessValidator(ephemerisProvider),
) {
    fun evaluate(
        profile: BirthProfile,
        referenceInstantUtc: Instant = Instant.now(),
        yearConvention: DashaYearConvention = DashaYearConvention.MEAN_JULIAN_365_25,
    ): VimshottariDashaResult {
        return when (val readiness = readinessValidator.evaluate(profile)) {
            is CalculationReadiness.Ready -> {
                val input = readiness.input
                val moonDeg = moonSiderealDeg(input.utcInstant)
                val analyzer = IntervalBoundaryAnalyzer(ephemerisProvider)
                val moonReport = analyzer.analyzeMoonInterval(input.utcInstant, input.utcInstant)
                val ayMargin = DashaUncertaintyReport.AYANAMSA_UNCERTAINTY_MARGIN_DEG
                val candidateLords = expandedCandidateLords(moonDeg, moonDeg, ayMargin)
                val nearBoundary = moonReport.nakshatraStability != BoundaryStability.STABLE || candidateLords.size > 1
                val warningsEn = mutableListOf(
                    "Uses Mean Lahiri polynomial Ayanamsa (preliminary pending printed IAE table verification); ±${"%.2f".format(ayMargin)}° margin covers nutation and convention uncertainty.",
                )
                val warningsTe = mutableListOf(
                    "సగటు లాహిరి అయనాంశం ఉపయోగించబడింది (IAE పట్టిక ధృవీకరణ పెండింగ్‌లో ఉంది); దశా తేదీలలో స్వల్ప తేడా ఉండవచ్చు.",
                )
                if (nearBoundary) {
                    warningsEn.add("Birth Moon lies near a Nakshatra boundary; Ayanamsa uncertainty (±${"%.2f".format(ayMargin)}°) can shift the starting Dasha lord (${candidateLords.joinToString { it.shortEn }}).")
                    warningsTe.add("జన్మ చంద్రుడు నక్షత్ర సరిహద్దుకు సమీపంలో ఉన్నాడు; అయనాంశ తేడాలతో ప్రారంభ దశాధిపతి మారవచ్చు.")
                }

                val timeline = VimshottariDashaCalculator.buildTimeline(
                    profileId = input.profileId,
                    birthUtc = input.utcInstant,
                    moonSiderealDeg = moonDeg,
                    referenceInstantUtc = referenceInstantUtc,
                    displayTimeZoneId = input.timeZoneId,
                    yearConvention = yearConvention,
                    markFirstPeriodUncertain = nearBoundary,
                    markAllPeriodsUncertain = nearBoundary,
                )
                val (activeM, activeA, activeP) = VimshottariDashaCalculator.findActiveHierarchy(timeline, referenceInstantUtc)
                val uncertainty = DashaUncertaintyReport(
                    accuracyMode = BirthTimeAccuracy.EXACT,
                    startingLordStability = if (candidateLords.size > 1) BoundaryStability.UNCERTAIN else moonReport.nakshatraStability,
                    candidateStartingLords = candidateLords,
                    warningsEn = warningsEn,
                    warningsTe = warningsTe,
                    ayanamsaUncertaintyDeg = ayMargin,
                    areRangesProvenEnvelopes = false,
                )
                VimshottariDashaResult.Computed(
                    timeline = timeline,
                    activeMahadasha = activeM,
                    activeAntardasha = activeA,
                    activePratyantardasha = activeP,
                    uncertainty = uncertainty,
                )
            }
            is CalculationReadiness.ApproximateBirthTime -> {
                val input = readiness.input
                val halfSpan = Duration.ofMinutes((input.uncertaintyMinutes ?: 30).toLong())
                val startUtc = input.utcInstant.minus(halfSpan)
                val endUtc = input.utcInstant.plus(halfSpan)
                val ayMargin = DashaUncertaintyReport.AYANAMSA_UNCERTAINTY_MARGIN_DEG

                val analyzer = IntervalBoundaryAnalyzer(ephemerisProvider)
                val moonReport = analyzer.analyzeMoonInterval(startUtc, endUtc)

                // Sample interior points + endpoints to verify Moon sidereal monotonicity before
                // computing approximate Mahadasha bounds (never rely blindly on endpoints alone).
                val sampleCount = 8
                val sampleTimes = (0..sampleCount).map { i ->
                    startUtc.plusSeconds((Duration.between(startUtc, endUtc).seconds * i) / sampleCount)
                }
                val sampleMoons = sampleTimes.map { moonSiderealDeg(it) }
                var strictlyForwardMonotonic = true
                for (i in 1 until sampleMoons.size) {
                    val stepDelta = com.example.astrology.vedic.VedicAngleMath.signedDeltaDegrees(sampleMoons[i - 1], sampleMoons[i])
                    if (stepDelta <= 0.0 || stepDelta >= 13.0) {
                        strictlyForwardMonotonic = false
                        break
                    }
                }

                val nominalMoon = moonSiderealDeg(input.utcInstant)
                val startMoon = sampleMoons.first()
                val endMoon = sampleMoons.last()
                val intervalLords = moonReport.candidateNakshatras
                    .map { NakshatraLords.lordForNakshatraNumber(it.number) }
                val ayLords = expandedCandidateLords(startMoon, endMoon, ayMargin)
                val candidateLords = (intervalLords + ayLords).distinct()

                val nominalTimeline = VimshottariDashaCalculator.buildTimeline(
                    profileId = input.profileId,
                    birthUtc = input.utcInstant,
                    moonSiderealDeg = nominalMoon,
                    referenceInstantUtc = referenceInstantUtc,
                    displayTimeZoneId = input.timeZoneId,
                    yearConvention = yearConvention,
                    markAllPeriodsUncertain = true,
                )

                val sampledSingleLord = candidateLords.size == 1 &&
                    strictlyForwardMonotonic &&
                    moonReport.nakshatraStability == BoundaryStability.STABLE

                val ranges = if (candidateLords.size == 1) {
                    // Propagate both birth-time interval AND Ayanamsa offset (±ayMargin).
                    val minMoon = com.example.astrology.vedic.VedicAngleMath.normalizeDegrees(startMoon - ayMargin)
                    val maxMoon = com.example.astrology.vedic.VedicAngleMath.normalizeDegrees(endMoon + ayMargin)
                    val earliestTimeline = VimshottariDashaCalculator.buildTimeline(
                        profileId = input.profileId,
                        birthUtc = startUtc,
                        moonSiderealDeg = maxMoon, // higher Moon longitude => smaller balance => earlier future ends
                        referenceInstantUtc = referenceInstantUtc,
                        displayTimeZoneId = input.timeZoneId,
                        yearConvention = yearConvention,
                        markAllPeriodsUncertain = true,
                    )
                    val latestTimeline = VimshottariDashaCalculator.buildTimeline(
                        profileId = input.profileId,
                        birthUtc = endUtc,
                        moonSiderealDeg = minMoon, // lower Moon longitude => larger balance => later future ends
                        referenceInstantUtc = referenceInstantUtc,
                        displayTimeZoneId = input.timeZoneId,
                        yearConvention = yearConvention,
                        markAllPeriodsUncertain = true,
                    )
                    nominalTimeline.mahadashas.mapIndexed { idx, nominalM ->
                        val eM = earliestTimeline.mahadashas.getOrNull(idx) ?: nominalM
                        val lM = latestTimeline.mahadashas.getOrNull(idx) ?: nominalM
                        val noteEn = if (sampledSingleLord) {
                            "Sampled birth-time + ±${"%.2f".format(ayMargin)}° Ayanamsa estimate (8 interior samples; NOT a formal mathematical proof of a complete continuous envelope)."
                        } else {
                            "Approximate sampled estimate only — boundary stability or monotonicity not established across the window."
                        }
                        val noteTe = if (sampledSingleLord) {
                            "జన్మ సమయం మరియు ±${"%.2f".format(ayMargin)}° అయనాంశ నమూనా అంచనా (గణితపరమైన పూర్తి హామీ పరిధి కాదు)."
                        } else {
                            "సుమారు నమూనా అంచనా మాత్రమే — ఖచ్చితమైన తేదీ హామీ కాదు."
                        }
                        MahadashaUncertaintyRange(
                            lord = nominalM.lord,
                            orderIndex = idx,
                            earliestStartUtc = minOf(nominalM.startUtc, eM.startUtc, lM.startUtc),
                            latestStartUtc = maxOf(nominalM.startUtc, eM.startUtc, lM.startUtc),
                            earliestEndUtc = minOf(nominalM.endUtc, eM.endUtc, lM.endUtc),
                            latestEndUtc = maxOf(nominalM.endUtc, eM.endUtc, lM.endUtc),
                            // Sampled checks are numerical estimates, never a formal proof of continuous bounds.
                            isMonotonicEnvelopeProven = false,
                            ayanamsaMarginDeg = ayMargin,
                            noteEn = noteEn,
                            noteTe = noteTe,
                        )
                    }
                } else {
                    emptyList()
                }

                val warningsEn = mutableListOf(
                    "Approximate birth time (±${input.uncertaintyMinutes} min) + ±${"%.2f".format(ayMargin)}° Mean Lahiri Ayanamsa uncertainty: Dasha dates are sampled estimates, never mathematically proven bounds or exact predictions.",
                    "Uses Mean Lahiri polynomial Ayanamsa (preliminary pending printed IAE table verification).",
                )
                val warningsTe = mutableListOf(
                    "సుమారు జన్మ సమయం (±${input.uncertaintyMinutes} నిమి.) + అయనాంశ అనిశ్చితి: దశా తేదీలు నమూనా అంచనాలు మాత్రమే, గణిత హామీ లేదా ఖచ్చితమైన భవిష్యవాణి కాదు.",
                    "సగటు లాహిరి అయనాంశం ఉపయోగించబడింది (IAE పట్టిక ధృవీకరణ పెండింగ్‌లో ఉంది).",
                )
                if (candidateLords.size > 1) {
                    warningsEn.add("Starting Mahadasha lord changes inside the birth-time/Ayanamsa window (${candidateLords.joinToString { it.shortEn }}). Date ranges are withheld as unavailable.")
                    warningsTe.add("అనిశ్చితి సమయంలో ప్రారంభ మహాదశాధిపతి మారుతోంది (${candidateLords.joinToString { it.shortTe }}). తేదీ పరిధులు చూపబడవు.")
                } else if (!sampledSingleLord) {
                    warningsEn.add("Sampled date ranges are approximate because Nakshatra boundary stability or interior monotonicity was not established across all sample points.")
                    warningsTe.add("నక్షత్ర సరిహద్దు స్థిరత్వం పూర్తిగా నిర్ధారించబడనందున తేదీ పరిధులు సుమారుగానే చూపబడ్డాయి.")
                }

                val (activeM, activeA, activeP) = VimshottariDashaCalculator.findActiveHierarchy(nominalTimeline, referenceInstantUtc)
                val uncertainty = DashaUncertaintyReport(
                    accuracyMode = BirthTimeAccuracy.APPROXIMATE,
                    startingLordStability = if (candidateLords.size > 1) BoundaryStability.CHANGES else moonReport.nakshatraStability,
                    candidateStartingLords = candidateLords,
                    mahadashaRanges = ranges,
                    warningsEn = warningsEn,
                    warningsTe = warningsTe,
                    ayanamsaUncertaintyDeg = ayMargin,
                    areRangesProvenEnvelopes = false,
                )
                VimshottariDashaResult.Computed(
                    timeline = nominalTimeline,
                    activeMahadasha = activeM,
                    activeAntardasha = activeA,
                    activePratyantardasha = activeP,
                    uncertainty = uncertainty,
                )
            }
            is CalculationReadiness.BirthTimeUnknown -> {
                if (BirthChartReadinessValidator.isUnverifiedPre1906IndiaOffset(
                        profile.birthDate,
                        profile.birthplace.timeZoneId,
                        profile.birthplace.country,
                    )
                ) {
                    return VimshottariDashaResult.Blocked(readiness)
                }
                val zoneId = runCatching { ZoneId.of(profile.birthplace.timeZoneId.trim()) }.getOrNull()
                    ?: return VimshottariDashaResult.Blocked(readiness)
                val startUtc = HistoricalTimeZoneConverter.startOfDayUtc(profile.birthDate, zoneId)
                val endUtc = HistoricalTimeZoneConverter.startOfDayUtc(profile.birthDate.plusDays(1), zoneId).minusSeconds(1)
                if (!endUtc.isAfter(startUtc)) return VimshottariDashaResult.Blocked(readiness)

                val moonReport = IntervalBoundaryAnalyzer(ephemerisProvider).analyzeMoonInterval(startUtc, endUtc)
                val stableNak = if (moonReport.nakshatraStability == BoundaryStability.STABLE) {
                    moonReport.candidateNakshatras.singleOrNull()
                } else null
                val stableLord = stableNak?.let { NakshatraLords.lordForNakshatraNumber(it.number) }
                val candidateLords = moonReport.candidateNakshatras
                    .map { NakshatraLords.lordForNakshatraNumber(it.number) }
                    .distinct()

                val warningsEn = mutableListOf(
                    "Birth time is unknown. No noon or midnight time was invented, and personalized Dasha start/end dates are withheld.",
                )
                val warningsTe = mutableListOf(
                    "పుట్టిన సమయం తెలియదు. మధ్యాహ్నం లేదా అర్ధరాత్రి సమయం ఊహించలేదు; వ్యక్తిగత దశా తేదీలు చూపబడవు.",
                )
                if (stableLord != null) {
                    warningsEn.add("Birth Nakshatra (${stableNak!!.nameEn}) and starting Dasha lord (${stableLord.nameEn}) remain constant across the entire civil birth date.")
                    warningsTe.add("ఆ రోజు మొత్తం జన్మ నక్షత్రం (${stableNak.nameTe}) మరియు ప్రారంభ దశాధిపతి (${stableLord.nameTe}) స్థిరంగా ఉన్నాయి.")
                } else {
                    warningsEn.add("Birth Nakshatra changed or approached a boundary during the birth date; starting Dasha lord is unavailable.")
                    warningsTe.add("ఆ తేదీన నక్షత్రం మారింది లేదా సరిహద్దుకు సమీపంలో ఉంది; ప్రారంభ దశాధిపతి నిర్ధారించబడదు.")
                }

                VimshottariDashaResult.UnknownTimeSummary(
                    profileId = profile.id,
                    localDateLabel = profile.birthDate.toString(),
                    timeZoneId = zoneId.id,
                    stableNakshatra = stableNak,
                    stableStartingLord = stableLord,
                    uncertainty = DashaUncertaintyReport(
                        accuracyMode = BirthTimeAccuracy.UNKNOWN,
                        startingLordStability = moonReport.nakshatraStability,
                        candidateStartingLords = candidateLords,
                        warningsEn = warningsEn,
                        warningsTe = warningsTe,
                    ),
                )
            }
            is CalculationReadiness.HistoricalVerificationRequired,
            is CalculationReadiness.InvalidBirthplace,
            is CalculationReadiness.UnresolvedTimeZone,
            is CalculationReadiness.UnsupportedCalculationDate,
            -> VimshottariDashaResult.Blocked(readiness)
        }
    }

    private fun moonSiderealDeg(instant: Instant): Double {
        val snap = ephemerisProvider.computeSnapshot(instant)
        val ay = LahiriAyanamsaCalculator.calculateDegrees(snap.julianDayTt)
        return LahiriAyanamsaCalculator.tropicalToSidereal(
            snap.positions.getValue(EphemerisBody.MOON).tropicalLongitudeDeg,
            ay,
        )
    }

    /**
     * Collects all candidate starting Mahadasha lords across the sidereal Moon interval
     * `[startMoonDeg - ayMarginDeg, endMoonDeg + ayMarginDeg]`, handling zodiac wraparound
     * and sampling densely so no intermediate Nakshatra is skipped.
     */
    private fun expandedCandidateLords(
        startMoonDeg: Double,
        endMoonDeg: Double,
        ayMarginDeg: Double,
    ): List<GrahaId> {
        val forwardArc = com.example.astrology.vedic.VedicAngleMath
            .normalizeDegrees(endMoonDeg - startMoonDeg)
        val safeArc = if (forwardArc > 180.0) 0.0 else forwardArc
        val expandedStart = startMoonDeg - ayMarginDeg
        val totalSpan = safeArc + 2.0 * ayMarginDeg
        val sampleCount = kotlin.math.ceil(totalSpan / 0.5).toInt().coerceAtLeast(2)
        val lords = linkedSetOf<GrahaId>()
        for (i in 0..sampleCount) {
            val lon = com.example.astrology.vedic.VedicAngleMath
                .normalizeDegrees(expandedStart + (totalSpan * i) / sampleCount)
            val nak = com.example.astrology.vedic.VedicClassifier.classifyNakshatra(lon)
            lords.add(NakshatraLords.lordForNakshatraNumber(nak.number))
        }
        return lords.toList()
    }
}
