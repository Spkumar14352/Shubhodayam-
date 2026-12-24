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
import com.example.astrology.vedic.VedicClassifier
import com.example.data.model.Language
import com.example.ui.theme.BrandAntiqueGold
import com.example.ui.theme.BrandDeepTeal
import com.example.ui.theme.BrandSecondaryTeal

/**
 * Fixed-sign coordinate mapping for the traditional South Indian D1 Rashi chart (4×4 perimeter ring).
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
}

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
                .testTag("south_indian_rashi_chart"),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Row 0: Meena, Mesha, Vrishabha, Mithuna
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    listOf(11, 0, 1, 2).forEach { rashiIdx ->
                        RashiCell(
                            rashiIndex = rashiIdx,
                            grahas = chart.grahasInRashi(rashiIdx),
                            isLagna = lagnaIndex == rashiIdx,
                            isMoonSign = moonIndex == rashiIdx,
                            isSelected = selectedRashiIndex == rashiIdx,
                            language = language,
                            onClick = { onSelectRashi(rashiIdx) },
                            modifier = Modifier.weight(1f).fillMaxSize(),
                        )
                    }
                }
                // Middle 2 rows: Left column (10, 9) + Center 2×2 panel + Right column (3, 4)
                Row(modifier = Modifier.weight(2f).fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                        RashiCell(
                            rashiIndex = 10,
                            grahas = chart.grahasInRashi(10),
                            isLagna = lagnaIndex == 10,
                            isMoonSign = moonIndex == 10,
                            isSelected = selectedRashiIndex == 10,
                            language = language,
                            onClick = { onSelectRashi(10) },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                        RashiCell(
                            rashiIndex = 9,
                            grahas = chart.grahasInRashi(9),
                            isLagna = lagnaIndex == 9,
                            isMoonSign = moonIndex == 9,
                            isSelected = selectedRashiIndex == 9,
                            language = language,
                            onClick = { onSelectRashi(9) },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                    }
                    // Center D1 summary panel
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
                                text = if (isTe) "జన్మ రాశి చక్రం" else "Janma Rashi",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = if (isTe) "D1 • సంపూర్ణ రాశి భావం" else "D1 • Whole-Sign",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            when (val asc = chart.ascendant) {
                                is AscendantCalculationResult.Computed -> {
                                    Text(
                                        text = if (isTe) "లగ్నం: ${asc.rashi.nameTe}" else "Lagna: ${asc.rashi.nameEn}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BrandSecondaryTeal,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                is AscendantCalculationResult.Undefined -> {
                                    Text(
                                        text = if (isTe) "లగ్నం అందుబాటులో లేదు" else "Lagna unavailable",
                                        fontSize = 10.5.sp,
                                        color = MaterialTheme.colorScheme.error,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                            Text(
                                text = if (isTe) "రాశి: ${chart.janmaRashi.nameTe}" else "Moon: ${chart.janmaRashi.nameEn}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                        RashiCell(
                            rashiIndex = 3,
                            grahas = chart.grahasInRashi(3),
                            isLagna = lagnaIndex == 3,
                            isMoonSign = moonIndex == 3,
                            isSelected = selectedRashiIndex == 3,
                            language = language,
                            onClick = { onSelectRashi(3) },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                        RashiCell(
                            rashiIndex = 4,
                            grahas = chart.grahasInRashi(4),
                            isLagna = lagnaIndex == 4,
                            isMoonSign = moonIndex == 4,
                            isSelected = selectedRashiIndex == 4,
                            language = language,
                            onClick = { onSelectRashi(4) },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                    }
                }
                // Row 3: Dhanu, Vrischika, Tula, Kanya
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    listOf(8, 7, 6, 5).forEach { rashiIdx ->
                        RashiCell(
                            rashiIndex = rashiIdx,
                            grahas = chart.grahasInRashi(rashiIdx),
                            isLagna = lagnaIndex == rashiIdx,
                            isMoonSign = moonIndex == rashiIdx,
                            isSelected = selectedRashiIndex == rashiIdx,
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
private fun RashiCell(
    rashiIndex: Int,
    grahas: List<GrahaPosition>,
    isLagna: Boolean,
    isMoonSign: Boolean,
    isSelected: Boolean,
    language: Language,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isTe = language == Language.TELUGU
    val rashi = VedicClassifier.classifyRashi(rashiIndex * 30.0)
    val rashiName = if (isTe) rashi.nameTe else rashi.nameEn.take(3)
    val occupantSummary = if (grahas.isEmpty()) {
        if (isTe) "ఖాళీ" else "empty"
    } else {
        grahas.joinToString(", ") { it.id.displayName(language) }
    }
    val cellDesc = buildString {
        append(if (isTe) rashi.nameTe else rashi.nameEn)
        if (isLagna) append(if (isTe) ", లగ్నం" else ", Ascendant Lagna")
        if (isMoonSign) append(if (isTe) ", జన్మ రాశి" else ", Moon sign")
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
            .testTag("rashi_cell_$rashiIndex"),
    ) {
        if (isLagna) {
            // Classic South Indian double diagonal slash in top-left corner marking Lagna.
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
                grahas.forEach { g ->
                    Text(
                        text = SouthIndianChartLayout.formatGrahaBadge(g, language),
                        fontSize = if (grahas.size >= 4) 9.sp else 10.5.sp,
                        fontWeight = if (g.id.isPhysicalPlanet) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            g.isRetrogradeForChart -> MaterialTheme.colorScheme.error
                            !g.id.isPhysicalPlanet -> MaterialTheme.colorScheme.onSurfaceVariant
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
                if (isMoonSign) {
                    Text(
                        text = if (isTe) "రాశి" else "M",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandSecondaryTeal,
                    )
                }
            }
        }
    }
}
