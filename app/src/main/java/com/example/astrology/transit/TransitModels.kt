package com.example.astrology.transit

import com.example.astrology.kundali.GrahaId
import com.example.astrology.kundali.GrahaMotionStatus
import com.example.astrology.vedic.NakshatraClassification
import com.example.astrology.vedic.RashiClassification
import com.example.data.model.Language
import java.time.Instant

enum class TransitReferenceFrame(val labelEn: String, val labelTe: String) {
    MOON_RELATIVE("From Moon Sign (Chandra Lagna)", "జన్మ రాశి నుండి"),
    LAGNA_RELATIVE("From Natal Lagna (Ascendant)", "జన్మ లగ్నం నుండి");

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

data class TransitGrahaPosition(
    val id: GrahaId,
    val tropicalLongitudeDeg: Double,
    val siderealLongitudeDeg: Double,
    val rashi: RashiClassification,
    val nakshatra: NakshatraClassification,
    val pada: Int,
    val motionStatus: GrahaMotionStatus,
    val speedDegPerDay: Double?,
    val natalRashi: RashiClassification? = null,
    /** Whole-Sign house counted from natal Lagna (1..12). Null when Lagna unavailable/uncertain. */
    val houseFromLagna: Int? = null,
    /** Whole-Sign house counted from Janma Rashi / Moon Sign (1..12). Null when Moon sign unavailable/uncertain. */
    val houseFromMoon: Int? = null,
)

enum class TransitEventType(val labelEn: String, val labelTe: String) {
    RASHI_INGRESS("Rashi Ingress", "రాశి ప్రవేశం"),
    NAKSHATRA_INGRESS("Nakshatra Ingress", "నక్షత్ర ప్రవేశం"),
    STATION_RETROGRADE("Turns Retrograde", "వక్ర ప్రారంభం"),
    STATION_DIRECT("Turns Direct", "మార్గి ప్రారంభం"),
    NODE_RASHI_INGRESS("Mean Node Sign Change", "సగటు పాత రాశి మార్పు");

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

enum class TransitTraversalKind(val labelEn: String, val labelTe: String) {
    NORMAL_FORWARD("Normal forward ingress", "సాధారణ మార్గి ప్రవేశం"),
    NORMAL_CYCLE_COMPLETION("Normal zodiac cycle completion", "సాధారణ రాశి చక్ర పునఃప్రవేశం"),
    RETROGRADE_REENTRY("Retrograde re-entry", "వక్ర పునఃప్రవేశం"),
    DIRECT_REENTRY_AFTER_RETROGRADE("Direct re-entry after retrograde", "వక్రం తర్వాత మార్గి పునఃప్రవేశం"),
    MEAN_NODE_REGRESSION("Normal mean lunar node regression", "సాధారణ సగటు పాత గతి");

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

data class TransitEvent(
    val grahaId: GrahaId,
    val eventType: TransitEventType,
    val instantUtc: Instant,
    val fromLabelEn: String,
    val toLabelEn: String,
    val fromLabelTe: String,
    val toLabelTe: String,
    val isRepeatedByRetrograde: Boolean = false,
    val traversalKind: TransitTraversalKind = TransitTraversalKind.NORMAL_FORWARD,
    val toleranceSeconds: Long,
)

/**
 * Neutral educational classification of Saturn's Whole-Sign position relative to Janma Rashi.
 * Strictly avoids predictions of loss, illness, death, job/marriage outcomes, or fear-based language.
 */
enum class SaturnTransitClassification(
    val labelEn: String,
    val labelTe: String,
    val descriptionEn: String,
    val descriptionTe: String,
) {
    NONE(
        labelEn = "Outside Sade Sati / Ashtama / Ardha Ashtama",
        labelTe = "ఏలినాటి / అష్టమ / అర్ధాష్టమ శని పరిధి వెలుపల",
        descriptionEn = "Saturn is currently not transiting the 12th, 1st, 2nd, 4th, or 8th Whole-Sign house from the natal Moon sign.",
        descriptionTe = "ప్రస్తుతం శని జన్మ రాశి నుండి 12, 1, 2, 4, లేదా 8వ సంపూర్ణ రాశి భావాలలో లేడు.",
    ),
    SADE_SATI_PHASE_1(
        labelEn = "Sade Sati — Rising Phase (12th from Moon)",
        labelTe = "ఏలినాటి శని — ప్రారంభ దశ (రాశి నుండి 12వ రాశి)",
        descriptionEn = "Traditional classification when Saturn transits the 12th sign from the natal Moon sign. This is a cultural astronomical marker, not a scientifically established prediction.",
        descriptionTe = "శని జన్మ రాశి నుండి 12వ రాశిలో సంచరించే సంప్రదాయ వర్గీకరణ. ఇది భయపడవలసిన అంశం లేదా శాస్త్రీయ భవిష్యవాణి కాదు.",
    ),
    SADE_SATI_PHASE_2(
        labelEn = "Sade Sati — Peak Phase (1st / Natal Moon Sign)",
        labelTe = "ఏలినాటి శని — మధ్య దశ (జన్మ రాశిపై)",
        descriptionEn = "Traditional classification when Saturn transits the same sign as the natal Moon. Presented strictly as informational tradition — no adverse life outcomes are predicted.",
        descriptionTe = "శని జన్మ రాశిలోనే సంచరించే సంప్రదాయ వర్గీకరణ. ఇది కేవలం సమాచారం మాత్రమే — ఎలాంటి చెడు ఫలితాల అంచనా కాదు.",
    ),
    SADE_SATI_PHASE_3(
        labelEn = "Sade Sati — Setting Phase (2nd from Moon)",
        labelTe = "ఏలినాటి శని — చివరి దశ (రాశి నుండి 2వ రాశి)",
        descriptionEn = "Traditional classification when Saturn transits the 2nd sign from the natal Moon sign. Educational reference only, without predictive claims.",
        descriptionTe = "శని జన్మ రాశి నుండి 2వ రాశిలో సంచరించే సంప్రదాయ వర్గీకరణ. కేవలం విద్యాపరమైన సమాచారం మాత్రమే.",
    ),
    ARDHA_ASHTAMA_SHANI(
        labelEn = "Ardha Ashtama Shani (4th from Moon)",
        labelTe = "అర్ధాష్టమ శని (రాశి నుండి 4వ రాశి)",
        descriptionEn = "Traditional classification when Saturn transits the 4th Whole-Sign house from the natal Moon sign. Informational only; no guaranteed events are implied.",
        descriptionTe = "శని జన్మ రాశి నుండి 4వ రాశిలో సంచరించే సంప్రదాయ వర్గీకరణ. ఇది భవిష్యవాణి కాదు.",
    ),
    ASHTAMA_SHANI(
        labelEn = "Ashtama Shani (8th from Moon)",
        labelTe = "అష్టమ శని (రాశి నుండి 8వ రాశి)",
        descriptionEn = "Traditional classification when Saturn transits the 8th Whole-Sign house from the natal Moon sign. Informational tradition only — not a prediction of loss or hardship.",
        descriptionTe = "శని జన్మ రాశి నుండి 8వ రాశిలో సంచరించే సంప్రదాయ వర్గీకరణ. ఎలాంటి నష్టం లేదా కష్టాల అంచనా కాదు.",
    );

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn

    fun description(language: Language): String =
        if (language == Language.TELUGU) descriptionTe else descriptionEn
}

data class TransitSnapshot(
    val referenceInstantUtc: Instant,
    val displayTimeZoneId: String,
    val ayanamsaDeg: Double,
    val grahas: List<TransitGrahaPosition>,
    val hasPersonalizedMoonMapping: Boolean,
    val hasPersonalizedLagnaMapping: Boolean,
    val saturnClassification: SaturnTransitClassification?,
    val mappingNoteEn: String,
    val mappingNoteTe: String,
    val conventionVersion: String = CONVENTION_VERSION,
) {
    companion object {
        const val CONVENTION_VERSION = "5b2f-transit-v1"
    }
}

sealed interface TransitEventSearchResult {
    data class Completed(
        val rangeStartUtc: Instant,
        val rangeEndUtc: Instant,
        val events: List<TransitEvent>,
        val maxToleranceSeconds: Long,
    ) : TransitEventSearchResult

    data object Cancelled : TransitEventSearchResult

    data class UnsupportedRange(val messageEn: String, val messageTe: String) : TransitEventSearchResult
}
