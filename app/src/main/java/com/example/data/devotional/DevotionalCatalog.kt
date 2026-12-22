package com.example.data.devotional

import java.time.LocalDate

/**
 * Curated offline-first catalog of traditional public-domain devotional texts,
 * chants, and concise original retellings of classic Puranic/Upanishadic stories.
 *
 * Guidelines strictly enforced:
 * - Zero fabricated Sanskrit/Telugu verses.
 * - Zero copyrighted contemporary translations or unauthorized audio URLs.
 * - Zero guaranteed supernatural, medical, or financial benefit claims.
 */
object DevotionalCatalog {
    const val CATALOG_VERSION = "1.1.0"

    private val ZERO_WIDTH_REGEX = Regex("[\\u200B-\\u200F\\uFEFF]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    /**
     * Unicode-normalized lowercase search helper for accurate Telugu & English matching.
     * Applies NFC normalization and removes invisible zero-width joiners/markers.
     */
    fun normalizeForSearch(input: String): String {
        val nfc = java.text.Normalizer.normalize(input, java.text.Normalizer.Form.NFC)
        return nfc
            .replace(ZERO_WIDTH_REGEX, "")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
            .lowercase(java.util.Locale.ROOT)
    }

    val entries: List<DevotionalEntry> = listOf(
        // 1. Slokas
        DevotionalEntry(
            id = "sloka_ganesha_shuklambaradharam",
            category = DevotionalCategory.SLOKAS,
            deity = Deity.GANESHA,
            titleTe = "శుక్లాంబరధరం విష్ణుం",
            titleEn = "Shuklambaradharam Vishnum",
            originalText = "శుక్లాంబరధరం విష్ణుం శశివర్ణం చతుర్భుజమ్ |\nప్రసన్నవదనం ధ్యాయేత్ సర్వవిఘ్నోపశాంతయే ||",
            transliteration = "Shuklambaradharam Vishnum Shashivarnam Chaturbhujam |\nPrasannavadanam Dhyayet Sarvavighnopashantaye ||",
            meaningTe = "తెల్లని వస్త్రాలు ధరించిన, సర్వవ్యాప్తుడైన, చంద్రకాంతి వర్ణము గల, నాలుగు భుజాలు మరియు ప్రసన్నమైన ముఖం కలిగిన భగవంతుని ఆటంకముల నివారణ కోసం ధ్యానించుచున్నాను.",
            meaningEn = "I meditate upon the all-pervading Lord, clad in white, radiant like the moon, four-armed and serene-faced, seeking calm resolution of obstacles.",
            contextTe = "సాంప్రదాయ పూజలు, శుభకార్యాలు మరియు విద్యాభ్యాసం ప్రారంభించే ముందు పఠించే ప్రాచీన మంగళ ప్రార్థన.",
            contextEn = "A widely recited traditional opening invocation chanted before prayers, ceremonies, and daily studies.",
            sourceAttribution = "Traditional Vishwaksena / Ganesha Invocation (Public Domain)",
            keywords = listOf("ganesha", "vinayaka", "shuklambaradharam", "vighna", "వినాయకుడు", "శుక్లాంబరధరం", "ప్రార్థన"),
            relatedIds = listOf("sloka_ganesha_vakratunda", "ashtottara_ganesha_dwadasa", "story_ganesha_pradakshina")
        ),
        DevotionalEntry(
            id = "sloka_ganesha_vakratunda",
            category = DevotionalCategory.SLOKAS,
            deity = Deity.GANESHA,
            titleTe = "వక్రతుండ మహాకాయ",
            titleEn = "Vakratunda Mahakaya",
            originalText = "వక్రతుండ మహాకాయ సూర్యకోటి సమప్రభ |\nనిర్విఘ్నం కురు మే దేవ సర్వకార్యేషు సర్వదా ||",
            transliteration = "Vakratunda Mahakaya Suryakoti Samaprabha |\nNirvighnam Kuru Me Deva Sarvakaryeshu Sarvada ||",
            meaningTe = "వక్రమైన తొండం, విశాలమైన ఆకారం మరియు కోటి సూర్యుల తేజస్సు కలిగిన ఓ గణేశా! నా ప్రతి సత్కార్యాన్ని ఎల్లప్పుడూ నిర్విఘ్నంగా పూర్తి చేయుము.",
            meaningEn = "O Lord with curved trunk and mighty form, radiant with the brilliance of myriad suns, guide all my undertakings free from obstacles.",
            contextTe = "కొత్త పనులు ప్రారంభించే ముందు మరియు నిత్య పూజలో వినాయకుని స్మరించడానికి పఠించే శ్లోకం.",
            contextEn = "Traditionally recited at the beginning of righteous endeavors and daily worship in Telugu households.",
            sourceAttribution = "Traditional Mangalacharanam (Public Domain)",
            keywords = listOf("ganesha", "vakratunda", "ganapathi", "వక్రతుండ", "గణపతి", "వినాయకుడు"),
            relatedIds = listOf("sloka_ganesha_shuklambaradharam", "ashtottara_ganesha_dwadasa")
        ),
        DevotionalEntry(
            id = "sloka_guru_brahma",
            category = DevotionalCategory.SLOKAS,
            deity = Deity.VISHNU,
            titleTe = "గురుర్బ్రహ్మ గురుర్విష్ణుః",
            titleEn = "Gurur Brahma Gurur Vishnuh",
            originalText = "గురుర్బ్రహ్మ గురుర్విష్ణుః గురుర్దేవో మహేశ్వరః |\nగురుః సాక్షాత్ పరబ్రహ్మ తస్మై శ్రీ గురవే నమః ||",
            transliteration = "Gurur Brahma Gurur Vishnuh Gurur Devo Maheshvarah |\nGuruh Sakshat Parabrahma Tasmai Shri Gurave Namah ||",
            meaningTe = "గురువే సృష్టికర్త బ్రహ్మ, పాలకుడైన విష్ణువు, సంహారకుడైన మహేశ్వరుడు; ఆ గురువే సాక్షాత్తు పరబ్రహ్మ స్వరూపం. అట్టి శ్రీ గురువుకు నమస్కారములు.",
            meaningEn = "The Guru embodies Brahma, Vishnu, and Maheshvara — the Guru is the living reflection of the Supreme Truth. Salutations to that revered Guru.",
            contextTe = "గురుపూర్ణిమ, ఉపాధ్యాయ దినోత్సవం మరియు నిత్య ప్రార్థనలలో గురువుల పట్ల కృతజ్ఞతను వ్యక్తం చేసే శ్లోకం.",
            contextEn = "From the Guru Gita tradition, recited to express gratitude toward teachers and spiritual guides.",
            sourceAttribution = "Guru Gita, Skanda Purana (Public Domain)",
            keywords = listOf("guru", "brahma", "vishnu", "shiva", "teacher", "గురువు", "గురుర్బ్రహ్మ"),
            relatedIds = listOf("sloka_saraswati_namastubhyam", "sloka_asato_ma")
        ),
        DevotionalEntry(
            id = "sloka_saraswati_namastubhyam",
            category = DevotionalCategory.SLOKAS,
            deity = Deity.SARASWATI,
            titleTe = "సరస్వతి నమస్తుభ్యం",
            titleEn = "Saraswati Namastubhyam",
            originalText = "సరస్వతి నమస్తుభ్యం వరదే కామరూపిణి |\nవిద్యారంభం కరిష్యామి సిద్ధిర్భవతు మే సదా ||",
            transliteration = "Saraswati Namastubhyam Varade Kamarupini |\nVidyarambham Karishyami Siddhir Bhavatu Me Sada ||",
            meaningTe = "వరాలను ప్రసాదించే, కోరిన రూపం ధరించే సరస్వతీ దేవీ నీకు నమస్కారములు. నేను విద్యను ప్రారంభిస్తున్నాను, సదా నాకు సత్ప్రగతి కలుగుగాక.",
            meaningEn = "Salutations to Goddess Saraswati, bestower of auspicious gifts. As I begin my learning, may clarity and steady progress accompany me.",
            contextTe = "విద్యార్థులు పుస్తక పఠనం, అక్షరాభ్యాసం మరియు వసంత పంచమి నాడు పఠించే ప్రసిద్ధ శ్లోకం.",
            contextEn = "Recited by students before studying, during Aksharabhyasam, and on Vasant Panchami.",
            sourceAttribution = "Traditional Vidyarambha Prayer (Public Domain)",
            keywords = listOf("saraswati", "vidya", "study", "education", "సరస్వతి", "విద్య"),
            relatedIds = listOf("story_gurukula_humility", "sloka_guru_brahma")
        ),
        DevotionalEntry(
            id = "sloka_lakshmi_namastestu",
            category = DevotionalCategory.SLOKAS,
            deity = Deity.LAKSHMI,
            titleTe = "నమస్తేస్తు మహామాయే",
            titleEn = "Namastestu Mahamaye",
            originalText = "నమస్తేస్తు మహామాయే శ్రీపీఠే సురపూజితే |\nశంఖచక్రగదాహస్తే మహాలక్ష్మి నమోస్తుతే ||",
            transliteration = "Namastestu Mahamaye Shripithe Surapujite |\nShankha Chakra Gadahaste Mahalakshmi Namostute ||",
            meaningTe = "శ్రీపీఠముపై ఆసీనురాలై దేవతలచే పూజింపబడే, శంఖు చక్ర గదాధారిణి అయిన ఓ మహాలక్ష్మీ! నీకు నా నమస్కారములు.",
            meaningEn = "Salutations to Goddess Mahalakshmi, seated upon the sacred throne, revered by the devas, holding the conch, discus, and mace.",
            contextTe = "శ్రావణ శుక్రవారాలు, వరలక్ష్మీ వ్రతం మరియు దీపావళి నాడు పఠించే మహాలక్ష్మీ అష్టకములోని మొదటి శ్లోకం.",
            contextEn = "The opening verse of Mahalakshmi Ashtakam, traditionally chanted on Fridays and during Varalakshmi Vratham.",
            sourceAttribution = "Mahalakshmi Ashtakam, Padma Purana (Public Domain)",
            keywords = listOf("lakshmi", "mahalakshmi", "ashtakam", "friday", "లక్ష్మి", "మహాలక్ష్మి"),
            relatedIds = listOf("sloka_deepam_shubham", "sloka_durga_sarvamangala")
        ),
        DevotionalEntry(
            id = "sloka_deepam_shubham",
            category = DevotionalCategory.SLOKAS,
            deity = Deity.LAKSHMI,
            titleTe = "శుభం కరోతి కల్యాణం",
            titleEn = "Shubham Karoti Kalyanam",
            originalText = "శుభం కరోతి కల్యాణం ఆరోగ్యం ధనసంపదః |\nశత్రుబుద్ధి వినాశాయ దీపజ్యోతి నమోస్తుతే ||",
            transliteration = "Shubham Karoti Kalyanam Arogyam Dhanasampadah |\nShatrubuddhi Vinashaya Dipajyotir Namostute ||",
            meaningTe = "శుభాన్ని, కల్యాణాన్ని, ఆరోగ్యాన్ని మరియు సద్భావనను ప్రసాదించే, ద్వేష బుద్ధిని తొలగించే దీపజ్యోతికి నమస్కారములు.",
            meaningEn = "Salutations to the sacred lamp light that symbolizes auspiciousness, well-being, inner clarity, and the fading of ill will.",
            contextTe = "సంధ్యా సమయంలో దీపారాధన చేసే వేళ తెలుగు ఇళ్లలో పఠించే ప్రాచీన దీప శ్లోకం.",
            contextEn = "Traditionally recited when lighting the evening oil lamp at home.",
            sourceAttribution = "Traditional Deepa Sloka (Public Domain)",
            keywords = listOf("deepam", "lamp", "diya", "evening", "lakshmi", "దీపం", "సంధ్యా"),
            relatedIds = listOf("sloka_lakshmi_namastestu", "harathi_karpura_gauram")
        ),
        DevotionalEntry(
            id = "sloka_durga_sarvamangala",
            category = DevotionalCategory.SLOKAS,
            deity = Deity.DURGA,
            titleTe = "సర్వమంగళ మాంగల్యే",
            titleEn = "Sarva Mangala Mangalye",
            originalText = "సర్వమంగళ మాంగల్యే శివే సర్వార్థసాధికే |\nశరణ్యే త్ర్యంబకే గౌరీ నారాయణి నమోస్తుతే ||",
            transliteration = "Sarvamangala Mangalye Shive Sarvarthasadhike |\nSharanye Tryambake Gauri Narayani Namostute ||",
            meaningTe = "సమస్త శుభాలకు శుభస్వరూపిణి, మంగళకారిణి, శరణాగత రక్షకి, త్రినేత్రి అయిన ఓ గౌరీ నారాయణీ! నీకు నమస్కారములు.",
            meaningEn = "Salutations to Devi Narayani — the auspicious essence of all good, giver of refuge, serene Mother Gauri.",
            contextTe = "దేవీ నవరాత్రులు, విజయదశమి మరియు అమ్మవారి పూజలో పఠించే దేవీ మాహాత్మ్య శ్లోకం.",
            contextEn = "A revered verse from Chapter 11 of the Devi Mahatmyam, recited during Navaratri and Devi worship.",
            sourceAttribution = "Devi Mahatmyam, Markandeya Purana Ch. 11 (Public Domain)",
            keywords = listOf("durga", "devi", "navaratri", "gauri", "దుర్గా", "నవరాత్రి", "అమ్మవారు"),
            relatedIds = listOf("sloka_lakshmi_namastestu", "sloka_saraswati_namastubhyam")
        ),
        DevotionalEntry(
            id = "sloka_shiva_kshamapana",
            category = DevotionalCategory.SLOKAS,
            deity = Deity.SHIVA,
            titleTe = "కరచరణకృతం వా",
            titleEn = "Karacharanakritam Vaa",
            originalText = "కరచరణకృతం వా కాయజం కర్మజం వా |\nశ్రవణనయనజం వా మానసం వాపరాధమ్ |\nవిహితమవిహితం వా సర్వమేతత్ క్షమస్వ |\nజయ జయ కరుణాబ్ధే శ్రీ మహాదేవ శంభో ||",
            transliteration = "Karacharanakritam Va Kayajam Karmajam Va |\nShravananayanajam Va Manasam Vaparadham |\nVihitamavihitam Va Sarvametat Kshamasva |\nJaya Jaya Karunabdhe Shri Mahadeva Shambho ||",
            meaningTe = "చేతులు, కాళ్లు, శరీరం, చెవులు, కళ్లు లేదా మనస్సుతో తెలిసో తెలియకో చేసిన తప్పులను కరుణాసముద్రుడవైన ఓ శ్రీ మహాదేవ శంభో, క్షమించుము.",
            meaningEn = "O Ocean of Compassion, Mahadeva Shambho, forgive any errors committed knowingly or unknowingly by hands, feet, speech, sight, hearing, or mind.",
            contextTe = "పూజ లేదా ప్రార్థన ముగింపులో నమ్రతతో క్షమాపణ కోరుతూ పఠించే శివ శ్లోకం.",
            contextEn = "Traditionally chanted at the conclusion of daily prayer as a humble gesture of humility and reflection.",
            sourceAttribution = "Shiva Aparadha Kshamapana Stotram (Trad. attr. Adi Shankaracharya, Public Domain)",
            keywords = listOf("shiva", "kshamapana", "mahadeva", "shambho", "శివుడు", "క్షమాపణ"),
            relatedIds = listOf("mantra_shiva_panchakshara", "harathi_karpura_gauram")
        ),
        DevotionalEntry(
            id = "sloka_asato_ma",
            category = DevotionalCategory.SLOKAS,
            deity = Deity.VISHNU,
            titleTe = "అసతో మా సద్గమయ",
            titleEn = "Asato Ma Sadgamaya",
            originalText = "ఓం అసతో మా సద్గమయ |\nతమసో మా జ్యోతిర్గమయ |\nమృత్యోర్మా అమృతం గమయ |\nఓం శాంతిః శాంతిః శాంతిః ||",
            transliteration = "Om Asato Ma Sadgamaya |\nTamaso Ma Jyotirgamaya |\nMrityor Ma Amritam Gamaya |\nOm Shantih Shantih Shantih ||",
            meaningTe = "అసత్యము నుండి సత్యమునకు, చీకటి నుండి వెలుగునకు, అశాశ్వతత్వము నుండి శాశ్వత జ్ఞానమునకు నన్ను నడిపించుము. ఓం శాంతిః శాంతిః శాంతిః.",
            meaningEn = "Lead us from the unreal to the real; lead us from darkness to light; lead us toward enduring awareness. Peace, peace, peace.",
            contextTe = "బృహదారణ్యకోపనిషత్తులోని శాశ్వత శాంతి మంత్రం; ఉదయపు ధ్యానానికి మరియు ఆత్మచింతనకు అనువైనది.",
            contextEn = "A classical Pavamana peace invocation from the Brihadaranyaka Upanishad suited for quiet morning reflection.",
            sourceAttribution = "Brihadaranyaka Upanishad 1.3.28 (Public Domain)",
            keywords = listOf("upanishad", "peace", "shanti", "asato ma", "శాంతి", "ఉపనిషత్"),
            relatedIds = listOf("mantra_gayatri", "sloka_guru_brahma")
        ),

        // 2. Mantras
        DevotionalEntry(
            id = "mantra_shiva_panchakshara",
            category = DevotionalCategory.MANTRAS,
            deity = Deity.SHIVA,
            titleTe = "ఓం నమః శివాయ (పంచాక్షరి)",
            titleEn = "Om Namah Shivaya (Panchakshara)",
            originalText = "ఓం నమః శివాయ ||",
            transliteration = "Om Namah Shivaya ||",
            meaningTe = "మంగళకరుడైన పరమశివునికి నా వినమ్ర నమస్కారములు.",
            meaningEn = "I bow with humility to Shiva, the auspicious inner consciousness.",
            contextTe = "శ్రీ రుద్రములో పేర్కొనబడిన పవిత్ర పంచాక్షరి మంత్రం; సోమవారాలు, ప్రదోషం మరియు శివరాత్రి నాడు జపించుతారు.",
            contextEn = "The five-syllable Panchakshara mantra from Sri Rudram, traditionally chanted during calm japa and Monday observances.",
            sourceAttribution = "Sri Rudram, Krishna Yajurveda (Public Domain)",
            keywords = listOf("shiva", "panchakshara", "om namah shivaya", "mantra", "శివ", "పంచాక్షరి"),
            relatedIds = listOf("mantra_maha_mrityunjaya", "sloka_shiva_kshamapana")
        ),
        DevotionalEntry(
            id = "mantra_gayatri",
            category = DevotionalCategory.MANTRAS,
            deity = Deity.VISHNU,
            titleTe = "గాయత్రీ మంత్రం",
            titleEn = "Gayatri Mantra",
            originalText = "ఓం భూర్భువః స్వః |\nతత్సవితుర్వరేణ్యం |\nభర్గో దేవస్య ధీమహి |\nధియో యో నః ప్రచోదయాత్ ||",
            transliteration = "Om Bhur Bhuvah Svah |\nTat Savitur Varenyam |\nBhargo Devasya Dhimahi |\nDhiyo Yo Nah Prachodayat ||",
            meaningTe = "సమస్త లోకాలను ప్రకాశింపజేసే ఆ పరమ తేజోస్వరూపమైన సవితృదేవుని ధ్యానించుచున్నాము; ఆ దివ్య జ్యోతి మా బుద్ధిని సన్మార్గములో ప్రేరేపించుగాక.",
            meaningEn = "We contemplate the radiant light of the supreme solar splendor; may that divine brilliance illuminate and guide our intellect.",
            contextTe = "ఋగ్వేదములోని పరమ పవిత్రమైన గాయత్రీ మంత్రం; సూర్యోదయ సమయాన ఏకాగ్రత మరియు ప్రశాంతతతో స్మరించబడుతుంది.",
            contextEn = "From Rigveda 3.62.10, traditionally meditated upon at dawn as a prayer for wisdom and clarity.",
            sourceAttribution = "Rigveda 3.62.10 (Public Domain)",
            keywords = listOf("gayatri", "vedic", "rigveda", "morning", "గాయత్రి", "వేదం"),
            relatedIds = listOf("sloka_asato_ma", "mantra_vishnu_narayana")
        ),
        DevotionalEntry(
            id = "mantra_maha_mrityunjaya",
            category = DevotionalCategory.MANTRAS,
            deity = Deity.SHIVA,
            titleTe = "మహామృత్యుంజయ మంత్రం",
            titleEn = "Maha Mrityunjaya Mantra",
            originalText = "ఓం త్ర్యంబకం యజామహే సుగంధిం పుష్టివర్ధనమ్ |\nఉర్వారుకమివ బంధనాన్ మృత్యోర్ముక్షీయ మామృతాత్ ||",
            transliteration = "Om Tryambakam Yajamahe Sugandhim Pushtivardhanam |\nUrvarukamiva Bandhanan Mrityor Mukshiya Maamritat ||",
            meaningTe = "సుగంధభరితమైన, పోషణనిచ్చే త్రినేత్రుడైన పరమశివుని ఆరాధిస్తున్నాము. పండిన దోసకాయ తీగ నుండి సులభంగా విడిపోయినట్లు, మమ్మల్ని భయం మరియు బంధనాల నుండి విముక్తి చేసి అమృతత్వ జ్ఞానాన్ని అనుగ్రహించుము.",
            meaningEn = "We contemplate the three-eyed Lord who nurtures all life. As a ripe fruit releases gently from its stem, may we be freed from attachment and fear while staying anchored in enduring truth.",
            contextTe = "ఋగ్వేదములోని ప్రాచీన శాంతి మరియు ఆధ్యాత్మిక ధైర్య మంత్రం. గమనిక: ఇది ఆధ్యాత్మిక ప్రార్థన మాత్రమే; వైద్య చికిత్సకు ప్రత్యామ్నాయం కాదు.",
            contextEn = "A Vedic prayer from Rigveda 7.59.12 traditionally recited for spiritual steadiness and peace of mind. Note: Intended as devotional reflection, not medical advice.",
            sourceAttribution = "Rigveda 7.59.12 (Public Domain)",
            keywords = listOf("shiva", "mrityunjaya", "tryambakam", "rigveda", "మృత్యుంజయ", "శివ"),
            relatedIds = listOf("mantra_shiva_panchakshara", "sloka_shiva_kshamapana")
        ),
        DevotionalEntry(
            id = "mantra_vishnu_narayana",
            category = DevotionalCategory.MANTRAS,
            deity = Deity.VISHNU,
            titleTe = "ఓం నమో నారాయణాయ (అష్టాక్షరి)",
            titleEn = "Om Namo Narayanaya (Ashtakshara)",
            originalText = "ఓం నమో నారాయణాయ ||",
            transliteration = "Om Namo Narayanaya ||",
            meaningTe = "సమస్త ప్రాణులకు ఆశ్రయమైన శ్రీమన్నారాయణునికి నా నమస్కారములు.",
            meaningEn = "I bow with devotion to Lord Narayana, the sheltering refuge of all beings.",
            contextTe = "వైష్ణవ సంప్రదాయంలో పవిత్రంగా జపించే అష్టాక్షరి మంత్రం.",
            contextEn = "The eight-syllable Ashtakshara mantra central to Vaishnava devotion and peaceful namasmarana.",
            sourceAttribution = "Narayana Upanishad (Public Domain)",
            keywords = listOf("vishnu", "narayana", "ashtakshara", "విష్ణువు", "నారాయణ", "అష్టాక్షరి"),
            relatedIds = listOf("stotram_venkateswara_dhyana", "suprabhatam_kausalya")
        ),

        // 3. Stotrams
        DevotionalEntry(
            id = "stotram_venkateswara_dhyana",
            category = DevotionalCategory.STOTRAMS,
            deity = Deity.VENKATESWARA,
            titleTe = "శ్రియః కాంతాయ కళ్యాణనిధయే",
            titleEn = "Sriyah Kantaya Kalyanani",
            originalText = "శ్రియః కాంతాయ కళ్యాణనిధయే నిధయేర్థినామ్ |\nశ్రీ వేంకటనివాసాయ శ్రీనివాసాయ మంగళమ్ ||",
            transliteration = "Shriyah Kantaya Kalyananidhaye Nidhayearthinam |\nShri Venkatanivasaya Shrinivasaya Mangalam ||",
            meaningTe = "లక్ష్మీదేవికి నాథుడైన, శుభములకు నిలయమైన, భక్తులకు ఆశ్రయమైన, తిరుమల కొండపై కొలువైన శ్రీనివాసునికి మంగళమగుగాక.",
            meaningEn = "May auspiciousness abide with Lord Srinivasa, consort of Lakshmi, treasure of grace, dwelling upon the sacred hills of Venkata.",
            contextTe = "శ్రీ వేంకటేశ్వర మంగళాశాసనములోని ప్రసిద్ధ ప్రథమ శ్లోకం; శనివారపు పూజలలో ప్రత్యేకంగా పఠిస్తారు.",
            contextEn = "The opening verse of Sri Venkatesa Mangalasasanam, widely recited during Saturday prayers.",
            sourceAttribution = "Sri Venkatesa Mangalasasanam (Traditional Public Domain)",
            keywords = listOf("venkateswara", "tirumala", "srinivasa", "balaji", "వేంకటేశ్వర", "తిరుమల"),
            relatedIds = listOf("suprabhatam_kausalya", "mantra_vishnu_narayana")
        ),
        DevotionalEntry(
            id = "stotram_hanuman_buddhirbalam",
            category = DevotionalCategory.STOTRAMS,
            deity = Deity.HANUMAN,
            titleTe = "బుద్ధిర్బలం యశో ధైర్యం",
            titleEn = "Buddhir Balam Yasho Dhairyam",
            originalText = "బుద్ధిర్బలం యశో ధైర్యం నిర్భయత్వమరోగతా |\nఅజాడ్యం వాక్పటుత్వం చ హనూమత్ స్మరణాద్భవేత్ ||",
            transliteration = "Buddhir Balam Yasho Dhairyam Nirbhayatvam Arogata |\nAjadyam Vakpatutvam Cha Hanumat Smaranad Bhavet ||",
            meaningTe = "శ్రీ ఆంజనేయుని స్మరించడం వల్ల వివేకం, మనోధైర్యం, నిర్భయత్వం, చురుకుదనం మరియు సత్ప్రసంగ నైపుణ్యం స్ఫురిస్తాయని సాంప్రదాయ విశ్వాసం.",
            meaningEn = "Traditional devotion remembers Sri Hanuman as an ideal of wisdom, inner strength, courage, steadiness, and articulate speech.",
            contextTe = "మంగళ, శనివారాలలో ఆంజనేయ స్వామి ధ్యానంలో పఠించే సాంప్రదాయ స్తుతి శ్లోకం.",
            contextEn = "A widely cherished Hanuman dhyana verse recited on Tuesdays and Saturdays as a reflection on courage and discipline.",
            sourceAttribution = "Traditional Hanuman Dhyana Sloka (Public Domain)",
            keywords = listOf("hanuman", "anjaneya", "courage", "strength", "ఆంజనేయ", "హనుమాన్"),
            relatedIds = listOf("suprabhatam_kausalya", "story_shabari_devotion")
        ),

        // 4. Suprabhatam
        DevotionalEntry(
            id = "suprabhatam_kausalya",
            category = DevotionalCategory.SUPRABHATAM,
            deity = Deity.VENKATESWARA,
            titleTe = "కౌసల్యా సుప్రజా రామా",
            titleEn = "Kausalya Supraja Rama",
            originalText = "కౌసల్యా సుప్రజా రామా పూర్వా సంధ్యా ప్రవర్తతే |\nఉత్తిష్ఠ నరశార్దూల కర్తవ్యం దైవమాహ్నికమ్ ||",
            transliteration = "Kausalya Supraja Rama Purva Sandhya Pravartate |\nUttishta Narashardula Kartavyam Daivamahnikam ||",
            meaningTe = "కౌసల్య కుమారుడైన ఓ రామా! తూర్పు దిక్కున ఉషోదయము ఆరంభమైనది. లేవయ్యా, దైవ కార్యములను, నిత్య కర్తవ్యములను ఆచరించవలసిన సమయం ఆసన్నమైనది.",
            meaningEn = "O noble Rama, worthy son of Kausalya, the eastern dawn is breaking. Arise to begin the sacred duties of the morning.",
            contextTe = "వాల్మీకి రామాయణం (బాలకాండ 23.2) లో విశ్వామిత్ర మహర్షి శ్రీరాముని మేల్కొల్పిన శ్లోకం; ఇది తిరుమల సుప్రభాతంలో తొలి శ్లోకంగా ప్రసిద్ధి చెందింది.",
            contextEn = "Originally spoken by Sage Vishvamitra in Valmiki Ramayana (Bala Kanda 23.2); opens the revered Sri Venkateswara Suprabhatam.",
            sourceAttribution = "Valmiki Ramayana, Bala Kanda 23.2 (Public Domain)",
            keywords = listOf("suprabhatam", "rama", "venkateswara", "morning", "సుప్రభాతం", "రామ", "వేంకటేశ్వర"),
            relatedIds = listOf("stotram_venkateswara_dhyana", "story_shabari_devotion")
        ),

        // 5. Ashtottara / Namavali (Accurately labeled traditional 12-name invocation)
        DevotionalEntry(
            id = "ashtottara_ganesha_dwadasa",
            category = DevotionalCategory.ASHTOTTARA,
            deity = Deity.GANESHA,
            titleTe = "శ్రీ గణేశ ద్వాదశ నామావళి (12 నామాలు)",
            titleEn = "Sri Ganesha Dwadasa Namavali (12 Names)",
            originalText = "1. ఓం సుముఖాయ నమః\n2. ఓం ఏకదంతాయ నమః\n3. ఓం కపిలాయ నమః\n4. ఓం గజకర్ణకాయ నమః\n5. ఓం లంబోదరాయ నమః\n6. ఓం వికటాయ నమః\n7. ఓం విఘ్నరాజాయ నమః\n8. ఓం వినాయకాయ నమః\n9. ఓం ధూమకేతవే నమః\n10. ఓం గణాధ్యక్షాయ నమః\n11. ఓం ఫాలచంద్రాయ నమః\n12. ఓం గజాననాయ నమః",
            transliteration = "1. Om Sumukhaya Namah\n2. Om Ekadantaya Namah\n3. Om Kapilaya Namah\n4. Om Gajakarnakaya Namah\n5. Om Lambodaraya Namah\n6. Om Vikataya Namah\n7. Om Vighnarajaya Namah\n8. Om Vinayakaya Namah\n9. Om Dhumaketave Namah\n10. Om Ganadhyakshaya Namah\n11. Om Phalachandraya Namah\n12. Om Gajananaya Namah",
            meaningTe = "సౌమ్యముఖుడు, ఏకదంతుడు, విఘ్నరాజు, గణాధ్యక్షుడు, గజాననుడు మొదలైన పవిత్ర 12 నామాలతో శ్రీ వినాయకుని పుష్పార్చన.",
            meaningEn = "Twelve classical sacred names of Lord Ganesha from the Sankata Nashana tradition, used for short daily archana and flower offerings.",
            contextTe = "నారద పురాణ సంప్రదాయంలోని ప్రసిద్ధ ద్వాదశ నామ స్తుతి. నిత్య పూజలో తక్కువ సమయంలో అర్చన చేయడానికి అనుకూలం.",
            contextEn = "Derived from the Narada Purana Dwadasa Nama tradition; suitable for concise daily archana.",
            sourceAttribution = "Narada Purana — Traditional 12-Name Ganesha Invocation (Public Domain)",
            keywords = listOf("ganesha", "namavali", "12 names", "dwadasa", "నామావళి", "వినాయకుడు"),
            relatedIds = listOf("sloka_ganesha_shuklambaradharam", "sloka_ganesha_vakratunda")
        ),

        // 6. Bhajans / Traditional Chants
        DevotionalEntry(
            id = "bhajan_ayyappa_saranam",
            category = DevotionalCategory.BHAJANS,
            deity = Deity.AYYAPPA,
            titleTe = "స్వామియే శరణం అయ్యప్ప (శరణు ఘోష)",
            titleEn = "Swamiye Saranam Ayyappa (Traditional Chant)",
            originalText = "స్వామియే శరణం అయ్యప్ప |\nఓం శ్రీ ధర్మశాస్తావే నమః |\nసత్యం వద ధర్మం చర |\nస్వామియే శరణం అయ్యప్ప ||",
            transliteration = "Swamiye Saranam Ayyappa |\nOm Shri Dharmashastave Namah |\nSatyam Vada Dharmam Chara |\nSwamiye Saranam Ayyappa ||",
            meaningTe = "ఓ ధర్మశాస్తా అయిన అయ్యప్పస్వామీ, నీవే మా శరణము. సత్యము పలుకుము, ధర్మము ఆచరించుము అనే వేద సందేశాన్ని స్మరిస్తూ నమస్కరిస్తున్నాము.",
            meaningEn = "We take refuge in Lord Ayyappa (Dharmashasta), pairing devotion with the Upanishadic reminder: speak truth and walk in dharma.",
            contextTe = "కార్తీక, మార్గశిర మాసాలలో అయ్యప్ప దీక్షాపరులు నిత్యం స్మరించే సాంప్రదాయ శరణు ఘోష.",
            contextEn = "Traditional communal chant recited during Mandala and Makaravilakku observances alongside Taittiriya Upanishad values.",
            sourceAttribution = "Traditional Sabarimala Saranam Ghosha & Taittiriya Upanishad 1.11.1 (Public Domain)",
            keywords = listOf("ayyappa", "sabarimala", "saranam", "bhajan", "అయ్యప్ప", "శరణం"),
            relatedIds = listOf("sloka_asato_ma", "bhajan_sai_namasmarana")
        ),
        DevotionalEntry(
            id = "bhajan_sai_namasmarana",
            category = DevotionalCategory.BHAJANS,
            deity = Deity.SAI_BABA,
            titleTe = "ఓం సాయి శ్రీ సాయి జయ జయ సాయి",
            titleEn = "Om Sai Sri Sai Jaya Jaya Sai (Namasmarana)",
            originalText = "ఓం సాయి శ్రీ సాయి జయ జయ సాయి |\nశ్రద్ధ మరియు సబూరి (సహనం) — సద్భావన మార్గం ||",
            transliteration = "Om Sai Shri Sai Jaya Jaya Sai |\nShraddha & Saburi — Path of Faith and Patience ||",
            meaningTe = "భక్తి శ్రద్ధలతో, సహనంతో సాయి నామస్మరణ చేస్తూ సేవ మరియు సమానత్వాన్ని ఆచరించడం.",
            meaningEn = "Traditional communal remembrance of Sai Baba emphasizing shraddha (steadfast devotion) and saburi (patient perseverance).",
            contextTe = "గురువారం సత్సంగాలలో భక్తులు సామూహికంగా చేసే సరళమైన నామసంకీర్తన (కాపీరైట్ లేని సాంప్రదాయ నామం).",
            contextEn = "A simple public-domain communal namasmarana chant recited on Thursdays.",
            sourceAttribution = "Traditional Community Devotional Chant (Public Domain)",
            keywords = listOf("sai baba", "shirdi", "shraddha", "saburi", "bhajan", "సాయిబాబా", "భజన"),
            relatedIds = listOf("bhajan_ayyappa_saranam", "sloka_guru_brahma")
        ),

        // 7. Harathi
        DevotionalEntry(
            id = "harathi_karpura_gauram",
            category = DevotionalCategory.HARATHI,
            deity = Deity.SHIVA,
            titleTe = "కర్పూర గౌరం కరుణావతారం",
            titleEn = "Karpura Gauram Karunavataram",
            originalText = "కర్పూర గౌరం కరుణావతారం సంసార సారం భుజగేంద్రహారమ్ |\nసదా వసంతం హృదయారవిందే భవం భవానీ సహితం నమామి ||",
            transliteration = "Karpura Gauram Karunavataram Sansara Saram Bhujagendraharam |\nSada Vasantam Hridayaravinde Bhavam Bhavani Sahitam Namami ||",
            meaningTe = "కర్పూరం వలె నిర్మలుడైన, కరుణకు ప్రతిరూపమైన, భక్తుల హృదయ కమలంలో నిరంతరం వసించే పరమశివునికి భవానీ దేవితో కలిసి నమస్కారములు.",
            meaningEn = "Pure like camphor, embodiment of compassion, ever abiding in the lotus of the heart — I bow to Lord Shiva together with Goddess Bhavani.",
            contextTe = "హారతి ఇచ్చే సమయంలో మరియు పూజ ముగింపులో సర్వదేవతల స్మరణతో పఠించే ప్రసిద్ధ మంగళ శ్లోకం.",
            contextEn = "Traditionally chanted while offering camphor harathi at the culmination of worship.",
            sourceAttribution = "Traditional Harathi Invocation / Yajurveda Tradition (Public Domain)",
            keywords = listOf("harathi", "aarti", "karpura", "shiva", "bhavani", "హారతి", "కర్పూర"),
            relatedIds = listOf("sloka_deepam_shubham", "sloka_shiva_kshamapana")
        ),

        // 8. Devotional Stories (Original concise bilingual retellings)
        DevotionalEntry(
            id = "story_ganesha_pradakshina",
            category = DevotionalCategory.STORIES,
            deity = Deity.GANESHA,
            titleTe = "వినాయకుని తల్లిదండ్రుల ప్రదక్షిణ",
            titleEn = "Ganesha's Sacred Circumambulation",
            originalText = "ఒకనాడు కైలాసంలో శివపార్వతులు ముల్లోకాలను ఎవరు ముందుగా చుట్టి వస్తారో వారే ప్రథమ పూజకు అర్హులని తెలిపారు. కుమారస్వామి తన నెమలి వాహనంపై విశ్వమంతా ప్రయాణించగా, వినాయకుడు మాత్రం తన తల్లిదండ్రులే సమస్త విశ్వమని భావించి భక్తితో వారి చుట్టూ మూడు ప్రదక్షిణలు చేశాడు.\n\nభక్తి, వినయం మరియు తల్లిదండ్రుల పట్ల గౌరవమే నిజమైన జ్ఞానమని పరమశివుడు ఆనందించి వినాయకునికి ప్రథమ పూజ గౌరవాన్ని అనుగ్రహించాడు.",
            transliteration = "Retold in Telugu & English from the Shiva Purana tradition.",
            meaningTe = "సందేశం: తల్లిదండ్రులను మరియు గురువులను గౌరవించడం సమస్త పుణ్యక్షేత్ర దర్శనంతో సమానమని ఈ కథ బోధిస్తుంది.",
            meaningEn = "Once at Kailasa, Shiva and Parvati invited their sons to circle the universe. While Kartikeya flew across the worlds on his peacock, Ganesha calmly folded his hands and circled his parents three times, recognizing them as his entire cosmos. Moved by his humility and wisdom, Shiva blessed Ganesha to be honored first before all sacred undertakings. Takeaway: Reverence for parents and elders is the heart of living dharma.",
            contextTe = "పిల్లలకు మరియు కుటుంబాలకు తల్లిదండ్రుల గౌరవాన్ని, వినయాన్ని తెలియజేసే ప్రసిద్ధ పురాణ కథ.",
            contextEn = "An original concise retelling inspired by the Shiva Purana tradition celebrating humility and filial devotion.",
            sourceAttribution = "Adapted from Shiva Purana (Original Concise Retelling, Public Domain)",
            keywords = listOf("story", "ganesha", "kartikeya", "parents", "shiva purana", "కథ", "వినాయకుడు"),
            relatedIds = listOf("sloka_ganesha_shuklambaradharam", "sloka_guru_brahma")
        ),
        DevotionalEntry(
            id = "story_shabari_devotion",
            category = DevotionalCategory.STORIES,
            deity = Deity.VENKATESWARA,
            titleTe = "శబరి నిర్మల భక్తి",
            titleEn = "Shabari's Pure Devotion",
            originalText = "తన గురువైన మతంగ మహర్షి మాటలపై అపారమైన విశ్వాసంతో శబరి ప్రతిరోజూ ఆశ్రమాన్ని శుభ్రం చేసి, శ్రీరాముని రాక కోసం ఎదురుచూస్తూ తీయని అడవి పండ్లను సేకరించింది.\n\nశ్రీరాముడు మరియు లక్ష్మణుడు ఆశ్రమానికి చేరినప్పుడు ఆడంబరాల కన్నా ఆమె నిర్మలమైన ప్రేమను, ఓర్పును స్వీకరించాడు. ఆడంబరం లేని హృదయపూర్వక భక్తికే భగవంతుడు ఎల్లప్పుడూ సన్నిహితంగా ఉంటాడని ఈ కథ తెలుపుతుంది.",
            transliteration = "Retold in Telugu & English from Valmiki Ramayana (Aranya Kanda).",
            meaningTe = "సందేశం: పెద్ద సంపదలు లేదా ఆడంబరాలు కాదు, స్వచ్ఛమైన ప్రేమ మరియు సహనమే నిజమైన భక్తి.",
            meaningEn = "Guided by her teacher Sage Matanga's promise, Shabari tended her modest forest hermitage each day with quiet patience, gathering sweet berries in hopeful anticipation of Rama. When Rama and Lakshmana arrived, they honored her sincerity above any grand ritual. Takeaway: True devotion rests on humility, patience, and an open heart rather than outward grandeur.",
            contextTe = "వాల్మీకి రామాయణ అరణ్యకాండలోని ఆదర్శ భక్తి కథ.",
            contextEn = "An original concise retelling inspired by Aranya Kanda of Valmiki Ramayana.",
            sourceAttribution = "Adapted from Valmiki Ramayana, Aranya Kanda (Original Retelling, Public Domain)",
            keywords = listOf("story", "shabari", "rama", "ramayana", "bhakti", "కథ", "శబరి", "రామాయణం"),
            relatedIds = listOf("suprabhatam_kausalya", "stotram_hanuman_buddhirbalam")
        ),
        DevotionalEntry(
            id = "story_gurukula_humility",
            category = DevotionalCategory.STORIES,
            deity = Deity.SARASWATI,
            titleTe = "వినయంతోనే నిజమైన విద్య",
            titleEn = "Humility as the Door to Wisdom",
            originalText = "ప్రాచీన గురుకుల సంప్రదాయంలో ఒక శిష్యుడు ఎన్నో శాస్త్రాలు చదివినప్పటికీ తనకు అన్నీ తెలుసనే గర్వంతో ఉన్నాడు. గురువు ఒక నిండు కుండను చూపి, 'ఇందులో మరొక చుక్క నీరు కూడా పట్టదు; ఖాళీగా ఉన్నప్పుడే కొత్త నీటిని నింపగలం' అని బోధించాడు.\n\nఆ మాటతో శిష్యుడు వినయాన్ని అలవరచుకొని, జ్ఞాన సముపార్జన నిరంతర ప్రయాణమని గ్రహించాడు.",
            transliteration = "Original concise reflection inspired by classical Gurukula wisdom.",
            meaningTe = "సందేశం: గర్వం నేర్చుకునే తలుపును మూసేస్తుంది; వినయం కొత్త జ్ఞానానికి స్వాగతం పలుకుతుంది.",
            meaningEn = "In a traditional Gurukula tale, a proud student believed he had mastered every scripture. His teacher filled a vessel to the brim and gently explained that nothing more enters a cup already full of pride. Understanding the lesson, the student embraced humility and approached learning anew each day. Takeaway: A humble, curious mind grows deepest in wisdom.",
            contextTe = "విద్యార్థులకు మరియు ఆధ్యాత్మిక సాధకులకు నిత్య స్ఫూర్తినిచ్చే గురుకుల కథ.",
            contextEn = "An original concise parable reflecting classical Gurukula teachings on humility.",
            sourceAttribution = "Traditional Gurukula Wisdom Parable (Original Retelling, Public Domain)",
            keywords = listOf("story", "saraswati", "guru", "humility", "wisdom", "కథ", "విద్య", "వినయం"),
            relatedIds = listOf("sloka_saraswati_namastubhyam", "sloka_guru_brahma")
        )
    )

    private val entriesById: Map<String, DevotionalEntry> = entries.associateBy { it.id }

    fun getById(id: String): DevotionalEntry? = entriesById[id]

    /** Returns classification metadata distinguishing complete verses, excerpts, and retellings. */
    fun textTypeFor(entry: DevotionalEntry): DevotionalTextType = when {
        entry.category == DevotionalCategory.STORIES -> DevotionalTextType.ORIGINAL_RETELLING
        entry.sourceAttribution.contains("Original Retelling", ignoreCase = true) ->
            DevotionalTextType.ORIGINAL_RETELLING
        entry.id in COMPLETE_SHORT_SLOKA_IDS -> DevotionalTextType.COMPLETE_TEXT
        else -> DevotionalTextType.EXCERPT
    }

    /** Evidence-based verification status for each catalog record. */
    fun verificationStatusFor(entry: DevotionalEntry): VerificationStatus = when {
        entry.category == DevotionalCategory.STORIES -> VerificationStatus.EDITORIAL_SUMMARY
        entry.id in SOURCE_REFERENCED_TRADITIONAL_IDS -> VerificationStatus.TRADITIONAL_SOURCE_REVIEWED
        else -> VerificationStatus.PENDING_REVIEW
    }

    private val COMPLETE_SHORT_SLOKA_IDS = setOf(
        "sloka_ganesha_shuklambaradharam",
        "sloka_ganesha_vakratunda",
        "sloka_guru_brahma",
        "sloka_saraswati_namastubhyam",
        "sloka_deepam_shubham",
        "sloka_durga_sarvamangala",
        "sloka_asato_ma",
        "mantra_gayatri",
        "mantra_mrityunjaya",
        "mantra_shiva_panchakshara",
        "mantra_vishnu_ashtakshara",
        "harathi_karpura_gauram"
    )

    private val SOURCE_REFERENCED_TRADITIONAL_IDS = setOf(
        "sloka_guru_brahma",
        "sloka_lakshmi_namastestu",
        "sloka_durga_sarvamangala",
        "sloka_asato_ma",
        "mantra_gayatri",
        "mantra_mrityunjaya",
        "mantra_shiva_panchakshara",
        "mantra_vishnu_ashtakshara",
        "suprabhatam_ramayana_kausalya",
        "ashtottara_ganesha_dwadasa",
        "harathi_karpura_gauram"
    )

    /**
     * Deterministic offline daily devotional selection by date (zero network / Gemini calls).
     */
    fun dailyEntryFor(date: LocalDate): DevotionalEntry {
        val index = Math.floorMod(date.toEpochDay(), entries.size.toLong()).toInt()
        return entries[index]
    }

    fun relatedEntries(entry: DevotionalEntry): List<DevotionalEntry> =
        entry.relatedIds.mapNotNull { entriesById[it] }

    fun search(
        query: String = "",
        category: DevotionalCategory? = null,
        deity: Deity? = null,
        favoritesOnly: Boolean = false,
        favoriteIds: Set<String> = emptySet(),
        recentIds: List<String>? = null
    ): List<DevotionalEntry> {
        val base = if (recentIds != null) {
            recentIds.mapNotNull { entriesById[it] }
        } else {
            entries
        }
        val normalized = normalizeForSearch(query)
        return base.filter { entry ->
            val matchesCategory = category == null || entry.category == category
            val matchesDeity = deity == null || entry.deity == deity
            val matchesFavorite = !favoritesOnly || favoriteIds.contains(entry.id)
            val matchesQuery = normalized.isEmpty() ||
                normalizeForSearch(entry.titleTe).contains(normalized) ||
                normalizeForSearch(entry.titleEn).contains(normalized) ||
                normalizeForSearch(entry.originalText).contains(normalized) ||
                normalizeForSearch(entry.transliteration).contains(normalized) ||
                normalizeForSearch(entry.meaningTe).contains(normalized) ||
                normalizeForSearch(entry.meaningEn).contains(normalized) ||
                normalizeForSearch(entry.deity.nameTe).contains(normalized) ||
                normalizeForSearch(entry.deity.nameEn).contains(normalized) ||
                normalizeForSearch(entry.category.titleTe).contains(normalized) ||
                normalizeForSearch(entry.category.titleEn).contains(normalized) ||
                entry.keywords.any { normalizeForSearch(it).contains(normalized) }
            matchesCategory && matchesDeity && matchesFavorite && matchesQuery
        }
    }

    /**
     * Validates catalog integrity: unique IDs, required bilingual fields, source attribution,
     * valid related references, no unauthorized/insecure audio URLs, and no exaggerated claims.
     */
    fun validateCatalog(): List<String> {
        val errors = mutableListOf<String>()
        val seenIds = mutableSetOf<String>()
        val disallowedClaimRegex = Regex(
            "(guaranteed cure|cures cancer|guaranteed wealth|instant riches|100% miracle)",
            RegexOption.IGNORE_CASE
        )

        entries.forEach { e ->
            if (e.id.isBlank()) errors.add("Blank id found")
            if (!seenIds.add(e.id)) errors.add("Duplicate id: ${e.id}")
            if (e.titleTe.isBlank() || e.titleEn.isBlank()) errors.add("Missing bilingual title: ${e.id}")
            if (e.originalText.isBlank()) errors.add("Missing originalText: ${e.id}")
            if (e.meaningTe.isBlank() || e.meaningEn.isBlank()) errors.add("Missing bilingual meaning: ${e.id}")
            if (e.sourceAttribution.isBlank()) errors.add("Missing sourceAttribution: ${e.id}")
            if (e.license.isBlank()) errors.add("Missing license: ${e.id}")
            e.relatedIds.forEach { rel ->
                if (!entriesById.containsKey(rel)) errors.add("Broken relatedId '$rel' in ${e.id}")
                if (rel == e.id) errors.add("Self-referential relatedId in ${e.id}")
            }
            e.audioMeta?.audioUrl?.let { url ->
                if (!url.trim().startsWith("https://", ignoreCase = true)) {
                    errors.add("Non-HTTPS audio URL in ${e.id}")
                }
                if (e.audioMeta.isAuthorized.not()) {
                    errors.add("Unauthorized audio URL present in ${e.id}")
                }
            }
            val combined = "${e.meaningEn} ${e.contextEn}"
            if (disallowedClaimRegex.containsMatchIn(combined)) {
                errors.add("Disallowed guarantee/medical claim in ${e.id}")
            }
        }
        return errors
    }
}
