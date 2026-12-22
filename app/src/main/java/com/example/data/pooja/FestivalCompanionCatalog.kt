package com.example.data.pooja

/**
 * Companion metadata enriching festivals already calculated by [com.example.data.festivals.FestivalCalendar].
 * Never introduces an independent or hardcoded yearly date engine.
 *
 * Festivals not yet represented by a rule in `/data/festivalRules.ts` are explicitly flagged
 * `isRuleBacked = false` with a transparent note so unverified dates are never fabricated.
 */
object FestivalCompanionCatalog {
    const val CATALOG_VERSION = "1.0.0"

    private fun basicFestItems() = listOf(
        SamagriItem("turmeric", "పసుపు", "Turmeric", true),
        SamagriItem("kumkum", "కుంకుమ", "Kumkum", true),
        SamagriItem("flowers", "పుష్పాలు", "Fresh flowers", true),
        SamagriItem("lamp_oil", "దీపం & నూనె / నెయ్యి", "Lamp & oil/ghee", true),
        SamagriItem("fruits", "పండ్లు", "Fruits", false)
    )

    val entries: List<FestivalCompanionMeta> = listOf(
        FestivalCompanionMeta(
            baseId = "ugadi", titleTe = "ఉగాది", titleEn = "Ugadi", isRuleBacked = true,
            regionalVariationsTe = "ఆంధ్ర, తెలంగాణలో షడ్రుచుల ఉగాది పచ్చడి మరియు పంచాంగ శ్రవణం ముఖ్యం; కర్ణాటకలో బెల్లం-వేప (బేవు-బెల్ల) పంచుతారు.",
            regionalVariationsEn = "Andhra & Telangana highlight six-taste Ugadi Pachadi and Panchanga Sravanam; neighboring regions share neem-jaggery mixes.",
            preparationChecklist = basicFestItems() + listOf(
                SamagriItem("neem_flowers", "వేప పువ్వు", "Neem flowers", true),
                SamagriItem("raw_mango", "పచ్చి మామిడి ముక్కలు", "Raw mango", true),
                SamagriItem("jaggery", "కొత్త బెల్లం", "New jaggery", true),
                SamagriItem("tamarind", "కొత్త చింతపండు", "Tamarind", true),
                SamagriItem("mango_leaves", "మామిడి తోరణం", "Mango leaf festoon", false)
            ),
            linkedPoojaId = "pooja_nitya",
            linkedDevotionalIds = listOf("sloka_ganesha_shuklambaradharam", "sloka_guru_brahma"),
            sourceReference = "data/festivalRules.ts (ugadi: Chaitra Shukla Pratipada)"
        ),
        FestivalCompanionMeta(
            baseId = "sri_rama_navami", titleTe = "శ్రీరామ నవమి", titleEn = "Sri Rama Navami", isRuleBacked = true,
            regionalVariationsTe = "భద్రాచలం సంప్రదాయం ప్రకారం సీతారాముల కల్యాణం, పానకం, వడపప్పు నైవేద్యం విశేషం.",
            regionalVariationsEn = "Celebrated with Sita-Rama Kalyanotsavam, cooling Panakam, and soaked moong dal (Vadapappu).",
            preparationChecklist = basicFestItems() + listOf(
                SamagriItem("panakam", "పానకం పదార్థాలు (బెల్లం, మిరియాలు, యాలకులు)", "Panakam ingredients", true),
                SamagriItem("vadapappu", "పెసరపప్పు (వడపప్పు)", "Moong dal (Vadapappu)", true)
            ),
            linkedPoojaId = "pooja_vishnu",
            linkedDevotionalIds = listOf("suprabhatam_kausalya", "mantra_vishnu_narayana"),
            sourceReference = "data/festivalRules.ts (sri_rama_navami: Chaitra Shukla Navami)"
        ),
        FestivalCompanionMeta(
            baseId = "hanuman_jayanti", titleTe = "హనుమాన్ జయంతి", titleEn = "Hanuman Jayanti", isRuleBacked = true,
            regionalVariationsTe = "తెలుగు రాష్ట్రాలలో వైశాఖ బహుళ దశమి నాడు జరుపుకుంటారు; ఉత్తర భారతంలో చైత్ర పౌర్ణమి ఆచరణ భిన్నంగా ఉంటుంది.",
            regionalVariationsEn = "Telugu states observe Vaishakha Krishna Dashami, whereas North Indian calendars observe Chaitra Purnima.",
            preparationChecklist = basicFestItems() + listOf(
                SamagriItem("betel", "తమలపాకులు", "Betel leaves", false)
            ),
            linkedPoojaId = "pooja_hanuman",
            linkedDevotionalIds = listOf("stotram_hanuman_buddhirbalam"),
            sourceReference = "data/festivalRules.ts (hanuman_jayanti: Vaishakha Krishna Dashami)"
        ),
        FestivalCompanionMeta(
            baseId = "akshaya_tritiya", titleTe = "అక్షయ తృతీయ", titleEn = "Akshaya Tritiya", isRuleBacked = true,
            regionalVariationsTe = "దానధర్మాలు, విద్యాభ్యాసం మరియు కొత్త శుభారంభాలకు ప్రాంతాలను బట్టి వివిధ ఆచరణలు ఉంటాయి.",
            regionalVariationsEn = "Widely marked by charity, water distribution, and auspicious beginnings.",
            preparationChecklist = basicFestItems(),
            linkedPoojaId = "pooja_lakshmi",
            linkedDevotionalIds = listOf("sloka_lakshmi_namastestu", "mantra_vishnu_narayana"),
            sourceReference = "data/festivalRules.ts (akshaya_tritiya: Vaishakha Shukla Tritiya)"
        ),
        FestivalCompanionMeta(
            baseId = "guru_purnima", titleTe = "గురు పూర్ణిమ", titleEn = "Guru Purnima", isRuleBacked = false,
            regionalVariationsTe = "ఆషాఢ పౌర్ణమి నాడు గురువులకు, ఉపాధ్యాయులకు కృతజ్ఞత తెలియజేసే పర్వదినం.",
            regionalVariationsEn = "Observed on Ashadha Purnima honoring teachers and spiritual mentors.",
            preparationChecklist = basicFestItems(),
            linkedPoojaId = "pooja_sai_baba",
            linkedDevotionalIds = listOf("sloka_guru_brahma", "bhajan_sai_namasmarana"),
            sourceReference = "Pending dedicated rule in data/festivalRules.ts (covered under generic Ashadha Purnima)",
            unavailableNoteTe = "ఖచ్చితమైన వార్షిక తేదీ కోసం పంచాంగంలోని ఆషాఢ పౌర్ణమిని చూడండి.",
            unavailableNoteEn = "Dedicated rule not yet listed; verify Ashadha Purnima in the Panchangam/Festival calendar."
        ),
        FestivalCompanionMeta(
            baseId = "nagula_chavithi", titleTe = "నాగుల చవితి", titleEn = "Nagula Chavithi", isRuleBacked = true,
            regionalVariationsTe = "కార్తీక శుక్ల చవితి నాడు ఆంధ్రప్రదేశ్, తెలంగాణలో విశేషంగా ఆచరిస్తారు; కొన్ని ప్రాంతాల్లో శ్రావణంలో నాగ పంచమి జరుపుతారు.",
            regionalVariationsEn = "Observed on Kartika Shukla Chavithi in Telugu states (distinct from Shravana Naga Panchami elsewhere).",
            preparationChecklist = basicFestItems() + listOf(
                SamagriItem("chalimidi", "చలిమిడి / చిమ్మిలి", "Chalimidi & sesame sweets", false),
                SamagriItem("milk", "ఆవు పాలు", "Milk", false)
            ),
            linkedPoojaId = "pooja_nitya",
            linkedDevotionalIds = listOf("sloka_deepam_shubham"),
            sourceReference = "data/festivalRules.ts (nagula_chavithi: Kartika Shukla Chaturthi)"
        ),
        FestivalCompanionMeta(
            baseId = "varalakshmi_vratham", titleTe = "వరలక్ష్మీ వ్రతం", titleEn = "Varalakshmi Vratham", isRuleBacked = true,
            regionalVariationsTe = "శ్రావణ పౌర్ణమి ముందు శుక్రవారం కలశ స్థాపన, తొమ్మిది ముడుల తోరం మరియు తాంబూల వితరణ చేస్తారు.",
            regionalVariationsEn = "Observed the Friday before Shravana Purnima with Kalasha setup, nine-knot toram, and neighborhood tambulam.",
            preparationChecklist = basicFestItems() + listOf(
                SamagriItem("kalash", "కలశం & కొబ్బరికాయ", "Kalash & coconut", true),
                SamagriItem("toram", "తోరం దారం", "Sacred thread (Toram)", true),
                SamagriItem("betel", "తమలపాకులు & వక్కలు", "Betel leaves & nuts", true)
            ),
            linkedPoojaId = "pooja_lakshmi",
            linkedDevotionalIds = listOf("sloka_lakshmi_namastestu"),
            sourceReference = "data/festivalRules.ts (varalakshmi_vratham: Friday before Shravana Purnima)"
        ),
        FestivalCompanionMeta(
            baseId = "vinayaka_chavithi", titleTe = "వినాయక చవితి", titleEn = "Vinayaka Chavithi", isRuleBacked = true,
            regionalVariationsTe = "పర్యావరణ హిత మట్టి గణపతి పూజ, 21 రకాల పత్రి మరియు ఉండ్రాళ్ళ నైవేద్యం తెలుగు సంప్రదాయం.",
            regionalVariationsEn = "Eco-friendly clay Ganesha idols, 21 leaves (Patri), and steamed Undrallu are Telugu traditions.",
            preparationChecklist = basicFestItems() + listOf(
                SamagriItem("clay_idol", "మట్టి గణపతి", "Clay Ganesha idol", true),
                SamagriItem("patri", "పత్రి (లభ్యమైన మేరకు)", "Sacred leaves (Patri)", false),
                SamagriItem("undrallu", "ఉండ్రాళ్ళు / కుడుములు పదార్థాలు", "Undrallu ingredients", false)
            ),
            linkedPoojaId = "pooja_ganesh",
            linkedDevotionalIds = listOf("sloka_ganesha_shuklambaradharam", "ashtottara_ganesha_dwadasa", "story_ganesha_pradakshina"),
            sourceReference = "data/festivalRules.ts (vinayaka_chavithi: Bhadrapada Shukla Chaturthi)"
        ),
        FestivalCompanionMeta(
            baseId = "krishnashtami", titleTe = "శ్రీకృష్ణాష్టమి", titleEn = "Krishna Janmashtami", isRuleBacked = true,
            regionalVariationsTe = "రాత్రి నిశీధ కాలంలో కృష్ణ పూజ, వెన్న-పాలు నివేదన మరియు ఉట్టి ఉత్సవాలు ప్రాంతాన్ని బట్టి మారుతాయి.",
            regionalVariationsEn = "Nighttime prayers, milk/butter offerings, and community festivities vary by region and sampradaya.",
            preparationChecklist = basicFestItems() + listOf(
                SamagriItem("butter", "వెన్న / పాలు", "Milk or butter", false),
                SamagriItem("poha", "అటుకులు / బెల్లం", "Poha & jaggery", false)
            ),
            linkedPoojaId = "pooja_vishnu",
            linkedDevotionalIds = listOf("mantra_vishnu_narayana"),
            sourceReference = "data/festivalRules.ts (krishnashtami: Shravana Krishna Ashtami, Nishita)"
        ),
        FestivalCompanionMeta(
            baseId = "navaratri", titleTe = "శరన్నవరాత్రులు", titleEn = "Navaratri", isRuleBacked = false,
            regionalVariationsTe = "ఆశ్వయుజ శుక్ల పాడ్యమి నుండి నవమి వరకు తొమ్మిది రోజుల దేవీ పూజ; తెలంగాణలో బతుకమ్మ ఉత్సవాలతో కలిసి జరుగుతుంది.",
            regionalVariationsEn = "Nine days of Devi worship in Ashwayuja Shukla Paksha; coincides with Bathukamma celebrations in Telangana.",
            preparationChecklist = basicFestItems() + listOf(
                SamagriItem("kumkum_archana", "కుంకుమ అర్చనకు కుంకుమ", "Extra kumkum", false)
            ),
            linkedPoojaId = "pooja_durga",
            linkedDevotionalIds = listOf("sloka_durga_sarvamangala", "sloka_saraswati_namastubhyam"),
            sourceReference = "Pending explicit Navaratri start rule in data/festivalRules.ts (Dasara & Bathukamma are calculated)",
            unavailableNoteTe = "తొమ్మిది రోజుల ప్రారంభ తేదీ పంచాంగంలో ఆశ్వయుజ శుక్ల పాడ్యమిని బట్టి నిర్ధారించండి.",
            unavailableNoteEn = "No standalone Navaratri-start rule yet; verify Ashwayuja Shukla Pratipada in Panchangam."
        ),
        FestivalCompanionMeta(
            baseId = "dasara", titleTe = "విజయదశమి (దసరా)", titleEn = "Vijayadashami", isRuleBacked = true,
            regionalVariationsTe = "సాయంత్రం జమ్మి (శమీ) చెట్టు పూజ, పెద్దల ఆశీర్వాదం మరియు ఆయుధ/పుస్తక పూజ తెలుగు సంప్రదాయం.",
            regionalVariationsEn = "Marked by Shami (Jammi) tree worship, exchanging leaves with elders, and Ayudha/book blessings.",
            preparationChecklist = basicFestItems() + listOf(
                SamagriItem("jammi_leaves", "జమ్మి ఆకులు (శమీ)", "Shami/Jammi leaves", false)
            ),
            linkedPoojaId = "pooja_durga",
            linkedDevotionalIds = listOf("sloka_durga_sarvamangala", "sloka_saraswati_namastubhyam"),
            sourceReference = "data/festivalRules.ts (dasara: Ashwayuja Shukla Dashami)"
        ),
        FestivalCompanionMeta(
            baseId = "deepavali", titleTe = "దీపావళి", titleEn = "Deepavali", isRuleBacked = true,
            regionalVariationsTe = "నరక చతుర్దశి ఉదయ స్నానం, సాయంత్రం మట్టి ప్రమిదల అలంకరణ మరియు లక్ష్మీ పూజ ప్రధానం.",
            regionalVariationsEn = "Celebrated with earthen oil lamps, Lakshmi prayer at dusk, and sharing sweets with family.",
            preparationChecklist = basicFestItems() + listOf(
                SamagriItem("earthen_diyas", "మట్టి ప్రమిదలు", "Earthen clay diyas", true),
                SamagriItem("sweets", "మిఠాయిలు / నైవేద్యం", "Festive sweets", false)
            ),
            linkedPoojaId = "pooja_lakshmi",
            linkedDevotionalIds = listOf("sloka_deepam_shubham", "sloka_lakshmi_namastestu"),
            sourceReference = "data/festivalRules.ts (deepavali: Ashwayuja Krishna Amavasya, Pradosha)"
        ),
        FestivalCompanionMeta(
            baseId = "karthika_masam_start", titleTe = "కార్తీక మాస ఆచరణలు", titleEn = "Karthika Masam Observances", isRuleBacked = true,
            regionalVariationsTe = "నిత్య దీపారాధన, సోమవార శివారాధన, వనభోజనాలు మరియు పోలి స్వర్గం తెలుగు సంస్కృతిలో ప్రసిద్ధం.",
            regionalVariationsEn = "Month-long observance spanning lamp lighting, Karthika Mondays, Vanabhojanalu, and Poli Swargam.",
            preparationChecklist = basicFestItems() + listOf(
                SamagriItem("amla", "ఉసిరికాయలు (దీపం కోసం)", "Amla / gooseberry", false),
                SamagriItem("cotton_wicks", "365 వత్తులు (పౌర్ణమి)", "Cotton wicks (365 for Pournami)", false)
            ),
            linkedPoojaId = "pooja_deepa_aradhana",
            linkedDevotionalIds = listOf("sloka_deepam_shubham", "mantra_shiva_panchakshara"),
            sourceReference = "data/festivalRules.ts (karthika_masam_start / karthika_pournami / karthika_amavasya)"
        ),
        FestivalCompanionMeta(
            baseId = "maha_shivaratri", titleTe = "మహా శివరాత్రి", titleEn = "Maha Shivaratri", isRuleBacked = true,
            regionalVariationsTe = "రాత్రి లింగోద్భవ కాలంలో శివ నామస్మరణ, బిల్వ పత్ర పూజ మరియు దేవాలయ దర్శనం ఆచరిస్తారు.",
            regionalVariationsEn = "Lingodbhava-kala prayers, bilva leaf offerings, and quiet vigil or temple visits mark the night.",
            preparationChecklist = basicFestItems() + listOf(
                SamagriItem("bilva", "మారేడు దళాలు", "Bilva leaves", false),
                SamagriItem("vibhuti", "విభూతి", "Vibhuti", false)
            ),
            linkedPoojaId = "pooja_shiva",
            linkedDevotionalIds = listOf("mantra_shiva_panchakshara", "sloka_shiva_kshamapana", "mantra_maha_mrityunjaya"),
            sourceReference = "data/festivalRules.ts (maha_shivaratri: Magha Krishna Chaturdashi, Nishita)"
        ),
        FestivalCompanionMeta(
            baseId = "makara_sankranti", titleTe = "మకర సంక్రాంతి", titleEn = "Sankranti", isRuleBacked = true,
            regionalVariationsTe = "ముగ్గులు, గొబ్బెమ్మలు, హరిదాసు కీర్తనలు మరియు చక్కెర పొంగలి తెలుగు లోగిళ్ళ విశేషాలు.",
            regionalVariationsEn = "Celebrated with colorful muggulu, sweet Pongal, kite flying, and harvest gratitude.",
            preparationChecklist = basicFestItems() + listOf(
                SamagriItem("new_rice", "కొత్త బియ్యం & బెల్లం", "New rice & jaggery", true),
                SamagriItem("muggu_powder", "ముగ్గు పిండి", "Rangoli/Muggu powder", false)
            ),
            linkedPoojaId = "pooja_nitya",
            linkedDevotionalIds = listOf("sloka_deepam_shubham", "mantra_gayatri"),
            sourceReference = "data/festivalRules.ts (makara_sankranti: Makara Sankramanam)"
        ),
        FestivalCompanionMeta(
            baseId = "bhogi", titleTe = "భోగి", titleEn = "Bhogi", isRuleBacked = true,
            regionalVariationsTe = "ఉదయం భోగి మంటలు (సురక్షితంగా) మరియు సాయంత్రం పిల్లలకు భోగి పళ్ళు పోయడం సంప్రదాయం.",
            regionalVariationsEn = "First day of Sankranti featuring morning warmth gathering and Bhogi Pallu blessings for children.",
            preparationChecklist = basicFestItems() + listOf(
                SamagriItem("regi_pallu", "రేగి పళ్ళు (భోగి పళ్ళు)", "Jujube berries (Regi pallu)", false)
            ),
            linkedPoojaId = "pooja_nitya",
            linkedDevotionalIds = listOf("sloka_deepam_shubham"),
            sourceReference = "data/festivalRules.ts (bhogi offset -1 from makara_sankranti)"
        ),
        FestivalCompanionMeta(
            baseId = "kanuma", titleTe = "కనుమ", titleEn = "Kanuma", isRuleBacked = true,
            regionalVariationsTe = "వ్యవసాయానికి తోడ్పడే గోవులను, పశువులను మరియు ప్రకృతిని గౌరవించే సంక్రాంతి మూడవ రోజు.",
            regionalVariationsEn = "Third day of Sankranti honoring cattle, agricultural work, and rural gratitude.",
            preparationChecklist = basicFestItems(),
            linkedPoojaId = "pooja_nitya",
            linkedDevotionalIds = listOf("sloka_asato_ma"),
            sourceReference = "data/festivalRules.ts (kanuma offset +1 from makara_sankranti)"
        ),
        FestivalCompanionMeta(
            baseId = "vaikunta_ekadashi", titleTe = "వైకుంఠ ఏకాదశి", titleEn = "Vaikunta Ekadashi", isRuleBacked = true,
            regionalVariationsTe = "విష్ణు ఆలయాలలో ఉత్తర ద్వార దర్శనం మరియు విష్ణు నామస్మరణ ప్రధాన ఆచరణ.",
            regionalVariationsEn = "Marked by northern gate (Vaikunta Dwaram) temple darshan and calm Vishnu chanting.",
            preparationChecklist = basicFestItems() + listOf(
                SamagriItem("tulasi", "తులసి దళాలు", "Tulasi leaves", false)
            ),
            linkedPoojaId = "pooja_vishnu",
            linkedDevotionalIds = listOf("mantra_vishnu_narayana"),
            sourceReference = "data/festivalRules.ts (vaikunta_ekadashi: Shukla Ekadashi in Dhanu sunSign)"
        ),
        FestivalCompanionMeta(
            baseId = "ratha_saptami", titleTe = "రథ సప్తమి", titleEn = "Ratha Saptami", isRuleBacked = false,
            regionalVariationsTe = "మాఘ శుక్ల సప్తమి నాడు సూర్య భగవానుని కృతజ్ఞతతో స్మరించే సంప్రదాయ దినం.",
            regionalVariationsEn = "Observed on Magha Shukla Saptami honoring the Sun's warmth and vitality.",
            preparationChecklist = basicFestItems(),
            linkedPoojaId = "pooja_nitya",
            linkedDevotionalIds = listOf("mantra_gayatri"),
            sourceReference = "Pending dedicated rule in data/festivalRules.ts",
            unavailableNoteTe = "ఖచ్చితమైన తేదీ కోసం పంచాంగంలో మాఘ శుక్ల సప్తమిని చూడండి.",
            unavailableNoteEn = "No dedicated rule yet; check Magha Shukla Saptami in the Panchangam."
        )
    )

    private val byBaseId: Map<String, FestivalCompanionMeta> = entries.associateBy { it.baseId }

    fun getForBaseId(baseId: String): FestivalCompanionMeta? = when (baseId) {
        "karthika_pournami", "karthika_amavasya" -> byBaseId["karthika_masam_start"]
        else -> byBaseId[baseId]
    }

    fun validateCatalog(): List<String> {
        val poojaIds = PoojaCatalog.entries.map { it.id }.toSet()
        return entries.flatMap { it.validateReferences(poojaIds) }
    }
}
