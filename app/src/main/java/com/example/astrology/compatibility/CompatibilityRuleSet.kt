package com.example.astrology.compatibility

import com.example.astrology.kundali.GrahaClassificationTable
import com.example.astrology.kundali.GrahaId
import com.example.astrology.vedic.VedicAngleMath

/**
 * Versioned classical Ashtakoota, Telugu/South Indian Dasa Porutham, and Kuja Dosha
 * rule tables with explicit source metadata and regional variation notes.
 *
 * No external API or copyrighted proprietary dataset is used.
 */
object CompatibilityRuleSet {
    const val ASHTAKOOTA_RULE_ID = "ASHTAKOOTA_NORTH_INDIAN_V1"
    const val REGIONAL_RULE_ID = "TELUGU_DASA_PORUTHAM_REF_V1"
    const val KUJA_RULE_ID = "KUJA_SOUTH_INDIAN_1_2_4_7_8_12_V1"

    val ASHTAKOOTA_SOURCE = RuleSourceMetadata(
        id = ASHTAKOOTA_RULE_ID,
        title = "Ashtakoota (Guna Milan) — Traditional North Indian Muhurta Chintamani Convention",
        editionOrVersion = "v1.0 (Phase 5B.2-F)",
        traditionConvention = "36-point 8-Koota sidereal Moon system (Mean Lahiri Ayanamsa)",
        referenceUrl = "https://en.wikipedia.org/wiki/Horoscope_matching",
        licenceOrAttribution = "Public traditional astronomical/astrological domain convention; original clean-room Kotlin implementation.",
        regionalVariationNoteEn = "Vashya fractional values (0.5/1.0/1.5) and Deva–Rakshasa Gana points (0 vs 1) vary slightly across printed Panchangs. Dual-sign Vashya uses the classical 15° split for Sagittarius and Capricorn.",
        regionalVariationNoteTe = "వశ్య భిన్న విలువలు (0.5/1.0/1.5) మరియు దేవ–రాక్షస గణ విలువలు వివిధ పంచాంగాల్లో స్వల్పంగా మారవచ్చు. ధనుస్సు మరియు మకర రాశులలో 15° విభజన ఉపయోగించబడింది.",
        verificationStatus = RuleVerificationStatus.REGIONAL_VARIATION_EXISTS,
    )

    val REGIONAL_SOURCE = RuleSourceMetadata(
        id = REGIONAL_RULE_ID,
        title = "South Indian / Telugu Reference — Dasa Porutham (10-Factor Nakshatra Matching)",
        editionOrVersion = "v1.0 (Phase 5B.2-F)",
        traditionConvention = "Separate traditional 10-factor Nakshatra/Rashi reference (NOT combined with Ashtakoota /36)",
        referenceUrl = "https://en.wikipedia.org/wiki/Porutham",
        licenceOrAttribution = "Public traditional South Indian astrological domain convention; original clean-room Kotlin implementation.",
        regionalVariationNoteEn = "Telugu, Tamil, Kannada, and Malayalam Panchangams vary in Rajju, Vedha, Mahendra, and Stree Deergha interpretations. Not all Telugu traditions use identical rules.",
        regionalVariationNoteTe = "తెలుగు, తమిళ, కన్నడ, మలయాళ పంచాంగాలలో రజ్జు, వేధ, మహేంద్ర మరియు స్త్రీ దీర్ఘ నియమాలలో వ్యత్యాసాలు ఉంటాయి. అన్ని తెలుగు సంప్రదాయాలు ఒకే విధంగా ఉండవు.",
        verificationStatus = RuleVerificationStatus.REGIONAL_VARIATION_EXISTS,
    )

    val KUJA_SOURCE = RuleSourceMetadata(
        id = KUJA_RULE_ID,
        title = "Kuja / Mangala Dosha — Traditional South Indian House Convention",
        editionOrVersion = "v1.0 (Phase 5B.2-F)",
        traditionConvention = "Whole-Sign Mars placement in houses 1, 2, 4, 7, 8, or 12 from Lagna, Moon, and Venus separately",
        referenceUrl = "https://en.wikipedia.org/wiki/Mangala_Dosha",
        licenceOrAttribution = "Public traditional astrological domain convention; informational/educational classification only.",
        regionalVariationNoteEn = "South Indian traditions generally include the 2nd house; many North Indian lineages omit the 2nd house and inspect houses 1, 4, 7, 8, and 12. Cancellation rules differ across schools.",
        regionalVariationNoteTe = "దక్షిణ భారత సంప్రదాయాలు సాధారణంగా 2వ భావాన్ని కలుపుతాయి; అనేక ఉత్తర భారత పద్ధతులు 1, 4, 7, 8, 12 భావాలనే చూస్తాయి. పరిహార సూచనలు సంప్రదాయాల మధ్య మారవచ్చు.",
        verificationStatus = RuleVerificationStatus.REGIONAL_VARIATION_EXISTS,
    )

    const val VARNA_SAFEGUARD_EN =
        "Varna here is strictly a traditional astrological sign-element classification (Water/Fire/Earth/Air). It does NOT refer to caste, community, social class, profession, or human worth."
    const val VARNA_SAFEGUARD_TE =
        "ఇక్కడ వర్ణం కేవలం రాశి తత్త్వాన్ని సూచించే సంప్రదాయ జ్యోతిష్య వర్గీకరణ మాత్రమే. ఇది కులం, సామాజిక వర్గం, వృత్తి లేదా వ్యక్తి విలువతో ఎట్టి సంబంధం కలిగి ఉండదు."

    // ---- 1. Varna (0=Shudra/Air, 1=Vaishya/Earth, 2=Kshatriya/Fire, 3=Brahmin/Water) ----
    enum class VarnaClass(val rank: Int, val labelEn: String, val labelTe: String) {
        AIR_SHUDRA(0, "Vayu / Shudra (Air sign class)", "వాయు వర్గం (సంప్రదాయ రాశి విభజన)"),
        EARTH_VAISHYA(1, "Prithvi / Vaishya (Earth sign class)", "పృథ్వీ వర్గం (సంప్రదాయ రాశి విభజన)"),
        FIRE_KSHATRIYA(2, "Agni / Kshatriya (Fire sign class)", "అగ్ని వర్గం (సంప్రదాయ రాశి విభజన)"),
        WATER_BRAHMIN(3, "Jala / Brahmin (Water sign class)", "జల వర్గం (సంప్రదాయ రాశి విభజన)"),
    }

    fun varnaForRashi(rashiIndex: Int): VarnaClass = when (((rashiIndex % 12) + 12) % 12) {
        3, 7, 11 -> VarnaClass.WATER_BRAHMIN
        0, 4, 8 -> VarnaClass.FIRE_KSHATRIYA
        1, 5, 9 -> VarnaClass.EARTH_VAISHYA
        else -> VarnaClass.AIR_SHUDRA
    }

    fun varnaScore(brideRashiIndex: Int, groomRashiIndex: Int): Double =
        if (varnaForRashi(groomRashiIndex).rank >= varnaForRashi(brideRashiIndex).rank) 1.0 else 0.0

    // ---- 2. Vashya (longitude-aware for Sagittarius 15° and Capricorn 15°) ----
    fun vashyaGroupForLongitude(siderealLongitudeDeg: Double): VashyaGroup {
        val norm = VedicAngleMath.normalizeDegrees(siderealLongitudeDeg)
        val rashiIndex = (norm / 30.0).toInt().coerceIn(0, 11)
        val degInSign = norm - rashiIndex * 30.0
        return when (rashiIndex) {
            0, 1 -> VashyaGroup.CHATUSHPADA
            2, 5, 6, 10 -> VashyaGroup.MANAVA
            3, 11 -> VashyaGroup.JALACHARA
            4 -> VashyaGroup.VANACHARA
            7 -> VashyaGroup.KEETA
            8 -> if (degInSign < 15.0) VashyaGroup.MANAVA else VashyaGroup.CHATUSHPADA
            9 -> if (degInSign < 15.0) VashyaGroup.CHATUSHPADA else VashyaGroup.JALACHARA
            else -> VashyaGroup.MANAVA
        }
    }

    /** Whole-sign simplified Vashya for Rashi-only Regional Porutham reference. */
    fun vashyaGroupForRashiSimplified(rashiIndex: Int): VashyaGroup =
        when (((rashiIndex % 12) + 12) % 12) {
            0, 1, 9 -> VashyaGroup.CHATUSHPADA
            2, 5, 6, 8, 10 -> VashyaGroup.MANAVA
            3, 11 -> VashyaGroup.JALACHARA
            4 -> VashyaGroup.VANACHARA
            7 -> VashyaGroup.KEETA
            else -> VashyaGroup.MANAVA
        }

    fun isDualVashyaSign(rashiIndex: Int): Boolean {
        val idx = ((rashiIndex % 12) + 12) % 12
        return idx == 8 || idx == 9
    }

    // Order: CHATUSHPADA(0), MANAVA(1), JALACHARA(2), VANACHARA(3), KEETA(4)
    private val VASHYA_MATRIX: Array<DoubleArray> = arrayOf(
        // CHAT   MANA   JALA   VANA   KEET
        doubleArrayOf(2.0, 1.0, 1.0, 0.5, 1.0), // CHATUSHPADA
        doubleArrayOf(1.0, 2.0, 1.5, 0.0, 1.0), // MANAVA
        doubleArrayOf(1.0, 1.5, 2.0, 1.0, 1.0), // JALACHARA
        doubleArrayOf(0.5, 0.0, 1.0, 2.0, 0.0), // VANACHARA
        doubleArrayOf(1.0, 1.0, 1.0, 0.0, 2.0), // KEETA
    )

    fun vashyaScore(groupA: VashyaGroup, groupB: VashyaGroup): Double =
        VASHYA_MATRIX[groupA.ordinal][groupB.ordinal]

    // ---- 3. Tara (1..9 cycle counted inclusively both ways) ----
    private val INAUSPICIOUS_TARAS = setOf(3, 5, 7)

    val TARA_NAMES_EN = arrayOf(
        "", "Janma", "Sampat", "Vipat", "Kshema", "Pratyak", "Sadhaka", "Naidhana", "Mitra", "Param Mitra",
    )
    val TARA_NAMES_TE = arrayOf(
        "", "జన్మ", "సంపత్", "విపత్", "క్షేమ", "ప్రత్యక్", "సాధక", "నైధన", "మిత్ర", "పరమ మిత్ర",
    )

    fun taraRemainder(fromNakNumber: Int, toNakNumber: Int): Int {
        val distance = ((toNakNumber - fromNakNumber) % 27 + 27) % 27 + 1
        return ((distance - 1) % 9) + 1
    }

    fun isTaraAuspicious(remainder: Int): Boolean = remainder !in INAUSPICIOUS_TARAS

    fun taraScore(nakA: Int, nakB: Int): Double {
        val abOk = isTaraAuspicious(taraRemainder(nakA, nakB))
        val baOk = isTaraAuspicious(taraRemainder(nakB, nakA))
        return when {
            abOk && baOk -> 3.0
            abOk || baOk -> 1.5
            else -> 0.0
        }
    }

    // ---- 4. Yoni (14 animals mapped across 27 Nakshatras) ----
    enum class YoniAnimal(val labelEn: String, val labelTe: String) {
        HORSE("Horse (Ashwa)", "అశ్వం"),
        ELEPHANT("Elephant (Gaja)", "గజం"),
        SHEEP("Sheep (Mesha)", "మేషం"),
        SERPENT("Serpent (Sarpa)", "సర్పం"),
        DOG("Dog (Shwana)", "శ్వానం"),
        CAT("Cat (Marjara)", "మార్జాలం"),
        RAT("Rat (Mushaka)", "మూషికం"),
        COW("Cow (Gau)", "గోవు"),
        BUFFALO("Buffalo (Mahisha)", "మహిషం"),
        TIGER("Tiger (Vyaghra)", "వ్యాఘ్రం"),
        DEER("Deer (Mriga)", "మృగం"),
        MONKEY("Monkey (Vanara)", "వానరం"),
        MONGOOSE("Mongoose (Nakula)", "నకులం"),
        LION("Lion (Simha)", "సింహం"),
    }

    private val NAKSHATRA_YONI: Array<YoniAnimal> = arrayOf(
        YoniAnimal.HORSE,    // 1 Ashwini
        YoniAnimal.ELEPHANT, // 2 Bharani
        YoniAnimal.SHEEP,    // 3 Krittika
        YoniAnimal.SERPENT,  // 4 Rohini
        YoniAnimal.SERPENT,  // 5 Mrigashirsha
        YoniAnimal.DOG,      // 6 Ardra
        YoniAnimal.CAT,      // 7 Punarvasu
        YoniAnimal.SHEEP,    // 8 Pushya
        YoniAnimal.CAT,      // 9 Ashlesha
        YoniAnimal.RAT,      // 10 Magha
        YoniAnimal.RAT,      // 11 Purva Phalguni
        YoniAnimal.COW,      // 12 Uttara Phalguni
        YoniAnimal.BUFFALO,  // 13 Hasta
        YoniAnimal.TIGER,    // 14 Chitra
        YoniAnimal.BUFFALO,  // 15 Swati
        YoniAnimal.TIGER,    // 16 Vishakha
        YoniAnimal.DEER,     // 17 Anuradha
        YoniAnimal.DEER,     // 18 Jyeshtha
        YoniAnimal.DOG,      // 19 Mula
        YoniAnimal.MONKEY,   // 20 Purva Ashadha
        YoniAnimal.MONGOOSE, // 21 Uttara Ashadha
        YoniAnimal.MONKEY,   // 22 Shravana
        YoniAnimal.LION,     // 23 Dhanishta
        YoniAnimal.HORSE,    // 24 Shatabhisha
        YoniAnimal.LION,     // 25 Purva Bhadrapada
        YoniAnimal.COW,      // 26 Uttara Bhadrapada
        YoniAnimal.ELEPHANT, // 27 Revati
    )

    // Symmetric 14×14 classical Yoni compatibility matrix (0..4).
    // Order: Horse, Elephant, Sheep, Serpent, Dog, Cat, Rat, Cow, Buffalo, Tiger, Deer, Monkey, Mongoose, Lion
    private val YONI_MATRIX: Array<IntArray> = arrayOf(
        // H  E  Sh Sr D  C  R  Cw B  T  Dr Mk Mg L
        intArrayOf(4, 2, 2, 3, 2, 2, 2, 1, 0, 1, 3, 3, 2, 1), // Horse
        intArrayOf(2, 4, 3, 3, 2, 2, 2, 2, 3, 1, 2, 3, 2, 0), // Elephant
        intArrayOf(2, 3, 4, 2, 1, 2, 1, 3, 3, 1, 2, 0, 3, 1), // Sheep
        intArrayOf(3, 3, 2, 4, 2, 1, 1, 1, 1, 2, 2, 2, 0, 2), // Serpent
        intArrayOf(2, 2, 1, 2, 4, 2, 1, 2, 2, 1, 0, 2, 1, 1), // Dog
        intArrayOf(2, 2, 2, 1, 2, 4, 0, 2, 2, 1, 3, 3, 2, 1), // Cat
        intArrayOf(2, 2, 1, 1, 1, 0, 4, 2, 2, 2, 2, 2, 1, 2), // Rat
        intArrayOf(1, 2, 3, 1, 2, 2, 2, 4, 3, 0, 3, 2, 2, 1), // Cow
        intArrayOf(0, 3, 3, 1, 2, 2, 2, 3, 4, 1, 2, 2, 2, 1), // Buffalo
        intArrayOf(1, 1, 1, 2, 1, 1, 2, 0, 1, 4, 1, 1, 2, 1), // Tiger
        intArrayOf(3, 2, 2, 2, 0, 3, 2, 3, 2, 1, 4, 2, 2, 1), // Deer
        intArrayOf(3, 3, 0, 2, 2, 3, 2, 2, 2, 1, 2, 4, 3, 2), // Monkey
        intArrayOf(2, 2, 3, 0, 1, 2, 1, 2, 2, 2, 2, 3, 4, 2), // Mongoose
        intArrayOf(1, 0, 1, 2, 1, 1, 2, 1, 1, 1, 1, 2, 2, 4), // Lion
    )

    fun yoniForNakshatra(nakshatraNumber: Int): YoniAnimal =
        NAKSHATRA_YONI[(nakshatraNumber - 1).coerceIn(0, 26)]

    fun yoniScore(nakA: Int, nakB: Int): Double =
        YONI_MATRIX[yoniForNakshatra(nakA).ordinal][yoniForNakshatra(nakB).ordinal].toDouble()

    // ---- 5. Graha Maitri (Naisargika natural friendship via GrahaClassificationTable.rashiLord) ----
    enum class PlanetaryRelation { FRIEND, NEUTRAL, ENEMY }

    private val NATURAL_FRIENDS: Map<GrahaId, Set<GrahaId>> = mapOf(
        GrahaId.SUN to setOf(GrahaId.MOON, GrahaId.MARS, GrahaId.JUPITER),
        GrahaId.MOON to setOf(GrahaId.SUN, GrahaId.MERCURY),
        GrahaId.MARS to setOf(GrahaId.SUN, GrahaId.MOON, GrahaId.JUPITER),
        GrahaId.MERCURY to setOf(GrahaId.SUN, GrahaId.VENUS),
        GrahaId.JUPITER to setOf(GrahaId.SUN, GrahaId.MOON, GrahaId.MARS),
        GrahaId.VENUS to setOf(GrahaId.MERCURY, GrahaId.SATURN),
        GrahaId.SATURN to setOf(GrahaId.MERCURY, GrahaId.VENUS),
    )

    private val NATURAL_ENEMIES: Map<GrahaId, Set<GrahaId>> = mapOf(
        GrahaId.SUN to setOf(GrahaId.VENUS, GrahaId.SATURN),
        GrahaId.MOON to emptySet(),
        GrahaId.MARS to setOf(GrahaId.MERCURY),
        GrahaId.MERCURY to setOf(GrahaId.MOON),
        GrahaId.JUPITER to setOf(GrahaId.MERCURY, GrahaId.VENUS),
        GrahaId.VENUS to setOf(GrahaId.SUN, GrahaId.MOON),
        GrahaId.SATURN to setOf(GrahaId.SUN, GrahaId.MOON, GrahaId.MARS),
    )

    fun naturalRelation(fromLord: GrahaId, toLord: GrahaId): PlanetaryRelation {
        if (fromLord == toLord) return PlanetaryRelation.FRIEND
        return when {
            toLord in NATURAL_FRIENDS[fromLord].orEmpty() -> PlanetaryRelation.FRIEND
            toLord in NATURAL_ENEMIES[fromLord].orEmpty() -> PlanetaryRelation.ENEMY
            else -> PlanetaryRelation.NEUTRAL
        }
    }

    fun grahaMaitriScore(rashiA: Int, rashiB: Int): Double {
        val lordA = GrahaClassificationTable.rashiLord(rashiA)
        val lordB = GrahaClassificationTable.rashiLord(rashiB)
        if (lordA == lordB) return 5.0
        val relAB = naturalRelation(lordA, lordB)
        val relBA = naturalRelation(lordB, lordA)
        return when {
            relAB == PlanetaryRelation.FRIEND && relBA == PlanetaryRelation.FRIEND -> 5.0
            (relAB == PlanetaryRelation.FRIEND && relBA == PlanetaryRelation.NEUTRAL) ||
                (relAB == PlanetaryRelation.NEUTRAL && relBA == PlanetaryRelation.FRIEND) -> 4.0
            relAB == PlanetaryRelation.NEUTRAL && relBA == PlanetaryRelation.NEUTRAL -> 3.0
            (relAB == PlanetaryRelation.FRIEND && relBA == PlanetaryRelation.ENEMY) ||
                (relAB == PlanetaryRelation.ENEMY && relBA == PlanetaryRelation.FRIEND) -> 1.0
            (relAB == PlanetaryRelation.NEUTRAL && relBA == PlanetaryRelation.ENEMY) ||
                (relAB == PlanetaryRelation.ENEMY && relBA == PlanetaryRelation.NEUTRAL) -> 0.5
            else -> 0.0
        }
    }

    // ---- 6. Gana (directional Muhurta Chintamani convention) ----
    enum class GanaClass(val labelEn: String, val labelTe: String) {
        DEVA("Deva", "దేవ గణం"),
        MANUSHYA("Manushya", "మనుష్య గణం"),
        RAKSHASA("Rakshasa", "రాక్షస గణం"),
    }

    private val DEVA_NAKSHATRAS = setOf(1, 5, 7, 8, 13, 15, 17, 22, 27)
    private val MANUSHYA_NAKSHATRAS = setOf(2, 4, 6, 11, 12, 20, 21, 25, 26)

    fun ganaForNakshatra(nakshatraNumber: Int): GanaClass = when (nakshatraNumber) {
        in DEVA_NAKSHATRAS -> GanaClass.DEVA
        in MANUSHYA_NAKSHATRAS -> GanaClass.MANUSHYA
        else -> GanaClass.RAKSHASA
    }

    fun ganaScore(brideNak: Int, groomNak: Int): Double {
        val b = ganaForNakshatra(brideNak)
        val g = ganaForNakshatra(groomNak)
        return when {
            b == g -> 6.0
            b == GanaClass.DEVA && g == GanaClass.MANUSHYA -> 6.0
            b == GanaClass.MANUSHYA && g == GanaClass.DEVA -> 5.0
            b == GanaClass.RAKSHASA && g == GanaClass.DEVA -> 1.0
            else -> 0.0
        }
    }

    // ---- 7. Bhakoot (relative Rashi 1/1, 1/7, 3/11, 4/10 => 7; 2/12, 5/9, 6/8 => 0) ----
    fun bhakootOffset(rashiA: Int, rashiB: Int): Pair<Int, Int> {
        val fwd = ((rashiB - rashiA) % 12 + 12) % 12 + 1
        val rev = ((rashiA - rashiB) % 12 + 12) % 12 + 1
        return minOf(fwd, rev) to maxOf(fwd, rev)
    }

    fun bhakootScore(rashiA: Int, rashiB: Int): Double {
        val (lo, hi) = bhakootOffset(rashiA, rashiB)
        return when (lo to hi) {
            1 to 1, 1 to 7, 3 to 11, 4 to 10 -> 7.0
            else -> 0.0
        }
    }

    // ---- 8. Nadi (serpentine 27-Nakshatra cycle) ----
    enum class NadiClass(val labelEn: String, val labelTe: String) {
        AADI("Aadi", "ఆది నాడి"),
        MADHYA("Madhya", "మధ్య నాడి"),
        ANTYA("Antya", "అంత్య నాడి"),
    }

    private val NAKSHATRA_NADI: Array<NadiClass> = Array(27) { idx ->
        val row = idx / 3
        val col = idx % 3
        val pos = if (row % 2 == 0) col else (2 - col)
        NadiClass.entries[pos]
    }

    fun nadiForNakshatra(nakshatraNumber: Int): NadiClass =
        NAKSHATRA_NADI[(nakshatraNumber - 1).coerceIn(0, 26)]

    fun nadiScore(nakA: Int, nakB: Int): Double =
        if (nadiForNakshatra(nakA) != nadiForNakshatra(nakB)) 8.0 else 0.0

    // ---- Regional Rajju & Vedha tables (South Indian Dasa Porutham reference) ----
    enum class RajjuGroup(val labelEn: String, val labelTe: String) {
        PAADA("Paada", "పాద రజ్జు"),
        KATI("Kati", "కటి రజ్జు"),
        NABHI("Nabhi", "నాభి రజ్జు"),
        KANTHA("Kantha", "కంఠ రజ్జు"),
        SIRO("Siro", "శిరో రజ్జు"),
    }

    // Standard South Indian 5-group serpentine Rajju mapping across 27 Nakshatras.
    private val RAJJU_GROUPS: Array<RajjuGroup> = arrayOf(
        RajjuGroup.PAADA,  // 1 Ashwini
        RajjuGroup.KATI,   // 2 Bharani
        RajjuGroup.NABHI,  // 3 Krittika
        RajjuGroup.KANTHA, // 4 Rohini
        RajjuGroup.SIRO,   // 5 Mrigashirsha
        RajjuGroup.KANTHA, // 6 Ardra
        RajjuGroup.NABHI,  // 7 Punarvasu
        RajjuGroup.KATI,   // 8 Pushya
        RajjuGroup.PAADA,  // 9 Ashlesha
        RajjuGroup.PAADA,  // 10 Magha
        RajjuGroup.KATI,   // 11 Purva Phalguni
        RajjuGroup.NABHI,  // 12 Uttara Phalguni
        RajjuGroup.KANTHA, // 13 Hasta
        RajjuGroup.SIRO,   // 14 Chitra
        RajjuGroup.KANTHA, // 15 Swati
        RajjuGroup.NABHI,  // 16 Vishakha
        RajjuGroup.KATI,   // 17 Anuradha
        RajjuGroup.PAADA,  // 18 Jyeshtha
        RajjuGroup.PAADA,  // 19 Mula
        RajjuGroup.KATI,   // 20 Purva Ashadha
        RajjuGroup.NABHI,  // 21 Uttara Ashadha
        RajjuGroup.KANTHA, // 22 Shravana
        RajjuGroup.SIRO,   // 23 Dhanishta
        RajjuGroup.KANTHA, // 24 Shatabhisha
        RajjuGroup.NABHI,  // 25 Purva Bhadrapada
        RajjuGroup.KATI,   // 26 Uttara Bhadrapada
        RajjuGroup.PAADA,  // 27 Revati
    )

    fun rajjuForNakshatra(nakshatraNumber: Int): RajjuGroup =
        RAJJU_GROUPS[(nakshatraNumber - 1).coerceIn(0, 26)]

    // Standard South Indian Vedha opposing pairs (1-based Nakshatra numbers).
    val VEDHA_PAIRS: Set<Pair<Int, Int>> = setOf(
        1 to 18,  // Ashwini - Jyeshtha
        2 to 17,  // Bharani - Anuradha
        3 to 16,  // Krittika - Vishakha
        4 to 15,  // Rohini - Swati
        5 to 14,  // Mrigashirsha - Chitra
        5 to 23,  // Mrigashirsha - Dhanishta
        14 to 23, // Chitra - Dhanishta (triad)
        6 to 22,  // Ardra - Shravana
        7 to 21,  // Punarvasu - Uttara Ashadha
        8 to 20,  // Pushya - Purva Ashadha
        9 to 19,  // Ashlesha - Mula
        10 to 27, // Magha - Revati
        11 to 26, // Purva Phalguni - Uttara Bhadrapada
        12 to 25, // Uttara Phalguni - Purva Bhadrapada
        13 to 24, // Hasta - Shatabhisha
    )

    fun hasVedha(nakA: Int, nakB: Int): Boolean {
        val lo = minOf(nakA, nakB)
        val hi = maxOf(nakA, nakB)
        return (lo to hi) in VEDHA_PAIRS
    }

    val MAHENDRA_DISTANCES: Set<Int> = setOf(4, 7, 10, 13, 16, 19, 22, 25)
    const val STREE_DEERGHA_MIN_DISTANCE = 13
}
