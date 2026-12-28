package com.example.screens.kundali

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.DashaUiState
import com.example.astrology.dasha.BirthDashaBalance
import com.example.astrology.dasha.DashaPeriod
import com.example.astrology.dasha.DashaStatus
import com.example.astrology.dasha.DashaTimeline
import com.example.astrology.dasha.DashaUncertaintyReport
import com.example.astrology.dasha.DashaYearConvention
import com.example.astrology.dasha.MahadashaUncertaintyRange
import com.example.astrology.dasha.VimshottariDashaCalculator
import com.example.astrology.dasha.VimshottariDashaResult
import com.example.data.model.Language
import com.example.ui.theme.BrandAntiqueGold
import com.example.ui.theme.BrandCream
import com.example.ui.theme.BrandDeepTeal
import com.example.ui.theme.BrandSecondaryTeal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dashaDateFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

@Composable
fun DashaTimelineTabSection(
    dashaUiState: DashaUiState,
    yearConvention: DashaYearConvention,
    displayTimeZoneId: String,
    language: Language,
    onSelectYearConvention: (DashaYearConvention) -> Unit,
    onRetry: () -> Unit,
) {
    val isTe = language == Language.TELUGU

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dasha_tab_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Year convention selector (never silently mixed)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = if (isTe) "వింశోత్తరి సంవత్సర నియమం" else "Vimshottari Year Convention",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DashaYearConvention.entries.forEach { conv ->
                        val shortLabel = when (conv) {
                            DashaYearConvention.MEAN_JULIAN_365_25 -> "365.25d"
                            DashaYearConvention.SAVANA_360 -> "360d Savana"
                            DashaYearConvention.MEAN_TROPICAL_365_2422 -> "365.2422d"
                        }
                        FilterChip(
                            selected = yearConvention == conv,
                            onClick = { onSelectYearConvention(conv) },
                            label = { Text(shortLabel, maxLines = 1) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dasha_year_conv_${conv.name.lowercase()}"),
                        )
                    }
                }
                Text(
                    text = if (isTe) yearConvention.noteTe else yearConvention.noteEn,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        when (dashaUiState) {
            DashaUiState.Idle, is DashaUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp)
                        .testTag("dasha_loading_indicator"),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
            is DashaUiState.Loaded -> {
                when (val res = dashaUiState.result) {
                    is VimshottariDashaResult.Blocked -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dasha_blocked_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = res.readiness.label(language),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = res.readiness.message(language),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                OutlinedButton(
                                    onClick = onRetry,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(if (isTe) "మళ్లీ ప్రయత్నించండి" else "Retry")
                                }
                            }
                        }
                    }
                    is VimshottariDashaResult.UnknownTimeSummary -> {
                        UnknownTimeDashaCard(res, language)
                    }
                    is VimshottariDashaResult.Computed -> {
                        val zone = remember(res.timeline.displayTimeZoneId, displayTimeZoneId) {
                            runCatching { ZoneId.of(res.timeline.displayTimeZoneId) }
                                .getOrElse { ZoneId.of("UTC") }
                        }
                        val rangesByOrder = remember(res.uncertainty.mahadashaRanges) {
                            res.uncertainty.mahadashaRanges.associateBy { it.orderIndex }
                        }

                        // Birth Dasha Balance Card
                        BirthDashaBalanceCard(
                            balance = res.timeline.balance,
                            zoneId = zone,
                            isUncertain = res.uncertainty.hasUncertainty,
                            language = language,
                        )

                        // Active Hierarchy Card
                        ActiveDashaHierarchyCard(
                            activeMahadasha = res.activeMahadasha,
                            activeAntardasha = res.activeAntardasha,
                            activePratyantardasha = res.activePratyantardasha,
                            zoneId = zone,
                            hasUncertainty = res.uncertainty.hasUncertainty,
                            language = language,
                        )

                        // Uncertainty Warnings
                        if (res.uncertainty.warningsEn.isNotEmpty()) {
                            DashaUncertaintyCard(res.uncertainty, language)
                        }

                        // Full 120-year timeline header
                        Text(
                            text = if (isTe) {
                                "120-సంవత్సరాల వింశోత్తరి మహాదశ క్రమం (${zone.id})"
                            } else {
                                "120-Year Vimshottari Timeline (${zone.id})"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = if (isTe) {
                                "అంతర్దశ మరియు ప్రత్యంతర్దశలు అసలు పూర్తి కాలపరిమితి ఆధారంగా గణించబడతాయి. విస్తరించడానికి మహాదశపై నొక్కండి."
                            } else {
                                "Tap a Mahadasha to expand Antardasha and Pratyantardasha (partitioned from unclamped parent cycle, never restarted at birth)."
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        res.timeline.mahadashas.forEachIndexed { idx, maha ->
                            ExpandableMahadashaCard(
                                index = idx,
                                mahadasha = maha,
                                timeline = res.timeline,
                                zoneId = zone,
                                range = rangesByOrder[idx],
                                language = language,
                            )
                        }

                        DashaNonPredictiveNote(isTe)
                    }
                }
            }
        }
    }
}

@Composable
private fun UnknownTimeDashaCard(
    summary: VimshottariDashaResult.UnknownTimeSummary,
    language: Language,
) {
    val isTe = language == Language.TELUGU
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dasha_unknown_time_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(
                    text = if (isTe) "పుట్టిన సమయం తెలియదు — దశా తేదీలు నిలిపివేయబడ్డాయి" else "Unknown Birth Time — Dasha Dates Withheld",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            val warnings = if (isTe) summary.uncertainty.warningsTe else summary.uncertainty.warningsEn
            warnings.forEach { w ->
                Text(
                    text = "• $w",
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            HorizontalDivider()
            val nakLabel = summary.stableNakshatra?.let { if (isTe) it.nameTe else it.nameEn }
                ?: if (isTe) "ఆ తేదీన మారింది / అందుబాటులో లేదు" else "Changed during date / Unavailable"
            val lordLabel = summary.stableStartingLord?.displayName(language)
                ?: if (isTe) "అందుబాటులో లేదు" else "Unavailable"
            Text(
                text = "${if (isTe) "స్థిర జన్మ నక్షత్రం" else "Day-stable Birth Nakshatra"}: $nakLabel",
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = "${if (isTe) "ప్రారంభ దశాధిపతి" else "Starting Mahadasha Lord"}: $lordLabel",
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = "${summary.localDateLabel} • ${summary.timeZoneId}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun BirthDashaBalanceCard(
    balance: BirthDashaBalance,
    zoneId: ZoneId,
    isUncertain: Boolean,
    language: Language,
) {
    val isTe = language == Language.TELUGU
    val remText = formatDurationYMD(balance.remainingDurationSeconds, balance.yearConvention, isTe)
    val pctElapsed = (balance.elapsedAngularFraction.toDouble() * 100.0).coerceIn(0.0, 100.0)

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = BrandDeepTeal),
        border = BorderStroke(1.dp, BrandAntiqueGold.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dasha_balance_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isTe) "జన్మ దశా శేషం" else "Birth Dasha Balance",
                    color = BrandAntiqueGold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                )
                if (isUncertain) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = BrandAntiqueGold.copy(alpha = 0.25f),
                    ) {
                        Text(
                            text = if (isTe) "అనిశ్చితం" else "Uncertain",
                            color = BrandAntiqueGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Text(
                text = "${balance.birthNakshatraLord.displayName(language)} — ${if (isTe) balance.birthNakshatra.nameTe else balance.birthNakshatra.nameEn} (P${balance.birthNakshatra.pada})",
                color = BrandCream,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
            Text(
                text = if (isTe) "మిగిలిన కాలం: $remText" else "Remaining at birth: $remText",
                color = BrandCream.copy(alpha = 0.92f),
                fontSize = 12.5.sp,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                text = if (isTe) {
                    "ముగింపు తేదీ: ${formatDashaDate(balance.firstMahadashaEndUtc, zoneId)} • నక్షత్రంలో గడిచిన భాగం: ${String.format(Locale.US, "%.2f%%", pctElapsed)}"
                } else {
                    "Ends: ${formatDashaDate(balance.firstMahadashaEndUtc, zoneId)} • Nakshatra elapsed: ${String.format(Locale.US, "%.2f%%", pctElapsed)}"
                },
                color = BrandCream.copy(alpha = 0.78f),
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun ActiveDashaHierarchyCard(
    activeMahadasha: DashaPeriod?,
    activeAntardasha: DashaPeriod?,
    activePratyantardasha: DashaPeriod?,
    zoneId: ZoneId,
    hasUncertainty: Boolean,
    language: Language,
) {
    val isTe = language == Language.TELUGU
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dasha_active_hierarchy_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = if (isTe) "ప్రస్తుత దశ" else "Current Active Period",
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                color = BrandSecondaryTeal,
            )
            if (activeMahadasha == null) {
                Text(
                    text = if (isTe) {
                        "ఎంచుకున్న తేదీ 120-సంవత్సరాల వింశోత్తరి పరిధిలో లేదు."
                    } else {
                        "Selected reference date is outside the 120-year Vimshottari timeline from birth."
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                ActivePeriodRow(activeMahadasha, zoneId, hasUncertainty, language)
                activeAntardasha?.let {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    ActivePeriodRow(it, zoneId, hasUncertainty, language)
                }
                activePratyantardasha?.let {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    ActivePeriodRow(it, zoneId, hasUncertainty, language)
                }
            }
        }
    }
}

@Composable
private fun ActivePeriodRow(
    period: DashaPeriod,
    zoneId: ZoneId,
    hideProgressDueToUncertainty: Boolean,
    language: Language,
) {
    val isTe = language == Language.TELUGU
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${period.level.label(language)}: ${period.lord.displayName(language)}",
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
            )
            Text(
                text = "${formatDashaDate(period.startUtc, zoneId)} – ${formatDashaDate(period.endUtc, zoneId)}",
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!hideProgressDueToUncertainty) {
            LinearProgressIndicator(
                progress = { period.elapsedFraction.toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = BrandSecondaryTeal,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
        } else {
            Text(
                text = if (isTe) {
                    "అనిశ్చిత జన్మ సమయం కారణంగా ఖచ్చితమైన పురోగతి శాతం చూపబడదు."
                } else {
                    "Exact progress bar withheld due to birth-time / boundary uncertainty."
                },
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun DashaUncertaintyCard(
    uncertainty: DashaUncertaintyReport,
    language: Language,
) {
    val isTe = language == Language.TELUGU
    val messages = if (isTe) uncertainty.warningsTe else uncertainty.warningsEn
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, BrandAntiqueGold.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dasha_uncertainty_card"),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(
                    text = if (isTe) "దశా ఖచ్చితత్వ గమనికలు" else "Dasha Uncertainty Notes",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            messages.forEach { msg ->
                Text(
                    text = "• $msg",
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            if (uncertainty.candidateStartingLords.size > 1) {
                val lords = uncertainty.candidateStartingLords.joinToString(", ") { it.displayName(language) }
                Text(
                    text = "${if (isTe) "సాధ్యమైన ప్రారంభ అధిపతులు" else "Candidate starting lords"}: $lords",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

@Composable
private fun ExpandableMahadashaCard(
    index: Int,
    mahadasha: DashaPeriod,
    timeline: DashaTimeline,
    zoneId: ZoneId,
    range: MahadashaUncertaintyRange?,
    language: Language,
) {
    val isTe = language == Language.TELUGU
    var expanded by remember(mahadasha.startUtc) { mutableStateOf(mahadasha.status == DashaStatus.ACTIVE) }
    var expandedAntarStart by remember(mahadasha.startUtc) { mutableStateOf<Instant?>(null) }

    val antardashas = remember(expanded, mahadasha, timeline.referenceInstantUtc, timeline.yearConvention) {
        if (expanded) {
            VimshottariDashaCalculator.antardashasFor(
                mahadasha = mahadasha,
                birthUtc = timeline.birthUtc,
                referenceInstantUtc = timeline.referenceInstantUtc,
                yearConvention = timeline.yearConvention,
            )
        } else emptyList()
    }

    val borderColor = if (mahadasha.status == DashaStatus.ACTIVE) BrandAntiqueGold else MaterialTheme.colorScheme.outlineVariant

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(if (mahadasha.status == DashaStatus.ACTIVE) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dasha_maha_card_$index"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${mahadasha.lord.displayName(language)} ${if (isTe) "మహాదశ" else "Mahadasha"}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                        )
                        StatusBadge(mahadasha.status, language)
                        if (mahadasha.isPartialBirthPeriod) {
                            Surface(shape = RoundedCornerShape(4.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                Text(
                                    text = if (isTe) "జన్మ శేషం" else "Partial",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "${formatDashaDate(mahadasha.startUtc, zoneId)} – ${formatDashaDate(mahadasha.endUtc, zoneId)}",
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            if (isTe) "వయసు %.1f – %.1f సం." else "Age %.1f – %.1f yrs",
                            mahadasha.ageStartYears,
                            mahadasha.ageEndYears,
                        ),
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (range != null && (range.earliestStartUtc != range.latestStartUtc || range.earliestEndUtc != range.latestEndUtc)) {
                        val prefix = if (range.isMonotonicEnvelopeProven) {
                            if (isTe) "అంచనా పరిధి (అయనాంశ ±${"%.2f".format(range.ayanamsaMarginDeg)}°): "
                            else "Range (incl. ±${"%.2f".format(range.ayanamsaMarginDeg)}° ayanamsa): "
                        } else {
                            if (isTe) "నమూనా అంచనా పరిధి మాత్రమే (సంపూర్ణ నిరూపణ కాదు, ±${"%.2f".format(range.ayanamsaMarginDeg)}°): "
                            else "Sampled estimate range only (not a proven continuous bound, ±${"%.2f".format(range.ayanamsaMarginDeg)}°): "
                        }
                        Text(
                            text = "$prefix${formatDashaDate(range.earliestStartUtc, zoneId)}–${formatDashaDate(range.latestStartUtc, zoneId)} → ${formatDashaDate(range.earliestEndUtc, zoneId)}–${formatDashaDate(range.latestEndUtc, zoneId)}",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse Antardasha" else "Expand Antardasha",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    HorizontalDivider()
                    Text(
                        text = if (isTe) "అంతర్దశలు (విస్తరించడానికి నొక్కండి)" else "Antardashas (tap for Pratyantardasha)",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandSecondaryTeal,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    antardashas.forEach { antar ->
                        val isAntarExpanded = expandedAntarStart == antar.startUtc
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (antar.status == DashaStatus.ACTIVE) {
                                BrandAntiqueGold.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    expandedAntarStart = if (isAntarExpanded) null else antar.startUtc
                                }
                                .testTag("dasha_antar_${mahadasha.lord.name.lowercase()}_${antar.lord.name.lowercase()}"),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "${mahadasha.lord.shortLabel(language)}–${antar.lord.displayName(language)}",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                        )
                                        if (antar.isPartialBirthPeriod) {
                                            Text(
                                                text = if (isTe) "(శేషం)" else "(partial)",
                                                fontSize = 9.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${formatDashaDate(antar.startUtc, zoneId)} – ${formatDashaDate(antar.endUtc, zoneId)}",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                if (isAntarExpanded) {
                                    val pratyantars = remember(antar, timeline.referenceInstantUtc, timeline.yearConvention) {
                                        VimshottariDashaCalculator.pratyantardashasFor(
                                            antardasha = antar,
                                            birthUtc = timeline.birthUtc,
                                            referenceInstantUtc = timeline.referenceInstantUtc,
                                            yearConvention = timeline.yearConvention,
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.padding(top = 6.dp, start = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            text = if (isTe) "ప్రత్యంతర్దశలు" else "Pratyantardashas",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = BrandSecondaryTeal,
                                        )
                                        pratyantars.forEach { p ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(
                                                    text = "${p.lord.shortLabel(language)}${if (p.isPartialBirthPeriod) "*" else ""}",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = if (p.status == DashaStatus.ACTIVE) FontWeight.Bold else FontWeight.Normal,
                                                )
                                                Text(
                                                    text = "${formatDashaDate(p.startUtc, zoneId)} – ${formatDashaDate(p.endUtc, zoneId)}",
                                                    fontSize = 10.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(status: DashaStatus, language: Language) {
    val bg = when (status) {
        DashaStatus.ACTIVE -> BrandSecondaryTeal
        DashaStatus.PAST -> MaterialTheme.colorScheme.surfaceVariant
        DashaStatus.UPCOMING -> BrandAntiqueGold.copy(alpha = 0.22f)
    }
    val fg = when (status) {
        DashaStatus.ACTIVE -> BrandCream
        DashaStatus.PAST -> MaterialTheme.colorScheme.onSurfaceVariant
        DashaStatus.UPCOMING -> MaterialTheme.colorScheme.onSurface
    }
    Surface(shape = RoundedCornerShape(4.dp), color = bg) {
        Text(
            text = status.label(language),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun DashaNonPredictiveNote(isTe: Boolean) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("dasha_non_predictive_note"),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp), tint = BrandSecondaryTeal)
            Text(
                text = if (isTe) {
                    "వింశోత్తరి దశలు సంప్రదాయ జ్యోతిష్య కాల విభజన మాత్రమే. ఇవి ఆరోగ్య, ఆర్థిక, వివాహ లేదా జీవిత సంఘటనల హామీలు కావు."
                } else {
                    "Vimshottari Dashas are traditional astronomical time divisions only — not guaranteed predictions of health, finances, marriage, or life events."
                },
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun formatDashaDate(instant: Instant, zoneId: ZoneId): String =
    instant.atZone(zoneId).toLocalDate().format(dashaDateFmt)

private fun formatDurationYMD(seconds: Long, conv: DashaYearConvention, isTe: Boolean): String {
    val totalDays = seconds / 86_400.0
    val years = (totalDays / conv.daysPerYear).toInt()
    val remAfterYears = totalDays - years * conv.daysPerYear
    val monthLen = conv.daysPerYear / 12.0
    val months = (remAfterYears / monthLen).toInt().coerceIn(0, 11)
    val days = (remAfterYears - months * monthLen).toInt().coerceIn(0, 30)
    return if (isTe) "${years} సం. ${months} నె. ${days} రో." else "${years}y ${months}m ${days}d"
}
