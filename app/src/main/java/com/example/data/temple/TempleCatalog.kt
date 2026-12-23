package com.example.data.temple

import com.example.data.model.Language
import java.text.Normalizer

/**
 * Offline bilingual directory of 24 major temples across Andhra Pradesh (12) and Telangana (12).
 * Every entry includes WGS-84 coordinates, official temple trust / Endowments source links,
 * and non-fabricated visiting guidance (directing devotees to check official portals for live timings).
 */
object TempleCatalog {
    const val CATALOG_VERSION = "1.0.0"

    private data class TempleEnrichment(
        val altTe: List<String> = emptyList(),
        val altEn: List<String> = emptyList(),
        val coordSource: String = "Approximate locality reference (not field-surveyed entrance pin)",
        val accuracy: CoordinateAccuracy = CoordinateAccuracy.APPROXIMATE_TOWN,
        val locStatus: LocationVerificationStatus = LocationVerificationStatus.APPROXIMATE,
        val uncertaintyMeters: Int? = null,
        val devotionalIds: List<String> = emptyList(),
        val poojaId: String? = null
    )

    private val enrichmentById: Map<String, TempleEnrichment> = mapOf(
        "ap_tirumala_venkateswara" to TempleEnrichment(
            altTe = listOf("తిరుపతి బాలాజీ", "వేంకటాచలం", "ఏడుకొండలవాడు"),
            altEn = listOf("Tirupati Balaji", "TTD", "Venkatachalam", "Saptagiri"),
            devotionalIds = listOf("stotram_venkateswara_dhyana", "suprabhatam_kausalya"),
            poojaId = "pooja_venkateswara"
        ),
        "ap_srisailam_mallikarjuna" to TempleEnrichment(
            altTe = listOf("శ్రీగిరి", "మల్లన్న"),
            altEn = listOf("Srigiri", "Mallanna", "Bhramaramba"),
            devotionalIds = listOf("mantra_shiva_panchakshara", "sloka_shiva_kshamapana"),
            poojaId = "pooja_shiva"
        ),
        "ap_vijayawada_kanakadurga" to TempleEnrichment(
            altTe = listOf("దుర్గమ్మ", "ఇంద్రకీలాద్రి"),
            altEn = listOf("Durgamma", "Indrakeeladri", "Bezwada"),
            devotionalIds = listOf("sloka_durga_sarvamangala"),
            poojaId = "pooja_durga"
        ),
        "ap_simhachalam_narasimha" to TempleEnrichment(
            altTe = listOf("అప్పన్న"),
            altEn = listOf("Appanna", "Simhadri"),
            devotionalIds = listOf("mantra_vishnu_narayana"),
            poojaId = "pooja_vishnu"
        ),
        "ap_annavaram_satyanarayana" to TempleEnrichment(
            altTe = listOf("సత్యదేవుడు", "రత్నగిరి"),
            altEn = listOf("Satyadevudu", "Ratnagiri"),
            devotionalIds = listOf("mantra_vishnu_narayana"),
            poojaId = "pooja_satyanarayana"
        ),
        "ap_kanipakam_vinayaka" to TempleEnrichment(
            altTe = listOf("కాణిపాకం వినాయకుడు"),
            altEn = listOf("Varasiddhi Vinayaka", "Bahuda"),
            devotionalIds = listOf("sloka_ganesha_vakratunda", "ashtottara_ganesha_dwadasa"),
            poojaId = "pooja_ganesh"
        ),
        "ap_srikalahasti_shiva" to TempleEnrichment(
            altTe = listOf("దక్షిణ కైలాసం", "వాయులింగం"),
            altEn = listOf("Dakshina Kailasam", "Vayu Lingam"),
            devotionalIds = listOf("mantra_shiva_panchakshara", "mantra_maha_mrityunjaya"),
            poojaId = "pooja_shiva"
        ),
        "ap_ahobilam_narasimha" to TempleEnrichment(
            altTe = listOf("నవ నరసింహులు", "అహోబిల క్షేత్రం"),
            altEn = listOf("Nava Narasimha", "Upper Ahobilam", "Lower Ahobilam"),
            devotionalIds = listOf("mantra_vishnu_narayana"),
            poojaId = "pooja_vishnu"
        ),
        "ap_arassavalli_surya" to TempleEnrichment(
            altTe = listOf("సూర్యదేవాలయం"),
            altEn = listOf("Arasavalli Sun Temple"),
            devotionalIds = listOf("mantra_gayatri"),
            poojaId = "pooja_nitya"
        ),
        "ap_draksharamam_bhimeswara" to TempleEnrichment(
            altTe = listOf("మాణిక్యాంబ", "పంచారామం"),
            altEn = listOf("Manikyamba", "Draksharama"),
            devotionalIds = listOf("mantra_shiva_panchakshara"),
            poojaId = "pooja_shiva"
        ),
        "ap_lepakshi_veerabhadra" to TempleEnrichment(
            altTe = listOf("వీరభద్ర ఆలయం"),
            altEn = listOf("Hanging Pillar Temple", "Nandi Lepakshi"),
            devotionalIds = listOf("sloka_shiva_kshamapana"),
            poojaId = "pooja_shiva"
        ),
        "ap_mantralayam_raghavendra" to TempleEnrichment(
            altTe = listOf("రాయరు", "రాఘవేంద్ర స్వామి"),
            altEn = listOf("Rayaru", "SRS Matha"),
            devotionalIds = listOf("sloka_guru_brahma"),
            poojaId = "pooja_nitya"
        ),
        "ts_yadadri_narasimha" to TempleEnrichment(
            altTe = listOf("యాదగిరిగుట్ట"),
            altEn = listOf("Yadagirigutta", "Yadadri"),
            devotionalIds = listOf("mantra_vishnu_narayana"),
            poojaId = "pooja_vishnu"
        ),
        "ts_bhadrachalam_rama" to TempleEnrichment(
            altTe = listOf("భద్రాద్రి రామయ్య"),
            altEn = listOf("Bhadradri", "Ramayya"),
            devotionalIds = listOf("suprabhatam_kausalya", "story_shabari_devotion"),
            poojaId = "pooja_vishnu"
        ),
        "ts_vemulawada_rajarajeswara" to TempleEnrichment(
            altTe = listOf("రాజన్న", "వేములవాడ"),
            altEn = listOf("Rajanna", "Dakshina Kashi"),
            devotionalIds = listOf("mantra_shiva_panchakshara"),
            poojaId = "pooja_shiva"
        ),
        "ts_basara_saraswati" to TempleEnrichment(
            altTe = listOf("బాసర సరస్వతి", "అక్షరాభ్యాసం"),
            altEn = listOf("Basar", "Aksharabhyasam"),
            devotionalIds = listOf("sloka_saraswati_namastubhyam"),
            poojaId = "pooja_saraswati"
        ),
        "ts_alampur_jogulamba" to TempleEnrichment(
            altTe = listOf("నవ బ్రహ్మ ఆలయాలు", "జోగులాంబ"),
            altEn = listOf("Nava Brahma", "Jogulamba"),
            devotionalIds = listOf("sloka_durga_sarvamangala"),
            poojaId = "pooja_durga"
        ),
        "ts_warangal_bhadrakali" to TempleEnrichment(
            altTe = listOf("వరంగల్ భద్రకాళి"),
            altEn = listOf("Bhadrakali Warangal"),
            devotionalIds = listOf("sloka_durga_sarvamangala"),
            poojaId = "pooja_durga"
        ),
        "ts_warangal_ramappa" to TempleEnrichment(
            altTe = listOf("రుద్రేశ్వర ఆలయం", "పాలంపేట"),
            altEn = listOf("Rudreshwara Temple", "Palampet", "UNESCO"),
            devotionalIds = listOf("mantra_shiva_panchakshara"),
            poojaId = "pooja_shiva"
        ),
        "ts_kaleshwaram_mukteswara" to TempleEnrichment(
            altTe = listOf("త్రిలింగ క్షేత్రం", "కాళేశ్వరం"),
            altEn = listOf("Trilinga Kshetram", "Mukteswara"),
            devotionalIds = listOf("mantra_shiva_panchakshara"),
            poojaId = "pooja_shiva"
        ),
        "ts_kondagattu_anjaneya" to TempleEnrichment(
            altTe = listOf("కొండగట్టు అంజన్న"),
            altEn = listOf("Kondagattu Anjanna"),
            devotionalIds = listOf("stotram_hanuman_buddhirbalam"),
            poojaId = "pooja_hanuman"
        ),
        "ts_hyderabad_birla_mandir" to TempleEnrichment(
            altTe = listOf("బిర్లా మందిర్", "నౌబత్ పహాడ్"),
            altEn = listOf("Naubat Pahad", "Birla Mandir"),
            devotionalIds = listOf("stotram_venkateswara_dhyana"),
            poojaId = "pooja_venkateswara"
        ),
        "ts_hyderabad_chilkur_balaji" to TempleEnrichment(
            altTe = listOf("వీసా బాలాజీ", "చిలుకూరు"),
            altEn = listOf("Visa Balaji", "Chilkur"),
            devotionalIds = listOf("stotram_venkateswara_dhyana"),
            poojaId = "pooja_venkateswara"
        ),
        "ts_keesaragutta_ramalingeswara" to TempleEnrichment(
            altTe = listOf("కీసరగుట్ట"),
            altEn = listOf("Keesara", "Ramalingeswara"),
            devotionalIds = listOf("mantra_shiva_panchakshara"),
            poojaId = "pooja_shiva"
        )
    )

    val entries: List<TempleEntry> = listOf(
        // ==================== ANDHRA PRADESH (12) ====================
        TempleEntry(
            id = "ap_tirumala_venkateswara",
            nameTe = "తిరుమల శ్రీ వేంకటేశ్వర స్వామి ఆలయం",
            nameEn = "Sri Venkateswara Swamy Temple, Tirumala",
            deity = TempleDeity.VENKATESWARA,
            state = TempleState.ANDHRA_PRADESH,
            districtTe = "తిరుపతి",
            districtEn = "Tirupati",
            townTe = "తిరుమల",
            townEn = "Tirumala",
            latitude = 13.6833,
            longitude = 79.3474,
            categories = listOf(TempleCategory.SWAYAMBHU, TempleCategory.HILL_SHRINE, TempleCategory.DIVYA_DESAM),
            significanceTe = "సప్తగిరులపై వెలసిన కలియుగ ప్రత్యక్ష దైవం శ్రీ వేంకటేశ్వర స్వామి దివ్య క్షేత్రం. ప్రపంచంలో అత్యధిక భక్తులు సందర్శించే పుణ్యక్షేత్రాలలో ఒకటి.",
            significanceEn = "Revered hill shrine atop the Seven Hills (Saptagiri), dedicated to Lord Venkateswara and administered by Tirumala Tirupati Devasthanams (TTD).",
            majorFestivalsTe = listOf("శ్రీవారి బ్రహ్మోత్సవాలు", "వైకుంఠ ఏకాదశి", "రథ సప్తమి"),
            majorFestivalsEn = listOf("Srivari Brahmotsavams", "Vaikunta Ekadashi", "Ratha Saptami"),
            visitingGuidanceTe = "దర్శనం, సేవలు మరియు వసతి కోసం అధికారిక TTD పోర్టల్‌లో ముందుగానే స్లాట్‌లను తనిఖీ చేయండి.",
            visitingGuidanceEn = "Check the official TTD portal for current darshan slots, dress guidelines, seva bookings, and accommodation.",
            officialSourceName = "Tirumala Tirupati Devasthanams (TTD)",
            officialSourceUrl = "https://www.tirumala.org/"
        ),
        TempleEntry(
            id = "ap_srisailam_mallikarjuna",
            nameTe = "శ్రీశైలం శ్రీ భ్రమరాంబ మల్లికార్జున స్వామి",
            nameEn = "Sri Bhramaramba Mallikarjuna Swamy Temple, Srisailam",
            deity = TempleDeity.SHIVA,
            state = TempleState.ANDHRA_PRADESH,
            districtTe = "నంద్యాల",
            districtEn = "Nandyal",
            townTe = "శ్రీశైలం",
            townEn = "Srisailam",
            latitude = 16.0736,
            longitude = 78.8687,
            categories = listOf(TempleCategory.JYOTIRLINGA, TempleCategory.SHAKTI_PEETHA, TempleCategory.HILL_SHRINE),
            significanceTe = "ద్వాదశ జ్యోతిర్లింగాలలో ఒకటి మరియు అష్టాదశ శక్తి పీఠాలలో ఒకటిగా ప్రసిద్ధి చెందిన నల్లమల గిరి క్షేత్రం.",
            significanceEn = "Unique shrine in the Nallamala hills honored as both one of the twelve Jyotirlingas and one of the eighteen Maha Shakti Peethas.",
            majorFestivalsTe = listOf("మహా శివరాత్రి", "ఉగాది", "దసరా"),
            majorFestivalsEn = listOf("Maha Shivaratri", "Ugadi", "Dasara"),
            visitingGuidanceTe = "అర్జిత సేవలు, స్పర్శ దర్శనం మరియు ఘాట్ రోడ్డు ప్రయాణ సమయాలను అధికారిక దేవస్థానం వెబ్‌సైట్‌లో సరిచూసుకోండి.",
            visitingGuidanceEn = "Verify current sparsha darshan rules, seva bookings, and Nallamala ghat road timings on the official temple portal.",
            officialSourceName = "Srisailam Devasthanam",
            officialSourceUrl = "https://www.srisailadevasthanam.org/"
        ),
        TempleEntry(
            id = "ap_vijayawada_kanakadurga",
            nameTe = "విజయవాడ శ్రీ కనకదుర్గ అమ్మవారు",
            nameEn = "Sri Kanaka Durga Temple, Vijayawada",
            deity = TempleDeity.DEVI,
            state = TempleState.ANDHRA_PRADESH,
            districtTe = "ఎన్టీఆర్ (విజయవాడ)",
            districtEn = "NTR (Vijayawada)",
            townTe = "ఇంద్రకీలాద్రి",
            townEn = "Indrakeeladri",
            latitude = 16.5150,
            longitude = 80.6059,
            categories = listOf(TempleCategory.SWAYAMBHU, TempleCategory.HILL_SHRINE, TempleCategory.RIVER_SHRINE),
            significanceTe = "కృష్ణానది తీరాన ఇంద్రకీలాద్రి పర్వతంపై వెలసిన స్వయంభూ శ్రీ దుర్గా మల్లేశ్వర క్షేత్రం.",
            significanceEn = "Iconic swayambhu shrine of Goddess Kanaka Durga overlooking the Krishna River atop Indrakeeladri hill.",
            majorFestivalsTe = listOf("దసరా శరన్నవరాత్రులు", "తెప్పోత్సవం", "శాకంబరి ఉత్సవం"),
            majorFestivalsEn = listOf("Dasara Sharannavaratri", "Teppotsavam", "Shakambari Utsavam"),
            visitingGuidanceTe = "దసరా రద్దీ రోజులలో ప్రత్యేక క్యూ లైన్లు మరియు దర్శన మార్గాలను అధికారిక పోర్టల్‌లో పరిశీలించండి.",
            visitingGuidanceEn = "Confirm current queue arrangements, darshan timings, and festival protocols via the official devasthanam site.",
            officialSourceName = "Sri Durga Malleswara Swamy Varla Devasthanam",
            officialSourceUrl = "https://kanakadurgamma.org/"
        ),
        TempleEntry(
            id = "ap_simhachalam_narasimha",
            nameTe = "సింహాచలం శ్రీ వరాహ లక్ష్మీ నరసింహ స్వామి",
            nameEn = "Sri Varaha Lakshmi Narasimha Temple, Simhachalam",
            deity = TempleDeity.NARASIMHA,
            state = TempleState.ANDHRA_PRADESH,
            districtTe = "విశాఖపట్నం",
            districtEn = "Visakhapatnam",
            townTe = "సింహాచలం",
            townEn = "Simhachalam",
            latitude = 17.7664,
            longitude = 83.2505,
            categories = listOf(TempleCategory.HILL_SHRINE, TempleCategory.HISTORIC_HERITAGE),
            significanceTe = "కళింగ శిల్పకళతో అలరారే అప్పన్న స్వామి ఆలయం; ఏడాది పొడవునా చందన లేపనంతో దర్శనమిస్తారు.",
            significanceEn = "Historic Kalinga-architecture hill shrine where the deity remains covered in sandalwood paste except during Chandanotsavam.",
            majorFestivalsTe = listOf("చందనోత్సవం (అక్షయ తృతీయ)", "కల్యాణోత్సవం", "గిరి ప్రదక్షిణ"),
            majorFestivalsEn = listOf("Chandanotsavam (Akshaya Tritiya)", "Kalyanotsavam", "Giri Pradakshina"),
            visitingGuidanceTe = "చందనోత్సవం మరియు గిరి ప్రదక్షిణ రోజులలో ప్రత్యేక ట్రాఫిక్ మార్గాలను అధికారికంగా తనిఖీ చేయండి.",
            visitingGuidanceEn = "Check the official devasthanam portal for darshan schedules and Chandanotsavam arrangements.",
            officialSourceName = "Simhachalam Devasthanam",
            officialSourceUrl = "https://www.simhachalamdevasthanam.org/"
        ),
        TempleEntry(
            id = "ap_annavaram_satyanarayana",
            nameTe = "అన్నవరం శ్రీ వీర వేంకట సత్యనారాయణ స్వామి",
            nameEn = "Sri Veera Venkata Satyanarayana Swamy Temple, Annavaram",
            deity = TempleDeity.VISHNU,
            state = TempleState.ANDHRA_PRADESH,
            districtTe = "కాకినాడ",
            districtEn = "Kakinada",
            townTe = "అన్నవరం",
            townEn = "Annavaram",
            latitude = 17.2839,
            longitude = 82.4046,
            categories = listOf(TempleCategory.HILL_SHRINE, TempleCategory.RIVER_SHRINE),
            significanceTe = "పంపా నది తీరాన రత్నగిరిపై వెలసిన సత్యనారాయణ వ్రతాలకు ప్రసిద్ధ పుణ్యక్షేత్రం.",
            significanceEn = "Famous Ratnagiri hilltop temple above the Pampa River, widely visited for Sri Satyanarayana Vratam.",
            majorFestivalsTe = listOf("సత్యదేవుని కల్యాణం", "కార్తీక మాసం", "భీష్మ ఏకాదశి"),
            majorFestivalsEn = listOf("Satyadevuni Kalyanam", "Karthika Masam", "Bhishma Ekadashi"),
            visitingGuidanceTe = "వ్రత టికెట్లు మరియు దర్శన సమయాల కోసం అధికారిక అన్నవరం దేవస్థానం వెబ్‌సైట్ చూడండి.",
            visitingGuidanceEn = "Refer to the official Annavaram Devasthanam portal for Vratam ticket batches and visiting hours.",
            officialSourceName = "Annavaram Devasthanam",
            officialSourceUrl = "https://annavaramdevasthanam.nic.in/"
        ),
        TempleEntry(
            id = "ap_kanipakam_vinayaka",
            nameTe = "కాణిపాకం శ్రీ వరసిద్ధి వినాయక స్వామి",
            nameEn = "Sri Varasiddhi Vinayaka Swamy Temple, Kanipakam",
            deity = TempleDeity.GANESHA,
            state = TempleState.ANDHRA_PRADESH,
            districtTe = "చిత్తూరు",
            districtEn = "Chittoor",
            townTe = "కాణిపాకం",
            townEn = "Kanipakam",
            latitude = 13.2856,
            longitude = 79.0419,
            categories = listOf(TempleCategory.SWAYAMBHU, TempleCategory.HISTORIC_HERITAGE),
            significanceTe = "బాహుదా నది తీరాన స్వయంభూగా వెలసిన విఘ్నేశ్వరుని ప్రాచీన క్షేత్రం.",
            significanceEn = "Ancient swayambhu Ganesha shrine located along the Bahuda River, known for its traditional annual Brahmotsavams.",
            majorFestivalsTe = listOf("వినాయక చవితి బ్రహ్మోత్సవాలు", "సంకష్టహర చతుర్థి"),
            majorFestivalsEn = listOf("Vinayaka Chavithi Brahmotsavams", "Sankashti Chaturthi"),
            visitingGuidanceTe = "అధికారిక దేవస్థానం పోర్టల్‌లో ప్రస్తుత సేవలు మరియు దర్శన సమయాలను తనిఖీ చేయండి.",
            visitingGuidanceEn = "Check current seva and darshan timings on the official Kanipakam temple website.",
            officialSourceName = "Kanipakam Devasthanam",
            officialSourceUrl = "https://www.kanipakam.com/"
        ),
        TempleEntry(
            id = "ap_srikalahasti_shiva",
            nameTe = "శ్రీకాళహస్తి శ్రీ కాళహస్తీశ్వర స్వామి",
            nameEn = "Sri Kalahasteeswara Swamy Temple, Srikalahasti",
            deity = TempleDeity.SHIVA,
            state = TempleState.ANDHRA_PRADESH,
            districtTe = "తిరుపతి",
            districtEn = "Tirupati",
            townTe = "శ్రీకాళహస్తి",
            townEn = "Srikalahasti",
            latitude = 13.7498,
            longitude = 79.6986,
            categories = listOf(TempleCategory.SWAYAMBHU, TempleCategory.HISTORIC_HERITAGE, TempleCategory.RIVER_SHRINE),
            significanceTe = "పంచభూత లింగాలలో వాయులింగంగా ప్రసిద్ధి చెందిన దక్షిణ కైలాసం; స్వర్ణముఖి నది తీరాన ఉన్న ఆలయం.",
            significanceEn = "Renowned as the Vayu (Wind) Lingam among the Pancha Bhoota Stalam shrines along the Swarnamukhi River.",
            majorFestivalsTe = listOf("మహా శివరాత్రి", "కన్నప్ప ఉత్సవం", "రాహు-కేతు పూజలు"),
            majorFestivalsEn = listOf("Maha Shivaratri", "Kannappa Utsavam", "Rahu-Ketu Pooja Days"),
            visitingGuidanceTe = "రాహు-కేతు పూజ మరియు దర్శన సమయాల వివరాలకు అధికారిక దేవస్థానం వెబ్‌సైట్‌ను సంప్రదించండి.",
            visitingGuidanceEn = "Verify current Rahu-Ketu pooja slots and darshan timings at the official temple portal.",
            officialSourceName = "Srikalahasti Devasthanam",
            officialSourceUrl = "https://srikalahastidevasthanam.in/"
        ),
        TempleEntry(
            id = "ap_ahobilam_narasimha",
            nameTe = "అహోబిలం నవ నరసింహ క్షేత్రం",
            nameEn = "Sri Ahobila Narasimha Swamy Temples, Ahobilam",
            deity = TempleDeity.NARASIMHA,
            state = TempleState.ANDHRA_PRADESH,
            districtTe = "నంద్యాల",
            districtEn = "Nandyal",
            townTe = "అహోబిలం",
            townEn = "Ahobilam",
            latitude = 15.1341,
            longitude = 78.7310,
            categories = listOf(TempleCategory.HILL_SHRINE, TempleCategory.DIVYA_DESAM),
            significanceTe = "నల్లమల అడవుల్లో నవ నరసింహులు వెలసిన పవిత్ర దివ్య దేశం (ఎగువ, దిగువ అహోబిలం).",
            significanceEn = "Sacred Nallamala hill Divya Desam comprising the nine shrines of Lord Narasimha across Lower and Upper Ahobilam.",
            majorFestivalsTe = listOf("ఫాల్గుణ బ్రహ్మోత్సవాలు", "నరసింహ జయంతి"),
            majorFestivalsEn = listOf("Phalguna Brahmotsavams", "Narasimha Jayanti"),
            visitingGuidanceTe = "ఎగువ అహోబిలం కొండ మార్గాలు మరియు వాహన వసతిని పర్యటనకు ముందు నిర్ధారించుకోండి.",
            visitingGuidanceEn = "Plan hill-shrine treks in advance and check official updates for forest entry and darshan schedules.",
            officialSourceName = "AP Endowments Department",
            officialSourceUrl = "https://tms.ap.gov.in/"
        ),
        TempleEntry(
            id = "ap_arassavalli_surya",
            nameTe = "అరసవల్లి శ్రీ సూర్యనారాయణ స్వామి",
            nameEn = "Sri Suryanarayana Swamy Temple, Arasavalli",
            deity = TempleDeity.SURYA,
            state = TempleState.ANDHRA_PRADESH,
            districtTe = "శ్రీకాకుళం",
            districtEn = "Srikakulam",
            townTe = "అరసవల్లి",
            townEn = "Arasavalli",
            latitude = 18.2994,
            longitude = 83.9136,
            categories = listOf(TempleCategory.HISTORIC_HERITAGE),
            significanceTe = "భారతదేశంలోని అరుదైన ప్రాచీన సూర్య ఆలయాలలో ఒకటి; ఏటా రెండుసార్లు కిరణ స్పర్శ విశేషం.",
            significanceEn = "One of India's rare ancient Sun temples, known for the semi-annual solar ray alignment onto the sanctum.",
            majorFestivalsTe = listOf("రథ సప్తమి", "సూర్య కిరణ దర్శనం (మార్చి, అక్టోబర్)"),
            majorFestivalsEn = listOf("Ratha Saptami", "Solar Ray Alignment Days (March & October)"),
            visitingGuidanceTe = "రథ సప్తమి మరియు కిరణ దర్శన రోజులలో అధికారిక ప్రకటనలను గమనించండి.",
            visitingGuidanceEn = "Consult the official Andhra Pradesh Endowments portal for current timings and Ratha Saptami updates.",
            officialSourceName = "AP Endowments Department (Arasavalli)",
            officialSourceUrl = "https://tms.ap.gov.in/"
        ),
        TempleEntry(
            id = "ap_draksharamam_bhimeswara",
            nameTe = "ద్రాక్షారామం శ్రీ భీమేశ్వర స్వామి",
            nameEn = "Sri Bhimeswara Swamy Temple, Draksharamam",
            deity = TempleDeity.SHIVA,
            state = TempleState.ANDHRA_PRADESH,
            districtTe = "డా. బి.ఆర్. అంబేద్కర్ కోనసీమ",
            districtEn = "Dr. B.R. Ambedkar Konaseema",
            townTe = "ద్రాక్షారామం",
            townEn = "Draksharamam",
            latitude = 16.7931,
            longitude = 82.0637,
            categories = listOf(TempleCategory.PANCHARAMA, TempleCategory.SHAKTI_PEETHA, TempleCategory.HISTORIC_HERITAGE),
            significanceTe = "పంచారామాలలో ఒకటి మరియు మాణిక్యాంబ శక్తి పీఠంగా ప్రసిద్ధి చెందిన ప్రాచీన శివాలయం.",
            significanceEn = "Celebrated Pancharama Kshetram and Manikyamba Shakti Peetha known for its two-tier stone architecture.",
            majorFestivalsTe = listOf("మహా శివరాత్రి", "కార్తీక మాస ఉత్సవాలు", "దసరా"),
            majorFestivalsEn = listOf("Maha Shivaratri", "Karthika Masam Utsavams", "Dasara"),
            visitingGuidanceTe = "ప్రస్తుత ఆలయ వేళలు మరియు సేవల వివరాలను అధికారిక AP దేవాదాయ పోర్టల్‌లో పరిశీలించండి.",
            visitingGuidanceEn = "Check the official AP Endowments portal for current opening hours and festival arrangements.",
            officialSourceName = "AP Endowments Department",
            officialSourceUrl = "https://tms.ap.gov.in/"
        ),
        TempleEntry(
            id = "ap_lepakshi_veerabhadra",
            nameTe = "లేపాక్షి శ్రీ వీరభద్ర స్వామి ఆలయం",
            nameEn = "Sri Veerabhadra Swamy Temple, Lepakshi",
            deity = TempleDeity.SHIVA,
            state = TempleState.ANDHRA_PRADESH,
            districtTe = "శ్రీ సత్యసాయి",
            districtEn = "Sri Sathya Sai",
            townTe = "లేపాక్షి",
            townEn = "Lepakshi",
            latitude = 13.8037,
            longitude = 77.6095,
            categories = listOf(TempleCategory.HISTORIC_HERITAGE),
            significanceTe = "విజయనగర శిల్పకళ, వేలాడే స్తంభం మరియు భారీ ఏకశిలా నంది విగ్రహానికి ప్రసిద్ధి.",
            significanceEn = "Masterpiece of Vijayanagara architecture famed for its hanging pillar, mural paintings, and monolithic Nandi.",
            majorFestivalsTe = listOf("మహా శివరాత్రి", "బ్రహ్మోత్సవాలు"),
            majorFestivalsEn = listOf("Maha Shivaratri", "Annual Brahmotsavams"),
            visitingGuidanceTe = "పురావస్తు వారసత్వ సంరక్షణ నిబంధనలను పాటించి, అధికారిక AP దేవాదాయ సమాచారం చూడండి.",
            visitingGuidanceEn = "Follow heritage preservation guidelines and verify visiting hours via official portals.",
            officialSourceName = "AP Endowments Department",
            officialSourceUrl = "https://tms.ap.gov.in/"
        ),
        TempleEntry(
            id = "ap_mantralayam_raghavendra",
            nameTe = "మంత్రాలయం శ్రీ రాఘవేంద్ర స్వామి మఠం",
            nameEn = "Sri Raghavendra Swamy Mutt, Mantralayam",
            deity = TempleDeity.VISHNU,
            state = TempleState.ANDHRA_PRADESH,
            districtTe = "కర్నూలు",
            districtEn = "Kurnool",
            townTe = "మంత్రాలయం",
            townEn = "Mantralayam",
            latitude = 15.9437,
            longitude = 77.4250,
            categories = listOf(TempleCategory.RIVER_SHRINE, TempleCategory.HISTORIC_HERITAGE),
            significanceTe = "తుంగభద్ర నది తీరాన శ్రీ గురు రాఘవేంద్ర స్వామి వారి జీవ బృందావనం ఉన్న పవిత్ర క్షేత్రం.",
            significanceEn = "Revered Brindavanam shrine of Sri Guru Raghavendra Swamy situated on the banks of the Tungabhadra River.",
            majorFestivalsTe = listOf("ఆరాధన మహోత్సవం", "మధ్వ నవమి", "రథోత్సవం"),
            majorFestivalsEn = listOf("Aradhana Mahotsavam", "Madhwa Navami", "Rathotsavam"),
            visitingGuidanceTe = "గదులు మరియు సేవల బుకింగ్ కోసం మఠం అధికారిక వెబ్‌సైట్‌ను ఉపయోగించండి.",
            visitingGuidanceEn = "Use the official Sri Raghavendra Swamy Mutt portal for room bookings and seva schedules.",
            officialSourceName = "Sri Raghavendra Swamy Mutt",
            officialSourceUrl = "https://www.srsmatha.org/"
        ),

        // ==================== TELANGANA (12) ====================
        TempleEntry(
            id = "ts_yadadri_narasimha",
            nameTe = "యాదాద్రి శ్రీ లక్ష్మీ నరసింహ స్వామి",
            nameEn = "Sri Lakshmi Narasimha Swamy Temple, Yadadri",
            deity = TempleDeity.NARASIMHA,
            state = TempleState.TELANGANA,
            districtTe = "యాదాద్రి భువనగిరి",
            districtEn = "Yadadri Bhuvanagiri",
            townTe = "యాదగిరిగుట్ట",
            townEn = "Yadagirigutta",
            latitude = 17.5891,
            longitude = 78.9435,
            categories = listOf(TempleCategory.SWAYAMBHU, TempleCategory.HILL_SHRINE, TempleCategory.HISTORIC_HERITAGE),
            significanceTe = "తెలంగాణలో అత్యంత ప్రసిద్ధ స్వయంభూ పంచనారసింహ గిరి క్షేత్రం; పునర్నిర్మిత కృష్ణశిలా ప్రాకారంతో విరాజిల్లుతోంది.",
            significanceEn = "Prominent swayambhu hilltop shrine of Sri Lakshmi Narasimha Swamy rebuilt in traditional black-granite stone architecture.",
            majorFestivalsTe = listOf("వార్షిక బ్రహ్మోత్సవాలు", "నరసింహ జయంతి", "వైకుంఠ ఏకాదశి"),
            majorFestivalsEn = listOf("Annual Brahmotsavams", "Narasimha Jayanti", "Vaikunta Ekadashi"),
            visitingGuidanceTe = "దర్శన వేళలు, బ్రేక్ దర్శనం మరియు ప్రసాద వివరాలకు అధికారిక యాదాద్రి పోర్టల్ చూడండి.",
            visitingGuidanceEn = "Check the official Yadadritemple portal for darshan slots, prasadam info, and parking updates.",
            officialSourceName = "Yadadri Temple Official Portal",
            officialSourceUrl = "https://yadadritemple.telangana.gov.in/"
        ),
        TempleEntry(
            id = "ts_bhadrachalam_rama",
            nameTe = "భద్రాచలం శ్రీ సీతారామచంద్ర స్వామి",
            nameEn = "Sri Sitaramachandra Swamy Temple, Bhadrachalam",
            deity = TempleDeity.RAMA,
            state = TempleState.TELANGANA,
            districtTe = "భద్రాద్రి కొత్తగూడెం",
            districtEn = "Bhadradri Kothagudem",
            townTe = "భద్రాచలం",
            townEn = "Bhadrachalam",
            latitude = 17.6688,
            longitude = 80.8936,
            categories = listOf(TempleCategory.RIVER_SHRINE, TempleCategory.HISTORIC_HERITAGE),
            significanceTe = "గోదావరి నది తీరాన భక్త రామదాసు కీర్తనలతో ప్రసిద్ధి చెందిన దివ్య శ్రీరామ క్షేత్రం.",
            significanceEn = "Historic riverside shrine along the Godavari closely associated with Bhakta Ramadasu and grand Sri Rama Navami celebrations.",
            majorFestivalsTe = listOf("శ్రీరామ నవమి కల్యాణం", "వైకుంఠ ఏకాదశి", "తెప్పోత్సవం"),
            majorFestivalsEn = listOf("Sri Rama Navami Kalyanam", "Vaikunta Ekadashi", "Teppotsavam"),
            visitingGuidanceTe = "శ్రీరామ నవమి కల్యాణ టికెట్లు మరియు దర్శన సమయాలను అధికారిక పోర్టల్‌లో నిర్ధారించండి.",
            visitingGuidanceEn = "Verify official Sri Rama Navami Kalyanam ticket schedules and daily darshan hours online.",
            officialSourceName = "Bhadrachalam Devasthanam",
            officialSourceUrl = "https://bhadradritemple.telangana.gov.in/"
        ),
        TempleEntry(
            id = "ts_vemulawada_rajarajeswara",
            nameTe = "వేములవాడ శ్రీ రాజరాజేశ్వర స్వామి",
            nameEn = "Sri Rajarajeswara Swamy Temple, Vemulawada",
            deity = TempleDeity.SHIVA,
            state = TempleState.TELANGANA,
            districtTe = "రాజన్న సిరిసిల్ల",
            districtEn = "Rajanna Sircilla",
            townTe = "వేములవాడ",
            townEn = "Vemulawada",
            latitude = 18.4682,
            longitude = 78.8673,
            categories = listOf(TempleCategory.HISTORIC_HERITAGE),
            significanceTe = "దక్షిణ కాశీగా పేరుగాంచిన రాజన్న ఆలయం; కోడె మొక్కు సేవకు ప్రత్యేక ప్రాధాన్యత ఉంది.",
            significanceEn = "Celebrated as 'Dakshina Kashi' in Telangana, well known for traditional Kode Mokku offerings and Shiva worship.",
            majorFestivalsTe = listOf("మహా శివరాత్రి", "శ్రీరామ నవమి", "కార్తీక సోమవారాలు"),
            majorFestivalsEn = listOf("Maha Shivaratri", "Sri Rama Navami", "Karthika Mondays"),
            visitingGuidanceTe = "కోడె మొక్కు, అభిషేకాలు మరియు రద్దీ సమయాల కోసం అధికారిక వెబ్‌సైట్ చూడండి.",
            visitingGuidanceEn = "Check the official Vemulawada temple portal for current seva timings and festival guidance.",
            officialSourceName = "Vemulawada Temple Official Portal",
            officialSourceUrl = "https://vemulawadatemple.telangana.gov.in/"
        ),
        TempleEntry(
            id = "ts_basara_saraswati",
            nameTe = "బాసర శ్రీ జ్ఞాన సరస్వతి దేవి",
            nameEn = "Sri Gnana Saraswati Temple, Basar",
            deity = TempleDeity.SARASWATI,
            state = TempleState.TELANGANA,
            districtTe = "నిర్మల్",
            districtEn = "Nirmal",
            townTe = "బాసర",
            townEn = "Basar",
            latitude = 18.8806,
            longitude = 77.9535,
            categories = listOf(TempleCategory.RIVER_SHRINE, TempleCategory.HISTORIC_HERITAGE),
            significanceTe = "గోదావరి నది తీరాన ఉన్న అరుదైన సరస్వతి దేవి క్షేత్రం; పిల్లల అక్షరాభ్యాసానికి విశేష ప్రసిద్ధి.",
            significanceEn = "One of the rare dedicated temples to Goddess Saraswati in South India, widely visited for Aksharabhyasam ceremonies.",
            majorFestivalsTe = listOf("వసంత పంచమి", "దసరా నవరాత్రులు", "వ్యాస పూర్ణిమ"),
            majorFestivalsEn = listOf("Vasant Panchami", "Dasara Navaratri", "Vyasa Purnima"),
            visitingGuidanceTe = "అక్షరాభ్యాసం సేవ వేళలు మరియు అవసరమైన సామాగ్రి కోసం అధికారిక దేవస్థానం పోర్టల్ పరిశీలించండి.",
            visitingGuidanceEn = "Check the official Telangana Endowments portal for Aksharabhyasam schedules and visiting rules.",
            officialSourceName = "Telangana Endowments Department",
            officialSourceUrl = "https://endowments.telangana.gov.in/"
        ),
        TempleEntry(
            id = "ts_alampur_jogulamba",
            nameTe = "అలంపూర్ శ్రీ జోగులాంబ బాల బ్రహ్మేశ్వర స్వామి",
            nameEn = "Sri Jogulamba Bala Brahmeswara Temples, Alampur",
            deity = TempleDeity.DEVI,
            state = TempleState.TELANGANA,
            districtTe = "జోగులాంబ గద్వాల",
            districtEn = "Jogulamba Gadwal",
            townTe = "అలంపూర్",
            townEn = "Alampur",
            latitude = 15.8819,
            longitude = 78.1332,
            categories = listOf(TempleCategory.SHAKTI_PEETHA, TempleCategory.RIVER_SHRINE, TempleCategory.HISTORIC_HERITAGE),
            significanceTe = "అష్టాదశ శక్తి పీఠాలలో ఐదవది; తుంగభద్ర తీరాన చాళుక్య నవబ్రహ్మ ఆలయ సముదాయంతో విరాజిల్లుతోంది.",
            significanceEn = "Fifth Maha Shakti Peetha beside the Tungabhadra River, home to the ancient Chalukya Navabrahma temple complex.",
            majorFestivalsTe = listOf("దసరా శరన్నవరాత్రులు", "మహా శివరాత్రి", "బ్రహ్మోత్సవాలు"),
            majorFestivalsEn = listOf("Dasara Sharannavaratri", "Maha Shivaratri", "Annual Brahmotsavams"),
            visitingGuidanceTe = "అలంపూర్ నవబ్రహ్మ సముదాయ సందర్శన వేళలను అధికారిక దేవాదాయ పోర్టల్‌లో చూడండి.",
            visitingGuidanceEn = "Review current opening hours and Shakti Peetha festival updates on the official endowments portal.",
            officialSourceName = "Telangana Endowments Department",
            officialSourceUrl = "https://endowments.telangana.gov.in/"
        ),
        TempleEntry(
            id = "ts_warangal_bhadrakali",
            nameTe = "వరంగల్ శ్రీ భద్రకాళి అమ్మవారు",
            nameEn = "Sri Bhadrakali Temple, Warangal",
            deity = TempleDeity.DEVI,
            state = TempleState.TELANGANA,
            districtTe = "హనుమకొండ",
            districtEn = "Hanumakonda",
            townTe = "వరంగల్",
            townEn = "Warangal",
            latitude = 18.0076,
            longitude = 79.5752,
            categories = listOf(TempleCategory.HISTORIC_HERITAGE, TempleCategory.RIVER_SHRINE),
            significanceTe = "చాళుక్య, కాకతీయ యుగాల ప్రాచీన భద్రకాళి చెరువు తీరపు శక్తి క్షేత్రం.",
            significanceEn = "Ancient goddess shrine set on a hillock overlooking Bhadrakali Lake, deeply linked with Kakatiya heritage.",
            majorFestivalsTe = listOf("శాకంబరి ఉత్సవం", "బతుకమ్మ", "దసరా"),
            majorFestivalsEn = listOf("Shakambari Utsavam", "Bathukamma", "Dasara"),
            visitingGuidanceTe = "ప్రత్యేక అలంకారాలు మరియు దర్శన వేళలను అధికారిక దేవాదాయ సమాచారంలో సరిచూసుకోండి.",
            visitingGuidanceEn = "Consult the official Telangana Endowments portal for current timings and special alankaram days.",
            officialSourceName = "Telangana Endowments Department",
            officialSourceUrl = "https://endowments.telangana.gov.in/"
        ),
        TempleEntry(
            id = "ts_warangal_ramappa",
            nameTe = "రామప్ప (శ్రీ రామలింగేశ్వర స్వామి) ఆలయం",
            nameEn = "Ramappa Temple (Sri Ramalingeswara Swamy)",
            deity = TempleDeity.SHIVA,
            state = TempleState.TELANGANA,
            districtTe = "ములుగు",
            districtEn = "Mulugu",
            townTe = "పాలంపేట",
            townEn = "Palampet",
            latitude = 18.2593,
            longitude = 79.9432,
            categories = listOf(TempleCategory.HISTORIC_HERITAGE),
            significanceTe = "యునెస్కో ప్రపంచ వారసత్వ గుర్తింపు పొందిన 13వ శతాబ్దపు కాకతీయ శిల్పకళా శివాలయం.",
            significanceEn = "13th-century Kakatiya Shiva temple recognized as a UNESCO World Heritage Site, noted for intricate stone carvings and floating bricks.",
            majorFestivalsTe = listOf("మహా శివరాత్రి", "కార్తీక మాసం"),
            majorFestivalsEn = listOf("Maha Shivaratri", "Karthika Masam"),
            visitingGuidanceTe = "యునెస్కో వారసత్వ ప్రదేశ నియమాలను పాటించి, అధికారిక టూరిజం/ASI వేళలను తనిఖీ చేయండి.",
            visitingGuidanceEn = "Respect heritage conservation rules and check official ASI/Telangana Tourism visiting hours.",
            officialSourceName = "Telangana Tourism",
            officialSourceUrl = "https://tourism.telangana.gov.in/"
        ),
        TempleEntry(
            id = "ts_kaleshwaram_mukteswara",
            nameTe = "కాళేశ్వరం శ్రీ కాళేశ్వర ముక్తేశ్వర స్వామి",
            nameEn = "Sri Kaleshwara Mukteswara Swamy Temple, Kaleshwaram",
            deity = TempleDeity.SHIVA,
            state = TempleState.TELANGANA,
            districtTe = "జయశంకర్ భూపాలపల్లి",
            districtEn = "Jayashankar Bhupalpally",
            townTe = "కాళేశ్వరం",
            townEn = "Kaleshwaram",
            latitude = 18.8110,
            longitude = 79.9065,
            categories = listOf(TempleCategory.RIVER_SHRINE, TempleCategory.HISTORIC_HERITAGE),
            significanceTe = "త్రివేణి సంగమం (గోదావరి, ప్రాణహిత, అంతర్వాహిని సరస్వతి) తీరాన ఒకే పానవట్టంపై రెండు లింగాలు ఉన్న క్షేత్రం.",
            significanceEn = "Triveni Sangamam shrine celebrated for two Shiva Lingams sharing a single pedestal (panavattam).",
            majorFestivalsTe = listOf("మహా శివరాత్రి", "పుష్కరాలు", "కార్తీక పౌర్ణమి"),
            majorFestivalsEn = listOf("Maha Shivaratri", "Godavari Pushkaralu", "Karthika Pournami"),
            visitingGuidanceTe = "నదీ స్నానాల వద్ద భద్రతా సూచనలను పాటించి, అధికారిక వేళలను తెలుసుకోండి.",
            visitingGuidanceEn = "Observe river-bank safety advisories and check official endowments notices before travel.",
            officialSourceName = "Telangana Endowments Department",
            officialSourceUrl = "https://endowments.telangana.gov.in/"
        ),
        TempleEntry(
            id = "ts_kondagattu_anjaneya",
            nameTe = "కొండగట్టు శ్రీ ఆంజనేయ స్వామి",
            nameEn = "Sri Anjaneya Swamy Temple, Kondagattu",
            deity = TempleDeity.HANUMAN,
            state = TempleState.TELANGANA,
            districtTe = "జగిత్యాల",
            districtEn = "Jagtial",
            townTe = "కొండగట్టు",
            townEn = "Kondagattu",
            latitude = 18.6989,
            longitude = 78.9301,
            categories = listOf(TempleCategory.HILL_SHRINE, TempleCategory.SWAYAMBHU),
            significanceTe = "తెలంగాణలో ప్రసిద్ధ హనుమాన్ గిరి క్షేత్రం; నారసింహ వదనంతో ఆంజనేయ స్వామి దర్శనమిస్తారు.",
            significanceEn = "Popular hilltop Hanuman shrine in northern Telangana known for traditional Hanuman Jayanthi observances.",
            majorFestivalsTe = listOf("హనుమాన్ చిన్న, పెద్ద జయంతి", "మంగళ, శనివార విశేష పూజలు"),
            majorFestivalsEn = listOf("Hanuman Chinna & Pedda Jayanthi", "Tuesday & Saturday Prayers"),
            visitingGuidanceTe = "హనుమాన్ దీక్ష మరియు జయంతి రద్దీ రోజులలో అధికారిక ప్రకటనలను పరిశీలించండి.",
            visitingGuidanceEn = "Check official temple notifications for busy Hanuman Jayanthi and Deeksha periods.",
            officialSourceName = "Telangana Endowments Department",
            officialSourceUrl = "https://endowments.telangana.gov.in/"
        ),
        TempleEntry(
            id = "ts_hyderabad_birla_mandir",
            nameTe = "హైదరాబాద్ బిర్లా మందిర్ (శ్రీ వేంకటేశ్వర ఆలయం)",
            nameEn = "Birla Mandir (Sri Venkateswara Temple), Hyderabad",
            deity = TempleDeity.VENKATESWARA,
            state = TempleState.TELANGANA,
            districtTe = "హైదరాబాద్",
            districtEn = "Hyderabad",
            townTe = "నౌబత్ పహాడ్",
            townEn = "Naubat Pahad",
            latitude = 17.4062,
            longitude = 78.4691,
            categories = listOf(TempleCategory.HILL_SHRINE),
            significanceTe = "హుస్సేన్ సాగర్ సమీపంలోని నౌబత్ పహాడ్ కొండపై తెల్లని పాలరాతితో నిర్మించిన ప్రశాంత ఆలయం.",
            significanceEn = "Serene white-marble hillside temple dedicated to Lord Venkateswara overlooking Hussain Sagar lake in central Hyderabad.",
            majorFestivalsTe = listOf("వైకుంఠ ఏకాదశి", "శ్రీరామ నవమి", "జన్మాష్టమి"),
            majorFestivalsEn = listOf("Vaikunta Ekadashi", "Sri Rama Navami", "Janmashtami"),
            visitingGuidanceTe = "మొబైల్ ఫోన్ నిల్వ మరియు ప్రస్తుత దర్శన సమయాలను పర్యటనకు ముందు సరిచూసుకోండి.",
            visitingGuidanceEn = "Check official tourism guidance for phone locker rules and daily morning/evening visiting hours.",
            officialSourceName = "Telangana Tourism",
            officialSourceUrl = "https://tourism.telangana.gov.in/"
        ),
        TempleEntry(
            id = "ts_hyderabad_chilkur_balaji",
            nameTe = "చిలుకూరు బాలాజీ ఆలయం",
            nameEn = "Chilkur Balaji Temple, Hyderabad",
            deity = TempleDeity.VENKATESWARA,
            state = TempleState.TELANGANA,
            districtTe = "రంగారెడ్డి",
            districtEn = "Rangareddy",
            townTe = "చిలుకూరు",
            townEn = "Chilkur",
            latitude = 17.3586,
            longitude = 78.2988,
            categories = listOf(TempleCategory.HISTORIC_HERITAGE),
            significanceTe = "ఒస్మాన్ సాగర్ సమీపంలోని ప్రాచీన బాలాజీ ఆలయం; 11 మరియు 108 ప్రదక్షిణల సంప్రదాయానికి ప్రసిద్ధి.",
            significanceEn = "Historic Venkateswara shrine near Osman Sagar known for its traditional 11 and 108 pradakshina custom and no-hundi tradition.",
            majorFestivalsTe = listOf("వార్షిక బ్రహ్మోత్సవాలు", "వైకుంఠ ఏకాదశి"),
            majorFestivalsEn = listOf("Annual Brahmotsavams", "Vaikunta Ekadashi"),
            visitingGuidanceTe = "వారాంతాల్లో రద్దీ ఎక్కువగా ఉంటుంది; అధికారిక దర్శన సమయాలను గమనించండి.",
            visitingGuidanceEn = "Weekends can be busy; plan pradakshinas early and follow temple announcements.",
            officialSourceName = "Chilkur Balaji Official Info",
            officialSourceUrl = "https://tourism.telangana.gov.in/"
        ),
        TempleEntry(
            id = "ts_keesaragutta_ramalingeswara",
            nameTe = "కీసరగుట్ట శ్రీ రామలింగేశ్వర స్వామి",
            nameEn = "Sri Ramalingeswara Swamy Temple, Keesaragutta",
            deity = TempleDeity.SHIVA,
            state = TempleState.TELANGANA,
            districtTe = "మేడ్చల్-మల్కాజిగిరి",
            districtEn = "Medchal-Malkajgiri",
            townTe = "కీసర",
            townEn = "Keesara",
            latitude = 17.5236,
            longitude = 78.6656,
            categories = listOf(TempleCategory.HILL_SHRINE, TempleCategory.HISTORIC_HERITAGE),
            significanceTe = "హైదరాబాద్ సమీపంలోని కొండపై వెలసిన ప్రాచీన శివాలయం; మహా శివరాత్రి నాడు భారీ జాతర జరుగుతుంది.",
            significanceEn = "Ancient hillside Shiva temple near Hyderabad, traditionally associated with Sri Rama and vibrant Maha Shivaratri gatherings.",
            majorFestivalsTe = listOf("మహా శివరాత్రి", "కార్తీక మాస ఉత్సవాలు"),
            majorFestivalsEn = listOf("Maha Shivaratri", "Karthika Masam Utsavams"),
            visitingGuidanceTe = "అధికారిక తెలంగాణ దేవాదాయ పోర్టల్‌లో ప్రస్తుత వేళలు మరియు సేవలను చూడండి.",
            visitingGuidanceEn = "Check the official Telangana Endowments portal for current timings and festival routes.",
            officialSourceName = "Telangana Endowments Department",
            officialSourceUrl = "https://endowments.telangana.gov.in/"
        )
    ).map { base ->
        val meta = enrichmentById[base.id]
        if (meta == null) base else base.copy(
            alternateNamesTe = meta.altTe,
            alternateNamesEn = meta.altEn,
            coordinateSource = meta.coordSource,
            coordinateAccuracy = meta.accuracy,
            locationVerificationStatus = meta.locStatus,
            uncertaintyMeters = meta.uncertaintyMeters,
            sourceVerifiedDateIso = null, // No live HTTP/field verification executed inside offline build container
            lastReviewedIso = null,
            linkedDevotionalIds = meta.devotionalIds,
            linkedPoojaId = meta.poojaId
        )
    }

    private val byIdMap: Map<String, TempleEntry> = entries.associateBy { it.id }

    fun getById(id: String): TempleEntry? = byIdMap[id]

    fun validIds(): Set<String> = byIdMap.keys

    fun districts(stateFilter: TempleState? = null): List<String> =
        entries
            .filter { stateFilter == null || it.state == stateFilter }
            .map { it.districtEn }
            .distinct()
            .sorted()

    fun normalizeQuery(text: String): String =
        Normalizer.normalize(text.trim(), Normalizer.Form.NFC).lowercase()

    fun filterAndSort(
        query: String = "",
        stateFilter: TempleState? = null,
        districtFilter: String? = null,
        deityFilter: TempleDeity? = null,
        categoryFilter: TempleCategory? = null,
        favoritesOnly: Boolean = false,
        visitedOnly: Boolean = false,
        radiusFilter: TempleRadiusFilter = TempleRadiusFilter.ALL,
        sortMode: TempleSortMode = TempleSortMode.NEAREST,
        favoriteIds: Set<String> = emptySet(),
        visitedIds: Set<String> = emptySet(),
        originLat: Double,
        originLon: Double
    ): List<TempleWithDistance> {
        val norm = normalizeQuery(query)
        val normDistrict = districtFilter?.trim()?.takeIf { it.isNotEmpty() }
        val ranked = GeoDistanceEngine.rankTemples(entries, originLat, originLon)
        val filtered = ranked.filter { item ->
            val t = item.temple
            val matchesState = stateFilter == null || t.state == stateFilter
            val matchesDistrict = normDistrict == null || t.districtEn.equals(normDistrict, ignoreCase = true)
            val matchesDeity = deityFilter == null || t.deity == deityFilter
            val matchesCategory = categoryFilter == null || categoryFilter in t.categories
            val matchesFav = !favoritesOnly || t.id in favoriteIds
            val matchesVisited = !visitedOnly || t.id in visitedIds
            val maxKm = radiusFilter.radiusKm
            val matchesRadius = maxKm == null || item.distanceKm <= maxKm
            val matchesQuery = norm.isEmpty() ||
                normalizeQuery(t.nameEn).contains(norm) ||
                normalizeQuery(t.nameTe).contains(norm) ||
                normalizeQuery(t.districtEn).contains(norm) ||
                normalizeQuery(t.districtTe).contains(norm) ||
                normalizeQuery(t.townEn).contains(norm) ||
                normalizeQuery(t.townTe).contains(norm) ||
                normalizeQuery(t.deity.labelEn).contains(norm) ||
                normalizeQuery(t.deity.labelTe).contains(norm) ||
                t.alternateNamesEn.any { normalizeQuery(it).contains(norm) } ||
                t.alternateNamesTe.any { normalizeQuery(it).contains(norm) }
            matchesState && matchesDistrict && matchesDeity && matchesCategory &&
                matchesFav && matchesVisited && matchesRadius && matchesQuery
        }
        return when (sortMode) {
            TempleSortMode.NEAREST -> filtered.sortedWith(compareBy<TempleWithDistance> { it.distanceKm }.thenBy { it.temple.id })
            TempleSortMode.NAME -> filtered.sortedWith(compareBy<TempleWithDistance> { it.temple.nameEn.lowercase() }.thenBy { it.temple.id })
        }
    }

    fun nearbyTemples(temple: TempleEntry, limit: Int = 4): List<TempleWithDistance> =
        GeoDistanceEngine.rankTemples(entries.filter { it.id != temple.id }, temple.latitude, temple.longitude)
            .take(limit)

    fun formatShareText(temple: TempleEntry, language: Language, distanceKm: Double? = null): String = buildString {
        appendLine(temple.name(language))
        appendLine(temple.locationLine(language))
        if (distanceKm != null) {
            val dStr = GeoDistanceEngine.formatDistance(distanceKm, language)
            appendLine(if (language == Language.TELUGU) "సరళ రేఖ దూరం: $dStr" else "Straight-line distance: $dStr")
        }
        appendLine(temple.significance(language))
        appendLine()
        GeoDistanceEngine.buildMapPinWebUrl(temple)?.let { mapUrl ->
            appendLine(if (language == Language.TELUGU) "మ్యాప్: $mapUrl" else "Map: $mapUrl")
        }
        if (GeoDistanceEngine.isValidHttpsUrl(temple.officialSourceUrl)) {
            appendLine(if (language == Language.TELUGU) "అధికారిక మూలం: ${temple.officialSourceUrl}" else "Official Source: ${temple.officialSourceUrl}")
        }
    }

    fun validateCatalog(): List<String> {
        val errors = mutableListOf<String>()
        val ids = mutableSetOf<String>()
        entries.forEach { t ->
            if (t.id.isBlank()) errors.add("Blank temple ID")
            if (!ids.add(t.id)) errors.add("Duplicate temple ID: ${t.id}")
            if (t.nameTe.isBlank() || t.nameEn.isBlank()) errors.add("Missing bilingual name on ${t.id}")
            if (t.districtTe.isBlank() || t.districtEn.isBlank()) errors.add("Missing district on ${t.id}")
            if (t.townTe.isBlank() || t.townEn.isBlank()) errors.add("Missing town on ${t.id}")
            if (!GeoDistanceEngine.isValidCoordinate(t.latitude, t.longitude)) {
                errors.add("Invalid coordinates on ${t.id}: (${t.latitude}, ${t.longitude})")
            }
            if (t.significanceTe.isBlank() || t.significanceEn.isBlank()) errors.add("Missing significance on ${t.id}")
            if (t.officialSourceName.isBlank() || !GeoDistanceEngine.isValidHttpsUrl(t.officialSourceUrl)) {
                errors.add("Invalid official source URL on ${t.id}: ${t.officialSourceUrl}")
            }
            if (t.categories.isEmpty()) errors.add("Missing categories on ${t.id}")
            if (t.coordinateSource.isBlank()) errors.add("Missing coordinateSource on ${t.id}")
            if (t.uncertaintyMeters != null && t.uncertaintyMeters <= 0) {
                errors.add("Invalid uncertaintyMeters on ${t.id}: ${t.uncertaintyMeters}")
            }
        }
        return errors
    }
}
