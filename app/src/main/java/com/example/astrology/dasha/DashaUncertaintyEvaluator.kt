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
                val nearBoundary = moonReport.nakshatraStability != BoundaryStability.STABLE
                val warningsEn = mutableListOf<String>(
                    "Uses Mean Lahiri polynomial Ayanamsa (preliminary pending printed IAE table verification); ±17″ nutation can shift Dasha dates slightly.",
                )
                val warningsTe = mutableListOf<String>(
                    "సగటు లాహిరి అయనాంశం ఉపయోగించబడింది (IAE పట్టిక ధృవీకరణ పెండింగ్‌లో ఉంది); దశా తేదీలలో స్వల్ప తేడా ఉండవచ్చు.",
                )
                if (nearBoundary) {
                    warningsEn.add("Birth Moon lies near a Nakshatra boundary; even minor birth-time or Ayanamsa offsets can change the starting Dasha lord.")
                    warningsTe.add("జన్మ చంద్రుడు నక్షత్ర సరిహద్దుకు సమీపంలో ఉన్నాడు; స్వల్ప సమయ/అయనాంశ తేడాలతో ప్రారంభ దశాధిపతి మారవచ్చు.")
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
                    startingLordStability = moonReport.nakshatraStability,
                    candidateStartingLords = listOf(timeline.balance.birthNakshatraLord),
                    warningsEn = warningsEn,
                    warningsTe = warningsTe,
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

                val analyzer = IntervalBoundaryAnalyzer(ephemerisProvider)
                val moonReport = analyzer.analyzeMoonInterval(startUtc, endUtc)
                val candidateLords = moonReport.candidateNakshatras
                    .map { NakshatraLords.lordForNakshatraNumber(it.number) }
                    .distinct()

                val nominalMoon = moonSiderealDeg(input.utcInstant)
                val startMoon = moonSiderealDeg(startUtc)
                val endMoon = moonSiderealDeg(endUtc)

                val nominalTimeline = VimshottariDashaCalculator.buildTimeline(
                    profileId = input.profileId,
                    birthUtc = input.utcInstant,
                    moonSiderealDeg = nominalMoon,
                    referenceInstantUtc = referenceInstantUtc,
                    displayTimeZoneId = input.timeZoneId,
                    yearConvention = yearConvention,
                    markAllPeriodsUncertain = true,
                )
                val earliestTimeline = VimshottariDashaCalculator.buildTimeline(
                    profileId = input.profileId,
                    birthUtc = startUtc,
                    moonSiderealDeg = startMoon,
                    referenceInstantUtc = referenceInstantUtc,
                    displayTimeZoneId = input.timeZoneId,
                    yearConvention = yearConvention,
                    markAllPeriodsUncertain = true,
                )
                val latestTimeline = VimshottariDashaCalculator.buildTimeline(
                    profileId = input.profileId,
                    birthUtc = endUtc,
                    moonSiderealDeg = endMoon,
                    referenceInstantUtc = referenceInstantUtc,
                    displayTimeZoneId = input.timeZoneId,
                    yearConvention = yearConvention,
                    markAllPeriodsUncertain = true,
                )

                val ranges = if (candidateLords.size == 1) {
                    nominalTimeline.mahadashas.mapIndexed { idx, nominalM ->
                        val eM = earliestTimeline.mahadashas.getOrNull(idx) ?: nominalM
                        val lM = latestTimeline.mahadashas.getOrNull(idx) ?: nominalM
                        MahadashaUncertaintyRange(
                            lord = nominalM.lord,
                            orderIndex = idx,
                            earliestStartUtc = minOf(nominalM.startUtc, eM.startUtc, lM.startUtc),
                            latestStartUtc = maxOf(nominalM.startUtc, eM.startUtc, lM.startUtc),
                            earliestEndUtc = minOf(nominalM.endUtc, eM.endUtc, lM.endUtc),
                            latestEndUtc = maxOf(nominalM.endUtc, eM.endUtc, lM.endUtc),
                        )
                    }
                } else {
                    emptyList()
                }

                val warningsEn = mutableListOf(
                    "Approximate birth time (±${input.uncertaintyMinutes} min): Dasha start/end dates and nested periods are marked uncertain.",
                    "Uses Mean Lahiri polynomial Ayanamsa (preliminary pending printed IAE table verification).",
                )
                val warningsTe = mutableListOf(
                    "సుమారు జన్మ సమయం (±${input.uncertaintyMinutes} నిమి.): దశా తేదీలు మరియు ఉప దశలు అనిశ్చితంగా గుర్తించబడ్డాయి.",
                    "సగటు లాహిరి అయనాంశం ఉపయోగించబడింది (IAE పట్టిక ధృవీకరణ పెండింగ్‌లో ఉంది).",
                )
                if (candidateLords.size > 1) {
                    warningsEn.add("Starting Mahadasha lord changes inside the birth-time window (${candidateLords.joinToString { it.shortEn }}). No definite timeline dates are guaranteed.")
                    warningsTe.add("అనిశ్చితి సమయంలో ప్రారంభ మహాదశాధిపతి మారుతోంది (${candidateLords.joinToString { it.shortTe }}).")
                }

                val (activeM, activeA, activeP) = VimshottariDashaCalculator.findActiveHierarchy(nominalTimeline, referenceInstantUtc)
                val uncertainty = DashaUncertaintyReport(
                    accuracyMode = BirthTimeAccuracy.APPROXIMATE,
                    startingLordStability = moonReport.nakshatraStability,
                    candidateStartingLords = candidateLords,
                    mahadashaRanges = ranges,
                    warningsEn = warningsEn,
                    warningsTe = warningsTe,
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
}
