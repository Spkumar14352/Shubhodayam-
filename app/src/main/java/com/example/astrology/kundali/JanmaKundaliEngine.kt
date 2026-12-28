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

        val navamsa = NavamsaCalculator.buildChart(ascendant = ascendant, grahas = grahas)
        val bhavaAnalysis = BhavaCalculator.analyze(
            ascendant = ascendant,
            wholeSignHouses = wholeSignHouses,
            grahas = grahas,
            ayanamsaDeg = ayanamsaDeg,
        )
        val grahaDetails = GrahaClassificationTable.buildDetails(grahas = grahas, navamsa = navamsa)

        val moon = grahas.first { it.id == GrahaId.MOON }
        val uncertainty = evaluateUncertainty(input, ascendant, moon, navamsa)

        val methodInfo = KundaliMethodInfo(
            ephemerisEngine = "${ephemerisProvider.engineId} ${ephemerisProvider.engineVersion} (MIT)",
            ayanamsaName = "Mean Lahiri (Chitrapaksha) — IAU 1976 polynomial",
            ayanamsaDeg = ayanamsaDeg,
            ayanamsaPrecisionNoteEn =
                "Mean Lahiri polynomial anchored at J2000.0 (23°51′25.532″); omits short-period nutation (up to ±17″) " +
                    "and differs from exact Spica opposite by ~54″–59″. Independent printed Indian Astronomical Ephemeris table comparison remains pending.",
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
            navamsa = navamsa,
            bhavaAnalysis = bhavaAnalysis,
            grahaDetails = grahaDetails,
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
        navamsa: NavamsaChart,
    ): UncertaintyAssessment {
        val analyzer = IntervalBoundaryAnalyzer(ephemerisProvider)
        val warningsEn = mutableListOf<String>()
        val warningsTe = mutableListOf<String>()
        val d9PlanetInstabilities = navamsa.grahas.filter { it.nearBoundary }.mapNotNull { it.id }

        if (input.isApproximateBirthplace) {
            val radiusKm = input.birthplaceUncertaintyRadiusKm ?: IntervalBoundaryAnalyzer.DEFAULT_CENTROID_FALLBACK_KM
            warningsEn.add("Birthplace uses city/town centroid coordinates (~${radiusKm.toInt()} km heuristic radius, NOT a guaranteed street-level bound); D9 Lagna is checked across WGS-84 scaled offsets.")
            warningsTe.add("జన్మస్థలానికి ఖచ్చితమైన చిరునామా బదులుగా నగర/పట్టణ కేంద్ర అక్షాంశాలు (~${radiusKm.toInt()} కి.మీ. పరిధి) ఉపయోగించబడ్డాయి; D9 లగ్నంపై స్థాన సున్నితత్వం పరిశీలించబడింది.")
        }
        if (ascendant is AscendantCalculationResult.Computed && ascendant.isHighLatitude) {
            warningsEn.add("High-latitude birthplace (≥ 66.5°): Lagna moves rapidly near the polar circle and is sensitive to small time errors.")
            warningsTe.add("ఉత్తర/దక్షిణ ధ్రువ సమీప ప్రాంతం (≥ 66.5°): లగ్నం సమయ మార్పులకు అత్యంత సున్నితంగా ఉంటుంది.")
        }
        if (ascendant is AscendantCalculationResult.Undefined) {
            warningsEn.add(ascendant.reasonEn)
            warningsTe.add(ascendant.reasonTe)
        }
        if (d9PlanetInstabilities.isNotEmpty()) {
            warningsEn.add("D9 Navamsa boundary sensitivity: ${d9PlanetInstabilities.joinToString { it.shortEn }} within 0.05° (3′) of a Navamsa division; sidereal/Ayanamsa offsets can flip D9 sign.")
            warningsTe.add("నవాంశ సరిహద్దు సమీపంలో ఉన్న గ్రహాలు: ${d9PlanetInstabilities.joinToString { it.shortTe }} (0.05° లోపు); అయనాంశ తేడాల వల్ల D9 రాశి మారవచ్చు.")
        }

        if (input.birthTimeAccuracy != BirthTimeAccuracy.APPROXIMATE || input.uncertaintyMinutes == null) {
            val moonReport = analyzer.analyzeMoonInterval(input.utcInstant, input.utcInstant)
            val lagnaReport = analyzer.analyzeLagnaInterval(
                startUtc = input.utcInstant,
                endUtc = input.utcInstant,
                latitudeDeg = input.latitudeDeg,
                longitudeDeg = input.longitudeDeg,
            )
            val d9Report = analyzer.analyzeNavamsaInterval(
                startUtc = input.utcInstant,
                endUtc = input.utcInstant,
                latitudeDeg = input.latitudeDeg,
                longitudeDeg = input.longitudeDeg,
                isApproximateBirthplace = input.isApproximateBirthplace,
                birthplaceUncertaintyRadiusKm = input.birthplaceUncertaintyRadiusKm,
            )

            if (lagnaReport.stability == BoundaryStability.UNCERTAIN) {
                warningsEn.add("Ascendant is within 0.1° of a Rashi boundary; even slight birth time error can shift Lagna.")
                warningsTe.add("లగ్నం రాశి సరిహద్దుకు 0.1° లోపు ఉంది; స్వల్ప సమయ తేడాతో లగ్నం మారవచ్చు.")
            }
            if (d9Report.d9LagnaStability != BoundaryStability.STABLE) {
                warningsEn.add("D9 Navamsa Lagna is near a 3°20′ boundary or sensitive to city-centroid coordinates and is not definite.")
                warningsTe.add("D9 నవాంశ లగ్నం 3°20′ సరిహద్దుకు సమీపంలో ఉన్నందున లేదా నగర కేంద్ర అక్షాంశాల సున్నితత్వం వల్ల నిర్ధారితం కాదు.")
            }
            if (moonReport.rashiStability != BoundaryStability.STABLE ||
                moonReport.nakshatraStability != BoundaryStability.STABLE ||
                moonReport.padaStability != BoundaryStability.STABLE ||
                d9Report.d9MoonStability != BoundaryStability.STABLE
            ) {
                warningsEn.add("Moon is near a D1 Rashi/Nakshatra/Pada or D9 Navamsa boundary.")
                warningsTe.add("చంద్రుడు D1 రాశి/నక్షత్రం/పాద లేదా D9 నవాంశ సరిహద్దుకు సమీపంలో ఉన్నాడు.")
            }

            return UncertaintyAssessment(
                accuracyMode = input.birthTimeAccuracy,
                intervalStartUtc = input.utcInstant,
                intervalEndUtc = input.utcInstant,
                isLagnaStable = lagnaReport.stability == BoundaryStability.STABLE,
                isMoonRashiStable = moonReport.rashiStability == BoundaryStability.STABLE,
                isMoonNakshatraStable = moonReport.nakshatraStability == BoundaryStability.STABLE,
                isMoonPadaStable = moonReport.padaStability == BoundaryStability.STABLE,
                lagnaStability = lagnaReport.stability,
                moonRashiStability = moonReport.rashiStability,
                moonNakshatraStability = moonReport.nakshatraStability,
                moonPadaStability = moonReport.padaStability,
                d9LagnaStability = d9Report.d9LagnaStability,
                d9MoonStability = d9Report.d9MoonStability,
                d9PlanetInstabilities = (d9PlanetInstabilities + d9Report.planetStabilities.filterValues { it != BoundaryStability.STABLE }.keys).distinct(),
                d9PlanetStabilities = d9Report.planetStabilities,
                d9PlanetMotionStatuses = d9Report.planetMotionStatuses,
                coordinateSensitiveD9Lagna = d9Report.coordinateSensitiveLagna,
                birthplaceUncertaintyRadiusKm = d9Report.appliedCentroidRadiusKm,
                candidateLagnaRashis = lagnaReport.candidateRashis,
                candidateD9LagnaRashis = d9Report.candidateD9LagnaRashis,
                candidateMoonRashis = moonReport.candidateRashis,
                candidateD9MoonRashis = d9Report.candidateD9MoonRashis,
                candidateNakshatras = moonReport.candidateNakshatras,
                candidatePadas = moonReport.candidatePadas,
                detectedTransitions = emptyList(),
                warningsEn = warningsEn,
                warningsTe = warningsTe,
                evaluationMethod = "BOUNDED_EXACT_BOUNDARY_GUARD_D1_D9",
                analysisStepSeconds = 0L,
            )
        }

        // Conservatively scan the full approximate interval [t - Δ, t + Δ] with adaptive stepping & bisection.
        val halfSpan = Duration.ofMinutes(input.uncertaintyMinutes.toLong())
        val start = input.utcInstant.minus(halfSpan)
        val end = input.utcInstant.plus(halfSpan)

        val moonReport = analyzer.analyzeMoonInterval(startUtc = start, endUtc = end)
        val lagnaReport = analyzer.analyzeLagnaInterval(
            startUtc = start,
            endUtc = end,
            latitudeDeg = input.latitudeDeg,
            longitudeDeg = input.longitudeDeg,
        )
        val d9Report = analyzer.analyzeNavamsaInterval(
            startUtc = start,
            endUtc = end,
            latitudeDeg = input.latitudeDeg,
            longitudeDeg = input.longitudeDeg,
            isApproximateBirthplace = input.isApproximateBirthplace,
            birthplaceUncertaintyRadiusKm = input.birthplaceUncertaintyRadiusKm,
        )

        val transitions = (lagnaReport.transitions + moonReport.transitions + d9Report.transitions)
            .sortedBy { it.windowStartUtc }

        warningsEn.add(
            "Approximate birth time (±${input.uncertaintyMinutes} min): nominal D1 and D9 placements are NOT a definite birth chart.",
        )
        warningsTe.add(
            "సుమారు పుట్టిన సమయం (±${input.uncertaintyMinutes} నిమి.): ఇక్కడ చూపిన D1/D9 విలువలు ఖచ్చితమైన జన్మ జాతకం కాదు.",
        )
        warningsEn.add(
            "Scanned entire interval using bounded adaptive steps (Moon ≤ ${moonReport.stepSeconds}s, Lagna ≤ ${lagnaReport.stepSeconds}s, D9 ≤ ${d9Report.stepSeconds}s) with bisection.",
        )
        warningsTe.add(
            "పూర్తి అనిశ్చితి వ్యవధిని పరిమిత అడుగులతో (చంద్రుడు ≤ ${moonReport.stepSeconds}సె., లగ్నం ≤ ${lagnaReport.stepSeconds}సె., D9 ≤ ${d9Report.stepSeconds}సె.) పరిశీలించడం జరిగింది.",
        )

        when (lagnaReport.stability) {
            BoundaryStability.UNAVAILABLE -> {
                warningsEn.add("Lagna is undefined or unavailable across part or all of the uncertainty interval.")
                warningsTe.add("అనిశ్చితి వ్యవధిలో కొంత లేదా పూర్తి భాగంలో లగ్నం నిర్వచించబడదు.")
            }
            BoundaryStability.CHANGES -> {
                warningsEn.add("Lagna changes within the uncertainty window (${lagnaReport.candidateRashis.joinToString { it.nameEn }}) and is not definite.")
                warningsTe.add("అనిశ్చితి సమయంలో లగ్నం మారుతోంది (${lagnaReport.candidateRashis.joinToString { it.nameTe }}).")
            }
            BoundaryStability.UNCERTAIN -> {
                val reason = if (lagnaReport.sawHighLatitudeReversalOrJump) {
                    "rapid/reversing high-latitude motion"
                } else {
                    "proximity to a Rashi boundary or safety margin"
                }
                warningsEn.add("Lagna stability could not be guaranteed due to $reason.")
                warningsTe.add("లగ్నం స్థిరత్వం నిర్ధారించబడలేదు (సరిహద్దు సమీపం లేదా అధిక అక్షాంశ వేగం).")
            }
            BoundaryStability.STABLE -> Unit
        }
        if (d9Report.d9LagnaStability != BoundaryStability.STABLE) {
            warningsEn.add("D9 Navamsa Lagna changes or is uncertain within the window (${d9Report.candidateD9LagnaRashis.joinToString { it.nameEn }}).")
            warningsTe.add("అనిశ్చితి వ్యవధిలో D9 నవాంశ లగ్నం మారుతోంది లేదా అనిశ్చితంగా ఉంది.")
        }
        if (d9Report.d9MoonStability != BoundaryStability.STABLE) {
            warningsEn.add("D9 Navamsa Moon changes or is uncertain within the window (${d9Report.candidateD9MoonRashis.joinToString { it.nameEn }}).")
            warningsTe.add("అనిశ్చితి వ్యవధిలో D9 నవాంశ చంద్రుడు మారుతోంది లేదా అనిశ్చితంగా ఉంది.")
        }

        if (moonReport.rashiStability == BoundaryStability.CHANGES) {
            warningsEn.add("Moon Rashi changes within the uncertainty window (${moonReport.candidateRashis.joinToString { it.nameEn }}).")
            warningsTe.add("అనిశ్చితి సమయంలో చంద్ర రాశి మారుతోంది (${moonReport.candidateRashis.joinToString { it.nameTe }}).")
        } else if (moonReport.rashiStability == BoundaryStability.UNCERTAIN) {
            warningsEn.add("Moon Rashi lies near a boundary within conservative safety margins and is marked uncertain.")
            warningsTe.add("చంద్ర రాశి సరిహద్దుకు సమీపంలో ఉన్నందున అనిశ్చితంగా గుర్తించబడింది.")
        }

        if (moonReport.nakshatraStability == BoundaryStability.CHANGES) {
            warningsEn.add("Birth Nakshatra changes within the uncertainty window (${moonReport.candidateNakshatras.joinToString { it.nameEn }}).")
            warningsTe.add("అనిశ్చితి సమయంలో జన్మ నక్షత్రం మారుతోంది (${moonReport.candidateNakshatras.joinToString { it.nameTe }}).")
        } else if (moonReport.nakshatraStability == BoundaryStability.UNCERTAIN) {
            warningsEn.add("Birth Nakshatra lies near a boundary within conservative safety margins and is marked uncertain.")
            warningsTe.add("జన్మ నక్షత్రం సరిహద్దుకు సమీపంలో ఉన్నందున అనిశ్చితంగా గుర్తించబడింది.")
        }

        if (moonReport.padaStability == BoundaryStability.CHANGES) {
            warningsEn.add("Nakshatra Pada changes within the uncertainty window (${moonReport.candidatePadas.sorted().joinToString { "P$it" }}).")
            warningsTe.add("అనిశ్చితి సమయంలో నక్షత్ర పాదం మారుతోంది (${moonReport.candidatePadas.sorted().joinToString { "పా.$it" }}).")
        } else if (moonReport.padaStability == BoundaryStability.UNCERTAIN) {
            warningsEn.add("Nakshatra Pada lies near a boundary within conservative safety margins and is marked uncertain.")
            warningsTe.add("నక్షత్ర పాదం సరిహద్దుకు సమీపంలో ఉన్నందున అనిశ్చితంగా గుర్తించబడింది.")
        }

        return UncertaintyAssessment(
            accuracyMode = BirthTimeAccuracy.APPROXIMATE,
            intervalStartUtc = start,
            intervalEndUtc = end,
            isLagnaStable = lagnaReport.stability == BoundaryStability.STABLE,
            isMoonRashiStable = moonReport.rashiStability == BoundaryStability.STABLE,
            isMoonNakshatraStable = moonReport.nakshatraStability == BoundaryStability.STABLE,
            isMoonPadaStable = moonReport.padaStability == BoundaryStability.STABLE,
            lagnaStability = lagnaReport.stability,
            moonRashiStability = moonReport.rashiStability,
            moonNakshatraStability = moonReport.nakshatraStability,
            moonPadaStability = moonReport.padaStability,
            d9LagnaStability = d9Report.d9LagnaStability,
            d9MoonStability = d9Report.d9MoonStability,
            d9PlanetInstabilities = (d9PlanetInstabilities + d9Report.planetStabilities.filterValues { it != BoundaryStability.STABLE }.keys).distinct(),
            d9PlanetStabilities = d9Report.planetStabilities,
            d9PlanetMotionStatuses = d9Report.planetMotionStatuses,
            coordinateSensitiveD9Lagna = d9Report.coordinateSensitiveLagna,
            birthplaceUncertaintyRadiusKm = d9Report.appliedCentroidRadiusKm,
            candidateLagnaRashis = lagnaReport.candidateRashis,
            candidateD9LagnaRashis = d9Report.candidateD9LagnaRashis,
            candidateMoonRashis = moonReport.candidateRashis,
            candidateD9MoonRashis = d9Report.candidateD9MoonRashis,
            candidateNakshatras = moonReport.candidateNakshatras,
            candidatePadas = moonReport.candidatePadas,
            detectedTransitions = transitions,
            warningsEn = warningsEn,
            warningsTe = warningsTe,
            evaluationMethod = "BOUNDED_ADAPTIVE_INTERVAL_BISECTION_D1_D9",
            analysisStepSeconds = maxOf(moonReport.stepSeconds, lagnaReport.stepSeconds, d9Report.stepSeconds),
        )
    }

    /**
     * Evaluates the entire civil birth date when birth time is UNKNOWN.
     * Blocks unverified pre-1906 Indian birth dates so historical timezone safeguards are never bypassed.
     * Correctly respects DST spring-forward (23h) and fall-back (25h) civil-day spans.
     * Never fabricates noon or midnight.
     */
    private fun buildUnknownTimeSummary(profile: BirthProfile): UnknownTimeBirthSummary? {
        if (BirthChartReadinessValidator.isUnverifiedPre1906IndiaOffset(
                profile.birthDate,
                profile.birthplace.timeZoneId,
                profile.birthplace.country,
            )
        ) {
            return null
        }
        val zoneId = try {
            ZoneId.of(profile.birthplace.timeZoneId.trim())
        } catch (_: Exception) {
            return null
        }

        val startUtc = HistoricalTimeZoneConverter.startOfDayUtc(profile.birthDate, zoneId)
        val endUtc = HistoricalTimeZoneConverter.startOfDayUtc(profile.birthDate.plusDays(1), zoneId).minusSeconds(1)
        if (!endUtc.isAfter(startUtc)) return null

        val analyzer = IntervalBoundaryAnalyzer(ephemerisProvider)
        val moonReport = analyzer.analyzeMoonInterval(startUtc = startUtc, endUtc = endUtc)

        val stableRashi = if (moonReport.rashiStability == BoundaryStability.STABLE) {
            moonReport.candidateRashis.singleOrNull()
        } else null
        val stableNak = if (moonReport.nakshatraStability == BoundaryStability.STABLE) {
            moonReport.candidateNakshatras.singleOrNull()
        } else null
        val stablePada = if (stableNak != null && moonReport.padaStability == BoundaryStability.STABLE) {
            moonReport.candidatePadas.singleOrNull()
        } else null

        val civilHours = Duration.between(startUtc, endUtc.plusSeconds(1)).toHours()
        val warningsEn = mutableListOf(
            "Birth time is unknown. No noon or midnight time was invented; Lagna, Whole-Sign Houses, and full D1 chart are blocked.",
        )
        val warningsTe = mutableListOf(
            "పుట్టిన సమయం తెలియదు. మధ్యాహ్నం లేదా అర్ధరాత్రి సమయాన్ని ఊహించలేదు; లగ్నం, భావాలు, D1 చార్ట్ నిలిపివేయబడ్డాయి.",
        )
        if (civilHours != 24L) {
            warningsEn.add("Civil date in ${zoneId.id} spans ${civilHours}h due to a DST or timezone rule transition.")
            warningsTe.add("${zoneId.id} టైమ్‌జోన్‌లో DST/సమయ నియమ మార్పు కారణంగా ఈ తేదీ ${civilHours} గంటల వ్యవధిని కలిగి ఉంది.")
        }
        when (moonReport.rashiStability) {
            BoundaryStability.CHANGES -> {
                warningsEn.add("Moon changed Rashi during this birth date (${moonReport.candidateRashis.joinToString { it.nameEn }}), so Moon Sign is unavailable.")
                warningsTe.add("ఈ తేదీన చంద్రుడు రాశి మారినందున (${moonReport.candidateRashis.joinToString { it.nameTe }}) జన్మ రాశి నిర్ధారించబడదు.")
            }
            BoundaryStability.UNCERTAIN -> {
                warningsEn.add("Moon approached a Rashi boundary within safety margins during this birth date, so Moon Sign is marked uncertain.")
                warningsTe.add("ఈ తేదీన చంద్రుడు రాశి సరిహద్దుకు సమీపంలో ఉన్నందున జన్మ రాశి అనిశ్చితంగా గుర్తించబడింది.")
            }
            else -> Unit
        }
        when (moonReport.nakshatraStability) {
            BoundaryStability.CHANGES -> {
                warningsEn.add("Moon changed Nakshatra during this birth date (${moonReport.candidateNakshatras.joinToString { it.nameEn }}), so Birth Nakshatra is unavailable.")
                warningsTe.add("ఈ తేదీన చంద్రుడు నక్షత్రం మారినందున జన్మ నక్షత్రం నిర్ధారించబడదు.")
            }
            BoundaryStability.UNCERTAIN -> {
                warningsEn.add("Moon approached a Nakshatra boundary within safety margins during this birth date, so Birth Nakshatra is marked uncertain.")
                warningsTe.add("ఈ తేదీన చంద్రుడు నక్షత్ర సరిహద్దుకు సమీపంలో ఉన్నందున జన్మ నక్షత్రం అనిశ్చితంగా గుర్తించబడింది.")
            }
            else -> Unit
        }
        if (stableNak != null && stablePada == null) {
            warningsEn.add("Moon Nakshatra Pada changed or approached a boundary during this birth date, so Pada is unavailable.")
            warningsTe.add("ఈ తేదీన నక్షత్ర పాదం మారిన లేదా సరిహద్దుకు సమీపంలో ఉన్నందున పాదం చూపబడదు.")
        }

        return UnknownTimeBirthSummary(
            profileId = profile.id,
            localDateLabel = profile.birthDate.toString(),
            timeZoneId = zoneId.id,
            stableMoonRashi = stableRashi,
            stableMoonNakshatra = stableNak,
            stableMoonNakshatraLord = stableNak?.let { NakshatraLords.lordForNakshatraNumber(it.number) },
            stableMoonPada = stablePada,
            uncertainty = UncertaintyAssessment(
                accuracyMode = BirthTimeAccuracy.UNKNOWN,
                intervalStartUtc = startUtc,
                intervalEndUtc = endUtc,
                isLagnaStable = false,
                isMoonRashiStable = stableRashi != null,
                isMoonNakshatraStable = stableNak != null,
                isMoonPadaStable = stablePada != null,
                lagnaStability = BoundaryStability.UNAVAILABLE,
                moonRashiStability = moonReport.rashiStability,
                moonNakshatraStability = moonReport.nakshatraStability,
                moonPadaStability = moonReport.padaStability,
                candidateMoonRashis = moonReport.candidateRashis,
                candidateNakshatras = moonReport.candidateNakshatras,
                candidatePadas = moonReport.candidatePadas,
                detectedTransitions = moonReport.transitions.sortedBy { it.windowStartUtc },
                warningsEn = warningsEn,
                warningsTe = warningsTe,
                evaluationMethod = "BOUNDED_ADAPTIVE_CIVIL_DATE_SCAN",
                analysisStepSeconds = moonReport.stepSeconds,
            ),
            methodNoteEn =
                "Scanned the full civil birth date (${civilHours}h in ${zoneId.id}) in ≤ ${moonReport.stepSeconds}s steps " +
                    "with conservative 16°/day lunar speed bound and 0.05° safety margin. Only demonstrably invariant values are shown.",
            methodNoteTe =
                "${zoneId.id} టైమ్‌జోన్‌లో పూర్తి తేదీని (${civilHours} గం.) ≤ ${moonReport.stepSeconds}సె. అడుగులతో " +
                    "పరిశీలించి నిశ్చితంగా స్థిరంగా ఉన్న విలువలను మాత్రమే చూపడం జరిగింది.",
        )
    }

    companion object {
        internal const val STATIONARY_SPEED_THRESHOLD_DEG_PER_DAY = 0.01
        private const val MEAN_NODE_SPEED_DEG_PER_DAY = -0.0529538
    }
}
