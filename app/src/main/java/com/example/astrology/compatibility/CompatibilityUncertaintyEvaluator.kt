package com.example.astrology.compatibility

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
import com.example.astrology.kundali.JanmaKundaliEngine
import com.example.astrology.vedic.LahiriAyanamsaCalculator
import com.example.astrology.vedic.RashiClassification
import com.example.astrology.vedic.VedicAngleMath
import com.example.astrology.vedic.VedicClassifier
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.math.ceil

/**
 * Evaluates a single [BirthProfile] into a conservative [PersonCompatibilityInputSummary]
 * honoring exact, approximate, and unknown birth times, dual-sign 15° Vashya splits,
 * ±0.05° Mean Lahiri Ayanamsa uncertainty, pre-1906 India offsets, and IANA time zones.
 */
class CompatibilityUncertaintyEvaluator(
    private val ephemerisProvider: EphemerisProvider = AstronomyEngineProvider,
    private val readinessValidator: BirthChartReadinessValidator = BirthChartReadinessValidator(ephemerisProvider),
) {
    private val kundaliEngine = JanmaKundaliEngine(ephemerisProvider)
    private val analyzer = IntervalBoundaryAnalyzer(ephemerisProvider)

    sealed interface EvaluatedPerson {
        data class Ready(val summary: PersonCompatibilityInputSummary) : EvaluatedPerson
        data class Blocked(val readiness: CalculationReadiness) : EvaluatedPerson
    }

    fun evaluatePerson(profile: BirthProfile): EvaluatedPerson {
        return when (val readiness = readinessValidator.evaluate(profile)) {
            is CalculationReadiness.Ready -> evaluateExact(profile, readiness)
            is CalculationReadiness.ApproximateBirthTime -> evaluateApproximate(profile, readiness)
            is CalculationReadiness.BirthTimeUnknown -> evaluateUnknownTime(profile, readiness)
            is CalculationReadiness.HistoricalVerificationRequired,
            is CalculationReadiness.InvalidBirthplace,
            is CalculationReadiness.UnresolvedTimeZone,
            is CalculationReadiness.UnsupportedCalculationDate,
            -> EvaluatedPerson.Blocked(readiness)
        }
    }

    private fun evaluateExact(
        profile: BirthProfile,
        readiness: CalculationReadiness.Ready,
    ): EvaluatedPerson {
        val input = readiness.input
        val moonDeg = moonSiderealDeg(input.utcInstant)
        val moonReport = analyzer.analyzeMoonInterval(input.utcInstant, input.utcInstant)
        val lagnaReport = analyzer.analyzeLagnaInterval(
            startUtc = input.utcInstant,
            endUtc = input.utcInstant,
            latitudeDeg = input.latitudeDeg,
            longitudeDeg = input.longitudeDeg,
        )
        val grahas = kundaliEngine.computeNavagrahas(input.utcInstant)
        val byId = grahas.associateBy { it.id }

        val candidates = collectMoonCandidates(
            startUtc = input.utcInstant,
            endUtc = input.utcInstant,
            ayanamsaMarginDeg = AYANAMSA_MARGIN_DEG,
        )

        val warningsEn = mutableListOf(
            "Uses Mean Lahiri Ayanamsa (preliminary pending printed IAE table verification); ±0.05° margin applied to Moon boundaries.",
        )
        val warningsTe = mutableListOf(
            "సగటు లాహిరి అయనాంశం ఉపయోగించబడింది (IAE ధృవీకరణ పెండింగ్); చంద్ర సరిహద్దులకు ±0.05° పరిధి చేర్చబడింది.",
        )
        if (candidates.size > 1) {
            warningsEn.add("Birth Moon sits close to a Rashi, Nakshatra, or dual-sign 15° Vashya boundary; affected Kootas show ranges.")
            warningsTe.add("జన్మ చంద్రుడు రాశి, నక్షత్రం లేదా 15° వశ్య సరిహద్దు వద్ద ఉన్నందున సంబంధిత కూటాలు పరిధిగా చూపబడ్డాయి.")
        }

        val moonRashi = VedicClassifier.classifyRashi(moonDeg)
        val moonNak = VedicClassifier.classifyNakshatra(moonDeg)
        val lagnaRashi = if (lagnaReport.stability == BoundaryStability.STABLE) {
            lagnaReport.candidateRashis.singleOrNull()
        } else {
            lagnaReport.candidateRashis.firstOrNull()
        }

        return EvaluatedPerson.Ready(
            PersonCompatibilityInputSummary(
                profileId = profile.id,
                displayLabel = profile.displayName.trim(),
                birthDateIso = profile.birthDate.toString(),
                timeZoneId = input.timeZoneId,
                birthTimeAccuracy = BirthTimeAccuracy.EXACT,
                moonRashi = moonRashi,
                moonNakshatra = moonNak,
                moonStability = if (candidates.map { it.rashi.index }.distinct().size > 1) {
                    BoundaryStability.UNCERTAIN
                } else {
                    moonReport.rashiStability
                },
                nakshatraStability = if (candidates.map { it.nakshatra.number }.distinct().size > 1) {
                    BoundaryStability.UNCERTAIN
                } else {
                    moonReport.nakshatraStability
                },
                lagnaRashi = lagnaRashi,
                lagnaStability = lagnaReport.stability,
                candidates = candidates,
                moonSiderealLongitudeDeg = moonDeg,
                venusRashi = stableSingleSign(input.utcInstant, input.utcInstant, GrahaId.VENUS),
                marsRashi = stableSingleSign(input.utcInstant, input.utcInstant, GrahaId.MARS),
                jupiterRashi = byId[GrahaId.JUPITER]?.rashi,
                warningsEn = warningsEn,
                warningsTe = warningsTe,
            ),
        )
    }

    private fun evaluateApproximate(
        profile: BirthProfile,
        readiness: CalculationReadiness.ApproximateBirthTime,
    ): EvaluatedPerson {
        val input = readiness.input
        val halfSpan = Duration.ofMinutes((input.uncertaintyMinutes ?: 30).toLong())
        val startUtc = input.utcInstant.minus(halfSpan)
        val endUtc = input.utcInstant.plus(halfSpan)

        val moonReport = analyzer.analyzeMoonInterval(startUtc, endUtc)
        val lagnaReport = analyzer.analyzeLagnaInterval(
            startUtc = startUtc,
            endUtc = endUtc,
            latitudeDeg = input.latitudeDeg,
            longitudeDeg = input.longitudeDeg,
        )
        val candidates = collectMoonCandidates(startUtc, endUtc, AYANAMSA_MARGIN_DEG)
        val nominalMoon = moonSiderealDeg(input.utcInstant)
        val warningsEn = mutableListOf(
            "Approximate birth time (±${input.uncertaintyMinutes} min) plus ±0.05° Ayanamsa margin: all candidate Moon positions were evaluated.",
            "Uses Mean Lahiri Ayanamsa (preliminary pending printed IAE table verification).",
        )
        val warningsTe = mutableListOf(
            "సుమారు జన్మ సమయం (±${input.uncertaintyMinutes} నిమి.) మరియు ±0.05° అయనాంశ పరిధిలోని అన్ని చంద్ర స్థానాలను పరిశీలించాము.",
            "సగటు లాహిరి అయనాంశం ఉపయోగించబడింది (IAE ధృవీకరణ పెండింగ్).",
        )
        if (lagnaReport.stability != BoundaryStability.STABLE) {
            warningsEn.add("Lagna changes or approaches a sign boundary during the birth-time window; Lagna-based Kuja frame is marked uncertain/unavailable.")
            warningsTe.add("జన్మ సమయ పరిధిలో లగ్నం మారుతున్నందున లగ్న ఆధారిత కుజ సూచన అనిశ్చితంగా ఉంది.")
        }

        return EvaluatedPerson.Ready(
            PersonCompatibilityInputSummary(
                profileId = profile.id,
                displayLabel = profile.displayName.trim(),
                birthDateIso = profile.birthDate.toString(),
                timeZoneId = input.timeZoneId,
                birthTimeAccuracy = BirthTimeAccuracy.APPROXIMATE,
                moonRashi = VedicClassifier.classifyRashi(nominalMoon),
                moonNakshatra = VedicClassifier.classifyNakshatra(nominalMoon),
                moonStability = if (candidates.map { it.rashi.index }.distinct().size > 1) {
                    BoundaryStability.CHANGES
                } else {
                    moonReport.rashiStability
                },
                nakshatraStability = if (candidates.map { it.nakshatra.number }.distinct().size > 1) {
                    BoundaryStability.CHANGES
                } else {
                    moonReport.nakshatraStability
                },
                lagnaRashi = if (lagnaReport.stability == BoundaryStability.STABLE) {
                    lagnaReport.candidateRashis.singleOrNull()
                } else null,
                lagnaStability = lagnaReport.stability,
                candidates = candidates,
                moonSiderealLongitudeDeg = nominalMoon,
                venusRashi = stableSingleSign(startUtc, endUtc, GrahaId.VENUS),
                marsRashi = stableSingleSign(startUtc, endUtc, GrahaId.MARS),
                jupiterRashi = stableSingleSign(startUtc, endUtc, GrahaId.JUPITER),
                warningsEn = warningsEn,
                warningsTe = warningsTe,
            ),
        )
    }

    private fun evaluateUnknownTime(
        profile: BirthProfile,
        readiness: CalculationReadiness.BirthTimeUnknown,
    ): EvaluatedPerson {
        if (BirthChartReadinessValidator.isUnverifiedPre1906IndiaOffset(
                profile.birthDate,
                profile.birthplace.timeZoneId,
                profile.birthplace.country,
            )
        ) {
            return EvaluatedPerson.Blocked(
                CalculationReadiness.UnsupportedCalculationDate(
                    messageEn = "Pre-1906 Indian birth dates require historical local timezone offset verification.",
                    messageTe = "1906 ముందు భారత జన్మ తేదీలకు చారిత్రక స్థానిక సమయ ధృవీకరణ అవసరం.",
                ),
            )
        }
        val zoneId = runCatching { ZoneId.of(profile.birthplace.timeZoneId.trim()) }.getOrNull()
            ?: return EvaluatedPerson.Blocked(readiness)
        val startUtc = HistoricalTimeZoneConverter.startOfDayUtc(profile.birthDate, zoneId)
        val endUtc = HistoricalTimeZoneConverter.startOfDayUtc(profile.birthDate.plusDays(1), zoneId).minusSeconds(1)
        if (!endUtc.isAfter(startUtc)) return EvaluatedPerson.Blocked(readiness)

        val moonReport = analyzer.analyzeMoonInterval(startUtc, endUtc)
        val candidates = collectMoonCandidates(startUtc, endUtc, AYANAMSA_MARGIN_DEG)

        val stableRashi = candidates.map { it.rashi.index }.distinct().singleOrNull()?.let {
            candidates.first { c -> c.rashi.index == it }.rashi
        }
        val stableNak = candidates.map { it.nakshatra.number }.distinct().singleOrNull()?.let {
            candidates.first { c -> c.nakshatra.number == it }.nakshatra
        }
        val moonStable = stableRashi != null && moonReport.rashiStability == BoundaryStability.STABLE
        val nakStable = stableNak != null && moonReport.nakshatraStability == BoundaryStability.STABLE

        // For unknown birth time, strictly withhold Moon-dependent Kootas when Moon changes during
        // the civil day rather than guessing noon or midnight.
        val usableCandidates = if (moonStable && nakStable) candidates else emptyList()

        val warningsEn = mutableListOf(
            "Birth time is unknown. No noon or midnight time was invented; Lagna-based factors are unavailable.",
        )
        val warningsTe = mutableListOf(
            "పుట్టిన సమయం తెలియదు. మధ్యాహ్నం లేదా అర్ధరాత్రి సమయం ఊహించలేదు; లగ్న ఆధారిత అంశాలు అందుబాటులో లేవు.",
        )
        if (usableCandidates.isEmpty() && moonStable) {
            warningsEn.add("Birth Nakshatra changes (or nears a boundary) during this civil birth date, while Moon sign (${stableRashi!!.nameEn}) stays stable. Rashi-based factors are computed; Nakshatra-based factors are withheld as Unavailable.")
            warningsTe.add("ఆ రోజున నక్షత్రం మారుతోంది/సరిహద్దు వద్ద ఉంది, కానీ చంద్ర రాశి (${stableRashi.nameTe}) స్థిరంగా ఉంది. రాశి ఆధారిత అంశాలు మాత్రమే చూపబడతాయి; నక్షత్ర ఆధారిత అంశాలు అందుబాటులో లేవు.")
        } else if (usableCandidates.isEmpty()) {
            warningsEn.add("Moon sign or Nakshatra changes (or approaches a boundary) during this civil birth date. Affected Ashtakoota & Porutham factors are withheld as Unavailable (never scored 0).")
            warningsTe.add("ఆ రోజున చంద్ర రాశి లేదా నక్షత్రం మారుతోంది/సరిహద్దు వద్ద ఉంది. అష్టకూట, పొంతన అంశాలు 0గా కాకుండా 'అందుబాటులో లేదు' అని చూపబడ్డాయి.")
        } else {
            warningsEn.add("Moon sign (${stableRashi!!.nameEn}) and Nakshatra (${stableNak!!.nameEn}) remain stable across the entire civil birth date.")
            warningsTe.add("ఆ రోజు మొత్తం చంద్ర రాశి (${stableRashi.nameTe}) మరియు నక్షత్రం (${stableNak.nameTe}) స్థిరంగా ఉన్నాయి.")
            if (usableCandidates.map { it.vashyaGroup }.distinct().size > 1) {
                warningsEn.add("Moon crosses a dual-sign 15° Vashya boundary (Sagittarius/Capricorn) during the civil date; Vashya is shown as a range.")
                warningsTe.add("ఆ రోజున చంద్రుడు 15° వశ్య సరిహద్దును దాటుతున్నందున వశ్యం పరిధిగా చూపబడింది.")
            }
        }

        return EvaluatedPerson.Ready(
            PersonCompatibilityInputSummary(
                profileId = profile.id,
                displayLabel = profile.displayName.trim(),
                birthDateIso = profile.birthDate.toString(),
                timeZoneId = zoneId.id,
                birthTimeAccuracy = BirthTimeAccuracy.UNKNOWN,
                moonRashi = stableRashi,
                moonNakshatra = stableNak,
                moonStability = if (moonStable) BoundaryStability.STABLE else moonReport.rashiStability,
                nakshatraStability = if (nakStable) BoundaryStability.STABLE else moonReport.nakshatraStability,
                lagnaRashi = null,
                lagnaStability = BoundaryStability.UNAVAILABLE,
                candidates = usableCandidates,
                moonSiderealLongitudeDeg = null, // Do NOT invent a noon/midnight longitude
                venusRashi = stableSingleSign(startUtc, endUtc, GrahaId.VENUS),
                marsRashi = stableSingleSign(startUtc, endUtc, GrahaId.MARS),
                jupiterRashi = stableSingleSign(startUtc, endUtc, GrahaId.JUPITER),
                warningsEn = warningsEn,
                warningsTe = warningsTe,
            ),
        )
    }

    /**
     * Collects distinct `(Rashi, Nakshatra, VashyaGroup)` candidates across `[startUtc, endUtc]`
     * expanded by `±ayanamsaMarginDeg`, checking endpoints, interior steps (<= 1 hr for civil day),
     * and explicit `±ayanamsaMarginDeg` shifts so dual-sign `15°` Vashya crossings are never missed.
     */
    private fun collectMoonCandidates(
        startUtc: Instant,
        endUtc: Instant,
        ayanamsaMarginDeg: Double,
    ): List<CompatibilityCandidate> {
        val totalSec = Duration.between(startUtc, endUtc).seconds.coerceAtLeast(0L)
        val stepSec = when {
            totalSec == 0L -> 1L
            totalSec <= 3_600L -> 300L
            else -> 1_800L
        }
        val numSteps = if (totalSec == 0L) 0 else ceil(totalSec.toDouble() / stepSec).toInt().coerceAtLeast(1)
        val out = linkedMapOf<Triple<Int, Int, VashyaGroup>, CompatibilityCandidate>()

        for (i in 0..numSteps) {
            val t = if (i == numSteps) endUtc else startUtc.plusSeconds(minOf(totalSec, i.toLong() * stepSec))
            val baseLon = moonSiderealDeg(t)
            for (offset in doubleArrayOf(-ayanamsaMarginDeg, 0.0, ayanamsaMarginDeg)) {
                val lon = VedicAngleMath.normalizeDegrees(baseLon + offset)
                val r = VedicClassifier.classifyRashi(lon)
                val n = VedicClassifier.classifyNakshatra(lon)
                val v = CompatibilityRuleSet.vashyaGroupForLongitude(lon)
                val key = Triple(r.index, n.number, v)
                if (!out.containsKey(key)) {
                    out[key] = CompatibilityCandidate(rashi = r, nakshatra = n, vashyaGroup = v)
                }
            }
        }
        return out.values.toList()
    }

    private fun stableSingleSign(startUtc: Instant, endUtc: Instant, gid: GrahaId): RashiClassification? {
        val totalSec = Duration.between(startUtc, endUtc).seconds.coerceAtLeast(0L)
        val samples = if (totalSec == 0L) listOf(startUtc) else listOf(startUtc, startUtc.plusSeconds(totalSec / 2), endUtc)
        val signs = samples.mapNotNull { t ->
            kundaliEngine.computeNavagrahas(t).firstOrNull { it.id == gid }?.rashi
        }
        val indices = signs.map { it.index }.distinct()
        return if (indices.size == 1) signs.first() else null
    }

    private fun moonSiderealDeg(instant: Instant): Double {
        val snap = ephemerisProvider.computeSnapshot(instant)
        val ay = LahiriAyanamsaCalculator.calculateDegrees(snap.julianDayTt)
        return LahiriAyanamsaCalculator.tropicalToSidereal(
            snap.positions.getValue(EphemerisBody.MOON).tropicalLongitudeDeg,
            ay,
        )
    }

    companion object {
        const val AYANAMSA_MARGIN_DEG = 0.05
    }
}
