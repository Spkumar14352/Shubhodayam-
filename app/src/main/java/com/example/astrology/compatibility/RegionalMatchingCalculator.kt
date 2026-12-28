package com.example.astrology.compatibility

import com.example.astrology.kundali.GrahaClassificationTable

/**
 * Optional South Indian / Telugu Dasa Porutham (10-factor Nakshatra/Rashi reference).
 *
 * Strictly kept separate from Ashtakoota (/36): NEVER summed or converted into a combined
 * compatibility percentage. Explicitly acknowledges regional variation across Telugu,
 * Tamil, Kannada, and Malayalam Panchangams.
 */
object RegionalMatchingCalculator {

    fun evaluate(
        personA: PersonCompatibilityInputSummary,
        personB: PersonCompatibilityInputSummary,
        roleMode: CompatibilityRoleMode,
    ): RegionalMatchingResult {
        val (primaryFrom, primaryTo) = when (roleMode) {
            CompatibilityRoleMode.PERSON_A_GROOM_PERSON_B_BRIDE -> personB to personA
            CompatibilityRoleMode.PERSON_A_BRIDE_PERSON_B_GROOM,
            CompatibilityRoleMode.SHOW_BOTH_ORDERINGS,
            -> personA to personB
        }

        val primaryFactors = evaluateDirection(primaryFrom, primaryTo)
        val reverseFactors = if (roleMode == CompatibilityRoleMode.SHOW_BOTH_ORDERINGS) {
            evaluateDirection(personB, personA)
        } else {
            null
        }

        val evaluated = primaryFactors.count {
            it.status != RegionalMatchStatus.UNAVAILABLE && it.status != RegionalMatchStatus.UNCERTAIN
        }
        val matched = primaryFactors.count {
            it.status == RegionalMatchStatus.MATCH || it.status == RegionalMatchStatus.MODERATE
        }

        return RegionalMatchingResult(
            ruleSource = CompatibilityRuleSet.REGIONAL_SOURCE,
            factors = primaryFactors,
            reverseOrderingFactors = reverseFactors,
            matchedCount = matched,
            evaluatedCount = evaluated,
            totalFactorCount = RegionalFactorId.entries.size,
            disclaimerEn =
                "Shown separately from Ashtakoota (/36) as an optional cultural reference. Telugu, Tamil, and other South Indian Panchangams vary on Mahendra, Stree Deergha, Rajju, and Vedha conventions; not all Telugu traditions are identical. No combined percentage is computed.",
            disclaimerTe =
                "ఇది అష్టకూట (/36) నుండి వేరుగా చూపబడిన ఐచ్ఛిక సంప్రదాయ సూచన మాత్రమే. తెలుగు మరియు ఇతర దక్షిణ భారత పంచాంగాలలో నియమాలు మారవచ్చు; అన్ని తెలుగు సంప్రదాయాలు ఒకే విధంగా ఉండవు. కలిపిన శాతం గణించబడదు.",
        )
    }

    private fun evaluateDirection(
        from: PersonCompatibilityInputSummary,
        to: PersonCompatibilityInputSummary,
    ): List<RegionalFactorResult> {
        val cA = from.candidates
        val cB = to.candidates
        val stableRA = from.moonRashi?.takeIf { from.moonStability == com.example.astrology.kundali.BoundaryStability.STABLE }
        val stableRB = to.moonRashi?.takeIf { to.moonStability == com.example.astrology.kundali.BoundaryStability.STABLE }
        return RegionalFactorId.entries.map { id ->
            if (cA.isEmpty() || cB.isEmpty()) {
                val rashiOnly = id == RegionalFactorId.RASHI ||
                    id == RegionalFactorId.RASHI_ADHIPATI ||
                    id == RegionalFactorId.VASHYA
                if (rashiOnly && stableRA != null && stableRB != null) {
                    evaluateRashiOnlyFactor(id, stableRA, stableRB)
                } else {
                    RegionalFactorResult(
                        id = id,
                        status = RegionalMatchStatus.UNAVAILABLE,
                        detailA = "Unavailable",
                        detailB = "Unavailable",
                        explanationEn = "Stable birth Moon Nakshatra not available for this factor.",
                        explanationTe = "ఈ అంశానికి స్థిరమైన జన్మ నక్షత్రం అందుబాటులో లేదు.",
                    )
                }
            } else {
                evaluateFactor(id, cA, cB)
            }
        }
    }

    private fun evaluateRashiOnlyFactor(
        id: RegionalFactorId,
        rA: com.example.astrology.vedic.RashiClassification,
        rB: com.example.astrology.vedic.RashiClassification,
    ): RegionalFactorResult {
        val status = when (id) {
            RegionalFactorId.RASHI -> {
                val (lo, hi) = CompatibilityRuleSet.bhakootOffset(rA.index, rB.index)
                when (lo to hi) {
                    1 to 1, 1 to 7, 3 to 11, 4 to 10 -> RegionalMatchStatus.MATCH
                    5 to 9 -> RegionalMatchStatus.MODERATE
                    else -> RegionalMatchStatus.DIFFERENT_OR_NOT_MATCHED
                }
            }
            RegionalFactorId.RASHI_ADHIPATI -> {
                val s = CompatibilityRuleSet.grahaMaitriScore(rA.index, rB.index)
                when {
                    s >= 4.0 -> RegionalMatchStatus.MATCH
                    s >= 3.0 -> RegionalMatchStatus.MODERATE
                    else -> RegionalMatchStatus.DIFFERENT_OR_NOT_MATCHED
                }
            }
            RegionalFactorId.VASHYA -> {
                val vA = CompatibilityRuleSet.vashyaGroupForRashiSimplified(rA.index)
                val vB = CompatibilityRuleSet.vashyaGroupForRashiSimplified(rB.index)
                val s = CompatibilityRuleSet.vashyaScore(vA, vB)
                when {
                    s >= 1.5 -> RegionalMatchStatus.MATCH
                    s >= 1.0 -> RegionalMatchStatus.MODERATE
                    else -> RegionalMatchStatus.DIFFERENT_OR_NOT_MATCHED
                }
            }
            else -> RegionalMatchStatus.UNAVAILABLE
        }
        val (dA, dB) = when (id) {
            RegionalFactorId.RASHI -> rA.nameEn to rB.nameEn
            RegionalFactorId.RASHI_ADHIPATI ->
                GrahaClassificationTable.rashiLord(rA.index).nameEn to
                    GrahaClassificationTable.rashiLord(rB.index).nameEn
            RegionalFactorId.VASHYA ->
                CompatibilityRuleSet.vashyaGroupForRashiSimplified(rA.index).labelEn to
                    CompatibilityRuleSet.vashyaGroupForRashiSimplified(rB.index).labelEn
            else -> "Unavailable" to "Unavailable"
        }
        val (varEn, varTe) = variationNote(id)
        return RegionalFactorResult(
            id = id,
            status = status,
            detailA = dA,
            detailB = dB,
            explanationEn = "Evaluated from stable Moon signs (${rA.nameEn} & ${rB.nameEn}) while Nakshatra is unavailable.",
            explanationTe = "నక్షత్రం అనిశ్చితంగా ఉన్నా స్థిర చంద్ర రాశుల (${rA.nameTe} & ${rB.nameTe}) ఆధారంగా మూల్యాంకనం చేయబడింది.",
            variationNoteEn = varEn,
            variationNoteTe = varTe,
        )
    }

    private fun evaluateFactor(
        id: RegionalFactorId,
        cA: List<CompatibilityCandidate>,
        cB: List<CompatibilityCandidate>,
    ): RegionalFactorResult {
        val statuses = linkedSetOf<RegionalMatchStatus>()
        for (a in cA) {
            for (b in cB) {
                statuses.add(scoreSingle(id, a, b))
            }
        }
        val status = if (statuses.size == 1) statuses.first() else RegionalMatchStatus.UNCERTAIN
        val a0 = cA.first()
        val b0 = cB.first()
        val (dA, dB) = details(id, cA, cB)
        val (exEn, exTe) = explanation(id, status, a0, b0)
        val (varEn, varTe) = variationNote(id)
        return RegionalFactorResult(
            id = id,
            status = status,
            detailA = dA,
            detailB = dB,
            explanationEn = exEn,
            explanationTe = exTe,
            variationNoteEn = varEn,
            variationNoteTe = varTe,
        )
    }

    private fun scoreSingle(
        id: RegionalFactorId,
        a: CompatibilityCandidate,
        b: CompatibilityCandidate,
    ): RegionalMatchStatus {
        val dist = ((b.nakshatra.number - a.nakshatra.number) % 27 + 27) % 27 + 1
        return when (id) {
            RegionalFactorId.DINA_TARA -> {
                val tara = ((dist - 1) % 9) + 1
                if (CompatibilityRuleSet.isTaraAuspicious(tara)) RegionalMatchStatus.MATCH
                else RegionalMatchStatus.DIFFERENT_OR_NOT_MATCHED
            }
            RegionalFactorId.GANA -> {
                val s = CompatibilityRuleSet.ganaScore(a.nakshatra.number, b.nakshatra.number)
                when {
                    s >= 5.0 -> RegionalMatchStatus.MATCH
                    s >= 1.0 -> RegionalMatchStatus.MODERATE
                    else -> RegionalMatchStatus.DIFFERENT_OR_NOT_MATCHED
                }
            }
            RegionalFactorId.MAHENDRA ->
                if (dist in CompatibilityRuleSet.MAHENDRA_DISTANCES) RegionalMatchStatus.MATCH
                else RegionalMatchStatus.DIFFERENT_OR_NOT_MATCHED
            RegionalFactorId.STREE_DEERGHA ->
                if (dist >= CompatibilityRuleSet.STREE_DEERGHA_MIN_DISTANCE) RegionalMatchStatus.MATCH
                else RegionalMatchStatus.DIFFERENT_OR_NOT_MATCHED
            RegionalFactorId.YONI -> {
                val s = CompatibilityRuleSet.yoniScore(a.nakshatra.number, b.nakshatra.number)
                when {
                    s >= 3.0 -> RegionalMatchStatus.MATCH
                    s >= 1.0 -> RegionalMatchStatus.MODERATE
                    else -> RegionalMatchStatus.DIFFERENT_OR_NOT_MATCHED
                }
            }
            RegionalFactorId.RASHI -> {
                val (lo, hi) = CompatibilityRuleSet.bhakootOffset(a.rashi.index, b.rashi.index)
                when (lo to hi) {
                    1 to 1, 1 to 7, 3 to 11, 4 to 10 -> RegionalMatchStatus.MATCH
                    5 to 9 -> RegionalMatchStatus.MODERATE
                    else -> RegionalMatchStatus.DIFFERENT_OR_NOT_MATCHED
                }
            }
            RegionalFactorId.RASHI_ADHIPATI -> {
                val s = CompatibilityRuleSet.grahaMaitriScore(a.rashi.index, b.rashi.index)
                when {
                    s >= 4.0 -> RegionalMatchStatus.MATCH
                    s >= 3.0 -> RegionalMatchStatus.MODERATE
                    else -> RegionalMatchStatus.DIFFERENT_OR_NOT_MATCHED
                }
            }
            RegionalFactorId.VASHYA -> {
                val vA = CompatibilityRuleSet.vashyaGroupForRashiSimplified(a.rashi.index)
                val vB = CompatibilityRuleSet.vashyaGroupForRashiSimplified(b.rashi.index)
                val s = CompatibilityRuleSet.vashyaScore(vA, vB)
                when {
                    s >= 1.5 -> RegionalMatchStatus.MATCH
                    s >= 1.0 -> RegionalMatchStatus.MODERATE
                    else -> RegionalMatchStatus.DIFFERENT_OR_NOT_MATCHED
                }
            }
            RegionalFactorId.RAJJU ->
                if (CompatibilityRuleSet.rajjuForNakshatra(a.nakshatra.number) !=
                    CompatibilityRuleSet.rajjuForNakshatra(b.nakshatra.number)
                ) RegionalMatchStatus.MATCH else RegionalMatchStatus.DIFFERENT_OR_NOT_MATCHED
            RegionalFactorId.VEDHA ->
                if (!CompatibilityRuleSet.hasVedha(a.nakshatra.number, b.nakshatra.number)) {
                    RegionalMatchStatus.MATCH
                } else {
                    RegionalMatchStatus.DIFFERENT_OR_NOT_MATCHED
                }
        }
    }

    private fun details(
        id: RegionalFactorId,
        cA: List<CompatibilityCandidate>,
        cB: List<CompatibilityCandidate>,
    ): Pair<String, String> {
        fun j(list: List<CompatibilityCandidate>, f: (CompatibilityCandidate) -> String) =
            list.map(f).distinct().joinToString(" / ")
        return when (id) {
            RegionalFactorId.DINA_TARA,
            RegionalFactorId.MAHENDRA,
            RegionalFactorId.STREE_DEERGHA,
            RegionalFactorId.VEDHA,
            -> j(cA) { it.nakshatra.nameEn } to j(cB) { it.nakshatra.nameEn }
            RegionalFactorId.GANA ->
                j(cA) { CompatibilityRuleSet.ganaForNakshatra(it.nakshatra.number).labelEn } to
                    j(cB) { CompatibilityRuleSet.ganaForNakshatra(it.nakshatra.number).labelEn }
            RegionalFactorId.YONI ->
                j(cA) { CompatibilityRuleSet.yoniForNakshatra(it.nakshatra.number).labelEn } to
                    j(cB) { CompatibilityRuleSet.yoniForNakshatra(it.nakshatra.number).labelEn }
            RegionalFactorId.RASHI ->
                j(cA) { it.rashi.nameEn } to j(cB) { it.rashi.nameEn }
            RegionalFactorId.RASHI_ADHIPATI ->
                j(cA) { GrahaClassificationTable.rashiLord(it.rashi.index).nameEn } to
                    j(cB) { GrahaClassificationTable.rashiLord(it.rashi.index).nameEn }
            RegionalFactorId.VASHYA ->
                j(cA) { CompatibilityRuleSet.vashyaGroupForRashiSimplified(it.rashi.index).labelEn } to
                    j(cB) { CompatibilityRuleSet.vashyaGroupForRashiSimplified(it.rashi.index).labelEn }
            RegionalFactorId.RAJJU ->
                j(cA) { CompatibilityRuleSet.rajjuForNakshatra(it.nakshatra.number).labelEn } to
                    j(cB) { CompatibilityRuleSet.rajjuForNakshatra(it.nakshatra.number).labelEn }
        }
    }

    private fun explanation(
        id: RegionalFactorId,
        status: RegionalMatchStatus,
        a: CompatibilityCandidate,
        b: CompatibilityCandidate,
    ): Pair<String, String> {
        if (status == RegionalMatchStatus.UNCERTAIN) {
            return "Result varies across candidate birth-time / Ayanamsa positions." to
                "అనిశ్చిత సమయం లేదా అయనాంశ తేడాల వల్ల ఫలితం మారవచ్చు."
        }
        val dist = ((b.nakshatra.number - a.nakshatra.number) % 27 + 27) % 27 + 1
        return when (id) {
            RegionalFactorId.DINA_TARA ->
                "Inclusive count from first to second Nakshatra is $dist (Tara remainder ${((dist - 1) % 9) + 1})." to
                    "మొదటి నక్షత్రం నుండి రెండవ నక్షత్రానికి గణన: $dist (తార శేషం ${((dist - 1) % 9) + 1})."
            RegionalFactorId.GANA ->
                "Traditional temperament-group classification reference." to
                    "సంప్రదాయ గణ వర్గీకరణ సూచన."
            RegionalFactorId.MAHENDRA ->
                "Inclusive Nakshatra count is $dist (reference set: 4, 7, 10, 13, 16, 19, 22, 25)." to
                    "నక్షత్ర గణన: $dist (సంప్రదాయ సంఖ్యలు: 4, 7, 10, 13, 16, 19, 22, 25)."
            RegionalFactorId.STREE_DEERGHA ->
                "Inclusive Nakshatra distance is $dist (reference threshold ≥ ${CompatibilityRuleSet.STREE_DEERGHA_MIN_DISTANCE})." to
                    "నక్షత్ర దూరం: $dist (సంప్రదాయ సూచన ≥ ${CompatibilityRuleSet.STREE_DEERGHA_MIN_DISTANCE})."
            RegionalFactorId.YONI ->
                "Traditional 14-animal Nakshatra pairing reference." to
                    "సంప్రదాయ 14-జంతు యోని వర్గీకరణ సూచన."
            RegionalFactorId.RASHI ->
                "Relative Moon-sign distance (neutral cultural reference)." to
                    "చంద్ర రాశుల మధ్య సంప్రదాయ దూరం."
            RegionalFactorId.RASHI_ADHIPATI ->
                "Natural friendship between the two Moon-sign lords." to
                    "రెండు చంద్ర రాశ్యాధిపతుల నైసర్గిక మైత్రి."
            RegionalFactorId.VASHYA ->
                "Simplified Rashi-level Vashya group comparison (note: Ashtakoota uses 15° dual-sign splits)." to
                    "రాశి ఆధారిత వశ్య వర్గ సూచన (అష్టకూటలో 15° విభజన ఉపయోగించబడుతుంది)."
            RegionalFactorId.RAJJU ->
                "Traditional 5-group serpentine Nakshatra classification (different groups conventionally marked as match). Cultural classification only — never a longevity, health, or mortality indicator." to
                    "సంప్రదాయ 5-వర్గ రజ్జు విభజన (భిన్న వర్గాలు అనుకూలంగా సూచించబడతాయి). ఇది ఆయుష్షు లేదా ఆరోగ్య సూచిక కాదు."
            RegionalFactorId.VEDHA ->
                "Checks the standard opposing Nakshatra reference table. Traditional cultural marker only — no adverse outcome is implied." to
                    "సంప్రదాయ వ్యతిరేక నక్షత్ర పట్టిక తనిఖీ. ఇది ఎలాంటి చెడు ఫలిత సూచిక కాదు."
        }
    }

    private fun variationNote(id: RegionalFactorId): Pair<String?, String?> = when (id) {
        RegionalFactorId.STREE_DEERGHA ->
            "Some traditions use 7, 9, or 13 Nakshatras as the threshold." to
                "కొన్ని సంప్రదాయాల్లో 7, 9, లేదా 13 నక్షత్రాలను పరిమితిగా చూస్తారు."
        RegionalFactorId.RAJJU ->
            "Some Panchangams use 3-group Rajju instead of 5-group." to
                "కొన్ని పంచాంగాలు 5-వర్గాలకు బదులుగా 3-వర్గ రజ్జును పాటిస్తాయి."
        RegionalFactorId.RASHI ->
            "Exception rules differ across Telugu and Tamil texts." to
                "తెలుగు మరియు తమిళ గ్రంథాల్లో మినహాయింపు నియమాలు మారవచ్చు."
        else -> null to null
    }
}
