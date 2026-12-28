package com.example.astrology.kundali

import com.example.astrology.birthprofile.BirthChartInput
import com.example.astrology.birthprofile.BirthTimeAccuracy
import com.example.astrology.birthprofile.CalculationReadiness
import com.example.astrology.vedic.BoundaryUncertainty
import com.example.astrology.vedic.NakshatraClassification
import com.example.astrology.vedic.RashiClassification
import com.example.data.model.Language
import java.time.Instant

/**
 * Traditional Navagraha identifiers.
 * RAHU and KETU are explicitly mathematical lunar nodes — NEVER physical planets.
 */
enum class GrahaId(
    val order: Int,
    val nameEn: String,
    val nameTe: String,
    val shortEn: String,
    val shortTe: String,
    val isPhysicalPlanet: Boolean,
) {
    SUN(1, "Sun (Surya)", "సూర్యుడు", "Su", "సూ", true),
    MOON(2, "Moon (Chandra)", "చంద్రుడు", "Mo", "చం", true),
    MARS(3, "Mars (Kuja)", "కుజుడు", "Ma", "కు", true),
    MERCURY(4, "Mercury (Budha)", "బుధుడు", "Me", "బు", true),
    JUPITER(5, "Jupiter (Guru)", "గురుడు", "Ju", "గు", true),
    VENUS(6, "Venus (Shukra)", "శుక్రుడు", "Ve", "శు", true),
    SATURN(7, "Saturn (Shani)", "శని", "Sa", "శ", true),
    RAHU(8, "Rahu (Mean Node)", "రాహువు (సగటు పాతం)", "Ra", "రా", false),
    KETU(9, "Ketu (Mean Node)", "కేతువు (సగటు పాతం)", "Ke", "కే", false);

    fun displayName(language: Language): String =
        if (language == Language.TELUGU) nameTe else nameEn

    fun shortLabel(language: Language): String =
        if (language == Language.TELUGU) shortTe else shortEn
}

enum class GrahaMotionStatus(
    val labelEn: String,
    val labelTe: String,
    val showRetrogradeMarker: Boolean,
) {
    DIRECT("Direct", "మార్గి", false),
    RETROGRADE("Retrograde", "వక్రం", true),
    STATIONARY("Stationary", "స్తంభన", false),
    MEAN_RETROGRADE_NODE("Mean Retrograde Node", "సగటు వక్ర పాతం", false);

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

/**
 * Full mathematical position and Vedic classification for a single Navagraha.
 */
data class GrahaPosition(
    val id: GrahaId,
    val tropicalLongitudeDeg: Double,
    val siderealLongitudeDeg: Double,
    val rashi: RashiClassification,
    val nakshatra: NakshatraClassification,
    val nakshatraLord: GrahaId,
    val speedDegPerDay: Double?,
    val motionStatus: GrahaMotionStatus,
    val boundaryUncertainty: BoundaryUncertainty,
    val methodMetadata: String,
) {
    val isRetrogradeForChart: Boolean
        get() = motionStatus.showRetrogradeMarker
}

/**
 * Traditional Nakshatra lords (Vimshottari 9-lord sequence cycling 3× across 27 Nakshatras).
 */
object NakshatraLords {
    private val CYCLE = listOf(
        GrahaId.KETU,
        GrahaId.VENUS,
        GrahaId.SUN,
        GrahaId.MOON,
        GrahaId.MARS,
        GrahaId.RAHU,
        GrahaId.JUPITER,
        GrahaId.SATURN,
        GrahaId.MERCURY,
    )

    fun lordForNakshatraNumber(nakshatraNumber: Int): GrahaId {
        require(nakshatraNumber in 1..27) { "Nakshatra number must be 1..27: $nakshatraNumber" }
        return CYCLE[(nakshatraNumber - 1) % CYCLE.size]
    }
}

sealed interface AscendantCalculationResult {
    data class Computed(
        val tropicalAscendantDeg: Double,
        val siderealAscendantDeg: Double,
        val rashi: RashiClassification,
        val nakshatra: NakshatraClassification,
        val nakshatraLord: GrahaId,
        val ramcDeg: Double,
        val obliquityDeg: Double,
        val gastHours: Double,
        val isHighLatitude: Boolean,
        val boundaryUncertainty: BoundaryUncertainty,
    ) : AscendantCalculationResult

    data class Undefined(
        val reasonEn: String,
        val reasonTe: String,
    ) : AscendantCalculationResult
}

/**
 * Foundational Whole-Sign House entry (NOT an unequal Bhava Chalit cusp system).
 */
data class WholeSignHouse(
    val houseNumber: Int, // 1..12
    val rashi: RashiClassification,
    val occupyingGrahas: List<GrahaId>,
)

/**
 * Conservative stability classification across an evaluated birth-time interval.
 * Never reports [STABLE] solely because a small number of samples agreed.
 */
enum class BoundaryStability(val labelEn: String, val labelTe: String) {
    STABLE("Stable", "స్థిరం"),
    CHANGES("Changes in window", "వ్యవధిలో మారుతుంది"),
    UNCERTAIN("Uncertain", "అనిశ్చితం"),
    UNAVAILABLE("Unavailable", "అందుబాటులో లేదు");

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

data class BoundaryTransition(
    val category: String, // "LAGNA", "MOON_RASHI", "MOON_NAKSHATRA", "MOON_PADA"
    val fromLabelEn: String,
    val toLabelEn: String,
    val fromLabelTe: String,
    val toLabelTe: String,
    val windowStartUtc: Instant,
    val windowEndUtc: Instant,
)

/**
 * Conservatively bounded stability assessment produced across the birth-time uncertainty interval.
 */
data class UncertaintyAssessment(
    val accuracyMode: BirthTimeAccuracy,
    val intervalStartUtc: Instant?,
    val intervalEndUtc: Instant?,
    val isLagnaStable: Boolean,
    val isMoonRashiStable: Boolean,
    val isMoonNakshatraStable: Boolean,
    val isMoonPadaStable: Boolean,
    val lagnaStability: BoundaryStability = if (isLagnaStable) BoundaryStability.STABLE else BoundaryStability.UNCERTAIN,
    val moonRashiStability: BoundaryStability = if (isMoonRashiStable) BoundaryStability.STABLE else BoundaryStability.UNCERTAIN,
    val moonNakshatraStability: BoundaryStability = if (isMoonNakshatraStable) BoundaryStability.STABLE else BoundaryStability.UNCERTAIN,
    val moonPadaStability: BoundaryStability = if (isMoonPadaStable) BoundaryStability.STABLE else BoundaryStability.UNCERTAIN,
    /** D9 Navamsa stability — tracked independently because D9 (3°20′) flips 9× faster than D1. */
    val d9LagnaStability: BoundaryStability = BoundaryStability.UNCERTAIN,
    val d9MoonStability: BoundaryStability = BoundaryStability.UNCERTAIN,
    val d9PlanetInstabilities: List<GrahaId> = emptyList(),
    val d9PlanetStabilities: Map<GrahaId, BoundaryStability> = emptyMap(),
    val d9PlanetMotionStatuses: Map<GrahaId, GrahaMotionStatus> = emptyMap(),
    val coordinateSensitiveD9Lagna: Boolean = false,
    val birthplaceUncertaintyRadiusKm: Double? = null,
    val candidateLagnaRashis: List<RashiClassification> = emptyList(),
    val candidateD9LagnaRashis: List<RashiClassification> = emptyList(),
    val candidateMoonRashis: List<RashiClassification> = emptyList(),
    val candidateD9MoonRashis: List<RashiClassification> = emptyList(),
    val candidateNakshatras: List<NakshatraClassification> = emptyList(),
    val candidatePadas: List<Int> = emptyList(),
    val detectedTransitions: List<BoundaryTransition> = emptyList(),
    val warningsEn: List<String> = emptyList(),
    val warningsTe: List<String> = emptyList(),
    val evaluationMethod: String = "BOUNDED_ADAPTIVE_INTERVAL_BISECTION",
    val analysisStepSeconds: Long = 0L,
) {
    val isDefiniteChart: Boolean
        get() = accuracyMode == BirthTimeAccuracy.EXACT &&
            lagnaStability == BoundaryStability.STABLE &&
            moonRashiStability == BoundaryStability.STABLE &&
            moonNakshatraStability == BoundaryStability.STABLE &&
            moonPadaStability == BoundaryStability.STABLE

    val isDefiniteD9Chart: Boolean
        get() = isDefiniteChart &&
            d9LagnaStability == BoundaryStability.STABLE &&
            d9MoonStability == BoundaryStability.STABLE &&
            d9PlanetInstabilities.isEmpty() &&
            !coordinateSensitiveD9Lagna

    val hasAnyInstability: Boolean
        get() = lagnaStability != BoundaryStability.STABLE ||
            moonRashiStability != BoundaryStability.STABLE ||
            moonNakshatraStability != BoundaryStability.STABLE ||
            moonPadaStability != BoundaryStability.STABLE ||
            d9LagnaStability != BoundaryStability.STABLE ||
            d9MoonStability != BoundaryStability.STABLE ||
            d9PlanetInstabilities.isNotEmpty() ||
            coordinateSensitiveD9Lagna
}

data class KundaliMethodInfo(
    val ephemerisEngine: String,
    val ayanamsaName: String,
    val ayanamsaDeg: Double,
    val ayanamsaPrecisionNoteEn: String,
    val ayanamsaPrecisionNoteTe: String,
    val nodeConvention: String = "MEAN (Meeus Ch. 47; Ketu = Rahu + 180°)",
    val houseSystem: String = "Whole-Sign, Equal (Asc Cusp), & Equal-Span Bhava Chalit (Sripati unavailable)",
    val navamsaRule: String = NavamsaCalculator.RULE_ID,
    val conventionVersion: String = CONVENTION_VERSION,
    val validationStatus: String = "PRELIMINARY — Printed IAE Lahiri table sign-off & Sripati unequal cusps remain pending",
) {
    companion object {
        const val CONVENTION_VERSION = "5b2e-v1"
    }
}

data class JanmaKundaliChart(
    val profileId: String,
    val input: BirthChartInput,
    val ascendant: AscendantCalculationResult,
    val grahas: List<GrahaPosition>,
    val wholeSignHouses: List<WholeSignHouse>, // Empty if Ascendant is undefined
    val navamsa: NavamsaChart,
    val bhavaAnalysis: BhavaAnalysis,
    val grahaDetails: List<AdvancedGrahaDetail>,
    val janmaRashi: RashiClassification,
    val janmaNakshatra: NakshatraClassification,
    val janmaNakshatraLord: GrahaId,
    val methodInfo: KundaliMethodInfo,
    val uncertainty: UncertaintyAssessment,
) {
    fun graha(id: GrahaId): GrahaPosition = grahas.first { it.id == id }
    fun grahasInRashi(rashiIndex: Int): List<GrahaPosition> =
        grahas.filter { it.rashi.index == rashiIndex }
}

/**
 * Safe partial summary allowed when birth time is [BirthTimeAccuracy.UNKNOWN].
 * Never fabricates noon or midnight, and omits Lagna & houses completely.
 */
data class UnknownTimeBirthSummary(
    val profileId: String,
    val localDateLabel: String,
    val timeZoneId: String,
    val stableMoonRashi: RashiClassification?,
    val stableMoonNakshatra: NakshatraClassification?,
    val stableMoonNakshatraLord: GrahaId?,
    val stableMoonPada: Int?,
    val uncertainty: UncertaintyAssessment,
    val methodNoteEn: String,
    val methodNoteTe: String,
)

sealed interface JanmaKundaliResult {
    data class FullChart(val chart: JanmaKundaliChart) : JanmaKundaliResult
    data class UnknownTimeSummary(val summary: UnknownTimeBirthSummary) : JanmaKundaliResult
    data class Blocked(val readiness: CalculationReadiness) : JanmaKundaliResult
}

object ResponsibleAstrologyNotice {
    const val NOTICE_EN =
        "Vedic astrology is a traditional belief system; its interpretations and predictions are not scientifically established. " +
            "This screen displays mathematical planetary positions and traditional chart geometry only — no predictions, " +
            "health/financial claims, fear-based dosha assertions, or paid remedies are generated."
    const val NOTICE_TE =
        "వైదిక జ్యోతిష్యం ఒక సంప్రదాయ విశ్వాస విధానం; దాని ఫలితాలు శాస్త్రీయంగా నిరూపితమైనవి కావు. " +
            "ఈ పేజీలో గణితపరమైన గ్రహ స్థానాలు మరియు సంప్రదాయ రాశి చక్రం మాత్రమే చూపబడతాయి — ఎలాంటి భవిష్యవాణి, " +
            "ఆరోగ్య/ఆర్థిక హామీలు, భయానక దోషాలు లేదా చెల్లింపు పరిహారాలు చూపబడవు."
}
