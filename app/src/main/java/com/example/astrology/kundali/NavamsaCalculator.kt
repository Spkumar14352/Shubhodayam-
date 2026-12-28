package com.example.astrology.kundali

import com.example.astrology.vedic.RashiClassification
import com.example.astrology.vedic.VedicAngleMath
import com.example.astrology.vedic.VedicClassifier
import com.example.data.model.Language
import kotlin.math.floor

/**
 * Rashi mobility modality used by traditional Parashari D9 Navamsa rules.
 */
enum class RashiModality(val labelEn: String, val labelTe: String) {
    MOVABLE("Movable (Chara)", "చర రాశి"),
    FIXED("Fixed (Sthira)", "స్థిర రాశి"),
    DUAL("Dual (Dwisvabhava)", "ద్విస్వభావ రాశి");

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn

    companion object {
        /** 0=Mesha (Movable), 1=Vrishabha (Fixed), 2=Mithuna (Dual), cycling mod 3. */
        fun forRashiIndex(rashiIndex: Int): RashiModality {
            val idx = ((rashiIndex % 12) + 12) % 12
            return when (idx % 3) {
                0 -> MOVABLE
                1 -> FIXED
                else -> DUAL
            }
        }
    }
}

/**
 * Derived D9 Navamsa placement for a single Graha or the Ascendant (Lagna).
 *
 * IMPORTANT: Navamsa positions are **traditional divisional classifications** derived
 * from sidereal D1 longitudes — they are NOT independent physical astronomical coordinates.
 */
data class NavamsaPlacement(
    val id: GrahaId?, // null represents Navamsa Lagna (Ascendant)
    val d1SiderealDeg: Double,
    val d1Rashi: RashiClassification,
    val modality: RashiModality,
    /** 1..9 subdivision within the D1 Rashi (each span is 3°20′ = 10/3°). */
    val navamsaPart: Int,
    /** 0..107 global Navamsa subdivision index (0 = Mesha 0°00′..3°20′). */
    val globalNavamsaIndex: Int,
    val d9Rashi: RashiClassification,
    /** Scaled degree inside the D9 sign `[0, 30)` for reference sorting only (not physical). */
    val scaledDegreeInD9Rashi: Double,
    /** True when the D1 Rashi index equals the D9 Navamsa Rashi index (traditional Vargottama). */
    val isVargottama: Boolean,
    val distanceToBoundaryDeg: Double,
    val nearBoundary: Boolean,
)

data class NavamsaChart(
    val ruleName: String = NavamsaCalculator.RULE_ID,
    val ruleSummaryEn: String = NavamsaCalculator.RULE_SUMMARY_EN,
    val ruleSummaryTe: String = NavamsaCalculator.RULE_SUMMARY_TE,
    val navamsaLagna: NavamsaPlacement?,
    val grahas: List<NavamsaPlacement>,
    val vargottamaGrahas: List<GrahaId>,
    val isLagnaVargottama: Boolean,
) {
    fun grahasInD9Rashi(rashiIndex: Int): List<NavamsaPlacement> =
        grahas.filter { it.d9Rashi.index == rashiIndex }
}

/**
 * Traditional Parashari D9 Navamsa calculator (3°20′ subdivisions).
 *
 * Rule specification:
 * - Each 30° Rashi divides into 9 equal Navamsas of `3°20′` (`10.0 / 3.0` degrees = `200′`).
 * - Starting Navamsa sign depends on D1 Rashi modality:
 *   - Movable (Chara: Mesha, Karka, Tula, Makara) → starts from the **same sign** `(r + 0) % 12`.
 *   - Fixed (Sthira: Vrishabha, Simha, Vrischika, Kumbha) → starts from the **9th sign** `(r + 8) % 12`.
 *   - Dual (Dwisvabhava: Mithuna, Kanya, Dhanu, Meena) → starts from the **5th sign** `(r + 4) % 12`.
 * - Subsequent subdivisions proceed consecutively in zodiacal order mod 12.
 * - Vargottama: D1 Rashi index == D9 Navamsa Rashi index.
 * - Rahu & Ketu use the existing Mean Lunar Node sidereal positions (not physical planets).
 */
object NavamsaCalculator {
    const val RULE_ID = "PARASHARI_D9_MOVABLE_FIXED_DUAL"
    const val NAVAMSA_SPAN_DEG = 30.0 / 9.0 // Exact 3°20′ = 3.3333333333333335°
    const val DEFAULT_BOUNDARY_THRESHOLD_DEG = 0.05 // 3 arcminutes (high sensitivity in D9)

    const val RULE_SUMMARY_EN =
        "Parashari D9 (3°20′ subdivisions): Movable starts same sign, Fixed starts 9th, Dual starts 5th. " +
            "D9 positions are traditional divisional classifications, NOT physical astronomical positions."
    const val RULE_SUMMARY_TE =
        "పరాశర D9 నవాంశ (3°20′ భాగాలు): చర రాశి అదే రాశి నుండి, స్థిర రాశి 9వ రాశి నుండి, ద్విస్వభావ రాశి 5వ రాశి నుండి మొదలవుతుంది. " +
            "D9 స్థానాలు సంప్రదాయ వర్గ విభజనలు మాత్రమే — భౌతిక గ్రహ స్థానాలు కావు."

    fun startingSignIndex(d1RashiIndex: Int): Int {
        val r = ((d1RashiIndex % 12) + 12) % 12
        return when (RashiModality.forRashiIndex(r)) {
            RashiModality.MOVABLE -> r
            RashiModality.FIXED -> (r + 8) % 12
            RashiModality.DUAL -> (r + 4) % 12
        }
    }

    /**
     * Classifies a normalized sidereal longitude `[0, 360)` into its Parashari D9 Navamsa.
     * Avoids floating-point boundary drift near exact multiples of `10/3°` via `1e-11°` guard.
     */
    fun classify(
        siderealDeg: Double,
        grahaId: GrahaId? = null,
        boundaryThresholdDeg: Double = DEFAULT_BOUNDARY_THRESHOLD_DEG,
    ): NavamsaPlacement {
        val norm = VedicAngleMath.normalizeDegrees(siderealDeg)
        val d1Rashi = VedicClassifier.classifyRashi(norm)

        // Exact integer arcminute subdivision eliminates IEEE-754 drift at 3°20′ multiples.
        val rawPartFloat = (d1Rashi.degreeInRashi + 1e-11) / NAVAMSA_SPAN_DEG
        val partZeroBased = floor(rawPartFloat).toInt().coerceIn(0, 8)
        val navamsaPart = partZeroBased + 1
        val globalIndex = d1Rashi.index * 9 + partZeroBased

        val startIdx = startingSignIndex(d1Rashi.index)
        val d9SignIndex = (startIdx + partZeroBased) % 12

        val offsetInPart = (d1Rashi.degreeInRashi - partZeroBased * NAVAMSA_SPAN_DEG)
            .coerceIn(0.0, NAVAMSA_SPAN_DEG)
        val scaledDeg = (offsetInPart / NAVAMSA_SPAN_DEG) * 30.0
        val d9Rashi = VedicClassifier.classifyRashi(d9SignIndex * 30.0 + scaledDeg.coerceAtMost(29.999999))

        val distToBoundary = minOf(offsetInPart, NAVAMSA_SPAN_DEG - offsetInPart)

        return NavamsaPlacement(
            id = grahaId,
            d1SiderealDeg = norm,
            d1Rashi = d1Rashi,
            modality = RashiModality.forRashiIndex(d1Rashi.index),
            navamsaPart = navamsaPart,
            globalNavamsaIndex = globalIndex,
            d9Rashi = d9Rashi.copy(degreeInRashi = scaledDeg),
            scaledDegreeInD9Rashi = scaledDeg,
            isVargottama = d1Rashi.index == d9SignIndex,
            distanceToBoundaryDeg = distToBoundary,
            nearBoundary = distToBoundary <= boundaryThresholdDeg,
        )
    }

    /** Builds a complete D9 Navamsa chart from D1 Navagrahas and optional Ascendant. */
    fun buildChart(
        ascendant: AscendantCalculationResult,
        grahas: List<GrahaPosition>,
        boundaryThresholdDeg: Double = DEFAULT_BOUNDARY_THRESHOLD_DEG,
    ): NavamsaChart {
        val d9Lagna = when (ascendant) {
            is AscendantCalculationResult.Computed -> classify(
                siderealDeg = ascendant.siderealAscendantDeg,
                grahaId = null,
                boundaryThresholdDeg = boundaryThresholdDeg,
            )
            is AscendantCalculationResult.Undefined -> null
        }
        val d9Grahas = grahas.map { g ->
            classify(
                siderealDeg = g.siderealLongitudeDeg,
                grahaId = g.id,
                boundaryThresholdDeg = boundaryThresholdDeg,
            )
        }
        val vargottama = d9Grahas.filter { it.isVargottama }.mapNotNull { it.id }
        return NavamsaChart(
            navamsaLagna = d9Lagna,
            grahas = d9Grahas,
            vargottamaGrahas = vargottama,
            isLagnaVargottama = d9Lagna?.isVargottama == true,
        )
    }
}
