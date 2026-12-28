package com.example.astrology.compatibility

import com.example.astrology.kundali.BoundaryStability
import com.example.astrology.vedic.RashiClassification

/**
 * Optional, neutral, educational Kuja / Mangala Dosha classifier using the documented
 * South Indian Whole-Sign house convention (1, 2, 4, 7, 8, 12).
 *
 * Explicitly evaluates Lagna, Moon, and Venus frames separately:
 * - Lagna frame is UNAVAILABLE whenever birth time is unknown or Lagna is unstable.
 * - Never makes predictions of spouse death, divorce, infertility, hardship, or illness.
 * - Never suggests remedies, gemstones, or paid rituals.
 */
object KujaDoshaCalculator {

    fun evaluate(
        personA: PersonCompatibilityInputSummary,
        personB: PersonCompatibilityInputSummary,
        convention: KujaDoshaConvention = KujaDoshaConvention.SOUTH_INDIAN_1_2_4_7_8_12,
    ): KujaDoshaAssessment {
        val assessA = evaluatePerson(personA, convention)
        val assessB = evaluatePerson(personB, convention)

        val lagnaA = assessA.frames.first { it.frame == KujaDoshaFrame.LAGNA }.status
        val lagnaB = assessB.frames.first { it.frame == KujaDoshaFrame.LAGNA }.status

        val (sumEn, sumTe) = when {
            lagnaA == KujaDoshaStatus.UNAVAILABLE || lagnaB == KujaDoshaStatus.UNAVAILABLE ->
                "Lagna-based comparison is incomplete because one or both birth times/Lagnas are unavailable or uncertain. Moon and Venus reference frames are shown separately where stable." to
                    "ఒకటి లేదా రెండు జాతకాలలో లగ్నం అందుబాటులో లేకపోవడం లేదా అనిశ్చితంగా ఉండటం వల్ల లగ్న ఆధారిత పోలిక పూర్తిగా లేదు. స్థిరంగా ఉన్న చంద్ర, శుక్ర సూచనలు వేర్వేరుగా చూపబడ్డాయి."
            isActive(lagnaA) && isActive(lagnaB) ->
                "From Lagna, both charts place Mars in one of the traditional reference houses (1, 2, 4, 7, 8, 12). Informational observation only." to
                    "లగ్నం నుండి రెండు జాతకాలలోనూ కుజుడు సంప్రదాయ సూచిక భావాలలో (1, 2, 4, 7, 8, 12) ఉన్నాడు. ఇది కేవలం సమాచారం మాత్రమే."
            !isActive(lagnaA) && !isActive(lagnaB) ->
                "From Lagna, neither chart places Mars in houses 1, 2, 4, 7, 8, or 12 under the South Indian convention." to
                    "దక్షిణ భారత పద్ధతిలో లగ్నం నుండి ఏ జాతకంలోనూ కుజుడు 1, 2, 4, 7, 8, 12 భావాలలో లేడు."
            else ->
                "From Lagna, traditional Mars placement differs between the two charts under the South Indian 1/2/4/7/8/12 convention. Many families review Moon/Venus frames and traditional cancellations; this is a cultural classification, not a relationship verdict." to
                    "దక్షిణ భారత 1/2/4/7/8/12 పద్ధతిలో లగ్నం నుండి కుజ స్థానం భిన్నంగా ఉంది. ఇది కేవలం సంప్రదాయ వర్గీకరణ మాత్రమే, బంధ నిర్ణయం కాదు."
        }

        return KujaDoshaAssessment(
            ruleSource = CompatibilityRuleSet.KUJA_SOURCE,
            convention = convention,
            personA = assessA,
            personB = assessB,
            comparisonSummaryEn = sumEn,
            comparisonSummaryTe = sumTe,
            educationalNoteEn =
                "Educational reference only (${convention.labelEn}; note that many North Indian traditions omit the 2nd house). Traditional Kuja Dosha classifications are cultural conventions and do NOT predict harm, hardship, illness, separation, or longevity.",
            educationalNoteTe =
                "కేవలం విద్యాపరమైన సమాచారం మాత్రమే (${convention.labelTe}; అనేక ఉత్తర భారత సంప్రదాయాలు 2వ భావాన్ని కలపవు). ఇది కష్టాలు, అనారోగ్యం, విడిపోవడం లేదా ఆయుష్షును సూచించదు.",
        )
    }

    private fun evaluatePerson(
        person: PersonCompatibilityInputSummary,
        convention: KujaDoshaConvention,
    ): PersonKujaAssessment {
        val mars = person.marsRashi
        val jupiter = person.jupiterRashi
        val frames = listOf(
            evaluateFrame(
                frame = KujaDoshaFrame.LAGNA,
                refRashi = person.lagnaRashi,
                refStability = person.lagnaStability,
                marsRashi = mars,
                jupiterRashi = jupiter,
                convention = convention,
                missingReasonEn = "Lagna requires a confirmed, stable birth time and was withheld.",
                missingReasonTe = "లగ్నానికి స్థిరమైన జన్మ సమయం అవసరం; కాబట్టి అందుబాటులో లేదు.",
            ),
            evaluateFrame(
                frame = KujaDoshaFrame.MOON,
                refRashi = person.moonRashi,
                refStability = person.moonStability,
                marsRashi = mars,
                jupiterRashi = jupiter,
                convention = convention,
                missingReasonEn = "Moon sign is unavailable or uncertain across the birth window.",
                missingReasonTe = "జన్మ సమయంలో చంద్ర రాశి స్థిరంగా లేదు లేదా అందుబాటులో లేదు.",
            ),
            evaluateFrame(
                frame = KujaDoshaFrame.VENUS,
                refRashi = person.venusRashi,
                refStability = if (person.venusRashi != null) BoundaryStability.STABLE else BoundaryStability.UNAVAILABLE,
                marsRashi = mars,
                jupiterRashi = jupiter,
                convention = convention,
                missingReasonEn = "Venus sign is unavailable or unstable across the birth window.",
                missingReasonTe = "శుక్ర రాశి స్థిరంగా లేదు లేదా అందుబాటులో లేదు.",
            ),
        )
        return PersonKujaAssessment(
            profileId = person.profileId,
            displayLabel = person.displayLabel,
            frames = frames,
        )
    }

    private fun evaluateFrame(
        frame: KujaDoshaFrame,
        refRashi: RashiClassification?,
        refStability: BoundaryStability,
        marsRashi: RashiClassification?,
        jupiterRashi: RashiClassification?,
        convention: KujaDoshaConvention,
        missingReasonEn: String,
        missingReasonTe: String,
    ): KujaDoshaFrameResult {
        if (refRashi == null || marsRashi == null) {
            return KujaDoshaFrameResult(
                frame = frame,
                status = KujaDoshaStatus.UNAVAILABLE,
                marsHouse = null,
                referenceRashi = refRashi,
                marsRashi = marsRashi,
                reasonEn = missingReasonEn,
                reasonTe = missingReasonTe,
            )
        }
        if (refStability != BoundaryStability.STABLE) {
            return KujaDoshaFrameResult(
                frame = frame,
                status = KujaDoshaStatus.UNCERTAIN,
                marsHouse = null,
                referenceRashi = refRashi,
                marsRashi = marsRashi,
                reasonEn = "Reference sign (${frame.labelEn}) changes or sits near a boundary during the birth window.",
                reasonTe = "${frame.labelTe} సరిహద్దు వద్ద ఉన్నందున లేదా మారుతున్నందున అనిశ్చితంగా ఉంది.",
            )
        }

        val house = (((marsRashi.index - refRashi.index) % 12) + 12) % 12 + 1
        if (house !in convention.activeHouses) {
            return KujaDoshaFrameResult(
                frame = frame,
                status = KujaDoshaStatus.NOT_PRESENT,
                marsHouse = house,
                referenceRashi = refRashi,
                marsRashi = marsRashi,
                reasonEn = "Mars is in Whole-Sign house $house (${marsRashi.nameEn}) from ${refRashi.nameEn}, outside ${convention.activeHouses.sorted().joinToString("/")}.",
                reasonTe = "${refRashi.nameTe} నుండి కుజుడు ${house}వ భావంలో (${marsRashi.nameTe}) ఉన్నాడు; ఇది సంప్రదాయ సూచిక భావాల వెలుపల ఉంది.",
            )
        }

        val (cancelEn, cancelTe) = traditionalCancellations(marsRashi.index, jupiterRashi?.index)
        val status = if (cancelEn.isNotEmpty()) {
            KujaDoshaStatus.PRESENT_WITH_CANCELLATION_NOTE
        } else {
            KujaDoshaStatus.PRESENT
        }
        val northNoteEn = if (house == 2) " (Note: many North Indian traditions omit the 2nd house.)" else ""
        val northNoteTe = if (house == 2) " (గమనిక: అనేక ఉత్తర భారత సంప్రదాయాలు 2వ భావాన్ని కలపవు.)" else ""

        return KujaDoshaFrameResult(
            frame = frame,
            status = status,
            marsHouse = house,
            referenceRashi = refRashi,
            marsRashi = marsRashi,
            traditionalCancellationNotesEn = cancelEn,
            traditionalCancellationNotesTe = cancelTe,
            reasonEn = "Mars is in Whole-Sign house $house (${marsRashi.nameEn}) from ${refRashi.nameEn}$northNoteEn",
            reasonTe = "${refRashi.nameTe} నుండి కుజుడు ${house}వ భావంలో (${marsRashi.nameTe}) ఉన్నాడు$northNoteTe",
        )
    }

    private fun traditionalCancellations(marsIndex: Int, jupiterIndex: Int?): Pair<List<String>, List<String>> {
        val en = mutableListOf<String>()
        val te = mutableListOf<String>()
        if (marsIndex == 0 || marsIndex == 7) {
            en.add("Traditional note: Mars occupies its own sign (Aries/Scorpio).")
            te.add("సంప్రదాయ సూచన: కుజుడు స్వక్షేత్రంలో (మేషం/వృశ్చికం) ఉన్నాడు.")
        }
        if (marsIndex == 9) {
            en.add("Traditional note: Mars occupies its exaltation sign (Capricorn).")
            te.add("సంప్రదాయ సూచన: కుజుడు ఉచ్చ రాశిలో (మకరం) ఉన్నాడు.")
        }
        if (jupiterIndex != null) {
            val jupToMars = (((marsIndex - jupiterIndex) % 12) + 12) % 12 + 1
            if (jupToMars in setOf(1, 5, 7, 9)) {
                en.add("Traditional note: Jupiter conjoins or casts a Parashari Whole-Sign aspect (house $jupToMars) onto Mars.")
                te.add("సంప్రదాయ సూచన: గురుడు కుజుడితో కలవడం లేదా సంపూర్ణ రాశి దృష్టి ($jupToMars) కలిగి ఉన్నాడు.")
            }
        }
        return en to te
    }

    private fun isActive(status: KujaDoshaStatus): Boolean =
        status == KujaDoshaStatus.PRESENT || status == KujaDoshaStatus.PRESENT_WITH_CANCELLATION_NOTE
}
