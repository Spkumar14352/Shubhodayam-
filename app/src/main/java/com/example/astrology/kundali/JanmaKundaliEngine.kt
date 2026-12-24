package com.example.astrology.kundali

import com.example.astrology.birthprofile.BirthChartInput
import com.example.astrology.birthprofile.BirthChartReadinessValidator
import com.example.astrology.birthprofile.BirthProfile
import com.example.astrology.birthprofile.BirthTimeAccuracy
import com.example.astrology.birthprofile.CalculationReadiness
import com.example.astrology.engine.AstronomyEngineProvider
import com.example.astrology.engine.EphemerisBody
import com.example.astrology.engine.EphemerisProvider
import com.example.astrology.engine.HistoricalTimeZoneConverter
import com.example.astrology.engine.LocalTimeResolution
import com.example.astrology.vedic.AyanamsaSystem
import com.example.astrology.vedic.LahiriAyanamsaCalculator
import com.example.astrology.vedic.MeanLunarNodeCalculator
import com.example.astrology.vedic.VedicClassifier
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs

/**
 * Modular, deterministic, offline-first Janma Kundali (D1 Rashi + Whole-Sign Houses) engine.
 *
 * Strictly reuses Phase 5B.2-A & 5B.2-B components:
 * - [EphemerisProvider] (`AstronomyEngineProvider`, MIT License)
 * - [LahiriAyanamsaCalculator] (explicitly labeled Mean Lahiri IAU 1976 polynomial)
 * - [MeanLunarNodeCalculator] (Meeus Ch. 47 Mean Rahu/Ketu, exact 180° opposition)
 * - [VedicClassifier] (12 Rashis, 27 Nakshatras, 108 Padas)
 * - [BirthChartReadinessValidator] & [HistoricalTimeZoneConverter]
 *
 * Deliberately excludes D9 Navamsa, Bhava Chalit, Vimshottari Dasha, marriage matching,
 * predictions, and network/AI calls.
 */
class JanmaKundaliEngine(
    private val ephemerisProvider: EphemerisProvider = AstronomyEngineProvider,
    private val readinessValidator: BirthChartReadinessValidator = BirthChartReadinessValidator(ephemerisProvider),
) {
    fun generate(profile: BirthProfile): JanmaKundaliResult {
        val readiness = readinessValidator.evaluate(profile)
        return when (readiness) {
            is CalculationReadiness.Ready -> {
                JanmaKundaliResult.FullChart(buildChart(readiness.input))
            }
            is CalculationReadiness.ApproximateBirthTime -> {
                JanmaKundaliResult.FullChart(buildChart(readiness.input))
            }
            is CalculationReadiness.BirthTimeUnknown -> {
                val summary = buildUnknownTimeSummary(profile)
                if (summary != null) {
                    JanmaKundaliResult.UnknownTimeSummary(summary)
                } else {
                    JanmaKundaliResult.Blocked(readiness)
                }
            }
            is CalculationReadiness.HistoricalVerificationRequired,
            is CalculationReadiness.InvalidBirthplace,
            is CalculationReadiness.UnresolvedTimeZone,
            is CalculationReadiness.UnsupportedCalculationDate,
            -> JanmaKundaliResult.Blocked(readiness)
        }
    }

    /** Computes a chart directly from an already-validated [BirthChartInput]. */
    fun buildChart(input: BirthChartInput): JanmaKundaliChart {
        val snap = ephemerisProvider.computeSnapshot(input.utcInstant)
        val ayanamsaDeg = LahiriAyanamsaCalculator.calculateDegrees(
            julianDayTt = snap.julianDayTt,
            system = AyanamsaSystem.LAHIRI_CHITRAPAKSHA,
        )

        val grahas = computeNavagrahas(input.utcInstant, ayanamsaDeg)
        val ascendant = AscendantCalculator.calculate(
            gastHours = snap.gastHours,
            julianDayTt = snap.julianDayTt,
            latitudeDeg = input.latitudeDeg,
            longitudeDeg = input.longitudeDeg,
            ayanamsaDeg = ayanamsaDeg,
        )

        val wholeSignHouses = when (ascendant) {
            is AscendantCalculationResult.Computed -> buildWholeSignHouses(ascendant.rashi.index, grahas)
            is AscendantCalculationResult.Undefined -> emptyList()
        }

        val moon = grahas.first { it.id == GrahaId.MOON }
        val uncertainty = evaluateUncertainty(input, ascendant, moon)

        val methodInfo = KundaliMethodInfo(
            ephemerisEngine = "${ephemerisProvider.engineId} ${ephemerisProvider.engineVersion} (MIT)",
            ayanamsaName = "Mean Lahiri (Chitrapaksha) — IAU 1976 polynomial",
            ayanamsaDeg = ayanamsaDeg,
            ayanamsaPrecisionNoteEn =
                "Mean Lahiri polynomial anchored at J2000.0 (23°51′25.532″); omits short-period nutation (up to ±17″). " +
                    "Independent printed Indian Astronomical Ephemeris table comparison remains pending.",
            ayanamsaPrecisionNoteTe =
                "సగటు లాహిరి (చిత్రపక్ష) అయనాంశం (J2000.0: 23°51′25.532″). సూక్ష్మ న్యూటేషన్ (±17″) మినహాయించబడింది; " +
                    "భారతీయ ఖగోళ పంచాంగ పట్టికతో నేరుగా పోలిక పెండింగ్‌లో ఉంది.",
        )

        return JanmaKundaliChart(
            profileId = input.profileId,
            input = input,
            ascendant = ascendant,
            grahas = grahas,
            wholeSignHouses = wholeSignHouses,
            janmaRashi = moon.rashi,
            janmaNakshatra = moon.nakshatra,
            janmaNakshatraLord = moon.nakshatraLord,
            methodInfo = methodInfo,
            uncertainty = uncertainty,
        )
    }

    /** Computes all 9 Navagraha positions (7 physical bodies + Mean Rahu/Ketu nodes). */
    fun computeNavagrahas(utcInstant: Instant, ayanamsaDeg: Double? = null): List<GrahaPosition> {
        val snap = ephemerisProvider.computeSnapshot(utcInstant)
        val effectiveAyanamsa = ayanamsaDeg ?: LahiriAyanamsaCalculator.calculateDegrees(snap.julianDayTt)

        val bodyToGraha = listOf(
            EphemerisBody.SUN to GrahaId.SUN,
            EphemerisBody.MOON to GrahaId.MOON,
            EphemerisBody.MARS to GrahaId.MARS,
            EphemerisBody.MERCURY to GrahaId.MERCURY,
            EphemerisBody.JUPITER to GrahaId.JUPITER,
            EphemerisBody.VENUS to GrahaId.VENUS,
            EphemerisBody.SATURN to GrahaId.SATURN,
        )

        val physical = bodyToGraha.map { (body, grahaId) ->
            val pos = snap.positions.getValue(body)
            val sidereal = LahiriAyanamsaCalculator.tropicalToSidereal(pos.tropicalLongitudeDeg, effectiveAyanamsa)
            val rashi = VedicClassifier.classifyRashi(sidereal)
            val nak = VedicClassifier.classifyNakshatra(sidereal)
            val motion = when {
                !body.supportsRetrograde -> GrahaMotionStatus.DIRECT
                abs(pos.speedDegPerDay) < STATIONARY_SPEED_THRESHOLD_DEG_PER_DAY -> GrahaMotionStatus.STATIONARY
                pos.isRetrograde -> GrahaMotionStatus.RETROGRADE
                else -> GrahaMotionStatus.DIRECT
            }
            GrahaPosition(
                id = grahaId,
                tropicalLongitudeDeg = pos.tropicalLongitudeDeg,
                siderealLongitudeDeg = sidereal,
                rashi = rashi,
                nakshatra = nak,
                nakshatraLord = NakshatraLords.lordForNakshatraNumber(nak.number),
                speedDegPerDay = pos.speedDegPerDay,
                motionStatus = motion,
                boundaryUncertainty = VedicClassifier.detectBoundaryUncertainty(sidereal),
                methodMetadata = "${ephemerisProvider.engineId} ${ephemerisProvider.engineVersion} (apparent geocentric ecliptic of date)",
            )
        }

        val nodes = MeanLunarNodeCalculator.calculate(snap.julianDayTt, effectiveAyanamsa)
        val rahuNak = VedicClassifier.classifyNakshatra(nodes.rahuSiderealDeg)
        val ketuNak = VedicClassifier.classifyNakshatra(nodes.ketuSiderealDeg)
        val rahu = GrahaPosition(
            id = GrahaId.RAHU,
            tropicalLongitudeDeg = nodes.rahuTropicalDeg,
            siderealLongitudeDeg = nodes.rahuSiderealDeg,
            rashi = VedicClassifier.classifyRashi(nodes.rahuSiderealDeg),
            nakshatra = rahuNak,
            nakshatraLord = NakshatraLords.lordForNakshatraNumber(rahuNak.number),
            speedDegPerDay = MEAN_NODE_SPEED_DEG_PER_DAY,
            motionStatus = GrahaMotionStatus.MEAN_RETROGRADE_NODE,
            boundaryUncertainty = VedicClassifier.detectBoundaryUncertainty(nodes.rahuSiderealDeg),
            methodMetadata = "Mean ascending lunar node (Meeus Ch. 47; not a physical planet)",
        )
        val ketu = GrahaPosition(
            id = GrahaId.KETU,
            tropicalLongitudeDeg = nodes.ketuTropicalDeg,
            siderealLongitudeDeg = nodes.ketuSiderealDeg,
            rashi = VedicClassifier.classifyRashi(nodes.ketuSiderealDeg),
            nakshatra = ketuNak,
            nakshatraLord = NakshatraLords.lordForNakshatraNumber(ketuNak.number),
            speedDegPerDay = MEAN_NODE_SPEED_DEG_PER_DAY,
            motionStatus = GrahaMotionStatus.MEAN_RETROGRADE_NODE,
            boundaryUncertainty = VedicClassifier.detectBoundaryUncertainty(nodes.ketuSiderealDeg),
            methodMetadata = "Mean descending lunar node (Rahu + 180°; not a physical planet)",
        )

        return (physical + rahu + ketu).sortedBy { it.id.order }
    }

    /** Whole-Sign House mapping relative to sidereal Lagna Rashi index (0..11). */
    fun buildWholeSignHouses(lagnaRashiIndex: Int, grahas: List<GrahaPosition>): List<WholeSignHouse> {
        val base = ((lagnaRashiIndex % 12) + 12) % 12
        return (1..12).map { houseNumber ->
            val signIndex = (base + houseNumber - 1) % 12
            val rashi = VedicClassifier.classifyRashi(signIndex * 30.0)
            WholeSignHouse(
                houseNumber = houseNumber,
                rashi = rashi,
                occupyingGrahas = grahas.filter { it.rashi.index == signIndex }.map { it.id },
            )
        }
    }

    private fun evaluateUncertainty(
        input: BirthChartInput,
        ascendant: AscendantCalculationResult,
        moon: GrahaPosition,
    ): UncertaintyAssessment {
        val warningsEn = mutableListOf<String>()
        val warningsTe = mutableListOf<String>()

        if (input.isApproximateBirthplace) {
            warningsEn.add("Birthplace uses city/town centroid coordinates rather than an exact birth address.")
            warningsTe.add("జన్మస్థలానికి ఖచ్చితమైన చిరునామా బదులుగా నగర/పట్టణ కేంద్ర అక్షాంశాలు ఉపయోగించబడ్డాయి.")
        }
        if (ascendant is AscendantCalculationResult.Computed && ascendant.isHighLatitude) {
            warningsEn.add("High-latitude birthplace (≥ 66.5°): Lagna moves rapidly near the polar circle and is sensitive to small time errors.")
            warningsTe.add("ఉత్తర/దక్షిణ ధ్రువ సమీప ప్రాంతం (≥ 66.5°): లగ్నం సమయ మార్పులకు అత్యంత సున్నితంగా ఉంటుంది.")
        }
        if (ascendant is AscendantCalculationResult.Undefined) {
            warningsEn.add(ascendant.reasonEn)
            warningsTe.add(ascendant.reasonTe)
        }

        if (input.birthTimeAccuracy != BirthTimeAccuracy.APPROXIMATE || input.uncertaintyMinutes == null) {
            val lagnaNear = ascendant is AscendantCalculationResult.Computed && ascendant.boundaryUncertainty.nearRashiBoundary
            val moonRashiNear = moon.boundaryUncertainty.nearRashiBoundary
            val moonNakNear = moon.boundaryUncertainty.nearNakshatraBoundary
            val moonPadaNear = moon.boundaryUncertainty.nearPadaBoundary

            if (lagnaNear) {
                warningsEn.add("Ascendant is within 0.1° of a Rashi boundary; even slight birth time error can shift Lagna.")
                warningsTe.add("లగ్నం రాశి సరిహద్దుకు 0.1° లోపు ఉంది; స్వల్ప సమయ తేడాతో లగ్నం మారవచ్చు.")
            }
            if (moonRashiNear || moonNakNear || moonPadaNear) {
                warningsEn.add("Moon is within 0.1° of a Rashi/Nakshatra/Pada boundary.")
                warningsTe.add("చంద్రుడు రాశి/నక్షత్రం/పాద సరిహద్దుకు 0.1° లోపు ఉన్నాడు.")
            }

            return UncertaintyAssessment(
                accuracyMode = input.birthTimeAccuracy,
                intervalStartUtc = input.utcInstant,
                intervalEndUtc = input.utcInstant,
                isLagnaStable = ascendant is AscendantCalculationResult.Computed && !lagnaNear,
                isMoonRashiStable = !moonRashiNear,
                isMoonNakshatraStable = !moonNakNear,
                isMoonPadaStable = !moonPadaNear,
                warningsEn = warningsEn,
                warningsTe = warningsTe,
            )
        }

        // Sample the full approximate interval [t - Δ, t + Δ] at 5 points.
        val halfSpan = Duration.ofMinutes(input.uncertaintyMinutes.toLong())
        val start = input.utcInstant.minus(halfSpan)
        val end = input.utcInstant.plus(halfSpan)
        val samples = listOf(
            start,
            input.utcInstant.minus(halfSpan.dividedBy(2)),
            input.utcInstant,
            input.utcInstant.plus(halfSpan.dividedBy(2)),
            end,
        )

        val lagnaRashis = linkedMapOf<Int, com.example.astrology.vedic.RashiClassification>()
        val moonRashis = linkedMapOf<Int, com.example.astrology.vedic.RashiClassification>()
        val moonNaks = linkedMapOf<Int, com.example.astrology.vedic.NakshatraClassification>()
        val moonPadas = linkedSetOf<Int>()

        for (t in samples) {
            val snap = ephemerisProvider.computeSnapshot(t)
            val ay = LahiriAyanamsaCalculator.calculateDegrees(snap.julianDayTt)
            val moonSid = LahiriAyanamsaCalculator.tropicalToSidereal(
                snap.positions.getValue(EphemerisBody.MOON).tropicalLongitudeDeg,
                ay,
            )
            val mRashi = VedicClassifier.classifyRashi(moonSid)
            val mNak = VedicClassifier.classifyNakshatra(moonSid)
            moonRashis[mRashi.index] = mRashi
            moonNaks[mNak.number] = mNak
            moonPadas.add(mNak.pada)

            val asc = AscendantCalculator.calculate(snap.gastHours, snap.julianDayTt, input.latitudeDeg, input.longitudeDeg, ay)
            if (asc is AscendantCalculationResult.Computed) {
                lagnaRashis[asc.rashi.index] = asc.rashi
            }
        }

        val lagnaStable = lagnaRashis.size == 1 && ascendant is AscendantCalculationResult.Computed
        val rashiStable = moonRashis.size == 1
        val nakStable = moonNaks.size == 1
        val padaStable = moonPadas.size == 1

        warningsEn.add("Approximate birth time (±${input.uncertaintyMinutes} min) evaluated across the full uncertainty interval.")
        warningsTe.add("సుమారు పుట్టిన సమయం (±${input.uncertaintyMinutes} నిమి.) పూర్తి అనిశ్చితి వ్యవధిలో పరిశీలించబడింది.")
        if (!lagnaStable) {
            warningsEn.add("Lagna changes within the uncertainty window (${lagnaRashis.values.joinToString { it.nameEn }}) and is not definite.")
            warningsTe.add("అనిశ్చితి సమయంలో లగ్నం మారుతోంది (${lagnaRashis.values.joinToString { it.nameTe }}).")
        }
        if (!rashiStable || !nakStable) {
            warningsEn.add("Moon Rashi or Nakshatra changes within the uncertainty window.")
            warningsTe.add("అనిశ్చితి సమయంలో చంద్ర రాశి లేదా నక్షత్రం మారుతున్నాయి.")
        }
        if (!padaStable) {
            warningsEn.add("Nakshatra Pada changes within the uncertainty window.")
            warningsTe.add("అనిశ్చితి సమయంలో నక్షత్ర పాదం మారుతోంది.")
        }

        return UncertaintyAssessment(
            accuracyMode = BirthTimeAccuracy.APPROXIMATE,
            intervalStartUtc = start,
            intervalEndUtc = end,
            isLagnaStable = lagnaStable,
            isMoonRashiStable = rashiStable,
            isMoonNakshatraStable = nakStable,
            isMoonPadaStable = padaStable,
            candidateLagnaRashis = lagnaRashis.values.toList(),
            candidateMoonRashis = moonRashis.values.toList(),
            candidateNakshatras = moonNaks.values.toList(),
            warningsEn = warningsEn,
            warningsTe = warningsTe,
        )
    }

    /**
     * Evaluates the entire civil birth date when birth time is UNKNOWN.
     * Never fabricates noon or midnight. Only exposes Moon Sign / Nakshatra / Pada if
     * demonstrably unchanged across the entire local date interval.
     */
    private fun buildUnknownTimeSummary(profile: BirthProfile): UnknownTimeBirthSummary? {
        val zoneId = try {
            ZoneId.of(profile.birthplace.timeZoneId.trim())
        } catch (_: Exception) {
            return null
        }

        val startUtc = HistoricalTimeZoneConverter.startOfDayUtc(profile.birthDate, zoneId)
        val endUtc = HistoricalTimeZoneConverter.startOfDayUtc(profile.birthDate.plusDays(1), zoneId).minusSeconds(1)
        val spanSec = Duration.between(startUtc, endUtc).seconds.coerceAtLeast(3600L)
        val samples = (0..4).map { idx -> startUtc.plusSeconds((spanSec * idx) / 4) }

        val moonRashis = linkedMapOf<Int, com.example.astrology.vedic.RashiClassification>()
        val moonNaks = linkedMapOf<Int, com.example.astrology.vedic.NakshatraClassification>()
        val moonPadas = linkedSetOf<Int>()

        for (t in samples) {
            val snap = ephemerisProvider.computeSnapshot(t)
            val ay = LahiriAyanamsaCalculator.calculateDegrees(snap.julianDayTt)
            val moonSid = LahiriAyanamsaCalculator.tropicalToSidereal(
                snap.positions.getValue(EphemerisBody.MOON).tropicalLongitudeDeg,
                ay,
            )
            val r = VedicClassifier.classifyRashi(moonSid)
            val n = VedicClassifier.classifyNakshatra(moonSid)
            moonRashis[r.index] = r
            moonNaks[n.number] = n
            moonPadas.add(n.pada)
        }

        val stableRashi = moonRashis.values.singleOrNull()
        val stableNak = moonNaks.values.singleOrNull()
        val stablePada = moonPadas.singleOrNull()

        val warningsEn = mutableListOf(
            "Birth time is unknown. No noon or midnight time was invented; Lagna, Whole-Sign Houses, and full D1 chart are blocked.",
        )
        val warningsTe = mutableListOf(
            "పుట్టిన సమయం తెలియదు. మధ్యాహ్నం లేదా అర్ధరాత్రి సమయాన్ని ఊహించలేదు; లగ్నం, భావాలు, D1 చార్ట్ నిలిపివేయబడ్డాయి.",
        )
        if (stableRashi == null) {
            warningsEn.add("Moon changed Rashi during this birth date (${moonRashis.values.joinToString { it.nameEn }}), so Moon Sign is unavailable.")
            warningsTe.add("ఈ తేదీన చంద్రుడు రాశి మారినందున (${moonRashis.values.joinToString { it.nameTe }}) జన్మ రాశి నిర్ధారించబడదు.")
        }
        if (stableNak == null) {
            warningsEn.add("Moon changed Nakshatra during this birth date, so Birth Nakshatra is unavailable.")
            warningsTe.add("ఈ తేదీన చంద్రుడు నక్షత్రం మారినందున జన్మ నక్షత్రం నిర్ధారించబడదు.")
        }

        return UnknownTimeBirthSummary(
            profileId = profile.id,
            localDateLabel = profile.birthDate.toString(),
            timeZoneId = zoneId.id,
            stableMoonRashi = stableRashi,
            stableMoonNakshatra = stableNak,
            stableMoonNakshatraLord = stableNak?.let { NakshatraLords.lordForNakshatraNumber(it.number) },
            stableMoonPada = if (stableNak != null) stablePada else null,
            uncertainty = UncertaintyAssessment(
                accuracyMode = BirthTimeAccuracy.UNKNOWN,
                intervalStartUtc = startUtc,
                intervalEndUtc = endUtc,
                isLagnaStable = false,
                isMoonRashiStable = stableRashi != null,
                isMoonNakshatraStable = stableNak != null,
                isMoonPadaStable = stableNak != null && stablePada != null,
                candidateMoonRashis = moonRashis.values.toList(),
                candidateNakshatras = moonNaks.values.toList(),
                warningsEn = warningsEn,
                warningsTe = warningsTe,
            ),
            methodNoteEn = "Evaluated 5 UTC samples spanning the full civil birth date in ${zoneId.id}. Only values invariant across the entire day are shown.",
            methodNoteTe = "${zoneId.id} టైమ్‌జోన్‌లో పూర్తి తేదీని 5 నమూనా సమయాలలో పరిశీలించి స్థిరంగా ఉన్న విలువలను మాత్రమే చూపడం జరిగింది.",
        )
    }

    companion object {
        private const val STATIONARY_SPEED_THRESHOLD_DEG_PER_DAY = 0.01
        private const val MEAN_NODE_SPEED_DEG_PER_DAY = -0.0529538
    }
}
