package com.example.astrology.compatibility

import com.example.astrology.kundali.GrahaClassificationTable

/**
 * Computes Ashtakoota (8-Koota, 36-point maximum) evaluations over single pairs or
 * conservative candidate sets arising from approximate/unknown birth times or Ayanamsa margins.
 *
 * Guarantees:
 * - Never inflates or normalizes incomplete scores into /36.
 * - Never invents a bride/groom role; defaults to showing both orderings neutrally.
 * - Always attaches the Varna cultural safeguard.
 */
object AshtakootaCalculator {

    fun evaluate(
        personA: PersonCompatibilityInputSummary,
        personB: PersonCompatibilityInputSummary,
        roleMode: CompatibilityRoleMode,
    ): AshtakootaResult {
        val primary = when (roleMode) {
            CompatibilityRoleMode.PERSON_A_GROOM_PERSON_B_BRIDE -> evaluateOrdered(
                bride = personB,
                groom = personA,
                labelEn = "${personB.displayLabel} (Bride) · ${personA.displayLabel} (Groom)",
                labelTe = "${personB.displayLabel} (వధువు) · ${personA.displayLabel} (వరుడు)",
            )
            CompatibilityRoleMode.PERSON_A_BRIDE_PERSON_B_GROOM -> evaluateOrdered(
                bride = personA,
                groom = personB,
                labelEn = "${personA.displayLabel} (Bride) · ${personB.displayLabel} (Groom)",
                labelTe = "${personA.displayLabel} (వధువు) · ${personB.displayLabel} (వరుడు)",
            )
            CompatibilityRoleMode.SHOW_BOTH_ORDERINGS -> evaluateOrdered(
                bride = personA,
                groom = personB,
                labelEn = "Order 1: ${personA.displayLabel} → ${personB.displayLabel}",
                labelTe = "క్రమం 1: ${personA.displayLabel} → ${personB.displayLabel}",
            )
        }

        val reverse = if (roleMode == CompatibilityRoleMode.SHOW_BOTH_ORDERINGS) {
            evaluateOrdered(
                bride = personB,
                groom = personA,
                labelEn = "Order 2: ${personB.displayLabel} → ${personA.displayLabel}",
                labelTe = "క్రమం 2: ${personB.displayLabel} → ${personA.displayLabel}",
            )
        } else {
            null
        }

        return AshtakootaResult(
            ruleSource = CompatibilityRuleSet.ASHTAKOOTA_SOURCE,
            roleMode = roleMode,
            primaryEvaluation = primary,
            reverseEvaluation = reverse,
            varnaSafeguardEn = CompatibilityRuleSet.VARNA_SAFEGUARD_EN,
            varnaSafeguardTe = CompatibilityRuleSet.VARNA_SAFEGUARD_TE,
        )
    }

    /** Computes exact single-pair Ashtakoota score for deterministic fixture verification. */
    fun evaluateExactPair(
        brideRashiIndex: Int,
        brideNakNumber: Int,
        brideVashya: VashyaGroup,
        groomRashiIndex: Int,
        groomNakNumber: Int,
        groomVashya: VashyaGroup,
    ): Map<KootaId, Double> = mapOf(
        KootaId.VARNA to CompatibilityRuleSet.varnaScore(brideRashiIndex, groomRashiIndex),
        KootaId.VASHYA to CompatibilityRuleSet.vashyaScore(brideVashya, groomVashya),
        KootaId.TARA to CompatibilityRuleSet.taraScore(brideNakNumber, groomNakNumber),
        KootaId.YONI to CompatibilityRuleSet.yoniScore(brideNakNumber, groomNakNumber),
        KootaId.GRAHA_MAITRI to CompatibilityRuleSet.grahaMaitriScore(brideRashiIndex, groomRashiIndex),
        KootaId.GANA to CompatibilityRuleSet.ganaScore(brideNakNumber, groomNakNumber),
        KootaId.BHAKOOT to CompatibilityRuleSet.bhakootScore(brideRashiIndex, groomRashiIndex),
        KootaId.NADI to CompatibilityRuleSet.nadiScore(brideNakNumber, groomNakNumber),
    )

    private fun evaluateOrdered(
        bride: PersonCompatibilityInputSummary,
        groom: PersonCompatibilityInputSummary,
        labelEn: String,
        labelTe: String,
    ): AshtakootaEvaluation {
        val candsA = bride.candidates
        val candsB = groom.candidates

        val kootas = KootaId.entries.map { id ->
            computeKoota(id, bride, groom)
        }

        val computedKootas = kootas.filter { it.status != CompatibilityFactorStatus.UNAVAILABLE }
        val isComplete = computedKootas.size == KootaId.entries.size
        val computedMax = computedKootas.sumOf { it.id.maxScore }
        val nominalSum = computedKootas.sumOf { it.nominalScore ?: 0.0 }

        var minTotal: Double? = null
        var maxTotal: Double? = null
        var anyRange = false

        if (isComplete && candsA.isNotEmpty() && candsB.isNotEmpty()) {
            var lo = Double.POSITIVE_INFINITY
            var hi = Double.NEGATIVE_INFINITY
            for (ca in candsA) {
                for (cb in candsB) {
                    val sum = evaluateExactPair(
                        brideRashiIndex = ca.rashi.index,
                        brideNakNumber = ca.nakshatra.number,
                        brideVashya = ca.vashyaGroup,
                        groomRashiIndex = cb.rashi.index,
                        groomNakNumber = cb.nakshatra.number,
                        groomVashya = cb.vashyaGroup,
                    ).values.sum()
                    if (sum < lo) lo = sum
                    if (sum > hi) hi = sum
                }
            }
            minTotal = lo
            maxTotal = hi
            anyRange = lo != hi || kootas.any { it.variesAcrossCandidates }
        } else if (computedKootas.isNotEmpty()) {
            minTotal = computedKootas.sumOf { it.minScore ?: 0.0 }
            maxTotal = computedKootas.sumOf { it.maxScore ?: 0.0 }
            anyRange = computedKootas.any { it.variesAcrossCandidates }
        }

        val completeness = when {
            isComplete -> AshtakootaCompletenessStatus.COMPLETE
            computedKootas.isNotEmpty() -> AshtakootaCompletenessStatus.PARTIAL
            else -> AshtakootaCompletenessStatus.UNAVAILABLE
        }

        return AshtakootaEvaluation(
            orderingLabelEn = labelEn,
            orderingLabelTe = labelTe,
            kootas = kootas,
            computedMaxPossible = computedMax,
            availableScoreSum = nominalSum,
            isComplete = isComplete,
            minTotalScore = minTotal,
            maxTotalScore = maxTotal,
            hasUncertaintyRange = anyRange,
            ruleSetId = CompatibilityRuleSet.ASHTAKOOTA_RULE_ID,
            completenessStatus = completeness,
        )
    }

    private fun computeKoota(
        id: KootaId,
        personA: PersonCompatibilityInputSummary,
        personB: PersonCompatibilityInputSummary,
    ): KootaResult {
        val candsA = personA.candidates
        val candsB = personB.candidates

        // If full Nakshatra+Rashi candidates are missing for either person, legitimately retain
        // ONLY factors whose required inputs are strictly stable (Rashi-only + non-dual Vashya).
        if (candsA.isEmpty() || candsB.isEmpty()) {
            val rA = personA.moonRashi?.takeIf { personA.moonStability == com.example.astrology.kundali.BoundaryStability.STABLE }
            val rB = personB.moonRashi?.takeIf { personB.moonStability == com.example.astrology.kundali.BoundaryStability.STABLE }
            val rashiOnlyAllowed = id == KootaId.VARNA || id == KootaId.GRAHA_MAITRI || id == KootaId.BHAKOOT
            val nonDualVashyaAllowed = id == KootaId.VASHYA &&
                rA != null && rB != null &&
                !CompatibilityRuleSet.isDualVashyaSign(rA.index) &&
                !CompatibilityRuleSet.isDualVashyaSign(rB.index)

            if (rA != null && rB != null && (rashiOnlyAllowed || nonDualVashyaAllowed)) {
                val score = when (id) {
                    KootaId.VARNA -> CompatibilityRuleSet.varnaScore(rA.index, rB.index)
                    KootaId.GRAHA_MAITRI -> CompatibilityRuleSet.grahaMaitriScore(rA.index, rB.index)
                    KootaId.BHAKOOT -> CompatibilityRuleSet.bhakootScore(rA.index, rB.index)
                    KootaId.VASHYA -> CompatibilityRuleSet.vashyaScore(
                        CompatibilityRuleSet.vashyaGroupForRashiSimplified(rA.index),
                        CompatibilityRuleSet.vashyaGroupForRashiSimplified(rB.index),
                    )
                    else -> return unavailableKoota(id)
                }
                val (fA, fB) = when (id) {
                    KootaId.VARNA -> CompatibilityRuleSet.varnaForRashi(rA.index).labelEn to
                        CompatibilityRuleSet.varnaForRashi(rB.index).labelEn
                    KootaId.GRAHA_MAITRI -> GrahaClassificationTable.rashiLord(rA.index).nameEn to
                        GrahaClassificationTable.rashiLord(rB.index).nameEn
                    KootaId.BHAKOOT -> rA.nameEn to rB.nameEn
                    KootaId.VASHYA -> CompatibilityRuleSet.vashyaGroupForRashiSimplified(rA.index).labelEn to
                        CompatibilityRuleSet.vashyaGroupForRashiSimplified(rB.index).labelEn
                    else -> rA.nameEn to rB.nameEn
                }
                val (noteEn, noteTe) = safeguardOrException(id, score, score)
                return KootaResult(
                    id = id,
                    status = CompatibilityFactorStatus.COMPUTED,
                    nominalScore = score,
                    minScore = score,
                    maxScore = score,
                    factorA = fA,
                    factorB = fB,
                    explanationEn = "Computed from stable Moon sign (${rA.nameEn} & ${rB.nameEn}) even though Nakshatra is unavailable: ${formatPts(score)} / ${formatPts(id.maxScore)}.",
                    explanationTe = "నక్షత్రం అనిశ్చితంగా ఉన్నా స్థిర చంద్ర రాశుల (${rA.nameTe} & ${rB.nameTe}) ఆధారంగా గణించబడింది: ${formatPts(score)} / ${formatPts(id.maxScore)}.",
                    exceptionOrSafeguardNoteEn = noteEn,
                    exceptionOrSafeguardNoteTe = noteTe,
                )
            }
            return unavailableKoota(id)
        }

        val scores = linkedSetOf<Double>()
        for (a in candsA) {
            for (b in candsB) {
                val s = when (id) {
                    KootaId.VARNA -> CompatibilityRuleSet.varnaScore(a.rashi.index, b.rashi.index)
                    KootaId.VASHYA -> CompatibilityRuleSet.vashyaScore(a.vashyaGroup, b.vashyaGroup)
                    KootaId.TARA -> CompatibilityRuleSet.taraScore(a.nakshatra.number, b.nakshatra.number)
                    KootaId.YONI -> CompatibilityRuleSet.yoniScore(a.nakshatra.number, b.nakshatra.number)
                    KootaId.GRAHA_MAITRI -> CompatibilityRuleSet.grahaMaitriScore(a.rashi.index, b.rashi.index)
                    KootaId.GANA -> CompatibilityRuleSet.ganaScore(a.nakshatra.number, b.nakshatra.number)
                    KootaId.BHAKOOT -> CompatibilityRuleSet.bhakootScore(a.rashi.index, b.rashi.index)
                    KootaId.NADI -> CompatibilityRuleSet.nadiScore(a.nakshatra.number, b.nakshatra.number)
                }
                scores.add(s)
            }
        }

        val lo = scores.min()
        val hi = scores.max()
        val isStable = lo == hi && candsA.size == 1 && candsB.size == 1
        val status = if (lo == hi) CompatibilityFactorStatus.COMPUTED else CompatibilityFactorStatus.UNCERTAIN_RANGE
        val sampleA = candsA.first()
        val sampleB = candsB.first()
        val (fA, fB) = describeFactors(id, candsA, candsB)
        val (exEn, exTe) = buildExplanation(id, sampleA, sampleB, lo, hi, isStable)
        val (noteEn, noteTe) = safeguardOrException(id, lo, hi)

        return KootaResult(
            id = id,
            status = status,
            nominalScore = if (lo == hi) lo else null,
            minScore = lo,
            maxScore = hi,
            factorA = fA,
            factorB = fB,
            explanationEn = exEn,
            explanationTe = exTe,
            exceptionOrSafeguardNoteEn = noteEn,
            exceptionOrSafeguardNoteTe = noteTe,
        )
    }

    private fun describeFactors(
        id: KootaId,
        candsA: List<CompatibilityCandidate>,
        candsB: List<CompatibilityCandidate>,
    ): Pair<String, String> {
        fun fmt(list: List<CompatibilityCandidate>, map: (CompatibilityCandidate) -> String): String =
            list.map(map).distinct().joinToString(" / ")
        return when (id) {
            KootaId.VARNA -> fmt(candsA) { CompatibilityRuleSet.varnaForRashi(it.rashi.index).labelEn } to
                fmt(candsB) { CompatibilityRuleSet.varnaForRashi(it.rashi.index).labelEn }
            KootaId.VASHYA -> fmt(candsA) { it.vashyaGroup.labelEn } to
                fmt(candsB) { it.vashyaGroup.labelEn }
            KootaId.TARA -> fmt(candsA) { it.nakshatra.nameEn } to
                fmt(candsB) { it.nakshatra.nameEn }
            KootaId.YONI -> fmt(candsA) { CompatibilityRuleSet.yoniForNakshatra(it.nakshatra.number).labelEn } to
                fmt(candsB) { CompatibilityRuleSet.yoniForNakshatra(it.nakshatra.number).labelEn }
            KootaId.GRAHA_MAITRI -> fmt(candsA) { GrahaClassificationTable.rashiLord(it.rashi.index).nameEn } to
                fmt(candsB) { GrahaClassificationTable.rashiLord(it.rashi.index).nameEn }
            KootaId.GANA -> fmt(candsA) { CompatibilityRuleSet.ganaForNakshatra(it.nakshatra.number).labelEn } to
                fmt(candsB) { CompatibilityRuleSet.ganaForNakshatra(it.nakshatra.number).labelEn }
            KootaId.BHAKOOT -> fmt(candsA) { it.rashi.nameEn } to
                fmt(candsB) { it.rashi.nameEn }
            KootaId.NADI -> fmt(candsA) { CompatibilityRuleSet.nadiForNakshatra(it.nakshatra.number).labelEn } to
                fmt(candsB) { CompatibilityRuleSet.nadiForNakshatra(it.nakshatra.number).labelEn }
        }
    }

    private fun buildExplanation(
        id: KootaId,
        a: CompatibilityCandidate,
        b: CompatibilityCandidate,
        lo: Double,
        hi: Double,
        isStable: Boolean,
    ): Pair<String, String> {
        if (lo != hi) {
            return "Score varies between ${formatPts(lo)} and ${formatPts(hi)} (of ${formatPts(id.maxScore)}) across candidate birth-time / Ayanamsa positions." to
                "అనిశ్చిత సమయం లేదా అయనాంశ తేడాల వల్ల స్కోరు ${formatPts(lo)} నుండి ${formatPts(hi)} వరకు మారవచ్చు (గరిష్టం ${formatPts(id.maxScore)})."
        }
        val suffixEn = if (!isStable) " (stable across all candidate positions)." else "."
        val suffixTe = if (!isStable) " (అన్ని సాధ్యమైన స్థానాలలో స్థిరంగా ఉంది)." else "."
        return when (id) {
            KootaId.VARNA ->
                "Traditional sign-element rank comparison scores ${formatPts(lo)} / 1$suffixEn" to
                    "సంప్రదాయ రాశి-తత్త్వ వర్గీకరణ ప్రకారం ${formatPts(lo)} / 1 పాయింట్లు$suffixTe"
            KootaId.VASHYA ->
                "Traditional Vashya group pairing (${a.vashyaGroup.labelEn} & ${b.vashyaGroup.labelEn}) scores ${formatPts(lo)} / 2$suffixEn" to
                    "సంప్రదాయ వశ్య వర్గ పొంతన (${a.vashyaGroup.labelTe} & ${b.vashyaGroup.labelTe}): ${formatPts(lo)} / 2$suffixTe"
            KootaId.TARA -> {
                val tAB = CompatibilityRuleSet.taraRemainder(a.nakshatra.number, b.nakshatra.number)
                val tBA = CompatibilityRuleSet.taraRemainder(b.nakshatra.number, a.nakshatra.number)
                "Tara counts: ${CompatibilityRuleSet.TARA_NAMES_EN[tAB]} ($tAB) & ${CompatibilityRuleSet.TARA_NAMES_EN[tBA]} ($tBA) → ${formatPts(lo)} / 3$suffixEn" to
                    "తార గణన: ${CompatibilityRuleSet.TARA_NAMES_TE[tAB]} ($tAB) & ${CompatibilityRuleSet.TARA_NAMES_TE[tBA]} ($tBA) → ${formatPts(lo)} / 3$suffixTe"
            }
            KootaId.YONI ->
                "Classical Yoni table pairing scores ${formatPts(lo)} / 4$suffixEn" to
                    "సంప్రదాయ యోని పట్టిక ప్రకారం ${formatPts(lo)} / 4 పాయింట్లు$suffixTe"
            KootaId.GRAHA_MAITRI ->
                "Natural friendship (Naisargika Maitri) between Moon-sign lords scores ${formatPts(lo)} / 5$suffixEn" to
                    "చంద్ర రాశ్యాధిపతుల నైసర్గిక మైత్రి ప్రకారం ${formatPts(lo)} / 5 పాయింట్లు$suffixTe"
            KootaId.GANA ->
                "Directional Muhurta Chintamani Gana pairing scores ${formatPts(lo)} / 6$suffixEn" to
                    "సంప్రదాయ ముహూర్త చింతామణి గణ పొంతన ప్రకారం ${formatPts(lo)} / 6 పాయింట్లు$suffixTe"
            KootaId.BHAKOOT -> {
                val (p, q) = CompatibilityRuleSet.bhakootOffset(a.rashi.index, b.rashi.index)
                "Moon-sign relative distance is $p/$q → ${formatPts(lo)} / 7$suffixEn" to
                    "చంద్ర రాశుల మధ్య సంప్రదాయ దూరం $p/$q → ${formatPts(lo)} / 7$suffixTe"
            }
            KootaId.NADI ->
                if (lo == 8.0) {
                    "Different Nadi groups → 8 / 8$suffixEn" to "భిన్న నాడులు → 8 / 8$suffixTe"
                } else {
                    "Same Nadi group → 0 / 8 (traditional reference note only)$suffixEn" to
                        "ఒకే నాడి → 0 / 8 (సంప్రదాయ సూచన మాత్రమే)$suffixTe"
                }
        }
    }

    private fun safeguardOrException(id: KootaId, lo: Double, hi: Double): Pair<String?, String?> = when (id) {
        KootaId.VARNA -> CompatibilityRuleSet.VARNA_SAFEGUARD_EN to CompatibilityRuleSet.VARNA_SAFEGUARD_TE
        KootaId.NADI -> if (lo == 0.0) {
            "Traditional texts note several exceptions (e.g., different Padas or Rashi lords). This is a cultural marker — never a medical, genetic, fertility, or health indicator." to
                "భిన్న పాదాలు లేదా రాశ్యాధిపతుల వల్ల సంప్రదాయ మినహాయింపులు ఉంటాయి. ఇది వైద్య, జన్యు లేదా సంతాన సూచిక కాదు."
        } else null to null
        KootaId.BHAKOOT -> if (lo == 0.0) {
            "Classical texts mention exceptions when Moon-sign lords are identical or natural friends. Informational tradition only." to
                "రాశ్యాధిపతులు ఒక్కరే అయినా లేదా మిత్రులైనా సంప్రదాయ మినహాయింపులు ఉన్నట్లు గ్రంథాలు సూచిస్తాయి. కేవలం సమాచారం మాత్రమే."
        } else null to null
        KootaId.GANA -> "Regional Muhurta texts vary slightly between 0 and 1 point for certain Deva–Rakshasa pairings." to
            "కొన్ని దేవ–రాక్షస జంటలకు ప్రాంతీయ పంచాంగాలలో 0 లేదా 1 పాయింట్ తేడా ఉండవచ్చు."
        KootaId.VASHYA -> if (lo != hi) {
            "Dual-sign 15° boundary (Sagittarius/Capricorn) or Moon uncertainty affected the Vashya group." to
                "ధనుస్సు/మకర 15° విభజన లేదా చంద్రుని అనిశ్చితి వల్ల వశ్య వర్గం మారవచ్చు."
        } else null to null
        else -> null to null
    }

    private fun unavailableKoota(id: KootaId): KootaResult = KootaResult(
        id = id,
        status = CompatibilityFactorStatus.UNAVAILABLE,
        nominalScore = null,
        minScore = null,
        maxScore = null,
        factorA = "Unavailable",
        factorB = "Unavailable",
        explanationEn = "Insufficient stable Moon position data (e.g., Nakshatra unavailable or dual-sign 15° boundary uncertain).",
        explanationTe = "ఈ కూటానికి స్థిరమైన చంద్ర స్థాన వివరాలు (నక్షత్రం లేదా 15° విభజన) అందుబాటులో లేవు.",
    )

    fun formatPts(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString() else "%.1f".format(value)
}
