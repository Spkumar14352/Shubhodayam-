package com.example.screens.kundali

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.astrology.kundali.AscendantCalculationResult
import com.example.astrology.kundali.GrahaPosition
import com.example.astrology.kundali.JanmaKundaliChart
import com.example.astrology.kundali.NavamsaChart
import com.example.astrology.kundali.NavamsaPlacement
import com.example.astrology.vedic.VedicClassifier
import com.example.data.model.Language
import com.example.ui.theme.BrandAntiqueGold
import com.example.ui.theme.BrandDeepTeal
import com.example.ui.theme.BrandSecondaryTeal

/**
 * Fixed-sign coordinate mapping for traditional South Indian charts (4×4 perimeter ring).
 * Shared by both D1 Rashi and D9 Navamsa charts.
 *
 * Row 0: Meena(11), Mesha(0), Vrishabha(1), Mithuna(2)
 * Row 1: Kumbha(10), [center], [center], Karka(3)
 * Row 2: Makara(9), [center], [center], Simha(4)
 * Row 3: Dhanu(8), Vrischika(7), Tula(6), Kanya(5)
 */
object SouthIndianChartLayout {
    data class CellSpec(
        val rashiIndex: Int,
        val row: Int,
        val col: Int,
    )

    val CELLS: List<CellSpec> = listOf(
        CellSpec(11, 0, 0),
        CellSpec(0, 0, 1),
        CellSpec(1, 0, 2),
        CellSpec(2, 0, 3),
        CellSpec(10, 1, 0),
        CellSpec(3, 1, 3),
        CellSpec(9, 2, 0),
        CellSpec(4, 2, 3),
        CellSpec(8, 3, 0),
        CellSpec(7, 3, 1),
        CellSpec(6, 3, 2),
        CellSpec(5, 3, 3),
    )

    fun rashiAt(row: Int, col: Int): Int? =
        CELLS.firstOrNull { it.row == row && it.col == col }?.rashiIndex

    fun formatGrahaBadge(graha: GrahaPosition, language: Language): String {
        val base = graha.id.shortLabel(language)
        return when {
            graha.isRetrogradeForChart -> if (language == Language.TELUGU) "$base(వ)" else "$base(R)"
            !graha.id.isPhysicalPlanet -> if (language == Language.TELUGU) "$base*" else "$base*"
            else -> base
        }
    }

    fun formatNavamsaBadge(placement: NavamsaPlacement, language: Language): String {
        val id = placement.id ?: return if (language == Language.TELUGU) "ల" else "La"
        val base = id.shortLabel(language)
        val suffix = buildString {
            if (!id.isPhysicalPlanet) append("*")
            if (placement.isVargottama) append(if (language == Language.TELUGU) "(వ.త)" else "(V)")
        }
        return "$base$suffix"
    }
}

data class ChartCellBadge(
    val text: String,
    val contentLabel: String,
    val isBold: Boolean = true,
    val isWarning: Boolean = false,
    val isVargottama: Boolean = false,
    val isMuted: Boolean = false,
)

@Composable
fun SouthIndianRashiChart(
    chart: JanmaKundaliChart,
    language: Language,
    selectedRashiIndex: Int? = null,
    onSelectRashi: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isTe = language == Language.TELUGU
    val lagnaIndex = (chart.ascendant as? AscendantCalculationResult.Computed)?.rashi?.index
    val moonIndex = chart.janmaRashi.index

    val lagnaLine = when (val asc = chart.ascendant) {
        is AscendantCalculationResult.Computed ->
            if (isTe) "లగ్నం: ${asc.rashi.nameTe}" else "Lagna: ${asc.rashi.nameEn}"
        is AscendantCalculationResult.Undefined ->
            if (isTe) "లగ్నం అందుబాటులో లేదు" else "Lagna unavailable"
    }

    SouthIndianChartGrid(
        title = if (isTe) "జన్మ రాశి చక్రం" else "Janma Rashi",
        subtitle = if (isTe) "D1 • సంపూర్ణ రాశి భావం" else "D1 • Whole-Sign",
        lagnaLine = lagnaLine,
        lagnaUnavailable = chart.ascendant is AscendantCalculationResult.Undefined,
        secondaryLine = if (isTe) "రాశి: ${chart.janmaRashi.nameTe}" else "Moon: ${chart.janmaRashi.nameEn}",
        lagnaRashiIndex = lagnaIndex,
        highlightRashiIndex = moonIndex,
        highlightBadgeText = if (isTe) "రాశి" else "M",
        highlightDescription = if (isTe) "జన్మ రాశి" else "Moon sign",
        cellOccupants = { rashiIdx ->
            chart.grahasInRashi(rashiIdx).map { g ->
                ChartCellBadge(
                    text = SouthIndianChartLayout.formatGrahaBadge(g, language),
                    contentLabel = g.id.displayName(language),
                    isBold = g.id.isPhysicalPlanet,
                    isWarning = g.isRetrogradeForChart,
                    isMuted = !g.id.isPhysicalPlanet,
                )
            }
        },
        chartTestTag = "south_indian_rashi_chart",
        cellTestTagPrefix = "rashi_cell",
        language = language,
        selectedRashiIndex = selectedRashiIndex,
        onSelectRashi = onSelectRashi,
        modifier = modifier,
    )
}

@Composable
fun SouthIndianNavamsaChart(
    navamsa: NavamsaChart,
    language: Language,
    isDefiniteD9: Boolean,
    selectedRashiIndex: Int? = null,
    onSelectRashi: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isTe = language == Language.TELUGU
    val d9LagnaIndex = navamsa.navamsaLagna?.d9Rashi?.index
    val d9MoonIndex = navamsa.grahas.firstOrNull { it.id == com.example.astrology.kundali.GrahaId.MOON }?.d9Rashi?.index

    val lagnaLine = navamsa.navamsaLagna?.let {
        if (isTe) "నవాంశ లగ్నం: ${it.d9Rashi.nameTe}" else "D9 Lagna: ${it.d9Rashi.nameEn}"
    } ?: if (isTe) "నవాంశ లగ్నం లేదు" else "D9 Lagna unavailable"

    val vCount = navamsa.vargottamaGrahas.size + if (navamsa.isLagnaVargottama) 1 else 0
    val secondaryLine = when {
        !isDefiniteD9 -> if (isTe) "నిర్ధారితం కాదు" else "Not definite"
        vCount > 0 -> if (isTe) "వర్గోత్తమం: $vCount" else "Vargottama: $vCount"
        else -> if (isTe) "వర్గ విభజన (3°20′)" else "Divisional (3°20′)"
    }

    SouthIndianChartGrid(
        title = if (isTe) "నవాంశ చక్రం" else "Navamsa (D9)",
        subtitle = if (isTe) "పరాశర వర్గ విభజన" else "Parashari Derived",
        lagnaLine = lagnaLine,
        lagnaUnavailable = navamsa.navamsaLagna == null,
        secondaryLine = secondaryLine,
        lagnaRashiIndex = d9LagnaIndex,
        highlightRashiIndex = d9MoonIndex,
        highlightBadgeText = if (isTe) "చం" else "M",
        highlightDescription = if (isTe) "నవాంశ చంద్ర రాశి" else "D9 Moon sign",
        cellOccupants = { rashiIdx ->
            navamsa.grahasInD9Rashi(rashiIdx).map { p ->
                val id = p.id
                ChartCellBadge(
                    text = SouthIndianChartLayout.formatNavamsaBadge(p, language),
                    contentLabel = buildString {
                        append(id?.displayName(language) ?: if (isTe) "లగ్నం" else "Lagna")
                        if (p.isVargottama) append(if (isTe) " (వర్గోత్తమం)" else " (Vargottama)")
                    },
                    isBold = id?.isPhysicalPlanet == true || p.isVargottama,
                    isVargottama = p.isVargottama,
                    isMuted = id?.isPhysicalPlanet == false,
                )
            }
        },
        chartTestTag = "d9_navamsa_chart",
        cellTestTagPrefix = "d9_cell",
        language = language,
        selectedRashiIndex = selectedRashiIndex,
        onSelectRashi = onSelectRashi,
        modifier = modifier,
    )
}

@Composable
fun SouthIndianChartGrid(
    title: String,
    subtitle: String,
    lagnaLine: String,
    lagnaUnavailable: Boolean,
    secondaryLine: String,
    lagnaRashiIndex: Int?,
    highlightRashiIndex: Int?,
    highlightBadgeText: String,
    highlightDescription: String,
    cellOccupants: (Int) -> List<ChartCellBadge>,
    chartTestTag: String,
    cellTestTagPrefix: String,
    language: Language,
    selectedRashiIndex: Int? = null,
    onSelectRashi: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        val gridWidth = minOf(maxWidth, 420.dp)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(2.dp, BrandAntiqueGold),
            shadowElevation = 2.dp,
            modifier = Modifier
                .widthIn(max = gridWidth)
                .fillMaxWidth()
                .aspectRatio(1f)
                .testTag(chartTestTag),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    listOf(11, 0, 1, 2).forEach { rashiIdx ->
                        SouthIndianSignCell(
                            rashiIndex = rashiIdx,
                            badges = cellOccupants(rashiIdx),
                            isLagna = lagnaRashiIndex == rashiIdx,
                            isHighlighted = highlightRashiIndex == rashiIdx,
                            highlightBadgeText = highlightBadgeText,
                            highlightDescription = highlightDescription,
                            isSelected = selectedRashiIndex == rashiIdx,
                            cellTestTag = "${cellTestTagPrefix}_$rashiIdx",
                            language = language,
                            onClick = { onSelectRashi(rashiIdx) },
                            modifier = Modifier.weight(1f).fillMaxSize(),
                        )
                    }
                }
                Row(modifier = Modifier.weight(2f).fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                        SouthIndianSignCell(
                            rashiIndex = 10,
                            badges = cellOccupants(10),
                            isLagna = lagnaRashiIndex == 10,
                            isHighlighted = highlightRashiIndex == 10,
                            highlightBadgeText = highlightBadgeText,
                            highlightDescription = highlightDescription,
                            isSelected = selectedRashiIndex == 10,
                            cellTestTag = "${cellTestTagPrefix}_10",
                            language = language,
                            onClick = { onSelectRashi(10) },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                        SouthIndianSignCell(
                            rashiIndex = 9,
                            badges = cellOccupants(9),
                            isLagna = lagnaRashiIndex == 9,
                            isHighlighted = highlightRashiIndex == 9,
                            highlightBadgeText = highlightBadgeText,
                            highlightDescription = highlightDescription,
                            isSelected = selectedRashiIndex == 9,
                            cellTestTag = "${cellTestTagPrefix}_9",
                            language = language,
                            onClick = { onSelectRashi(9) },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(2f)
                            .fillMaxSize()
                            .background(BrandDeepTeal.copy(alpha = 0.08f))
                            .border(1.dp, BrandAntiqueGold.copy(alpha = 0.7f))
                            .padding(8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = subtitle,
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = lagnaLine,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (lagnaUnavailable) MaterialTheme.colorScheme.error else BrandSecondaryTeal,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = secondaryLine,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                        SouthIndianSignCell(
                            rashiIndex = 3,
                            badges = cellOccupants(3),
                            isLagna = lagnaRashiIndex == 3,
                            isHighlighted = highlightRashiIndex == 3,
                            highlightBadgeText = highlightBadgeText,
                            highlightDescription = highlightDescription,
                            isSelected = selectedRashiIndex == 3,
                            cellTestTag = "${cellTestTagPrefix}_3",
                            language = language,
                            onClick = { onSelectRashi(3) },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                        SouthIndianSignCell(
                            rashiIndex = 4,
                            badges = cellOccupants(4),
                            isLagna = lagnaRashiIndex == 4,
                            isHighlighted = highlightRashiIndex == 4,
                            highlightBadgeText = highlightBadgeText,
                            highlightDescription = highlightDescription,
                            isSelected = selectedRashiIndex == 4,
                            cellTestTag = "${cellTestTagPrefix}_4",
                            language = language,
                            onClick = { onSelectRashi(4) },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                    }
                }
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    listOf(8, 7, 6, 5).forEach { rashiIdx ->
                        SouthIndianSignCell(
                            rashiIndex = rashiIdx,
                            badges = cellOccupants(rashiIdx),
                            isLagna = lagnaRashiIndex == rashiIdx,
                            isHighlighted = highlightRashiIndex == rashiIdx,
                            highlightBadgeText = highlightBadgeText,
                            highlightDescription = highlightDescription,
                            isSelected = selectedRashiIndex == rashiIdx,
                            cellTestTag = "${cellTestTagPrefix}_$rashiIdx",
                            language = language,
                            onClick = { onSelectRashi(rashiIdx) },
                            modifier = Modifier.weight(1f).fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SouthIndianSignCell(
    rashiIndex: Int,
    badges: List<ChartCellBadge>,
    isLagna: Boolean,
    isHighlighted: Boolean,
    highlightBadgeText: String,
    highlightDescription: String,
    isSelected: Boolean,
    cellTestTag: String,
    language: Language,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isTe = language == Language.TELUGU
    val rashi = VedicClassifier.classifyRashi(rashiIndex * 30.0)
    val rashiName = if (isTe) rashi.nameTe else rashi.nameEn.take(3)
    val occupantSummary = if (badges.isEmpty()) {
        if (isTe) "ఖాళీ" else "empty"
    } else {
        badges.joinToString(", ") { it.contentLabel }
    }
    val cellDesc = buildString {
        append(if (isTe) rashi.nameTe else rashi.nameEn)
        if (isLagna) append(if (isTe) ", లగ్నం" else ", Ascendant Lagna")
        if (isHighlighted) append(", $highlightDescription")
        append(": ")
        append(occupantSummary)
    }

    val bgColor = when {
        isSelected -> BrandAntiqueGold.copy(alpha = 0.28f)
        isLagna -> BrandAntiqueGold.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.surface
    }

    Box(
        modifier = modifier
            .background(bgColor)
            .border(
                width = if (isSelected) 1.5.dp else 0.75.dp,
                color = if (isSelected) BrandAntiqueGold else BrandAntiqueGold.copy(alpha = 0.55f),
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = cellDesc }
            .testTag(cellTestTag),
    ) {
        if (isLagna) {
            val slashColor = BrandAntiqueGold
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 1.6.dp.toPx()
                drawLine(
                    color = slashColor,
                    start = Offset(0f, size.height * 0.24f),
                    end = Offset(size.width * 0.24f, 0f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = slashColor,
                    start = Offset(0f, size.height * 0.34f),
                    end = Offset(size.width * 0.34f, 0f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = rashiName,
                    fontSize = 8.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isLagna) {
                    Text(
                        text = if (isTe) "ల" else "La",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = BrandAntiqueGold,
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                badges.forEach { badge ->
                    Text(
                        text = badge.text,
                        fontSize = if (badges.size >= 4) 8.5.sp else 10.sp,
                        fontWeight = if (badge.isBold) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            badge.isWarning -> MaterialTheme.colorScheme.error
                            badge.isVargottama -> BrandSecondaryTeal
                            badge.isMuted -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                if (isHighlighted) {
                    Text(
                        text = highlightBadgeText,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandSecondaryTeal,
                    )
                }
            }
        }
    }
}
