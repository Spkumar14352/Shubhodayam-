package com.example.astrology.kundali

import com.example.astrology.vedic.LahiriAyanamsaCalculator
import com.example.astrology.vedic.RashiClassification
import com.example.astrology.vedic.VedicAngleMath
import com.example.astrology.vedic.VedicClassifier
import com.example.data.model.Language
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Distinct house-calculation conventions.
 * Equal Houses and Equal-Span Bhava Chalit are NEVER labeled as Sripati or another unequal system.
 */
enum class HouseSystemType(
    val labelEn: String,
    val labelTe: String,
    val isSupported: Boolean,
) {
    WHOLE_SIGN(
        labelEn = "Whole-Sign Houses (Rashi = House)",
        labelTe = "సంపూర్ణ రాశి భావాలు (Whole-Sign)",
        isSupported = true,
    ),
    EQUAL_ASC_CUSP(
        labelEn = "Equal Houses (Ascendant = 1st House Cusp)",
        labelTe = "సమాన భావాలు (లగ్నం ప్రారంభ బిందువు)",
        isSupported = true,
    ),
    EQUAL_LAGNA_MIDPOINT(
        labelEn = "Bhava Chalit — Equal-Span Lagna Midpoint (Not Sripati)",
        labelTe = "భావ చలితం — లగ్న మధ్య బిందువు (సమాన విస్తీర్ణం, శ్రీపతి కాదు)",
        isSupported = true,
    ),
    SRIPATI_UNEQUAL(
        labelEn = "Sripati / Porphyry Unequal Cusps (Unavailable)",
        labelTe = "శ్రీపతి అసమాన భావాలు (అందుబాటులో లేదు)",
        isSupported = false,
    );

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

/**
 * Single house entry separating Bhava Madhya (center), Bhava Sandhi (start/end boundary),
 * and occupying Grahas under the selected house system.
 */
data class BhavaHouse(
    val houseNumber: Int, // 1..12
    val startBoundarySiderealDeg: Double, // Bhava Sandhi (start)
    val midpointSiderealDeg: Double,      // Bhava Madhya (center)
    val endBoundarySiderealDeg: Double,   // Bhava Sandhi (end)
    val rashiAtMidpoint: RashiClassification,
    val occupyingGrahas: List<GrahaId>,
)

data class UnsupportedHouseSystemNote(
    val system: HouseSystemType,
    val reasonEn: String,
    val reasonTe: String,
)

data class BhavaAnalysis(
    val wholeSignHouses: List<WholeSignHouse>,
    val equalAscCuspHouses: List<BhavaHouse>,
    val equalLagnaMidpointChalit: List<BhavaHouse>,
    /** Sidereal Midheaven (MC) reference longitude, when RAMC and obliquity are finite. */
    val midheavenTropicalDeg: Double?,
    val midheavenSiderealDeg: Double?,
    val ascendantSiderealDeg: Double?,
    val conventionNotesEn: String,
    val conventionNotesTe: String,
    val unsupportedSystems: List<UnsupportedHouseSystemNote>,
) {
    val isAvailable: Boolean
        get() = ascendantSiderealDeg != null && equalAscCuspHouses.size == 12
}

/**
 * Deterministic Bhava calculator strictly distinguishing:
 * A. Whole-Sign Houses (`house 1` = entire Lagna Rashi)
 * B. Equal Houses (`house k` = `[Asc + (k-1)*30°, Asc + k*30°)`, cusp = start boundary)
 * C. Equal-Span Bhava Chalit (`Bhava Madhya k` = `Asc + (k-1)*30°`, Sandhis at `±15°`; NOT Sripati)
 * D. Unequal Sripati / Porphyry cusps → explicitly marked UNAVAILABLE until independent
 *    MC/IC quadrant-trisection reference fixtures are validated.
 */
object BhavaCalculator {
    private const val HOUSE_SPAN_DEG = 30.0
    private const val HALF_SPAN_DEG = 15.0

    /**
     * Computes tropical Midheaven (MC, degrees `[0, 360)`) from RAMC and true obliquity `ε`
     * per Meeus *Astronomical Algorithms* Ch. 13.
     */
    fun computeTropicalMidheaven(ramcDeg: Double, obliquityDeg: Double): Double? {
        if (!ramcDeg.isFinite() || !obliquityDeg.isFinite()) return null
        val theta = Math.toRadians(VedicAngleMath.normalizeDegrees(ramcDeg))
        val eps = Math.toRadians(obliquityDeg)
        val mc = atan2(sin(theta), cos(theta) * cos(eps))
        return if (mc.isFinite()) VedicAngleMath.normalizeDegrees(Math.toDegrees(mc)) else null
    }

    /** True if `angleDeg` lies inside the half-open circular arc `[startDeg, endDeg)` moving forward. */
    fun isInCircularInterval(angleDeg: Double, startDeg: Double, endDeg: Double): Boolean {
        val a = VedicAngleMath.normalizeDegrees(angleDeg)
        val s = VedicAngleMath.normalizeDegrees(startDeg)
        val e = VedicAngleMath.normalizeDegrees(endDeg)
        val span = VedicAngleMath.normalizeDegrees(e - s)
        val offset = VedicAngleMath.normalizeDegrees(a - s)
        return if (span == 0.0) true else offset < span
    }

    /**
     * Builds Equal Houses with Ascendant degree as the **1st House starting cusp**.
     * `start_k = normalize(Asc + (k-1)*30°)`, `mid_k = normalize(start_k + 15°)`.
     */
    fun buildEqualAscCuspHouses(
        ascSiderealDeg: Double,
        grahas: List<GrahaPosition>,
    ): List<BhavaHouse> {
        val asc = VedicAngleMath.normalizeDegrees(ascSiderealDeg)
        return (1..12).map { houseNumber ->
            val start = VedicAngleMath.normalizeDegrees(asc + (houseNumber - 1) * HOUSE_SPAN_DEG)
            val mid = VedicAngleMath.normalizeDegrees(start + HALF_SPAN_DEG)
            val end = VedicAngleMath.normalizeDegrees(start + HOUSE_SPAN_DEG)
            BhavaHouse(
                houseNumber = houseNumber,
                startBoundarySiderealDeg = start,
                midpointSiderealDeg = mid,
                endBoundarySiderealDeg = end,
                rashiAtMidpoint = VedicClassifier.classifyRashi(mid),
                occupyingGrahas = grahas.filter { isInCircularInterval(it.siderealLongitudeDeg, start, end) }.map { it.id },
            )
        }
    }

    /**
     * Builds Equal-Span Bhava Chalit centered on Ascendant degree (`Asc = 1st Bhava Madhya`).
     * `mid_k = normalize(Asc + (k-1)*30°)`, `Sandhi = mid_k ± 15°`.
     * Explicitly NOT an unequal Sripati/Porphyry quadrant system.
     */
    fun buildEqualLagnaMidpointChalit(
        ascSiderealDeg: Double,
        grahas: List<GrahaPosition>,
    ): List<BhavaHouse> {
        val asc = VedicAngleMath.normalizeDegrees(ascSiderealDeg)
        return (1..12).map { houseNumber ->
            val mid = VedicAngleMath.normalizeDegrees(asc + (houseNumber - 1) * HOUSE_SPAN_DEG)
            val start = VedicAngleMath.normalizeDegrees(mid - HALF_SPAN_DEG)
            val end = VedicAngleMath.normalizeDegrees(mid + HALF_SPAN_DEG)
            BhavaHouse(
                houseNumber = houseNumber,
                startBoundarySiderealDeg = start,
                midpointSiderealDeg = mid,
                endBoundarySiderealDeg = end,
                rashiAtMidpoint = VedicClassifier.classifyRashi(mid),
                occupyingGrahas = grahas.filter { isInCircularInterval(it.siderealLongitudeDeg, start, end) }.map { it.id },
            )
        }
    }

    fun analyze(
        ascendant: AscendantCalculationResult,
        wholeSignHouses: List<WholeSignHouse>,
        grahas: List<GrahaPosition>,
        ayanamsaDeg: Double,
    ): BhavaAnalysis {
        val sripatiNote = UnsupportedHouseSystemNote(
            system = HouseSystemType.SRIPATI_UNEQUAL,
            reasonEn = "Sripati / Porphyry unequal quadrant cusps are marked unavailable pending independent MC/IC reference table verification and high-latitude rules. Equal houses are never mislabeled as Sripati.",
            reasonTe = "స్వతంత్ర MC/IC రిఫరెన్స్ పట్టిక ధృవీకరణ లేనందున శ్రీపతి అసమాన భావాలు అందుబాటులో లేవు అని చూపబడుతున్నాయి. సమాన భావాలను శ్రీపతిగా చూపించబడదు.",
        )

        if (ascendant !is AscendantCalculationResult.Computed) {
            return BhavaAnalysis(
                wholeSignHouses = emptyList(),
                equalAscCuspHouses = emptyList(),
                equalLagnaMidpointChalit = emptyList(),
                midheavenTropicalDeg = null,
                midheavenSiderealDeg = null,
                ascendantSiderealDeg = null,
                conventionNotesEn = "House calculations are unavailable because Ascendant (Lagna) is undefined for these inputs.",
                conventionNotesTe = "లగ్నం నిర్వచించబడనందున భావ గణనలు అందుబాటులో లేవు.",
                unsupportedSystems = listOf(sripatiNote),
            )
        }

        val mcTropical = computeTropicalMidheaven(ascendant.ramcDeg, ascendant.obliquityDeg)
        val mcSidereal = mcTropical?.let { LahiriAyanamsaCalculator.tropicalToSidereal(it, ayanamsaDeg) }

        return BhavaAnalysis(
            wholeSignHouses = wholeSignHouses,
            equalAscCuspHouses = buildEqualAscCuspHouses(ascendant.siderealAscendantDeg, grahas),
            equalLagnaMidpointChalit = buildEqualLagnaMidpointChalit(ascendant.siderealAscendantDeg, grahas),
            midheavenTropicalDeg = mcTropical,
            midheavenSiderealDeg = mcSidereal,
            ascendantSiderealDeg = ascendant.siderealAscendantDeg,
            conventionNotesEn =
                "Three distinct supported conventions are shown: (1) Whole-Sign (entire Lagna sign = House 1), " +
                    "(2) Equal Houses (Ascendant degree = start cusp of House 1, 30° spans), and " +
                    "(3) Equal-Span Bhava Chalit (Ascendant degree = 1st Bhava Madhya, Sandhis ±15°). " +
                    "Midheaven (MC) is shown as an astronomical reference only; unequal Sripati cusps are unavailable.",
            conventionNotesTe =
                "మూడు వేర్వేరు గణన విధానాలు చూపబడ్డాయి: (1) సంపూర్ణ రాశి భావం (లగ్న రాశి మొత్తం 1వ భావం), " +
                    "(2) సమాన భావం (లగ్న అంశ 1వ భావం ప్రారంభం), (3) సమాన-విస్తీర్ణ భావ చలితం (లగ్న అంశ 1వ భావ మధ్యం, సంధులు ±15°). " +
                    "MC కేవలం ఖగోళ రిఫరెన్స్ మాత్రమే; శ్రీపతి అసమాన భావాలు అందుబాటులో లేవు.",
            unsupportedSystems = listOf(sripatiNote),
        )
    }
}
