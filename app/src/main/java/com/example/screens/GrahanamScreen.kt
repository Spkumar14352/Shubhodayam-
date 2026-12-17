package com.example.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.components.ImageShareSheet
import com.example.data.eclipses.Eclipse
import com.example.data.eclipses.EclipseBody
import com.example.data.model.AppConfig
import com.example.data.model.City
import com.example.data.model.Language
import com.example.i18n.Translations
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.muhurthamColors
import com.example.utils.InfoCardGenerator
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DATE_TIME = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
private val DATE = DateTimeFormatter.ofPattern("dd MMMM yyyy (EEE)", Locale.ENGLISH)

@Composable
fun GrahanamScreen(
    language: Language,
    city: City,
    eclipses: List<Eclipse>?,
    onCardShared: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val isTelugu = language == Language.TELUGU
    fun t(te: String, en: String) = if (isTelugu) te else en
    var sharing by remember { mutableStateOf<Eclipse?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Upcoming, 1 = Past

    val now = remember { LocalDateTime.now() }
    val filteredEclipses = remember(eclipses, selectedTab) {
        val all = eclipses ?: return@remember null
        if (selectedTab == 0) {
            all.filter { !it.end.isBefore(now) }.ifEmpty { all }
        } else {
            all.filter { it.end.isBefore(now) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("grahanam_screen")
    ) {
        SubScreenHeader(
            title = Translations.tr("menu_grahanam", language),
            subtitle = if (isTelugu) "Grahanam (Eclipses)" else "గ్రహణం (Eclipses)",
            leadingIcon = Icons.Default.DarkMode,
            onBack = onBack
        )

        if (filteredEclipses == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            return@Column
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Upcoming / Past segmented toggle
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GrahanamTabPill(
                            teLabel = "రాబోయేవి",
                            enLabel = "Upcoming",
                            isTelugu = isTelugu,
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            modifier = Modifier.weight(1f)
                        )
                        GrahanamTabPill(
                            teLabel = "గతవి",
                            enLabel = "Past",
                            isTelugu = isTelugu,
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                Text(
                    text = t(
                        "రాబోయే ${com.example.data.eclipses.EclipseConstants.LOOKAHEAD_MONTHS} నెలల గ్రహణాలు – ${city.nameTe} సమయాలు (IST)",
                        "Eclipses in the next ${com.example.data.eclipses.EclipseConstants.LOOKAHEAD_MONTHS} months – timings for ${city.nameEn} (IST)"
                    ),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (filteredEclipses.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = if (selectedTab == 1) {
                                t("ఈ కాలంలో గత గ్రహణాల రికార్డులు లేవు.", "No past eclipses in this lookahead window.")
                            } else {
                                t("ఈ కాలంలో గ్రహణాలు లేవు.", "No eclipses in this period.")
                            },
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp, horizontal = 16.dp)
                        )
                    }
                }
            }

            items(filteredEclipses, key = { it.id }) { eclipse ->
                EclipseCard(language, city, eclipse, onShare = { sharing = eclipse })
            }

            item { TraditionalCustomsCard(language) }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    sharing?.let { eclipse ->
        val title = if (isTelugu) eclipse.nameTe else eclipse.nameEn
        ImageShareSheet(
            language = language,
            title = title,
            shareText = "$title – ${eclipse.start.format(DATE)} – Shubhodaya app: ${AppConfig.PLAY_STORE_URL}",
            onShared = onCardShared,
            onDismiss = { sharing = null },
            createBitmap = {
                InfoCardGenerator.createCard(
                    title = title,
                    subtitle = "${eclipse.start.format(DATE)} • ${if (isTelugu) city.nameTe else city.nameEn} (IST)",
                    rows = timingRows(language, eclipse),
                    notes = eclipseNotes(language, city, eclipse)
                )
            }
        )
    }
}

@Composable
private fun GrahanamTabPill(
    teLabel: String,
    enLabel: String,
    isTelugu: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(11.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isTelugu) teLabel else enLabel,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (isTelugu) enLabel else teLabel,
                fontSize = 10.sp,
                color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun timingRows(language: Language, eclipse: Eclipse): List<Pair<String, String>> {
    val isTelugu = language == Language.TELUGU
    fun t(te: String, en: String) = if (isTelugu) te else en
    return listOfNotNull(
        t("స్పర్శ (ప్రారంభం)", "Sparsha (Start)") to eclipse.start.format(DATE_TIME),
        t("మధ్య (గరిష్ఠం)", "Madhya (Maximum)") to eclipse.peak.format(DATE_TIME),
        t("మోక్షం (ముగింపు)", "Moksha (End)") to eclipse.end.format(DATE_TIME),
        t("వ్యవధి", "Duration") to formatDuration(eclipse.duration, isTelugu),
        eclipse.sutakStart?.let {
            t("సూతకం (వేధ) ప్రారంభం", "Sutak (Vedha) Begins") to it.format(DATE_TIME)
        }
    )
}

private fun eclipseNotes(language: Language, city: City, eclipse: Eclipse): List<String> {
    val isTelugu = language == Language.TELUGU
    fun t(te: String, en: String) = if (isTelugu) te else en
    return listOfNotNull(
        if (eclipse.isVisible) {
            t("${city.nameTe} నుండి కనిపిస్తుంది.", "Visible from ${city.nameEn}.")
        } else {
            t(
                "${city.nameTe} నుండి కనిపించదు. సాధారణంగా కనిపించే గ్రహణాలకే సూతకం పాటిస్తారు.",
                "Not visible from ${city.nameEn}. Sutak is usually observed only for eclipses visible locally."
            )
        },
        if (!eclipse.isTraditionallyObserved) {
            t("ఉపచ్ఛాయ గ్రహణం – సంప్రదాయంగా సాధారణంగా పాటించరు.", "Penumbral eclipse – not usually observed traditionally.")
        } else null,
        if (eclipse.body == EclipseBody.SOLAR) {
            t("సూర్యుని నేరుగా ఎప్పుడూ చూడవద్దు – ధృవీకరించిన గ్రహణ కళ్లద్దాలు వాడండి.", "Never look at the Sun directly – use certified eclipse glasses.")
        } else null
    )
}

private fun formatDuration(duration: Duration, isTelugu: Boolean): String {
    val hours = duration.toHours()
    val minutes = duration.toMinutes() % 60
    return if (isTelugu) "$hours గం $minutes ని" else "$hours h $minutes min"
}

@Composable
private fun EclipseVisualBadge(body: EclipseBody, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(68.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.radialGradient(
                    colors = if (body == EclipseBody.SOLAR) {
                        listOf(Color(0xFF2B1C06), Color(0xFF0A1014))
                    } else {
                        listOf(Color(0xFF2B110E), Color(0xFF0A1014))
                    }
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension * 0.30f
            if (body == EclipseBody.SOLAR) {
                // Radiant golden corona glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFD54F).copy(alpha = 0.95f),
                            Color(0xFFFF8F00).copy(alpha = 0.50f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = radius * 1.65f
                    ),
                    radius = radius * 1.65f,
                    center = center
                )
                // Eclipsed dark sun disc
                drawCircle(
                    color = Color(0xFF0C0E10),
                    radius = radius * 0.92f,
                    center = center
                )
            } else {
                // Copper-red lunar eclipse glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE67E45).copy(alpha = 0.45f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = radius * 1.55f
                    ),
                    radius = radius * 1.55f,
                    center = center
                )
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFF3B387),
                            Color(0xFFC85A32),
                            Color(0xFF6B2415)
                        ),
                        start = Offset(center.x - radius, center.y - radius),
                        end = Offset(center.x + radius, center.y + radius)
                    ),
                    radius = radius,
                    center = center
                )
            }
        }
    }
}

@Composable
private fun EclipseCard(language: Language, city: City, eclipse: Eclipse, onShare: () -> Unit) {
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("eclipse_card_${eclipse.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top header with eclipse disc visual + bilingual name & date
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                EclipseVisualBadge(body = eclipse.body)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isTelugu) eclipse.nameTe else eclipse.nameEn,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isTelugu) eclipse.nameEn else eclipse.nameTe,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = eclipse.start.format(DATE),
                        fontSize = 13.sp,
                        fontFamily = RobotoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = muhurtham.goldAccent
                    )
                }
            }

            // Visibility status bar (green when visible, neutral grey when not visible)
            val visibilityBg = if (eclipse.isVisible) muhurtham.auspiciousGreenBg else MaterialTheme.colorScheme.surfaceVariant
            val visibilityBorder = if (eclipse.isVisible) muhurtham.auspiciousGreenBorder else MaterialTheme.colorScheme.outlineVariant
            val visibilityColor = if (eclipse.isVisible) muhurtham.auspiciousGreen else muhurtham.offlineGrey
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = visibilityBg,
                border = BorderStroke(1.dp, visibilityBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = null,
                        tint = visibilityColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = when {
                            eclipse.isVisible && isTelugu -> "${city.nameTe} లో కనిపిస్తుంది • Visible"
                            eclipse.isVisible -> "Visible in ${city.nameEn}"
                            isTelugu -> "${city.nameTe} లో కనిపించదు • Not visible"
                            else -> "Not visible in ${city.nameEn}"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = visibilityColor
                    )
                }
            }

            // Timings block
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isTelugu) "సమయం (IST)" else "Timings (IST)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    timingRows(language, eclipse).forEach { (label, value) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = value,
                                fontSize = 12.sp,
                                fontFamily = RobotoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Notes & safety alert
            eclipseNotes(language, city, eclipse).forEach { note ->
                val isSafety = note.contains("glasses") || note.contains("కళ్లద్దాలు")
                if (isSafety) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = muhurtham.inauspiciousRedBg,
                        border = BorderStroke(1.dp, muhurtham.inauspiciousRedBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = muhurtham.inauspiciousRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = note,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = muhurtham.inauspiciousRed
                            )
                        }
                    }
                } else {
                    Text(
                        text = note,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Share CTA
            Button(
                onClick = onShare,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("eclipse_share_${eclipse.id}")
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = Translations.tr("share_on_whatsapp", language),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun TraditionalCustomsCard(language: Language) {
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors
    val customs = if (isTelugu) {
        listOf(
            "చాలా కుటుంబాలు ఈ సమయంలో వంట చేయడం, భోజనం చేయడం మానుకుంటాయి.",
            "గ్రహణ సమయంలో దేవాలయాలు సాధారణంగా మూసివేస్తారు; శుద్ధి తర్వాత తిరిగి తెరుస్తారు.",
            "మోక్షం తర్వాత స్నానం చేయడం సాధారణ ఆచారం.",
            "చాలా మంది గ్రహణ సమయంలో జపం, ధ్యానం చేస్తారు."
        )
    } else {
        listOf(
            "Many families avoid cooking and eating during this period.",
            "Temples usually close during grahanam and reopen after cleansing.",
            "Bathing after moksha is a common custom.",
            "Many people chant or meditate during the eclipse."
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("grahanam_customs"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = muhurtham.goldSoftBg),
        border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (isTelugu) "సంప్రదాయ ఆచారాలు" else "Traditional Customs",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            customs.forEach {
                Text(
                    text = "• $it",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = muhurtham.inauspiciousRedBg,
                border = BorderStroke(1.dp, muhurtham.inauspiciousRedBorder)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = muhurtham.inauspiciousRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isTelugu) {
                            "సూర్య గ్రహణాన్ని నేరుగా ఎప్పుడూ చూడవద్దు – ధృవీకరించిన గ్రహణ కళ్లద్దాలు వాడండి."
                        } else {
                            "Never look at the Sun directly – use certified eclipse glasses."
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = muhurtham.inauspiciousRed
                    )
                }
            }
        }
    }
}

/** The next eclipse starting within [days] days of [now], or null. */
fun upcomingEclipseWithin(eclipses: List<Eclipse>, now: LocalDateTime, days: Long): Eclipse? =
    eclipses.firstOrNull { it.end > now && !it.start.toLocalDate().isAfter(now.toLocalDate().plusDays(days)) }
