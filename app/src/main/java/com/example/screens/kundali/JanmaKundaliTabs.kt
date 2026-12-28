package com.example.screens.kundali

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.astrology.kundali.AdvancedGrahaDetail
import com.example.astrology.kundali.BhavaAnalysis
import com.example.astrology.kundali.BhavaHouse
import com.example.astrology.kundali.BoundaryStability
import com.example.astrology.kundali.GrahaDignity
import com.example.astrology.kundali.HouseSystemType
import com.example.astrology.kundali.JanmaKundaliChart
import com.example.astrology.kundali.NavamsaCalculator
import com.example.astrology.kundali.NavamsaPlacement
import com.example.astrology.vedic.VedicClassifier
import com.example.data.model.Language
import com.example.ui.theme.BrandAntiqueGold
import com.example.ui.theme.BrandSecondaryTeal
import java.util.Locale

enum class KundaliTab(
    val labelEn: String,
    val labelTe: String,
    val testTag: String,
) {
    OVERVIEW("Overview", "సారాంశం", "kundali_tab_overview"),
    D1_RASHI("D1 Rashi", "రాశి చక్రం", "kundali_tab_d1"),
    D9_NAVAMSA("D9 Navamsa", "నవాంశ చక్రం", "kundali_tab_d9"),
    BHAVA("Bhava", "భావ చక్రం", "kundali_tab_bhava"),
    GRAHA_DETAILS("Graha Details", "గ్రహ వివరాలు", "kundali_tab_grahas"),
    DASHA("Dasha", "మహాదశ", "kundali_tab_dasha"),
    TRANSITS("Transits", "గ్రహ గోచారం", "kundali_tab_transits"),
    METHODS("Methods", "గణన విధానం", "kundali_tab_methods");

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

@Composable
fun D9NonDefiniteBanner(
    chart: JanmaKundaliChart,
    isTe: Boolean,
) {
    val u = chart.uncertainty
    val lang = if (isTe) Language.TELUGU else Language.ENGLISH
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("kundali_d9_non_definite_banner"),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = if (isTe) {
                        "నవాంశ (D9) చక్రం నిర్ధారితం కాదు"
                    } else {
                        "D9 Navamsa Is Not Definite for These Inputs"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                val details = buildList {
                    if (u.d9LagnaStability != BoundaryStability.STABLE) {
                        add(
                            if (isTe) "నవాంశ లగ్నం: ${u.d9LagnaStability.label(lang)}"
                            else "D9 Lagna: ${u.d9LagnaStability.label(lang)}",
                        )
                    }
                    if (u.d9MoonStability != BoundaryStability.STABLE) {
                        add(
                            if (isTe) "నవాంశ చంద్రుడు: ${u.d9MoonStability.label(lang)}"
                            else "D9 Moon: ${u.d9MoonStability.label(lang)}",
                        )
                    }
                    if (u.coordinateSensitiveD9Lagna) {
                        add(
                            if (isTe) "జన్మస్థల కోఆర్డినేట్ సున్నితత్వం (±0.05°)"
                            else "Sensitive to city/town centroid (±0.05°)",
                        )
                    }
                    if (u.d9PlanetInstabilities.isNotEmpty()) {
                        val names = u.d9PlanetInstabilities.joinToString(", ") { it.shortLabel(lang) }
                        add(
                            if (isTe) "సరిహద్దు దగ్గర గ్రహాలు: $names"
                            else "Near 3°20′ boundary: $names",
                        )
                    }
                }
                Text(
                    text = details.joinToString(" • "),
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                    text = if (isTe) {
                        "D9 3°20′ భాగాలు D1 కంటే 9 రెట్లు వేగంగా మారతాయి కాబట్టి D1 స్థిరత్వం ఆధారంగా D9ను స్థిరమని భావించలేము."
                    } else {
                        "Because 3°20′ Navamsa divisions flip 9× faster than D1 signs, D9 stability is evaluated independently and shown as nominal only."
                    },
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f),
                )
            }
        }
    }
}

@Composable
fun NavamsaTabSection(
    chart: JanmaKundaliChart,
    language: Language,
    selectedD9RashiIndex: Int?,
    onSelectD9Rashi: (Int) -> Unit,
) {
    val isTe = language == Language.TELUGU
    val nav = chart.navamsa
    val isDefiniteD9 = chart.uncertainty.isDefiniteD9Chart

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!isDefiniteD9) {
            D9NonDefiniteBanner(chart = chart, isTe = isTe)
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, BrandAntiqueGold.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("kundali_d9_rule_notice"),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Default.Info, contentDescription = null, tint = BrandSecondaryTeal, modifier = Modifier.size(18.dp))
                Text(
                    text = if (isTe) NavamsaCalculator.RULE_SUMMARY_TE else NavamsaCalculator.RULE_SUMMARY_EN,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Text(
            text = if (!isDefiniteD9) {
                if (isTe) "నమూనా దక్షిణ భారతీయ D9 నవాంశ చక్రం (నిర్ధారితం కాదు)" else "Nominal South Indian D9 Navamsa (Not Definite)"
            } else {
                if (isTe) "దక్షిణ భారతీయ D9 నవాంశ చక్రం" else "South Indian D9 Navamsa Chart"
            },
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onBackground,
        )

        SouthIndianNavamsaChart(
            navamsa = nav,
            language = language,
            isDefiniteD9 = isDefiniteD9,
            selectedRashiIndex = selectedD9RashiIndex,
            onSelectRashi = onSelectD9Rashi,
        )

        Text(
            text = if (isTe) {
                "ల: నవాంశ లగ్నం • (వ.త): వర్గోత్తమం (D1=D9) • *: రాహు/కేతు (సగటు చంద్ర పాతాలు)"
            } else {
                "La: D9 Lagna • (V): Vargottama (D1=D9) • *: Rahu/Ketu (mean lunar nodes)"
            },
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // D9 Placement Table
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("kundali_d9_table"),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isTe) "D9 నవాంశ స్థానాలు (వర్గ విభజన)" else "D9 Navamsa Placements (Derived Classification)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
                nav.navamsaLagna?.let { d9Lagna ->
                    NavamsaPlacementRow(placement = d9Lagna, language = language)
                    HorizontalDivider()
                }
                nav.grahas.forEach { placement ->
                    NavamsaPlacementRow(placement = placement, language = language)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }
            }
        }
    }
}

@Composable
private fun NavamsaPlacementRow(
    placement: NavamsaPlacement,
    language: Language,
) {
    val isTe = language == Language.TELUGU
    val name = placement.id?.displayName(language) ?: if (isTe) "నవాంశ లగ్నం" else "Navamsa Lagna"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("kundali_d9_row_${placement.id?.name?.lowercase() ?: "lagna"}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1.35f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = name, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (placement.isVargottama) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = BrandAntiqueGold.copy(alpha = 0.25f),
                    ) {
                        Text(
                            text = if (isTe) "వర్గో." else "V",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }
            }
            Text(
                text = "${placement.modality.label(language)} • P${placement.navamsaPart}/9",
                fontSize = 9.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(modifier = Modifier.weight(1.1f)) {
            Text(
                text = "D1: ${if (isTe) placement.d1Rashi.nameTe else placement.d1Rashi.nameEn}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = formatDegMinTab(placement.d1Rashi.degreeInRashi),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(modifier = Modifier.weight(1.1f), horizontalAlignment = Alignment.End) {
            Text(
                text = if (isTe) placement.d9Rashi.nameTe else placement.d9Rashi.nameEn,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (placement.isVargottama) BrandSecondaryTeal else MaterialTheme.colorScheme.onSurface,
            )
            if (placement.nearBoundary) {
                Text(
                    text = if (isTe) "సరిహద్దు దగ్గర" else "Near boundary",
                    fontSize = 9.5.sp,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
fun BhavaTabSection(
    analysis: BhavaAnalysis,
    selectedSystem: HouseSystemType,
    onSelectSystem: (HouseSystemType) -> Unit,
    language: Language,
) {
    val isTe = language == Language.TELUGU

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Distinct system selector chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                HouseSystemType.WHOLE_SIGN to (if (isTe) "సంపూర్ణ రాశి" else "Whole-Sign"),
                HouseSystemType.EQUAL_ASC_CUSP to (if (isTe) "సమాన భావం (Asc ప్రారంభం)" else "Equal (Asc Cusp)"),
                HouseSystemType.EQUAL_LAGNA_MIDPOINT to (if (isTe) "భావ చలితం (సమానం)" else "Bhava Chalit (Equal-Span)"),
            ).forEach { (sys, shortLabel) ->
                FilterChip(
                    selected = selectedSystem == sys,
                    onClick = { onSelectSystem(sys) },
                    label = { Text(shortLabel, maxLines = 1) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("bhava_system_chip_${sys.name.lowercase()}"),
                )
            }
        }

        // Convention clarity card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("kundali_bhava_convention_note"),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = selectedSystem.label(language),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
                Text(
                    text = if (isTe) analysis.conventionNotesTe else analysis.conventionNotesEn,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Astronomical Midheaven (MC) Reference Card
        if (analysis.midheavenSiderealDeg != null && analysis.midheavenTropicalDeg != null) {
            val mcRashi = VedicClassifier.classifyRashi(analysis.midheavenSiderealDeg)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, BrandAntiqueGold.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth().testTag("kundali_mc_reference_card"),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isTe) "ఖగోళ మధ్యాకాశం (MC రిఫరెన్స్)" else "Midheaven (MC — Reference Only)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                        )
                        Text(
                            text = if (isTe) mcRashi.nameTe else mcRashi.nameEn,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Sid ${formatDegTab(analysis.midheavenSiderealDeg)}",
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Trp ${formatDegTab(analysis.midheavenTropicalDeg)}",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // House table for selected system
        if (!analysis.isAvailable) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth().testTag("kundali_bhava_unavailable_card"),
            ) {
                Text(
                    text = if (isTe) {
                        "లగ్నం నిర్వచించబడనందున భావ గణనలు అందుబాటులో లేవు."
                    } else {
                        "House calculations are unavailable because Ascendant (Lagna) is undefined for these inputs."
                    },
                    modifier = Modifier.padding(14.dp),
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        } else {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("kundali_bhava_table"),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    when (selectedSystem) {
                        HouseSystemType.WHOLE_SIGN -> {
                            Text(
                                text = if (isTe) "సంపూర్ణ రాశి భావాలు (Whole-Sign)" else "Whole-Sign Houses (Rashi = House)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                            analysis.wholeSignHouses.forEach { house ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (isTe) "${house.houseNumber}వ భావం" else "H${house.houseNumber}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        modifier = Modifier.width(68.dp),
                                    )
                                    Text(
                                        text = if (isTe) house.rashi.nameTe else house.rashi.nameEn,
                                        fontSize = 12.sp,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = if (house.occupyingGrahas.isEmpty()) "—" else house.occupyingGrahas.joinToString(", ") { it.shortLabel(language) },
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                        HouseSystemType.EQUAL_ASC_CUSP -> {
                            Text(
                                text = if (isTe) "సమాన భావాలు (లగ్నం 1వ భావ ప్రారంభం)" else "Equal Houses (Asc = House 1 Start Cusp)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                            analysis.equalAscCuspHouses.forEach { house ->
                                BhavaHouseRow(house = house, showMidpointLabel = false, language = language)
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                        HouseSystemType.EQUAL_LAGNA_MIDPOINT, HouseSystemType.SRIPATI_UNEQUAL -> {
                            Text(
                                text = if (isTe) "సమాన-విస్తీర్ణ భావ చలితం (లగ్నం మధ్య బిందువు — శ్రీపతి కాదు)" else "Equal-Span Bhava Chalit (Asc = 1st Madhya, Not Sripati)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                            analysis.equalLagnaMidpointChalit.forEach { house ->
                                BhavaHouseRow(house = house, showMidpointLabel = true, language = language)
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }

        // Explicit Sripati Unavailable Notice
        analysis.unsupportedSystems.forEach { note ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, BrandAntiqueGold.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth().testTag("kundali_sripati_unavailable_card"),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text(
                            text = note.system.label(language),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    Text(
                        text = if (isTe) note.reasonTe else note.reasonEn,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun BhavaHouseRow(
    house: BhavaHouse,
    showMidpointLabel: Boolean,
    language: Language,
) {
    val isTe = language == Language.TELUGU
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("bhava_row_${house.houseNumber}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.width(64.dp)) {
            Text(
                text = if (isTe) "${house.houseNumber}వ భావం" else "H${house.houseNumber}",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
            )
            Text(
                text = if (isTe) house.rashiAtMidpoint.nameTe else house.rashiAtMidpoint.nameEn.take(3),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(modifier = Modifier.weight(1.3f)) {
            Text(
                text = (if (showMidpointLabel) (if (isTe) "మధ్య: " else "Madhya: ") else (if (isTe) "మధ్య: " else "Mid: ")) +
                    formatDegTab(house.midpointSiderealDeg),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = (if (isTe) "సంధి: " else "Sandhi: ") +
                    "${formatDegTab(house.startBoundarySiderealDeg)}–${formatDegTab(house.endBoundarySiderealDeg)}",
                fontSize = 9.5.sp,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = if (house.occupyingGrahas.isEmpty()) "—" else house.occupyingGrahas.joinToString(", ") { it.shortLabel(language) },
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.7f),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GrahaDetailsTabSection(
    details: List<AdvancedGrahaDetail>,
    language: Language,
) {
    val isTe = language == Language.TELUGU
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = if (isTe) {
                "గ్రహ వివరాలు — సంప్రదాయ వర్గీకరణ మాత్రమే (బలం స్కోర్లు లేదా భవిష్యవాణి కాదు)"
            } else {
                "Graha Details — Traditional Classifications Only (No Strength Scores or Predictions)"
            },
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        details.forEach { d ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("graha_detail_card_${d.id.name.lowercase()}"),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = d.id.displayName(language),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                            Text(
                                text = "${if (isTe) d.rashi.nameTe else d.rashi.nameEn} ${formatDegMinTab(d.rashi.degreeInRashi)} • " +
                                    "D9: ${if (isTe) d.navamsaRashi.nameTe else d.navamsaRashi.nameEn} (P${d.navamsaPart})",
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (d.isVargottama) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = BrandAntiqueGold.copy(alpha = 0.25f),
                            ) {
                                Text(
                                    text = if (isTe) "వర్గోత్తమం" else "Vargottama",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DetailChip(
                            text = "${if (isTe) "రాశి అధిపతి" else "Rashi Lord"}: ${d.rashiLord.shortLabel(language)}",
                        )
                        DetailChip(
                            text = "${if (isTe) "నక్షత్రం" else "Nakshatra"}: ${if (isTe) d.nakshatra.nameTe else d.nakshatra.nameEn} P${d.nakshatra.pada} (${d.nakshatraLord.shortLabel(language)})",
                        )
                        DetailChip(
                            text = d.dignity.label(language),
                            highlighted = d.dignity == GrahaDignity.EXALTED || d.dignity == GrahaDignity.OWN_SIGN,
                            isWarning = d.dignity == GrahaDignity.DEBILITATED,
                        )
                        DetailChip(
                            text = d.motionStatus.label(language) + (d.speedDegPerDay?.let { " (${String.format(Locale.US, "%+.2f°/d", it)})" } ?: ""),
                        )
                    }

                    if (!d.isPhysicalPlanet) {
                        Text(
                            text = if (isTe) {
                                "గణిత చంద్ర పాతం — భౌతిక గ్రహ ఉచ్చ/నీచ/స్వక్షేత్ర నియమాలు వర్తించవు."
                            } else {
                                "Mathematical lunar node — physical-planet exaltation, debilitation, and own-sign dignities are not assigned."
                            },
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
private fun DetailChip(
    text: String,
    highlighted: Boolean = false,
    isWarning: Boolean = false,
) {
    val bg = when {
        isWarning -> MaterialTheme.colorScheme.errorContainer
        highlighted -> BrandAntiqueGold.copy(alpha = 0.2f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    }
    val fg = when {
        isWarning -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(shape = RoundedCornerShape(6.dp), color = bg) {
        Text(
            text = text,
            fontSize = 10.5.sp,
            color = fg,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun CalculationMethodsTabSection(
    chart: JanmaKundaliChart,
    isTe: Boolean,
    dashaYearConvention: com.example.astrology.dasha.DashaYearConvention = com.example.astrology.dasha.DashaYearConvention.MEAN_JULIAN_365_25,
) {
    val m = chart.methodInfo
    val lang = if (isTe) Language.TELUGU else Language.ENGLISH
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("kundali_methods_detail_card"),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isTe) "ఖగోళ & సంప్రదాయ గణన విధానం" else "Astronomical & Traditional Calculation Methods",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                    )
                }
                MethodLine(if (isTe) "ఖగోళ ఇంజిన్" else "Ephemeris Engine", m.ephemerisEngine)
                MethodLine(if (isTe) "అయనాంశం" else "Ayanamsa", "${m.ayanamsaName} (${formatDegTab(m.ayanamsaDeg)})")
                MethodLine(if (isTe) "అయనాంశ పరిమితి" else "Ayanamsa Precision Note", if (isTe) m.ayanamsaPrecisionNoteTe else m.ayanamsaPrecisionNoteEn)
                MethodLine(if (isTe) "చంద్ర పాత నియమం" else "Lunar Node Convention", m.nodeConvention)
                MethodLine(if (isTe) "నవాంశ (D9) నియమం" else "Navamsa (D9) Rule", m.navamsaRule)
                MethodLine(if (isTe) "భావ విధానం" else "House Conventions", m.houseSystem)
                MethodLine(
                    if (isTe) "వింశోత్తరి దశా సంవత్సర నియమం" else "Vimshottari Year Convention",
                    "${dashaYearConvention.label(lang)} (${dashaYearConvention.secondsPerYear} s/yr) • exact integer seconds, unclamped parent cycles",
                )
                MethodLine(
                    if (isTe) "గోచార సంఖ్యా ఖచ్చితత్వం" else "Transit Event Search Tolerances",
                    "Adaptive scan + bisection: <= 60 s (Moon/Sun/Mercury/Venus), <= 180 s (Mars/Jupiter/Saturn/Nodes), bounded <= 730 days",
                )
                MethodLine(if (isTe) "ధృవీకరణ స్థితి" else "Validation Status", m.validationStatus)
                MethodLine(if (isTe) "గణన వెర్షన్" else "Convention Version", m.conventionVersion)
                MethodLine(if (isTe) "అనిశ్చితి విధానం" else "Uncertainty Engine", chart.uncertainty.evaluationMethod)
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, BrandAntiqueGold.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("kundali_privacy_offline_card"),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = BrandSecondaryTeal, modifier = Modifier.size(18.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isTe) "పూర్తిగా ఆఫ్‌లైన్ & గోప్యత రక్షణ" else "100% Offline & On-Device Privacy",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                    )
                    Text(
                        text = if (isTe) {
                            "D1, D9, భావ చక్రం మరియు గ్రహ వివరాలు పూర్తిగా మీ పరికరంలోనే గణించబడతాయి. జన్మ వివరాలు AI, అనలిటిక్స్, ప్రకటనలు లేదా Supabase కు పంపబడవు."
                        } else {
                            "All D1, D9, Bhava, and Graha calculations run offline on device. Birth details and chart data are never sent to AI models, analytics, ads, or Supabase."
                        },
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun MethodLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(text = label, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        Text(text = value, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

internal fun formatDegTab(deg: Double): String = String.format(Locale.US, "%.2f°", deg)

internal fun formatDegMinTab(deg: Double): String {
    val d = deg.toInt()
    val m = ((deg - d) * 60.0).toInt().coerceIn(0, 59)
    return String.format(Locale.US, "%02d°%02d′", d, m)
}
