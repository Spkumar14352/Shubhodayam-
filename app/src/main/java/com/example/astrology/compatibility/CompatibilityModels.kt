package com.example.astrology.compatibility

import com.example.astrology.birthprofile.BirthTimeAccuracy
import com.example.astrology.birthprofile.CalculationReadiness
import com.example.astrology.kundali.BoundaryStability
import com.example.astrology.kundali.GrahaId
import com.example.astrology.vedic.NakshatraClassification
import com.example.astrology.vedic.RashiClassification
import com.example.data.model.Language
import java.time.Instant

/**
 * Explicit directional role selector for directional Ashtakoota / Dasa Porutham rules.
 * Defaults to [SHOW_BOTH_ORDERINGS] so the app NEVER infers bride/groom roles from names,
 * gender, or profile attributes.
 */
enum class CompatibilityRoleMode(val labelEn: String, val labelTe: String) {
    SHOW_BOTH_ORDERINGS(
        labelEn = "Show Both Orderings (Neutral)",
        labelTe = "రెండు క్రమాలను చూపు (తటస్థం)",
    ),
    PERSON_A_BRIDE_PERSON_B_GROOM(
        labelEn = "Person A (Bride) · Person B (Groom)",
        labelTe = "వ్యక్తి A (వధువు) · వ్యక్తి B (వరుడు)",
    ),
    PERSON_A_GROOM_PERSON_B_BRIDE(
        labelEn = "Person A (Groom) · Person B (Bride)",
        labelTe = "వ్యక్తి A (వరుడు) · వ్యక్తి B (వధువు)",
    );

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

enum class RuleVerificationStatus(val labelEn: String, val labelTe: String) {
    CODE_VERIFIED_AGAINST_TEXTBOOK("Verified vs classical text", "శాస్త్రీయ గ్రంథం ప్రకారం తనిఖీ చేయబడింది"),
    REGIONAL_VARIATION_EXISTS("Regional variation exists", "ప్రాంతీయ వ్యత్యాసాలు ఉన్నాయి"),
    PRELIMINARY_PENDING_IAE("Preliminary (IAE validation pending)", "ప్రాథమికం (IAE ధృవీకరణ పెండింగ్)");

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

data class RuleSourceMetadata(
    val id: String,
    val title: String,
    val editionOrVersion: String,
    val traditionConvention: String,
    val referenceUrl: String,
    val licenceOrAttribution: String,
    val regionalVariationNoteEn: String,
    val regionalVariationNoteTe: String,
    val verificationStatus: RuleVerificationStatus,
)

enum class KootaId(
    val labelEn: String,
    val labelTe: String,
    val maxScore: Double,
    val isDirectional: Boolean,
    val dependsOnDegreeInsideSign: Boolean = false,
) {
    VARNA("Varna", "వర్ణం", 1.0, isDirectional = true),
    VASHYA("Vashya", "వశ్యం", 2.0, isDirectional = false, dependsOnDegreeInsideSign = true),
    TARA("Tara", "తార", 3.0, isDirectional = false),
    YONI("Yoni", "యోని", 4.0, isDirectional = false),
    GRAHA_MAITRI("Graha Maitri", "గ్రహ మైత్రి", 5.0, isDirectional = false),
    GANA("Gana", "గణం", 6.0, isDirectional = true),
    BHAKOOT("Bhakoot", "భకూట్", 7.0, isDirectional = false),
    NADI("Nadi", "నాడి", 8.0, isDirectional = false);

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn

    companion object {
        const val TOTAL_MAX_SCORE = 36.0
    }
}

enum class CompatibilityFactorStatus(val labelEn: String, val labelTe: String) {
    COMPUTED("Computed", "గణించబడింది"),
    UNCERTAIN_RANGE("Uncertain range", "అనిశ్చిత పరిధి"),
    UNAVAILABLE("Unavailable", "అందుబాటులో లేదు");

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

data class KootaResult(
    val id: KootaId,
    val status: CompatibilityFactorStatus,
    val nominalScore: Double?,
    val minScore: Double?,
    val maxScore: Double?,
    val factorA: String,
    val factorB: String,
    val explanationEn: String,
    val explanationTe: String,
    val exceptionOrSafeguardNoteEn: String? = null,
    val exceptionOrSafeguardNoteTe: String? = null,
) {
    val variesAcrossCandidates: Boolean
        get() = minScore != null && maxScore != null && minScore != maxScore
}

enum class AshtakootaCompletenessStatus(val labelEn: String, val labelTe: String) {
    COMPLETE("Complete", "సంపూర్ణం"),
    PARTIAL("Partial (stable Rashi factors only)", "పాక్షికం (స్థిర రాశి అంశాలు మాత్రమే)"),
    UNAVAILABLE("Unavailable", "అందుబాటులో లేదు");

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

/**
 * Single directional evaluation of Ashtakoota (36-point maximum).
 * When any Koota is [CompatibilityFactorStatus.UNAVAILABLE], [completeNominalTotal] is null and
 * [availableScoreSum] holds only the sum of computed Kootas — NEVER inflated to /36.
 */
data class AshtakootaEvaluation(
    val orderingLabelEn: String,
    val orderingLabelTe: String,
    val kootas: List<KootaResult>,
    val computedMaxPossible: Double,
    val availableScoreSum: Double,
    val isComplete: Boolean,
    val minTotalScore: Double?,
    val maxTotalScore: Double?,
    val hasUncertaintyRange: Boolean,
    val ruleSetId: String,
    val completenessStatus: AshtakootaCompletenessStatus = when {
        isComplete -> AshtakootaCompletenessStatus.COMPLETE
        kootas.any { it.status != CompatibilityFactorStatus.UNAVAILABLE } -> AshtakootaCompletenessStatus.PARTIAL
        else -> AshtakootaCompletenessStatus.UNAVAILABLE
    },
) {
    /** Exact /36 total when complete and single-valued, null otherwise. */
    val completeNominalTotal: Double?
        get() = if (isComplete && !hasUncertaintyRange) availableScoreSum else null
}

data class AshtakootaResult(
    val ruleSource: RuleSourceMetadata,
    val roleMode: CompatibilityRoleMode,
    val primaryEvaluation: AshtakootaEvaluation,
    /** Non-null when [roleMode] is [CompatibilityRoleMode.SHOW_BOTH_ORDERINGS]. */
    val reverseEvaluation: AshtakootaEvaluation? = null,
    val varnaSafeguardEn: String,
    val varnaSafeguardTe: String,
)

enum class RegionalFactorId(val labelEn: String, val labelTe: String) {
    DINA_TARA("Dina / Tara Porutham", "దిన / తార పొంతన"),
    GANA("Gana Porutham", "గణ పొంతన"),
    MAHENDRA("Mahendra Porutham", "మహేంద్ర పొంతన"),
    STREE_DEERGHA("Stree Deergha Porutham", "స్త్రీ దీర్ఘ పొంతన"),
    YONI("Yoni Porutham", "యోని పొంతన"),
    RASHI("Rashi Porutham", "రాశి పొంతన"),
    RASHI_ADHIPATI("Rashi Adhipati Porutham", "రాశి అధిపతి పొంతన"),
    VASHYA("Vashya Porutham", "వశ్య పొంతన"),
    RAJJU("Rajju Porutham", "రజ్జు పొంతన"),
    VEDHA("Vedha Porutham", "వేధ పొంతన");

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

enum class RegionalMatchStatus(val labelEn: String, val labelTe: String) {
    MATCH("Match", "అనుకూలం"),
    MODERATE("Moderate / Partial", "మధ్యమం / పాక్షికం"),
    DIFFERENT_OR_NOT_MATCHED("Traditional non-match", "సంప్రదాయ అసంగతి"),
    UNCERTAIN("Uncertain", "అనిశ్చితం"),
    UNAVAILABLE("Unavailable", "అందుబాటులో లేదు");

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

data class RegionalFactorResult(
    val id: RegionalFactorId,
    val status: RegionalMatchStatus,
    val detailA: String,
    val detailB: String,
    val explanationEn: String,
    val explanationTe: String,
    val variationNoteEn: String? = null,
    val variationNoteTe: String? = null,
)

data class RegionalMatchingResult(
    val ruleSource: RuleSourceMetadata,
    val factors: List<RegionalFactorResult>,
    val reverseOrderingFactors: List<RegionalFactorResult>? = null,
    val matchedCount: Int,
    val evaluatedCount: Int,
    val totalFactorCount: Int = RegionalFactorId.entries.size,
    val disclaimerEn: String,
    val disclaimerTe: String,
)

enum class KujaDoshaConvention(val id: String, val labelEn: String, val labelTe: String, val activeHouses: Set<Int>) {
    SOUTH_INDIAN_1_2_4_7_8_12(
        id = "SOUTH_INDIAN_1_2_4_7_8_12",
        labelEn = "South Indian (Houses 1, 2, 4, 7, 8, 12)",
        labelTe = "దక్షిణ భారత పద్ధతి (1, 2, 4, 7, 8, 12 భావాలు)",
        activeHouses = setOf(1, 2, 4, 7, 8, 12),
    );

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

enum class KujaDoshaFrame(val labelEn: String, val labelTe: String) {
    LAGNA("From Lagna (Ascendant)", "లగ్నం నుండి"),
    MOON("From Moon Sign (Janma Rashi)", "చంద్ర రాశి నుండి"),
    VENUS("From Venus (Shukra)", "శుక్రుని నుండి");

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

enum class KujaDoshaStatus(val labelEn: String, val labelTe: String) {
    PRESENT("Traditionally present", "సంప్రదాయపరంగా ఉంది"),
    NOT_PRESENT("Not present", "లేదు"),
    PRESENT_WITH_CANCELLATION_NOTE("Present (traditional cancellation noted)", "ఉంది (సంప్రదాయ పరిహార సూచనతో)"),
    UNCERTAIN("Uncertain (boundary/time)", "అనిశ్చితం (సరిహద్దు/సమయం)"),
    UNAVAILABLE("Unavailable", "అందుబాటులో లేదు");

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

data class KujaDoshaFrameResult(
    val frame: KujaDoshaFrame,
    val status: KujaDoshaStatus,
    val marsHouse: Int?,
    val referenceRashi: RashiClassification?,
    val marsRashi: RashiClassification?,
    val traditionalCancellationNotesEn: List<String> = emptyList(),
    val traditionalCancellationNotesTe: List<String> = emptyList(),
    val reasonEn: String,
    val reasonTe: String,
)

data class PersonKujaAssessment(
    val profileId: String,
    val displayLabel: String,
    val frames: List<KujaDoshaFrameResult>,
)

data class KujaDoshaAssessment(
    val ruleSource: RuleSourceMetadata,
    val convention: KujaDoshaConvention,
    val personA: PersonKujaAssessment,
    val personB: PersonKujaAssessment,
    val comparisonSummaryEn: String,
    val comparisonSummaryTe: String,
    val educationalNoteEn: String,
    val educationalNoteTe: String,
)

data class CompatibilityCandidate(
    val rashi: RashiClassification,
    val nakshatra: NakshatraClassification,
    val vashyaGroup: VashyaGroup,
)

enum class VashyaGroup(val labelEn: String, val labelTe: String) {
    CHATUSHPADA("Chatushpada (Quadruped)", "చతుష్పాద"),
    MANAVA("Manava (Human)", "మానవ"),
    JALACHARA("Jalachara (Aquatic)", "జలచర"),
    VANACHARA("Vanachara (Forest/Leo)", "వనచర"),
    KEETA("Keeta (Scorpio)", "కీట");

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

data class PersonCompatibilityInputSummary(
    val profileId: String,
    val displayLabel: String,
    val birthDateIso: String,
    val timeZoneId: String,
    val birthTimeAccuracy: BirthTimeAccuracy,
    val moonRashi: RashiClassification?,
    val moonNakshatra: NakshatraClassification?,
    val moonStability: BoundaryStability,
    val nakshatraStability: BoundaryStability,
    val lagnaRashi: RashiClassification?,
    val lagnaStability: BoundaryStability,
    val candidates: List<CompatibilityCandidate>,
    val moonSiderealLongitudeDeg: Double?,
    val venusRashi: RashiClassification?,
    val marsRashi: RashiClassification?,
    val jupiterRashi: RashiClassification?,
    val isPreliminaryLahiri: Boolean = true,
    val warningsEn: List<String> = emptyList(),
    val warningsTe: List<String> = emptyList(),
)

data class ResponsibleMarriageNotice(
    val titleEn: String = "Cultural Tradition & Responsible Guidance",
    val titleTe: String = "సాంస్కృతిక సంప్రదాయం & బాధ్యతాయుత మార్గదర్శనం",
    val bodyEn: String =
        "Astrological marriage matching is a traditional cultural practice, not a scientifically validated measure of relationship compatibility or future outcomes. Mutual respect, consent, shared values, open communication, and trust remain the foundation of any partnership.",
    val bodyTe: String =
        "వివాహ పొంతన ఒక సంప్రదాయ సాంస్కృతిక విధానం మాత్రమే; ఇది శాస్త్రీయంగా నిరూపితమైన అనుకూలత కొలమానం లేదా భవిష్యవాణి కాదు. పరస్పర గౌరవం, అంగీకారం, సమాన విలువలు, స్పష్టమైన సంభాషణ మరియు నమ్మకం ఏ బంధానికైనా అసలైన పునాదులు.",
)

data class CompatibilityComputationResult(
    val computedAtUtc: Instant,
    val roleMode: CompatibilityRoleMode,
    val personA: PersonCompatibilityInputSummary,
    val personB: PersonCompatibilityInputSummary,
    val ashtakoota: AshtakootaResult,
    val regionalMatching: RegionalMatchingResult?,
    val kujaDosha: KujaDoshaAssessment?,
    val responsibleNotice: ResponsibleMarriageNotice = ResponsibleMarriageNotice(),
    val isPreliminaryLahiri: Boolean = true,
    val conventionVersion: String = CONVENTION_VERSION,
) {
    companion object {
        const val CONVENTION_VERSION = "5b2f-compat-v1"
        const val MINIMUM_ADULT_AGE_YEARS = 18L
    }
}

sealed interface CompatibilityResult {
    data class Computed(val data: CompatibilityComputationResult) : CompatibilityResult

    data class Blocked(
        val reasonCode: String,
        val messageEn: String,
        val messageTe: String,
        val readinessA: CalculationReadiness? = null,
        val readinessB: CalculationReadiness? = null,
    ) : CompatibilityResult
}

internal data class GrahaSignContext(
    val marsRashi: RashiClassification?,
    val venusRashi: RashiClassification?,
    val jupiterRashi: RashiClassification?,
    val lagnaRashi: RashiClassification?,
    val moonRashi: RashiClassification?,
    val lagnaStability: BoundaryStability,
    val moonStability: BoundaryStability,
    val lords: Map<GrahaId, RashiClassification> = emptyMap(),
)
