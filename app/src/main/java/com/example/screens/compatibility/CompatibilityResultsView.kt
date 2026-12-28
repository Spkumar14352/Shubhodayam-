package com.example.screens.compatibility

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.astrology.compatibility.AshtakootaCalculator
import com.example.astrology.compatibility.AshtakootaEvaluation
import com.example.astrology.compatibility.AshtakootaResult
import com.example.astrology.compatibility.CompatibilityComputationResult
import com.example.astrology.compatibility.CompatibilityFactorStatus
import com.example.astrology.compatibility.KootaResult
import com.example.astrology.compatibility.KujaDoshaAssessment
import com.example.astrology.compatibility.PersonCompatibilityInputSummary
import com.example.astrology.compatibility.PersonKujaAssessment
import com.example.astrology.compatibility.RegionalMatchingResult
import com.example.astrology.compatibility.ResponsibleMarriageNotice
import com.example.data.model.Language
import com.example.ui.theme.BrandAntiqueGold
import com.example.ui.theme.BrandCream
import com.example.ui.theme.BrandDeepTeal
import com.example.ui.theme.BrandSecondaryTeal

@Composable
fun CompatibilityResultsSection(
    data: CompatibilityComputationResult,
    language: Language,
) {
    val isTe = language == Language.TELUGU
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Input Summaries & Uncertainty Warnings
        PersonSummaryCard(data.personA, data.personB, isTe)

        // 2. Ashtakoota Primary (and Neutral Reverse if SHOW_BOTH_ORDERINGS)
        AshtakootaCard(data.ashtakoota, language)

        // 3. Optional Regional South Indian / Telugu Dasa Porutham (strictly separate!)
        data.regionalMatching?.let { reg ->
            RegionalMatchingCard(reg, language)
        }

        // 4. Optional Kuja Dosha Educational Reference
        data.kujaDosha?.let { kuja ->
            KujaDoshaCard(kuja, language)
        }

        // 5. Mandatory Responsible Marriage Notice
        ResponsibleNoticeCard(data.responsibleNotice, isTe)
    }
}

@Composable
private fun PersonSummaryCard(
    a: PersonCompatibilityInputSummary,
    b: PersonCompatibilityInputSummary,
    isTe: Boolean,
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("compatibility_summary_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (isTe) "జన్మ వివరాల స్థిరత్వం (ప్రాథమిక సగటు లాహిరి)" else "Birth Chart Inputs & Stability",
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
            )
            PersonRow(a, isTe)
            HorizontalDivider()
            PersonRow(b, isTe)
            val allWarnings = (if (isTe) a.warningsTe + b.warningsTe else a.warningsEn + b.warningsEn).distinct()
            if (allWarnings.isNotEmpty()) {
                HorizontalDivider()
                allWarnings.forEach { w ->
                    Text(
                        text = "• $w",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun PersonRow(p: PersonCompatibilityInputSummary, isTe: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = "${p.displayLabel} • ${p.birthDateIso} (${p.birthTimeAccuracy.name})",
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
        )
        val rashi = p.moonRashi?.let { if (isTe) it.nameTe else it.nameEn }
            ?: if (isTe) "అందుబాటులో లేదు" else "Unavailable"
        val nak = p.moonNakshatra?.let { if (isTe) it.nameTe else it.nameEn }
            ?: if (isTe) "అందుబాటులో లేదు" else "Unavailable"
        val lagna = p.lagnaRashi?.let { if (isTe) it.nameTe else it.nameEn }
            ?: if (isTe) "అందుబాటులో లేదు" else "Unavailable"
        Text(
            text = if (isTe) "చంద్ర రాశి: $rashi • నక్షత్రం: $nak • లగ్నం: $lagna"
            else "Moon Rashi: $rashi • Nakshatra: $nak • Lagna: $lagna",
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AshtakootaCard(
    result: AshtakootaResult,
    language: Language,
) {
    val isTe = language == Language.TELUGU
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, BrandAntiqueGold.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth().testTag("compatibility_ashtakoota_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = BrandDeepTeal,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isTe) "అష్టకూట పొంతన (36 పాయింట్ల పద్ధతి)" else "Ashtakoota (36-Point Reference)",
                        fontWeight = FontWeight.Bold,
                        color = BrandCream,
                        fontSize = 15.sp,
                    )
                    Text(
                        text = result.ruleSource.title,
                        color = BrandAntiqueGold,
                        fontSize = 10.5.sp,
                    )
                }
            }

            EvaluationBlock(result.primaryEvaluation, language, tagPrefix = "primary")
            result.reverseEvaluation?.let { rev ->
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                EvaluationBlock(rev, language, tagPrefix = "reverse")
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (isTe) result.varnaSafeguardTe else result.varnaSafeguardEn,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(10.dp),
                )
            }

            Text(
                text = if (isTe) result.ruleSource.regionalVariationNoteTe else result.ruleSource.regionalVariationNoteEn,
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EvaluationBlock(
    eval: AshtakootaEvaluation,
    language: Language,
    tagPrefix: String,
) {
    val isTe = language == Language.TELUGU
    val totalLabel = when (eval.completenessStatus) {
        com.example.astrology.compatibility.AshtakootaCompletenessStatus.PARTIAL -> {
            if (isTe) "పాక్షికం (${AshtakootaCalculator.formatPts(eval.availableScoreSum)} / ${AshtakootaCalculator.formatPts(eval.computedMaxPossible)} అందుబాటులో ఉన్న కూటాలు మాత్రమే)"
            else "Partial (${AshtakootaCalculator.formatPts(eval.availableScoreSum)} / ${AshtakootaCalculator.formatPts(eval.computedMaxPossible)} available Kootas only — not scaled to /36)"
        }
        com.example.astrology.compatibility.AshtakootaCompletenessStatus.UNAVAILABLE -> {
            if (isTe) "అందుబాటులో లేదు" else "Unavailable"
        }
        com.example.astrology.compatibility.AshtakootaCompletenessStatus.COMPLETE -> when {
            eval.hasUncertaintyRange && eval.minTotalScore != null && eval.maxTotalScore != null -> {
                "${AshtakootaCalculator.formatPts(eval.minTotalScore)} – ${AshtakootaCalculator.formatPts(eval.maxTotalScore)} / 36"
            }
            eval.completeNominalTotal != null -> {
                "${AshtakootaCalculator.formatPts(eval.completeNominalTotal!!)} / 36"
            }
            else -> if (isTe) "అందుబాటులో లేదు" else "Unavailable"
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isTe) eval.orderingLabelTe else eval.orderingLabelEn,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp,
                )
                Text(
                    text = eval.completenessStatus.label(language),
                    fontSize = 10.sp,
                    color = BrandSecondaryTeal,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.testTag("compatibility_completeness_$tagPrefix"),
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = BrandAntiqueGold.copy(alpha = 0.22f),
            ) {
                Text(
                    text = totalLabel,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = BrandDeepTeal,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp).testTag("compatibility_total_$tagPrefix"),
                )
            }
        }
        eval.kootas.forEach { k ->
            ExpandableKootaRow(k, language, tagPrefix)
        }
    }
}

@Composable
private fun ExpandableKootaRow(
    k: KootaResult,
    language: Language,
    tagPrefix: String,
) {
    val isTe = language == Language.TELUGU
    var expanded by remember { mutableStateOf(false) }
    val scoreText = when {
        k.status == CompatibilityFactorStatus.UNAVAILABLE -> if (isTe) "లభ్యం కాదు" else "N/A"
        k.variesAcrossCandidates && k.minScore != null && k.maxScore != null ->
            "${AshtakootaCalculator.formatPts(k.minScore)}–${AshtakootaCalculator.formatPts(k.maxScore)} / ${AshtakootaCalculator.formatPts(k.id.maxScore)}"
        k.nominalScore != null ->
            "${AshtakootaCalculator.formatPts(k.nominalScore)} / ${AshtakootaCalculator.formatPts(k.id.maxScore)}"
        else -> "N/A"
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("compatibility_koota_${tagPrefix}_${k.id.name.lowercase()}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = k.id.label(language),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                    )
                    Text(
                        text = "${k.factorA} • ${k.factorB}",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = scoreText, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (isTe) k.explanationTe else k.explanationEn,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                    )
                    val note = if (isTe) k.exceptionOrSafeguardNoteTe else k.exceptionOrSafeguardNoteEn
                    if (!note.isNullOrBlank()) {
                        Text(
                            text = note,
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp,
                            color = BrandSecondaryTeal,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RegionalMatchingCard(
    reg: RegionalMatchingResult,
    language: Language,
) {
    val isTe = language == Language.TELUGU
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("compatibility_regional_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (isTe) "నక్షత్ర పొంతన — దక్షిణ భారత / తెలుగు సూచన (వేరుగా)" else "South Indian / Telugu Dasa Porutham (Separate Reference)",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
            )
            Text(
                text = if (isTe) {
                    "మ్యాచ్ అయినవి: ${reg.matchedCount} / ${reg.evaluatedCount} పరిశీలించిన అంశాలు (మొత్తం ${reg.totalFactorCount})"
                } else {
                    "Matched: ${reg.matchedCount} / ${reg.evaluatedCount} evaluated factors (of ${reg.totalFactorCount})"
                },
                fontSize = 12.sp,
                color = BrandSecondaryTeal,
                fontWeight = FontWeight.SemiBold,
            )
            reg.factors.forEach { f ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = f.id.label(language), fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                        Text(
                            text = "${f.detailA} • ${f.detailB}",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (isTe) f.explanationTe else f.explanationEn,
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = f.status.label(language),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        )
                    }
                }
            }
            Text(
                text = if (isTe) reg.disclaimerTe else reg.disclaimerEn,
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun KujaDoshaCard(
    kuja: KujaDoshaAssessment,
    language: Language,
) {
    val isTe = language == Language.TELUGU
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("compatibility_kuja_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (isTe) "కుజ దోషం (సమాచార సూచన మాత్రమే)" else "Kuja / Mangala Dosha (Informational Only)",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
            )
            Text(
                text = if (isTe) kuja.comparisonSummaryTe else kuja.comparisonSummaryEn,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
            KujaPersonBlock(kuja.personA, language)
            HorizontalDivider()
            KujaPersonBlock(kuja.personB, language)
            Text(
                text = if (isTe) kuja.educationalNoteTe else kuja.educationalNoteEn,
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun KujaPersonBlock(person: PersonKujaAssessment, language: Language) {
    val isTe = language == Language.TELUGU
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = person.displayLabel, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
        person.frames.forEach { fr ->
            Column(modifier = Modifier.padding(start = 6.dp, top = 2.dp)) {
                Text(
                    text = "${fr.frame.label(language)}: ${fr.status.label(language)}",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = if (isTe) fr.reasonTe else fr.reasonEn,
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val notes = if (isTe) fr.traditionalCancellationNotesTe else fr.traditionalCancellationNotesEn
                notes.forEach { n ->
                    Text(
                        text = "• $n",
                        fontSize = 10.5.sp,
                        color = BrandSecondaryTeal,
                    )
                }
            }
        }
    }
}

@Composable
private fun ResponsibleNoticeCard(notice: ResponsibleMarriageNotice, isTe: Boolean) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = BrandAntiqueGold.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, BrandAntiqueGold.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().testTag("compatibility_responsible_notice"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = if (isTe) notice.titleTe else notice.titleEn,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = BrandDeepTeal,
            )
            Text(
                text = if (isTe) notice.bodyTe else notice.bodyEn,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
