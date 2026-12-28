package com.example.astrology.kundali

import com.example.astrology.vedic.NakshatraClassification
import com.example.astrology.vedic.RashiClassification
import com.example.data.model.Language

/**
 * Traditional Parashari sign dignity classification (no numerical strength scores or predictions).
 * Lunar nodes (Rahu / Ketu) are explicitly excluded from physical-planet dignity rules.
 */
enum class GrahaDignity(val labelEn: String, val labelTe: String) {
    EXALTED("Exalted (Uchcha)", "ఉచ్చ"),
    DEBILITATED("Debilitated (Neecha)", "నీచ"),
    OWN_SIGN("Own Sign (Swakshetra)", "స్వక్షేత్రం"),
    OTHER("Neutral / Other Sign", "సాధారణ రాశి"),
    NOT_APPLICABLE_NODE("N/A (Lunar Node)", "వర్తించదు (చంద్ర పాతం)");

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

/**
 * Extended planetary & traditional classification detail combining mathematical ephemeris data
 * with documented Parashari lookup tables.
 */
data class AdvancedGrahaDetail(
    val id: GrahaId,
    val isPhysicalPlanet: Boolean,
    val tropicalLongitudeDeg: Double,
    val siderealLongitudeDeg: Double,
    val rashi: RashiClassification,
    val rashiLord: GrahaId,
    val nakshatra: NakshatraClassification,
    val nakshatraLord: GrahaId,
    val navamsaRashi: RashiClassification,
    val navamsaPart: Int,
    val isVargottama: Boolean,
    val motionStatus: GrahaMotionStatus,
    val speedDegPerDay: Double?,
    /** Null for Rahu/Ketu (lunar nodes are not assigned physical-planet exaltation/debilitation). */
    val exaltationRashiIndex: Int?,
    val debilitationRashiIndex: Int?,
    val ownRashiIndices: Set<Int>,
    val dignity: GrahaDignity,
)

/**
 * Documented traditional Parashari rule tables (Brihat Parashara Hora Shastra standard signs).
 *
 * Conventions:
 * - Sign indices: 0=Mesha, 1=Vrishabha, 2=Mithuna, 3=Karka, 4=Simha, 5=Kanya,
 *   6=Tula, 7=Vrischika, 8=Dhanu, 9=Makara, 10=Kumbha, 11=Meena.
 * - Rahu & Ketu are mathematical lunar nodes — no exaltation, debilitation, or own-sign
 *   attributes are assigned to them here because node dignities vary across lineages and
 *   lunar nodes are not physical planets.
 */
object GrahaClassificationTable {

    /** Traditional sign ruler (0..11). */
    private val RASHI_LORDS: List<GrahaId> = listOf(
        GrahaId.MARS,    // 0 Mesha
        GrahaId.VENUS,   // 1 Vrishabha
        GrahaId.MERCURY, // 2 Mithuna
        GrahaId.MOON,    // 3 Karka
        GrahaId.SUN,     // 4 Simha
        GrahaId.MERCURY, // 5 Kanya
        GrahaId.VENUS,   // 6 Tula
        GrahaId.MARS,    // 7 Vrischika
        GrahaId.JUPITER, // 8 Dhanu
        GrahaId.SATURN,  // 9 Makara
        GrahaId.SATURN,  // 10 Kumbha
        GrahaId.JUPITER, // 11 Meena
    )

    /** Traditional exaltation (Uchcha) sign index for the 7 classical physical planets. */
    private val EXALTATION_SIGN: Map<GrahaId, Int> = mapOf(
        GrahaId.SUN to 0,     // Mesha
        GrahaId.MOON to 1,    // Vrishabha
        GrahaId.MARS to 9,    // Makara
        GrahaId.MERCURY to 5, // Kanya
        GrahaId.JUPITER to 3, // Karka
        GrahaId.VENUS to 11,  // Meena
        GrahaId.SATURN to 6,  // Tula
    )

    /** Traditional debilitation (Neecha) sign index — always exact 7th sign opposite exaltation. */
    private val DEBILITATION_SIGN: Map<GrahaId, Int> =
        EXALTATION_SIGN.mapValues { (_, signIdx) -> (signIdx + 6) % 12 }

    /** Traditional own signs (Swakshetra) for the 7 classical physical planets. */
    private val OWN_SIGNS: Map<GrahaId, Set<Int>> = mapOf(
        GrahaId.SUN to setOf(4),          // Simha
        GrahaId.MOON to setOf(3),         // Karka
        GrahaId.MARS to setOf(0, 7),      // Mesha, Vrischika
        GrahaId.MERCURY to setOf(2, 5),   // Mithuna, Kanya
        GrahaId.JUPITER to setOf(8, 11),  // Dhanu, Meena
        GrahaId.VENUS to setOf(1, 6),     // Vrishabha, Tula
        GrahaId.SATURN to setOf(9, 10),   // Makara, Kumbha
    )

    fun rashiLord(rashiIndex: Int): GrahaId =
        RASHI_LORDS[((rashiIndex % 12) + 12) % 12]

    fun exaltationSignIndex(id: GrahaId): Int? = EXALTATION_SIGN[id]

    fun debilitationSignIndex(id: GrahaId): Int? = DEBILITATION_SIGN[id]

    fun ownSignIndices(id: GrahaId): Set<Int> = OWN_SIGNS[id].orEmpty()

    fun classifyDignity(id: GrahaId, rashiIndex: Int): GrahaDignity {
        if (!id.isPhysicalPlanet) return GrahaDignity.NOT_APPLICABLE_NODE
        val r = ((rashiIndex % 12) + 12) % 12
        return when {
            EXALTATION_SIGN[id] == r -> GrahaDignity.EXALTED
            DEBILITATION_SIGN[id] == r -> GrahaDignity.DEBILITATED
            OWN_SIGNS[id]?.contains(r) == true -> GrahaDignity.OWN_SIGN
            else -> GrahaDignity.OTHER
        }
    }

    fun buildDetails(
        grahas: List<GrahaPosition>,
        navamsa: NavamsaChart,
    ): List<AdvancedGrahaDetail> {
        val navById = navamsa.grahas.associateBy { it.id }
        return grahas.map { g ->
            val nav = navById.getValue(g.id)
            AdvancedGrahaDetail(
                id = g.id,
                isPhysicalPlanet = g.id.isPhysicalPlanet,
                tropicalLongitudeDeg = g.tropicalLongitudeDeg,
                siderealLongitudeDeg = g.siderealLongitudeDeg,
                rashi = g.rashi,
                rashiLord = rashiLord(g.rashi.index),
                nakshatra = g.nakshatra,
                nakshatraLord = g.nakshatraLord,
                navamsaRashi = nav.d9Rashi,
                navamsaPart = nav.navamsaPart,
                isVargottama = nav.isVargottama,
                motionStatus = g.motionStatus,
                speedDegPerDay = g.speedDegPerDay,
                exaltationRashiIndex = exaltationSignIndex(g.id),
                debilitationRashiIndex = debilitationSignIndex(g.id),
                ownRashiIndices = ownSignIndices(g.id),
                dignity = classifyDignity(g.id, g.rashi.index),
            )
        }
    }
}
