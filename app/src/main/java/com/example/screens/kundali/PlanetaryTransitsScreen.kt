package com.example.screens.kundali

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.TransitEventsUiState
import com.example.TransitUiState
import com.example.astrology.transit.SaturnTransitClassification
import com.example.astrology.transit.TransitEvent
import com.example.astrology.transit.TransitEventType
import com.example.astrology.transit.TransitGrahaPosition
import com.example.astrology.transit.TransitReferenceFrame
import com.example.astrology.transit.TransitSnapshot
import com.example.astrology.transit.TransitTraversalKind
import com.example.data.model.Language
import com.example.ui.theme.BrandAntiqueGold
import com.example.ui.theme.BrandCream
import com.example.ui.theme.BrandDeepTeal
import com.example.ui.theme.BrandSecondaryTeal
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val transitDateFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val transitEventFmt = DateTimeFormatter.ofPattern("d MMM yyyy HH:mm", Locale.ENGLISH)

@Composable
fun PlanetaryTransitsTabSection(
    transitUiState: TransitUiState,
    transitEventsUiState: TransitEventsUiState,
    referenceDate: LocalDate,
    displayTimeZoneId: String,
    language: Language,
    onSelectDate: (LocalDate) -> Unit,
    onSearchEvents: (daysForward: Int) -> Unit,
    onCancelSearch: () -> Unit,
) {
    val isTe = language == Language.TELUGU
    var referenceFrame by remember { mutableStateOf(TransitReferenceFrame.MOON_RELATIVE) }
    var searchDays by remember { mutableIntStateOf(90) }
    val zone = remember(displayTimeZoneId) {
        runCatching { ZoneId.of(displayTimeZoneId) }.getOrElse { ZoneId.of("UTC") }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("transits_tab_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Reference date selector strip
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isTe) "గ్రహ గోచార తేదీ" else "Transit Reference Date",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                    )
                    Text(
                        text = "${referenceDate.format(transitDateFmt)} • ${zone.id}",
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = BrandSecondaryTeal,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedButton(
                        onClick = { onSelectDate(referenceDate.minusDays(1)) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("transit_prev_day_btn"),
                    ) { Text(if (isTe) "-1 రోజు" else "-1d") }
                    OutlinedButton(
                        onClick = { onSelectDate(LocalDate.now()) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("transit_today_btn"),
                    ) { Text(if (isTe) "ఈరోజు" else "Today") }
                    OutlinedButton(
                        onClick = { onSelectDate(referenceDate.plusDays(1)) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("transit_next_day_btn"),
                    ) { Text(if (isTe) "+1 రోజు" else "+1d") }
                    OutlinedButton(
                        onClick = { onSelectDate(referenceDate.plusDays(30)) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("transit_plus_30d_btn"),
                    ) { Text(if (isTe) "+30 రో." else "+30d") }
                }
                Text(
                    text = if (isTe) {
                        "గమనిక: ఇతర తేదీలకు 12:00 UTC వద్ద గ్రహ స్థానాలు లెక్కించబడతాయి (జన్మ సమయానికి కాదు)."
                    } else {
                        "Note: Past/future transit dates are evaluated at 12:00 UTC (never applied to unknown birth times)."
                    },
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Reference frame selector (strictly separated Moon vs Lagna)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TransitReferenceFrame.entries.forEach { frame ->
                FilterChip(
                    selected = referenceFrame == frame,
                    onClick = { referenceFrame = frame },
                    label = { Text(frame.label(language), maxLines = 1) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("transit_frame_${frame.name.lowercase()}"),
                )
            }
        }

        when (transitUiState) {
            TransitUiState.Idle, is TransitUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp)
                        .testTag("transit_loading_indicator"),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
            is TransitUiState.Loaded -> {
                val snap = transitUiState.snapshot
                MappingHonestyBanner(snap, isTe)

                // Neutral Saturn classification card (when personalized Moon sign is available)
                snap.saturnClassification?.let { sc ->
                    SaturnClassificationCard(sc, language)
                }

                // Navagraha Transit Table
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transit_positions_card"),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isTe) "గ్రహ గోచారం (నవగ్రహాలు)" else "Navagraha Transit Positions",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        )
                        Text(
                            text = if (isTe) {
                                "అయనాంశం (సగటు లాహిరి): ${formatDegTab(snap.ayanamsaDeg)}"
                            } else {
                                "Preliminary Mean Lahiri Ayanamsa: ${formatDegTab(snap.ayanamsaDeg)}"
                            },
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider()
                        snap.grahas.forEach { g ->
                            TransitGrahaRow(g, referenceFrame, language)
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                        }
                    }
                }
            }
        }

        // Upcoming Transit Events Search
        UpcomingEventsCard(
            transitEventsUiState = transitEventsUiState,
            searchDays = searchDays,
            zoneId = zone,
            language = language,
            onSelectDays = { searchDays = it },
            onSearch = { onSearchEvents(searchDays) },
            onCancel = onCancelSearch,
        )
    }
}

@Composable
private fun MappingHonestyBanner(snap: TransitSnapshot, isTe: Boolean) {
    val isLimited = !snap.hasPersonalizedMoonMapping || !snap.hasPersonalizedLagnaMapping
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isLimited) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        border = BorderStroke(1.dp, if (isLimited) BrandAntiqueGold.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("transit_mapping_banner"),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = if (isLimited) Icons.Default.Warning else Icons.Default.Info,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = if (isLimited) MaterialTheme.colorScheme.onSecondaryContainer else BrandSecondaryTeal,
            )
            Text(
                text = if (isTe) snap.mappingNoteTe else snap.mappingNoteEn,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = if (isLimited) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SaturnClassificationCard(
    classification: SaturnTransitClassification,
    language: Language,
) {
    val isTe = language == Language.TELUGU
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, BrandAntiqueGold.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("transit_saturn_classification_card"),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = if (isTe) "శని గోచార సంప్రదాయ వర్గీకరణ (సమాచారం మాత్రమే)" else "Traditional Saturn Transit Classification (Informational)",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = BrandSecondaryTeal,
            )
            Text(
                text = classification.label(language),
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
            Text(
                text = classification.description(language),
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TransitGrahaRow(
    g: TransitGrahaPosition,
    frame: TransitReferenceFrame,
    language: Language,
) {
    val isTe = language == Language.TELUGU
    val houseNum = when (frame) {
        TransitReferenceFrame.MOON_RELATIVE -> g.houseFromMoon
        TransitReferenceFrame.LAGNA_RELATIVE -> g.houseFromLagna
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("transit_graha_row_${g.id.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1.2f)) {
            Text(text = g.id.displayName(language), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text(
                text = g.motionStatus.label(language) + (g.speedDegPerDay?.let { String.format(Locale.US, " (%+.2f°/d)", it) } ?: ""),
                fontSize = 9.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(modifier = Modifier.weight(1.45f)) {
            Text(
                text = "${if (isTe) g.rashi.nameTe else g.rashi.nameEn} ${formatDegMinTab(g.rashi.degreeInRashi)}",
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "${if (isTe) g.nakshatra.nameTe else g.nakshatra.nameEn} • P${g.pada}",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(modifier = Modifier.weight(0.85f), horizontalAlignment = Alignment.End) {
            Text(
                text = houseNum?.let { if (isTe) "${it}వ భావం" else "H$it" } ?: "—",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = if (houseNum != null) BrandSecondaryTeal else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            g.natalRashi?.let { nr ->
                Text(
                    text = if (isTe) "జన్మ: ${nr.nameTe}" else "N: ${nr.nameEn.take(3)}",
                    fontSize = 9.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun UpcomingEventsCard(
    transitEventsUiState: TransitEventsUiState,
    searchDays: Int,
    zoneId: ZoneId,
    language: Language,
    onSelectDays: (Int) -> Unit,
    onSearch: () -> Unit,
    onCancel: () -> Unit,
) {
    val isTe = language == Language.TELUGU
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("transit_events_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = if (isTe) "రాబోయే గ్రహ సంచారాలు" else "Upcoming Transit Events",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(30, 90, 180, 365).forEach { days ->
                    FilterChip(
                        selected = searchDays == days,
                        onClick = { onSelectDays(days) },
                        label = { Text(if (isTe) "$days రో." else "${days}d") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("transit_range_chip_$days"),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (transitEventsUiState is TransitEventsUiState.Searching) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("transit_cancel_search_btn"),
                    ) {
                        Text(if (isTe) "రద్దు చేయండి" else "Cancel Search")
                    }
                    Spacer(Modifier.width(4.dp))
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Button(
                        onClick = onSearch,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandDeepTeal,
                            contentColor = BrandCream,
                        ),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("transit_search_events_btn"),
                    ) {
                        Text(if (isTe) "సంచారాలు వెతకండి" else "Search Events")
                    }
                }
            }

            when (transitEventsUiState) {
                TransitEventsUiState.Idle -> {
                    Text(
                        text = if (isTe) {
                            "రాశి మార్పులు, నక్షత్ర మార్పులు, వక్ర/మార్గి స్థానాలు మరియు సగటు రాహు/కేతు రాశి మార్పులను ఆఫ్‌లైన్‌లో వెతకండి."
                        } else {
                            "Compute offline Rashi ingresses, Nakshatra ingresses, retrograde/direct stations, and mean node sign changes."
                        },
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                is TransitEventsUiState.Searching -> {
                    Text(
                        text = if (isTe) "లెక్కిస్తోంది..." else "Scanning ephemeris with bisection refinement…",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TransitEventsUiState.Cancelled -> {
                    Text(
                        text = if (isTe) "శోధన రద్దు చేయబడింది." else "Transit event search cancelled.",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                is TransitEventsUiState.Error -> {
                    Text(
                        text = if (isTe) transitEventsUiState.messageTe else transitEventsUiState.messageEn,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                is TransitEventsUiState.Completed -> {
                    val res = transitEventsUiState.result
                    Text(
                        text = if (isTe) {
                            "${res.events.size} సంఘటనలు కనుగొనబడ్డాయి (గరిష్ట ఖచ్చితత్వం ±${res.maxToleranceSeconds} సె.)"
                        } else {
                            "${res.events.size} events found (max tolerance ±${res.maxToleranceSeconds} s, displayed in ${zoneId.id})"
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider()
                    res.events.take(80).forEach { ev ->
                        TransitEventRow(ev, zoneId, language)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                    if (res.events.size > 80) {
                        Text(
                            text = if (isTe) "మొదటి 80 సంఘటనలు చూపబడ్డాయి." else "Showing first 80 of ${res.events.size} events.",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransitEventRow(ev: TransitEvent, zoneId: ZoneId, language: Language) {
    val isTe = language == Language.TELUGU
    val formatted = ev.instantUtc.atZone(zoneId).format(transitEventFmt)
    val transition = if (isTe) "${ev.fromLabelTe} → ${ev.toLabelTe}" else "${ev.fromLabelEn} → ${ev.toLabelEn}"
    val isStation = ev.eventType == TransitEventType.STATION_RETROGRADE || ev.eventType == TransitEventType.STATION_DIRECT
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "${ev.grahaId.displayName(language)} • ${ev.eventType.label(language)}",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp,
                    color = if (isStation) BrandSecondaryTeal else MaterialTheme.colorScheme.onSurface,
                )
                if (ev.traversalKind != TransitTraversalKind.NORMAL_FORWARD) {
                    val badgeColor = if (ev.isRepeatedByRetrograde) {
                        BrandAntiqueGold.copy(alpha = 0.24f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                    Surface(shape = RoundedCornerShape(4.dp), color = badgeColor) {
                        Text(
                            text = ev.traversalKind.label(language),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }
            }
            Text(text = transition, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            text = formatted,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
