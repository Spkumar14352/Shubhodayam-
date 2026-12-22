package com.example.data.pooja

import com.example.data.devotional.DevotionalCatalog
import com.example.data.devotional.VerificationStatus

/**
 * Offline informational catalog of traditional Telugu Vrathams & cultural observances.
 * Strictly presented as cultural and spiritual information — never medical advice.
 */
object VrathamCatalog {
    const val CATALOG_VERSION = "1.0.0"

    val entries: List<VrathamEntry> = listOf(
        VrathamEntry(
            id = "vratham_ekadashi",
            titleTe = "ఏకాదశి",
            titleEn = "Ekadashi",
            deityLabelTe = "శ్రీ మహావిష్ణువు",
            deityLabelEn = "Lord Vishnu",
            purposeTe = "ప్రతి పక్షంలోని పదకొండవ తిథిని ప్రశాంతమైన భగవత్ స్మరణకు, ఆత్మ పరిశీలనకు కేటాయించే సంప్రదాయం.",
            purposeEn = "The eleventh lunar day of each fortnight traditionally set aside for quiet devotion, reflection, and simplicity.",
            culturalSignificanceTe = "తెలుగు రాష్ట్రాల్లో ఉత్తాన ఏకాదశి మరియు వైకుంఠ ఏకాదశి అత్యంత ప్రాముఖ్యత కలిగినవి.",
            culturalSignificanceEn = "Utthana Ekadashi and Vaikunta (Mukkoti) Ekadashi are especially prominent in Andhra Pradesh and Telangana temples.",
            observanceInfoTe = "భక్తులు తమ ఆరోగ్యం మరియు కుటుంబ సంప్రదాయాన్ని బట్టి తేలికపాటి సాత్వికాహారం, ఫలాలు లేదా భక్తి స్మరణతో ఆచరిస్తారు.",
            observanceInfoEn = "Devotees choose observances suited to their health — commonly light satvik meals, fruit, prayer, and Vishnu chanting.",
            linkedDevotionalIds = listOf("mantra_vishnu_narayana"),
            linkedPoojaId = "pooja_vishnu",
            sourceAttribution = "Traditional Telugu Amanta Calendar Observance (Editorial Summary)"
        ),
        VrathamEntry(
            id = "vratham_pradosham",
            titleTe = "ప్రదోష వ్రతం",
            titleEn = "Pradosham",
            deityLabelTe = "శ్రీ శివుడు",
            deityLabelEn = "Lord Shiva",
            purposeTe = "త్రయోదశి నాటి సాయంత్ర సంధ్యా సమయాన్ని (ప్రదోష కాలం) శివారాధనకు కేటాయించే ఆచరణ.",
            purposeEn = "Twilight observance on Trayodashi (thirteenth lunar day) dedicated to quiet contemplation of Lord Shiva.",
            culturalSignificanceTe = "శివాలయాలలో సాయంత్రం దీపారాధన, నంది అభిషేకం మరియు భజనలతో ప్రదోషం జరుపుకుంటారు.",
            culturalSignificanceEn = "Shiva temples mark Pradosham with evening lamp lighting, prayers, and devotional hymns.",
            observanceInfoTe = "సాయంత్రం దీపం వెలిగించి శివ పంచాక్షరి మంత్రాన్ని శాంతంగా పఠించవచ్చు.",
            observanceInfoEn = "Many families light an evening lamp at home and recite the Shiva Panchakshara mantra.",
            linkedDevotionalIds = listOf("mantra_shiva_panchakshara", "sloka_shiva_kshamapana"),
            linkedPoojaId = "pooja_shiva",
            sourceAttribution = "Traditional Shaiva Twilight Observance (Editorial Summary)"
        ),
        VrathamEntry(
            id = "vratham_sankashti",
            titleTe = "సంకష్టహర చతుర్థి",
            titleEn = "Sankashti Chaturthi",
            deityLabelTe = "శ్రీ వినాయకుడు",
            deityLabelEn = "Lord Ganesha",
            purposeTe = "ప్రతి మాసంలోని కృష్ణ పక్ష చవితిని వినాయకుడి స్మరణకు, మనో ధైర్యానికి కేటాయించే ఆచరణ.",
            purposeEn = "Monthly Krishna Paksha fourth lunar day dedicated to Lord Ganesha, calm focus, and overcoming obstacles.",
            culturalSignificanceTe = "సాయంత్రం చంద్రోదయం వేళ గణపతి ప్రార్థన చేయడం అనేక కుటుంబాల ఆనవాయితీ.",
            culturalSignificanceEn = "Evening prayers to Lord Ganesha around moonrise are observed across many Telugu households.",
            observanceInfoTe = "వినాయకుని ద్వాదశ నామావళి పఠనం మరియు సరళ దీపారాధన చేయవచ్చు.",
            observanceInfoEn = "Families recite Ganesha's twelve names and offer a simple evening prayer suited to daily schedules.",
            linkedDevotionalIds = listOf("sloka_ganesha_shuklambaradharam", "ashtottara_ganesha_dwadasa"),
            linkedPoojaId = "pooja_ganesh",
            sourceAttribution = "Traditional Amanta Calendar Observance (Editorial Summary)"
        ),
        VrathamEntry(
            id = "vratham_pournami",
            titleTe = "పౌర్ణమి",
            titleEn = "Pournami (Full Moon)",
            deityLabelTe = "సకల దైవతలు",
            deityLabelEn = "Universal Devotion",
            purposeTe = "పూర్ణ చంద్రుని వెలుగులో కృతజ్ఞత, ధ్యానం మరియు సత్యనారాయణ లేదా లక్ష్మీ ఆరాధనకు అనువైన దినం.",
            purposeEn = "Full moon observance associated with gratitude, evening prayer, and Satyanarayana or Lakshmi worship.",
            culturalSignificanceTe = "కార్తీక పౌర్ణమి, గురు పౌర్ణమి మరియు శ్రావణ పౌర్ణమి విశేషంగా జరుపుకుంటారు.",
            culturalSignificanceEn = "Karthika Pournami, Guru Purnima, and Shravana Pournami hold deep cultural prominence.",
            observanceInfoTe = "సాయంత్రం దీపారాధన, స్తోత్ర పారాయణం మరియు కుటుంబంతో కలిసి ప్రశాంత ప్రార్థన.",
            observanceInfoEn = "Light an evening lamp, share a brief family prayer, or read devotional texts calmly.",
            linkedDevotionalIds = listOf("sloka_deepam_shubham", "sloka_guru_brahma"),
            linkedPoojaId = "pooja_satyanarayana",
            sourceAttribution = "Traditional Telugu Lunar Calendar Observance (Editorial Summary)"
        ),
        VrathamEntry(
            id = "vratham_amavasya",
            titleTe = "అమావాస్య",
            titleEn = "Amavasya (New Moon)",
            deityLabelTe = "పితృదేవతలు & సద్గురువులు",
            deityLabelEn = "Ancestral Remembrance",
            purposeTe = "పూర్వీకులను కృతజ్ఞతతో స్మరించుకునే మరియు నిశ్శబ్ద ధ్యానానికి కేటాయించే సంప్రదాయ దినం.",
            purposeEn = "New moon day traditionally dedicated to grateful remembrance of ancestors and quiet inner reflection.",
            culturalSignificanceTe = "దీపావళి (ఆశ్వయుజ అమావాస్య) మరియు కార్తీక అమావాస్య విశేషమైన సాంస్కృతిక దినాలు.",
            culturalSignificanceEn = "Deepavali and Karthika Amavasya are prominent annual observances.",
            observanceInfoTe = "ఇంట్లో దీపం వెలిగించి పూర్వీకుల పట్ల కృతజ్ఞత వ్యక్తం చేయడం, దానధర్మాలు చేయడం సాధారణ సంప్రదాయం.",
            observanceInfoEn = "Simple lamp lighting, grateful remembrance of elders, and charitable acts are common customs.",
            linkedDevotionalIds = listOf("sloka_asato_ma"),
            linkedPoojaId = "pooja_deepa_aradhana",
            sourceAttribution = "Traditional Cultural Remembrance Summary"
        ),
        VrathamEntry(
            id = "vratham_somavaram",
            titleTe = "సోమవార వ్రతం",
            titleEn = "Somavara Vratham",
            deityLabelTe = "శ్రీ శివుడు",
            deityLabelEn = "Lord Shiva",
            purposeTe = "సోమవారాన్ని శివారాధనకు, శాంతి మరియు దయ విలువల స్మరణకు కేటాయించే ఆచరణ.",
            purposeEn = "Monday devotional practice dedicated to Lord Shiva, calm reflection, and kindness.",
            culturalSignificanceTe = "ముఖ్యంగా కార్తీక సోమవారాలలో శివాలయాలలో భక్తులు దీపారాధన మరియు అభిషేకాలు నిర్వహిస్తారు.",
            culturalSignificanceEn = "Karthika Mondays are especially vibrant across Telugu Shiva temples with evening lamps.",
            observanceInfoTe = "మీ ఆరోగ్యానికి సరిపడేలా తేలికపాటి భోజనం లేదా సాధారణ ప్రార్థనతో ఆచరించండి.",
            observanceInfoEn = "Observe comfortably according to personal health with light meals, prayer, or evening lamp lighting.",
            linkedDevotionalIds = listOf("mantra_shiva_panchakshara", "mantra_maha_mrityunjaya"),
            linkedPoojaId = "pooja_shiva",
            sourceAttribution = "Traditional Telugu Household Observance (Editorial Summary)"
        ),
        VrathamEntry(
            id = "vratham_varalakshmi",
            titleTe = "వరలక్ష్మీ వ్రతం",
            titleEn = "Varalakshmi Vratham",
            deityLabelTe = "శ్రీ మహాలక్ష్మి",
            deityLabelEn = "Goddess Lakshmi",
            purposeTe = "శ్రావణ పౌర్ణమి ముందు వచ్చే శుక్రవారం కుటుంబ సౌభాగ్యం, సామరస్యం కోసం జరుపుకునే సాంస్కృతిక వ్రతం.",
            purposeEn = "Observed on the Friday preceding Shravana Purnima celebrating family harmony, hospitality, and gratitude.",
            culturalSignificanceTe = "ఆంధ్రప్రదేశ్ మరియు తెలంగాణలో బంధుమిత్రులకు తాంబూలం ఇచ్చి సత్కరించే ప్రసిద్ధ శ్రావణ పండుగ.",
            culturalSignificanceEn = "A cherished Shravana observance across Andhra and Telangana featuring Kalasha decoration and community sharing.",
            observanceInfoTe = "కలశ అలంకరణ, మహాలక్ష్మీ స్తోత్ర పారాయణం మరియు పండుగ వంటల నైవేద్యం కుటుంబ ఆనవాయితీ.",
            observanceInfoEn = "Decorating the Kalasha, reciting Mahalakshmi prayers, and welcoming neighbors with sweets.",
            linkedDevotionalIds = listOf("sloka_lakshmi_namastestu", "sloka_deepam_shubham"),
            linkedPoojaId = "pooja_lakshmi",
            sourceAttribution = "Traditional Shravana Household Observance (Editorial Summary)"
        ),
        VrathamEntry(
            id = "vratham_karthika",
            titleTe = "కార్తీక మాస ఆచరణలు",
            titleEn = "Karthika Masam Observances",
            deityLabelTe = "శివకేశవులు",
            deityLabelEn = "Lord Shiva & Lord Vishnu",
            purposeTe = "దీపారాధన, ప్రకృతి స్మరణ మరియు దానధర్మాలతో కూడిన పవిత్ర నెలవారీ సాంప్రదాయ ఆచరణ.",
            purposeEn = "Month-long Telugu cultural observance highlighting lamp lighting, gratitude toward nature, and charity.",
            culturalSignificanceTe = "వనభోజనాలు, ఆకాశ దీపం, కార్తీక పౌర్ణమి మరియు పోలి స్వర్గం తెలుగు సంస్కృతిలో విశిష్టమైనవి.",
            culturalSignificanceEn = "Vanabhojanalu (community picnics under trees), 365-wick lamps, and Poli Swargam define the season.",
            observanceInfoTe = "ప్రతిరోజూ ఉదయం లేదా సాయంత్రం దీపం వెలిగించి, మీ సౌకర్యం ప్రకారం దానధర్మాలు చేయవచ్చు.",
            observanceInfoEn = "Simple daily lamp lighting and community sharing fit seamlessly into modern routines.",
            linkedDevotionalIds = listOf("sloka_deepam_shubham", "mantra_shiva_panchakshara"),
            linkedPoojaId = "pooja_deepa_aradhana",
            sourceAttribution = "Traditional Telugu Karthika Observances (Editorial Summary)"
        ),
        VrathamEntry(
            id = "vratham_satyanarayana",
            titleTe = "శ్రీ సత్యనారాయణ వ్రతం",
            titleEn = "Satyanarayana Vratham",
            deityLabelTe = "శ్రీ మహావిష్ణువు",
            deityLabelEn = "Lord Vishnu",
            purposeTe = "సత్యం, కృతజ్ఞత మరియు కుటుంబ ఐక్యతను గుర్తుచేసే సంప్రదాయ గృహ వ్రతం.",
            purposeEn = "A family observance centered on truthfulness, gratitude, and hospitality on milestones or Purnima.",
            culturalSignificanceTe = "గృహప్రవేశం, వివాహం వంటి శుభ సందర్భాలలో మరియు అన్నవరం క్షేత్ర సంప్రదాయంలో ప్రసిద్ధి.",
            culturalSignificanceEn = "Widely performed at home milestones and revered at Annavaram in Andhra Pradesh.",
            observanceInfoTe = "సంపూర్ణ వ్రత కల్పం కోసం కుటుంబ పురోహితులు లేదా ప్రామాణిక ముద్రిత గ్రంథాన్ని అనుసరించండి.",
            observanceInfoEn = "Consult your family purohit or traditional printed Vratha Kalpam for full ceremonial steps.",
            linkedDevotionalIds = listOf("mantra_vishnu_narayana", "sloka_ganesha_shuklambaradharam"),
            linkedPoojaId = "pooja_satyanarayana",
            sourceAttribution = "Introductory Cultural Reference — Consult family tradition for ritual specifics"
        ),
        VrathamEntry(
            id = "vratham_ayyappa",
            titleTe = "శ్రీ అయ్యప్ప ఆధ్యాత్మిక ఆచరణ",
            titleEn = "Ayyappa Spiritual Observance",
            deityLabelTe = "శ్రీ అయ్యప్పస్వామి",
            deityLabelEn = "Lord Ayyappa",
            purposeTe = "స్వీయ క్రమశిక్షణ, వినయం, సహనం మరియు సమభావాలను పెంపొందించుకునే ఆధ్యాత్మిక సంప్రదాయం.",
            purposeEn = "Spiritual tradition emphasizing self-discipline, humility, simplicity, and mutual respect.",
            culturalSignificanceTe = "కార్తీక, మార్గశిర మాసాలలో అయ్యప్ప భజనలు మరియు గురుస్వామి మార్గదర్శకత్వంలో శబరిమల యాత్రా సంప్రదాయం.",
            culturalSignificanceEn = "Observed in Karthika and Margashira months with community bhajans and guidance from experienced Guruswamis.",
            observanceInfoTe = "ఏ దీక్ష అయినా ఆరోగ్య స్థితికి అనుగుణంగా, అనుభవజ్ఞులైన గురుస్వామి లేదా వైద్యుల సూచనతో సురక్షితంగా ఆచరించండి.",
            observanceInfoEn = "Approach any extended observance thoughtfully based on personal health and guidance from experienced Guruswamis.",
            linkedDevotionalIds = listOf("bhajan_ayyappa_saranam", "sloka_asato_ma"),
            linkedPoojaId = "pooja_ayyappa",
            sourceAttribution = "Traditional South Indian Devotional Practice (Editorial Summary)"
        )
    )

    private val byId: Map<String, VrathamEntry> = entries.associateBy { it.id }

    fun getById(id: String): VrathamEntry? = byId[id]

    fun validateCatalog(): List<String> {
        val errors = mutableListOf<String>()
        val seenIds = mutableSetOf<String>()
        val disallowed = Regex(
            "(guaranteed cure|guaranteed wealth|guaranteed fertility|skip meals|dehydrat|calorie limit)",
            RegexOption.IGNORE_CASE
        )
        entries.forEach { v ->
            if (!seenIds.add(v.id)) errors.add("Duplicate vratham id: ${v.id}")
            if (v.titleTe.isBlank() || v.titleEn.isBlank()) errors.add("Missing bilingual title: ${v.id}")
            if (v.wellnessNoteEn.isBlank() || v.wellnessNoteTe.isBlank()) errors.add("Missing wellness note: ${v.id}")
            v.linkedDevotionalIds.forEach { dId ->
                if (DevotionalCatalog.getById(dId) == null) errors.add("Broken devotional ref '$dId' in ${v.id}")
            }
            if (v.linkedPoojaId != null && PoojaCatalog.getById(v.linkedPoojaId) == null) {
                errors.add("Broken pooja ref '${v.linkedPoojaId}' in ${v.id}")
            }
            val body = "${v.purposeEn} ${v.culturalSignificanceEn} ${v.observanceInfoEn}"
            if (disallowed.containsMatchIn(body)) errors.add("Disallowed medical/guarantee claim in ${v.id}")
        }
        return errors
    }
}
