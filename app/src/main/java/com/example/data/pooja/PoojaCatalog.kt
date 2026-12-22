package com.example.data.pooja

import com.example.data.devotional.Deity
import com.example.data.devotional.DevotionalCatalog
import com.example.data.devotional.VerificationStatus
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Offline-first curated catalog of 14 traditional Telugu household Pooja Vidhanam guides.
 *
 * Guidelines strictly observed:
 * - Zero fabricated mantras or universal-mandate claims; respects regional/family traditions.
 * - Complex rituals are explicitly labeled as Introductory Guides with preparation checklists.
 * - Zero medical, financial, fertility, or supernatural guarantee claims.
 */
object PoojaCatalog {
    const val CATALOG_VERSION = "1.0.0"

    private fun commonBasicSamagri(): List<SamagriItem> = listOf(
        SamagriItem("turmeric", "పసుపు", "Turmeric", isRequired = true),
        SamagriItem("kumkum", "కుంకుమ", "Kumkum", isRequired = true),
        SamagriItem("flowers", "తాజా పుష్పాలు", "Fresh flowers", isRequired = true),
        SamagriItem("lamp_oil", "దీపం & నూనె / నెయ్యి", "Lamp & oil/ghee", isRequired = true),
        SamagriItem("wicks", "పత్తి వత్తులు", "Cotton wicks", isRequired = true),
        SamagriItem("incense", "అగరుబత్తీలు / ధూపం", "Incense sticks", isRequired = false),
        SamagriItem("camphor", "కర్పూరం", "Camphor", isRequired = false),
        SamagriItem("water_kalash", "నీటి కలశం / గిన్నె", "Clean water vessel", isRequired = true),
        SamagriItem("fruits", "పండ్లు (నైవేద్యం)", "Fruits for offering", isRequired = false),
        SamagriItem("coconut", "కొబ్బరికాయ", "Coconut", isRequired = false)
    )

    private fun standardSimpleSteps(
        deityFocusTe: String,
        deityFocusEn: String,
        mainDevotionalId: String?
    ): List<PoojaStep> = listOf(
        PoojaStep(
            stepNumber = 1,
            titleTe = "శుభ్రత & ఆచమనం",
            titleEn = "Clean Space & Achamanam",
            instructionTe = "పూజా స్థలాన్ని శుభ్రపరిచి, ప్రశాంతమైన మనస్సుతో కూర్చుని, మీ కుటుంబ సంప్రదాయం ప్రకారం ఆచమనం చేసి శుభ ఆరంభం చేయండి.",
            instructionEn = "Clean the prayer area, sit comfortably with a calm mind, and begin with water purification (Achamanam) per your family custom."
        ),
        PoojaStep(
            stepNumber = 2,
            titleTe = "దీపారాధన",
            titleEn = "Lighting the Lamp",
            instructionTe = "దీపానికి పసుపు, కుంకుమ పెట్టి, నూనె లేదా ఆవు నెయ్యి పోసి వత్తిని వెలిగించి దీప శ్లోకాన్ని స్మరించండి.",
            instructionEn = "Apply turmeric and kumkum to the lamp, fill with sesame oil or ghee, light the wick, and recite the traditional lamp prayer.",
            linkedDevotionalId = "sloka_deepam_shubham"
        ),
        PoojaStep(
            stepNumber = 3,
            titleTe = "గణేశ ప్రార్థన",
            titleEn = "Ganesha Invocation",
            instructionTe = "ఏ పూజ అయినా ఆరంభించే ముందు విఘ్నాలు తొలగాలని శ్రీ మహాగణపతిని స్మరించండి.",
            instructionEn = "Begin by invoking Lord Ganesha to seek clarity and calm completion of your prayer.",
            linkedDevotionalId = "sloka_ganesha_shuklambaradharam"
        ),
        PoojaStep(
            stepNumber = 4,
            titleTe = "ప్రధాన ధ్యానం & అర్చన",
            titleEn = "Primary Prayer & Offering",
            instructionTe = deityFocusTe,
            instructionEn = deityFocusEn,
            linkedDevotionalId = mainDevotionalId
        ),
        PoojaStep(
            stepNumber = 5,
            titleTe = "నైవేద్యం & కృతజ్ఞత",
            titleEn = "Naivedyam & Gratitude",
            instructionTe = "ఇంట్లో ఉన్న శుభ్రమైన పండ్లు, పాలు లేదా సాధారణ ప్రసాదాన్ని భక్తితో నివేదించి కుటుంబ క్షేమం కోరండి.",
            instructionEn = "Offer clean fruit, milk, or simple home-prepared food with gratitude and quiet reflection."
        ),
        PoojaStep(
            stepNumber = 6,
            titleTe = "మంగళ హారతి & ప్రార్థన",
            titleEn = "Closing Harathi",
            instructionTe = "కర్పూర లేదా దీప హారతి చూపి, కళ్ళకు అద్దుకుని, తెలిసీ తెలియని లోపాలకు క్షమాపణ కోరుతూ పూజను ముగించండి.",
            instructionEn = "Offer a gentle lamp or camphor harathi and close with a brief prayer of humility and peace.",
            linkedDevotionalId = "harathi_karpura_gauram"
        )
    )

    val entries: List<PoojaEntry> = listOf(
        PoojaEntry(
            id = "pooja_nitya",
            titleTe = "నిత్య పూజ",
            titleEn = "Nitya Pooja",
            deity = null,
            category = PoojaCategory.DAILY_POOJA,
            significanceTe = "ప్రతిరోజూ కొద్ది సమయం ప్రశాంతంగా దీపం వెలిగించి, ఇష్టదైవాన్ని స్మరించే సాంప్రదాయ గృహ ఆచరణ.",
            significanceEn = "A simple daily household prayer practice centered on lighting a lamp, gratitude, and calm recollection.",
            preparationMinutes = 5,
            durationLabelTe = "10–15 నిమిషాలు",
            durationLabelEn = "10–15 min",
            materials = commonBasicSamagri(),
            preparationInstructionsTe = "స్నానం అనంతరం పూజా మందిరాన్ని తుడిచి, దీపం, పుష్పాలు, నీరు సిద్ధంగా ఉంచండి.",
            preparationInstructionsEn = "After bathing, tidy the home altar and arrange the lamp, fresh flowers, and clean water.",
            steps = standardSimpleSteps(
                "మీ ఇష్టదైవ చిత్రం లేదా విగ్రహానికి పుష్పాలు సమర్పించి, గాయత్రీ లేదా గురు శ్లోకాన్ని పఠించండి.",
                "Offer fresh flowers to your family deity and recite your preferred daily prayer such as Guru or Gayatri verse.",
                "sloka_guru_brahma"
            ),
            linkedDevotionalIds = listOf("sloka_deepam_shubham", "sloka_ganesha_shuklambaradharam", "sloka_guru_brahma", "harathi_karpura_gauram"),
            closingPrayerTe = "అసతో మా సద్గమయ, తమసో మా జ్యోతిర్గమయ — అందరికీ శాంతి, శుభం కలుగుగాక.",
            closingPrayerEn = "May all beings move toward truth, clarity, and peace.",
            regionalVariationsTe = "కొందరు ఉదయం తులసి పూజతో కలిపి, మరికొందరు సాయంత్రం దీపారాధన సమయంలో నిర్వహిస్తారు.",
            regionalVariationsEn = "Families vary between morning worship, Tulasi prayer, and brief evening lamp lighting.",
            sourceAttribution = "Traditional Telugu Household Daily Prayer Practice (Editorial Summary)",
            verificationStatus = VerificationStatus.EDITORIAL_SUMMARY,
            keywords = listOf("nitya", "daily", "morning", "నిత్య పూజ", "రోజువారీ")
        ),
        PoojaEntry(
            id = "pooja_ganesh",
            titleTe = "శ్రీ గణేశ పూజ",
            titleEn = "Ganesh Pooja",
            deity = Deity.GANESHA,
            category = PoojaCategory.DEITY_SPECIFIC,
            significanceTe = "కొత్త పనులు, విద్య మరియు శుభకార్యాల ప్రారంభంలో విఘ్నాలు తొలగించే శ్రీ వినాయకుడికి చేసే పూజ.",
            significanceEn = "Worship of Lord Ganesha seeking clarity and calm beginnings in studies, work, and family occasions.",
            preparationMinutes = 10,
            durationLabelTe = "15–20 నిమిషాలు",
            durationLabelEn = "15–20 min",
            materials = commonBasicSamagri() + listOf(
                SamagriItem("durva", "గరిక / దూర్వ పత్రాలు", "Durva grass blades", isRequired = false),
                SamagriItem("jaggery", "బెల్లం / ఉండ్రాళ్ళు", "Jaggery or sweet offering", isRequired = false)
            ),
            preparationInstructionsTe = "పసుపు గణపతిని లేదా గణేశ ప్రతిమను ప్లేటుపై ఉంచి పసుపు, కుంకుమ, పుష్పాలు సిద్ధం చేయండి.",
            preparationInstructionsEn = "Place a clean Ganesha idol or turmeric cone on a plate with flowers, turmeric, and kumkum.",
            steps = standardSimpleSteps(
                "శ్రీ గణపతికి గరిక, ఎర్ర లేదా పసుపు పుష్పాలు సమర్పిస్తూ ద్వాదశ నామావళి పఠించండి.",
                "Offer fresh flowers or durva blades while gently reciting Ganesha's twelve traditional names.",
                "ashtottara_ganesha_dwadasa"
            ),
            linkedDevotionalIds = listOf("sloka_ganesha_shuklambaradharam", "sloka_ganesha_vakratunda", "ashtottara_ganesha_dwadasa"),
            closingPrayerTe = "వక్రతుండ మహాకాయ సూర్యకోటి సమప్రభ — అన్ని సత్కార్యాలలో శుభం కలుగుగాక.",
            closingPrayerEn = "May every honest endeavor proceed smoothly with serenity and wisdom.",
            regionalVariationsTe = "వినాయక చవితి నాడు తెలుగు రాష్ట్రాల్లో 21 రకాల పత్రి పూజ మరియు ఉండ్రాళ్ళ నైవేద్యం విశేషం.",
            regionalVariationsEn = "On Vinayaka Chavithi, Andhra and Telangana homes additionally offer 21 varieties of leaves (Patri) and steamed Undrallu.",
            sourceAttribution = "Traditional Ganesha Worship (Narada Purana Dwadasa Namavali reference)",
            verificationStatus = VerificationStatus.TRADITIONAL_SOURCE_REVIEWED,
            keywords = listOf("ganesh", "vinayaka", "chavithi", "వినాయక", "గణేశ")
        ),
        PoojaEntry(
            id = "pooja_shiva",
            titleTe = "శ్రీ శివ పూజ",
            titleEn = "Shiva Pooja",
            deity = Deity.SHIVA,
            category = PoojaCategory.DEITY_SPECIFIC,
            significanceTe = "సోమవారాలు, ప్రదోష కాలం మరియు కార్తీక మాసంలో పరమశివుని స్మరిస్తూ చేసే శాంతప్రదమైన ఆరాధన.",
            significanceEn = "Contemplative worship of Lord Shiva traditionally observed on Mondays, Pradosham evenings, and Karthika Masam.",
            preparationMinutes = 10,
            durationLabelTe = "15–25 నిమిషాలు",
            durationLabelEn = "15–25 min",
            materials = commonBasicSamagri() + listOf(
                SamagriItem("bilva", "మారేడు దళాలు (బిల్వపత్రం)", "Bilva leaves", isRequired = false),
                SamagriItem("vibhuti", "విభూతి / భస్మం", "Sacred ash (Vibhuti)", isRequired = false)
            ),
            preparationInstructionsTe = "శుభ్రమైన నీటితో శివలింగం లేదా చిత్రపటాన్ని శుభ్రం చేసి విభూతి, బిల్వ పత్రాలు సిద్ధం చేయండి.",
            preparationInstructionsEn = "Clean the Shiva Lingam or image gently with pure water and keep vibhuti and flowers ready.",
            steps = standardSimpleSteps(
                "పంచాక్షరి మంత్రాన్ని శాంతంగా స్మరిస్తూ నీరు లేదా పుష్పాలు, బిల్వపత్రాలు సమర్పించండి.",
                "Offer pure water, white flowers, or bilva leaves while silently or gently reciting the Panchakshara mantra.",
                "mantra_shiva_panchakshara"
            ),
            linkedDevotionalIds = listOf("mantra_shiva_panchakshara", "sloka_shiva_kshamapana", "mantra_maha_mrityunjaya"),
            closingPrayerTe = "ఓం నమః శివాయ — మనస్సున శాంతి, కరుణ నివసించుగాక.",
            closingPrayerEn = "Om Namah Shivaya — may inner calm and compassion guide our actions.",
            regionalVariationsTe = "మహా శివరాత్రి మరియు కార్తీక సోమవారాల్లో పంచామృతాభిషేకం మరియు రుద్రాభిషేకం దేవాలయ సంప్రదాయం ప్రకారం నిర్వహిస్తారు.",
            regionalVariationsEn = "During Maha Shivaratri and Karthika Mondays, families and temples follow Rudrabhishekam customs varying by sampradaya.",
            sourceAttribution = "Sri Rudram / Traditional Shaiva Worship Summary",
            verificationStatus = VerificationStatus.EDITORIAL_SUMMARY,
            keywords = listOf("shiva", "somavaram", "shivaratri", "శివ", "లింగం")
        ),
        PoojaEntry(
            id = "pooja_vishnu",
            titleTe = "శ్రీ మహావిష్ణు పూజ",
            titleEn = "Vishnu Pooja",
            deity = Deity.VISHNU,
            category = PoojaCategory.DEITY_SPECIFIC,
            significanceTe = "ఏకాదశి, గురువారాలు మరియు విశేష దినాలలో శ్రీమహావిష్ణువును తులసి దళాలతో పూజించే ఆచరణ.",
            significanceEn = "Traditional devotion to Lord Vishnu featuring Tulasi leaves, calm chanting, and gratitude.",
            preparationMinutes = 10,
            durationLabelTe = "15–20 నిమిషాలు",
            durationLabelEn = "15–20 min",
            materials = commonBasicSamagri() + listOf(
                SamagriItem("tulasi_leaves", "తులసి దళాలు", "Tulasi leaves", isRequired = false),
                SamagriItem("chandan", "గంధం", "Sandalwood paste", isRequired = false)
            ),
            preparationInstructionsTe = "శుభ్రమైన తులసి దళాలు, పుష్పాలు, గంధం మరియు నైవేద్యం సిద్ధంగా ఉంచండి.",
            preparationInstructionsEn = "Arrange fresh flowers, sandalwood paste, Tulasi leaves, and a simple offering.",
            steps = standardSimpleSteps(
                "అష్టాక్షరి మంత్ర స్మరణతో శ్రీ మహావిష్ణువుకు పుష్పాలు మరియు తులసి దళాలు సమర్పించండి.",
                "Offer flowers and Tulasi leaves while reciting the Ashtakshara invocation with steady focus.",
                "mantra_vishnu_narayana"
            ),
            linkedDevotionalIds = listOf("mantra_vishnu_narayana", "sloka_guru_brahma"),
            closingPrayerTe = "ఓం నమో నారాయణాయ — సర్వజనులకు శ్రేయస్సు కలుగుగాక.",
            closingPrayerEn = "Om Namo Narayanaya — wishing harmony and well-being to all.",
            regionalVariationsTe = "శ్రీవైష్ణవ, స్మార్త మరియు మాధ్వ గృహ సంప్రదాయాలలో తీర్థ ప్రసాద విధానం స్వల్పంగా మారుతుంది.",
            regionalVariationsEn = "Offering sequences vary modestly across Smarta, Sri Vaishnava, and Madhva family traditions.",
            sourceAttribution = "Narayana Upanishad Ashtakshara / Traditional Vaishnava Practice",
            verificationStatus = VerificationStatus.EDITORIAL_SUMMARY,
            keywords = listOf("vishnu", "narayana", "ekadashi", "విష్ణు", "తులసి")
        ),
        PoojaEntry(
            id = "pooja_venkateswara",
            titleTe = "శ్రీ వేంకటేశ్వర స్వామి పూజ",
            titleEn = "Venkateswara Swamy Pooja",
            deity = Deity.VENKATESWARA,
            category = PoojaCategory.DEITY_SPECIFIC,
            significanceTe = "తెలుగు ఇళ్లలో ముఖ్యంగా శనివారాలు నిర్వహించే తిరుమల శ్రీవారి భక్తిపూర్వక ఆరాధన.",
            significanceEn = "Devotional household worship of Lord Venkateswara, widely practiced on Saturdays across Andhra Pradesh and Telangana.",
            preparationMinutes = 10,
            durationLabelTe = "15–25 నిమిషాలు",
            durationLabelEn = "15–25 min",
            materials = commonBasicSamagri() + listOf(
                SamagriItem("tulasi_leaves", "తులసి దళాలు", "Tulasi leaves", isRequired = false),
                SamagriItem("pachha_karpooram", "పచ్చ కర్పూరం (ఐచ్ఛికం)", "Edible camphor (optional)", isRequired = false)
            ),
            preparationInstructionsTe = "శనివారం ఉదయం పూజా స్థలాన్ని శుభ్రం చేసి, శ్రీవారి చిత్రానికి గంధం, పుష్పాలు సిద్ధం చేయండి.",
            preparationInstructionsEn = "Clean the shrine, prepare fresh flowers, Tulasi leaves, and a ghee or sesame-oil lamp.",
            steps = standardSimpleSteps(
                "శ్రీ వేంకటేశ్వర మంగళాశాసనం మరియు సుప్రభాత శ్లోకాన్ని భక్తితో పఠించండి.",
                "Recite the traditional Sri Venkatesa Mangalasasanam and Suprabhatam lines with quiet devotion.",
                "stotram_venkateswara_dhyana"
            ),
            linkedDevotionalIds = listOf("stotram_venkateswara_dhyana", "suprabhatam_kausalya", "mantra_vishnu_narayana"),
            closingPrayerTe = "శ్రియః కాంతాయ కల్యాణ నిధయే — శ్రీవారి కృప అందరిపై ఉండుగాక.",
            closingPrayerEn = "May auspiciousness and steady faith rest with the household.",
            regionalVariationsTe = "శ్రావణ శనివారాల్లో పిండి దీపం లేదా గోవింద నామ సంకీర్తన ఆచరించడం తెలుగు సంప్రదాయం.",
            regionalVariationsEn = "During Shravana Saturdays, many Telugu households light rice-flour lamps and sing Govinda Namalu.",
            sourceAttribution = "Sri Venkatesa Mangalasasanam Traditional Practice (Editorial Summary)",
            verificationStatus = VerificationStatus.EDITORIAL_SUMMARY,
            keywords = listOf("venkateswara", "balaji", "tirupati", "govinda", "వేంకటేశ్వర", "శ్రీవారు")
        ),
        PoojaEntry(
            id = "pooja_lakshmi",
            titleTe = "శ్రీ మహాలక్ష్మి పూజ",
            titleEn = "Lakshmi Pooja",
            deity = Deity.LAKSHMI,
            category = PoojaCategory.DEITY_SPECIFIC,
            significanceTe = "శుక్రవారాలు, వరలక్ష్మీ వ్రతం మరియు దీపావళి నాడు శ్రీ మహాలక్ష్మిని కృతజ్ఞతతో ఆరాధించే పూజ.",
            significanceEn = "Friday, Varalakshmi, and Deepavali worship expressing gratitude and harmony under Goddess Mahalakshmi's grace.",
            preparationMinutes = 10,
            durationLabelTe = "15–20 నిమిషాలు",
            durationLabelEn = "15–20 min",
            materials = commonBasicSamagri() + listOf(
                SamagriItem("akshata", "పసుపు అక్షతలు", "Turmeric rice (Akshata)", isRequired = true),
                SamagriItem("betel", "తమలపాకులు & వక్కలు", "Betel leaves & nuts", isRequired = false)
            ),
            preparationInstructionsTe = "పూజా స్థలాన్ని అలంకరించి, శుభ్రమైన అక్షతలు, పసుపు-కుంకుమ మరియు పుష్పాలు ఉంచండి.",
            preparationInstructionsEn = "Prepare clean akshata, turmeric, kumkum, flowers, and an oil lamp at dusk or morning.",
            steps = standardSimpleSteps(
                "మహాలక్ష్మీ అష్టకములోని ప్రసిద్ధ శ్లోకాన్ని పఠిస్తూ పుష్పాలు మరియు అక్షతలు సమర్పించండి.",
                "Recite the opening Mahalakshmi Ashtakam verse while offering flowers and turmeric rice.",
                "sloka_lakshmi_namastestu"
            ),
            linkedDevotionalIds = listOf("sloka_lakshmi_namastestu", "sloka_deepam_shubham"),
            closingPrayerTe = "ఇంటా బయటా శాంతి, సద్భావన మరియు కృతజ్ఞత వికసించుగాక.",
            closingPrayerEn = "May harmony, dignity, and gratitude enrich the home.",
            regionalVariationsTe = "ఆంధ్రప్రదేశ్ మరియు తెలంగాణలో శ్రావణ శుక్రవారాల్లో వాయినం మరియు తోరబంధం కుటుంబ ఆనవాయితీగా ఉంటాయి.",
            regionalVariationsEn = "In Andhra and Telangana, Shravana Fridays often include exchanging tambulam among neighbors.",
            sourceAttribution = "Mahalakshmi Ashtakam (Padma Purana tradition) Summary",
            verificationStatus = VerificationStatus.EDITORIAL_SUMMARY,
            keywords = listOf("lakshmi", "mahalakshmi", "friday", "deepavali", "లక్ష్మి")
        ),
        PoojaEntry(
            id = "pooja_hanuman",
            titleTe = "శ్రీ ఆంజనేయ స్వామి పూజ",
            titleEn = "Hanuman Pooja",
            deity = Deity.HANUMAN,
            category = PoojaCategory.DEITY_SPECIFIC,
            significanceTe = "ధైర్యం, వినయం మరియు నిస్వార్థ భక్తికి ప్రతీక అయిన శ్రీ ఆంజనేయ స్వామిని మంగళ, శనివారాల్లో పూజించే విధానం.",
            significanceEn = "Worship of Lord Hanuman honoring courage, humility, and selfless devotion, common on Tuesdays and Saturdays.",
            preparationMinutes = 8,
            durationLabelTe = "10–15 నిమిషాలు",
            durationLabelEn = "10–15 min",
            materials = commonBasicSamagri() + listOf(
                SamagriItem("betel", "తమలపాకులు (ఐచ్ఛికం)", "Betel leaves (optional)", isRequired = false)
            ),
            preparationInstructionsTe = "శ్రీరామ నామాన్ని స్మరిస్తూ శుభ్రమైన పుష్పాలు, దీపం సిద్ధం చేసుకోండి.",
            preparationInstructionsEn = "Begin with quiet remembrance of Sri Rama, with a clean lamp and flowers ready.",
            steps = standardSimpleSteps(
                "ఆంజనేయ ధ్యాన శ్లోకాన్ని మరియు శ్రీరామ నామాన్ని భక్తితో జపించండి.",
                "Recite the traditional Hanuman dhyana verse and Sri Rama remembrance with calm focus.",
                "stotram_hanuman_buddhirbalam"
            ),
            linkedDevotionalIds = listOf("stotram_hanuman_buddhirbalam", "suprabhatam_kausalya"),
            closingPrayerTe = "మనోజవం మారుత తుల్య వేగం — సద్బుద్ధి, ధైర్యం మరియు వినయం లభించుగాక.",
            closingPrayerEn = "May clarity of thought, steady courage, and humility accompany us.",
            regionalVariationsTe = "తెలుగు ప్రాంతాల్లో తమలపాకుల మాల లేదా వడమాల అలంకరణ ఆలయ సంప్రదాయంలో విశేషం.",
            regionalVariationsEn = "Garlands of betel leaves are widely offered in temples across Telugu states.",
            sourceAttribution = "Traditional Hanuman Dhyana Practice (Editorial Summary)",
            verificationStatus = VerificationStatus.EDITORIAL_SUMMARY,
            keywords = listOf("hanuman", "anjaneya", "tuesday", "saturday", "ఆంజనేయ", "హనుమాన్")
        ),
        PoojaEntry(
            id = "pooja_saraswati",
            titleTe = "శ్రీ సరస్వతీ దేవి పూజ",
            titleEn = "Saraswati Pooja",
            deity = Deity.SARASWATI,
            category = PoojaCategory.DEITY_SPECIFIC,
            significanceTe = "విద్య, సంగీతం, కళలు మరియు జ్ఞానం పట్ల గౌరవంతో విద్యార్థులు, కళాకారులు చేసే పూజ.",
            significanceEn = "Prayer dedicated to Goddess Saraswati celebrating learning, music, arts, and curiosity.",
            preparationMinutes = 8,
            durationLabelTe = "10–15 నిమిషాలు",
            durationLabelEn = "10–15 min",
            materials = commonBasicSamagri() + listOf(
                SamagriItem("books", "పుస్తకం / లేఖిని", "Book or pen (for blessing)", isRequired = false)
            ),
            preparationInstructionsTe = "శుభ్రమైన పుస్తకం లేదా అధ్యయన స్థలాన్ని సిద్ధంగా ఉంచి తెలుపు పుష్పాలను సమర్పించండి.",
            preparationInstructionsEn = "Tidy your study desk, place a book neatly near the altar, and keep white or fresh flowers ready.",
            steps = standardSimpleSteps(
                "సరస్వతీ నమస్తుభ్యం శ్లోకాన్ని పఠిస్తూ పుష్పాలు సమర్పించి జ్ఞాన సముపార్జనకు నమస్కరించండి.",
                "Offer flowers while reciting Saraswati Namastubhyam with gratitude toward teachers and learning.",
                "sloka_saraswati_namastubhyam"
            ),
            linkedDevotionalIds = listOf("sloka_saraswati_namastubhyam", "story_gurukula_humility"),
            closingPrayerTe = "వినయంతో నిరంతర అభ్యాసం చేసే సద్బుద్ధి కలుగుగాక.",
            closingPrayerEn = "May humility and joyful curiosity guide every day of learning.",
            regionalVariationsTe = "బాసర వంటి క్షేత్రాలలో అక్షరాభ్యాసం మరియు దసరా శరన్నవరాత్రుల్లో సరస్వతీ అలంకారం విశేషం.",
            regionalVariationsEn = "Aksharabhyasam traditions (such as at Basar) and Dasara Saraswati alankaram are prominent regional observances.",
            sourceAttribution = "Traditional Vidyarambha Practice (Editorial Summary)",
            verificationStatus = VerificationStatus.EDITORIAL_SUMMARY,
            keywords = listOf("saraswati", "study", "vidya", "basar", "సరస్వతి", "విద్య")
        ),
        PoojaEntry(
            id = "pooja_durga",
            titleTe = "శ్రీ దుర్గాదేవి పూజ",
            titleEn = "Durga Pooja",
            deity = Deity.DURGA,
            category = PoojaCategory.FESTIVAL_POOJA,
            significanceTe = "నవరాత్రులు, శుక్రవారాలు మరియు మంగళవారాల్లో శ్రీ కనకదుర్గా / దుర్గాదేవిని ఆరాధించే సాంప్రదాయ పూజ.",
            significanceEn = "Traditional prayer to Goddess Durga celebrated on Navaratri, Tuesdays, and Fridays across Telugu homes.",
            preparationMinutes = 10,
            durationLabelTe = "15–20 నిమిషాలు",
            durationLabelEn = "15–20 min",
            materials = commonBasicSamagri() + listOf(
                SamagriItem("kumkum", "కుంకుమ అర్చనకు కుంకుమ", "Extra kumkum for archana", isRequired = false),
                SamagriItem("lemons", "నిమ్మకాయ (ఐచ్ఛికం)", "Lemon (optional custom)", isRequired = false)
            ),
            preparationInstructionsTe = "పూజా స్థలాన్ని శుభ్రపరిచి కుంకుమ, పుష్పాలు, దీపం సిద్ధంగా ఉంచుకోండి.",
            preparationInstructionsEn = "Prepare turmeric, kumkum, red or yellow flowers, and a clean ghee or oil lamp.",
            steps = standardSimpleSteps(
                "సర్వమంగళ మాంగల్యే శ్లోకాన్ని పఠిస్తూ అమ్మవారికి పుష్పాలు మరియు కుంకుమ సమర్పించండి.",
                "Offer flowers and kumkum gently while reciting Sarva Mangala Mangalye.",
                "sloka_durga_sarvamangala"
            ),
            linkedDevotionalIds = listOf("sloka_durga_sarvamangala", "sloka_lakshmi_namastestu"),
            closingPrayerTe = "శరణ్యే త్ర్యంబకే గౌరి నారాయణి నమోస్తుతే — అందరికీ ధైర్యం, శుభం కలుగుగాక.",
            closingPrayerEn = "May strength, compassion, and auspicious harmony surround the family.",
            regionalVariationsTe = "విజయవాడ ఇంద్రకీలాద్రి సంప్రదాయం ప్రకారం దసరా నవరాత్రులలో విభిన్న అలంకారాలు, కుంకుమ అర్చన చేస్తారు.",
            regionalVariationsEn = "Inspired by Vijayawada Indrakeeladri traditions, Telugu households observe nine days of Navaratri with distinct offerings.",
            sourceAttribution = "Devi Mahatmyam Ch. 11 Invocation Summary",
            verificationStatus = VerificationStatus.TRADITIONAL_SOURCE_REVIEWED,
            keywords = listOf("durga", "kanakadurga", "navaratri", "dasara", "దుర్గ", "నవరాత్రి")
        ),
        PoojaEntry(
            id = "pooja_sai_baba",
            titleTe = "శ్రీ సాయిబాబా పూజ",
            titleEn = "Sai Baba Pooja",
            deity = Deity.SAI_BABA,
            category = PoojaCategory.DEITY_SPECIFIC,
            significanceTe = "గురువారాల్లో శ్రద్ధ మరియు సహనం (సబూరి) విలువలను స్మరిస్తూ చేసే ప్రశాంతమైన ప్రార్థన.",
            significanceEn = "Quiet Thursday devotional remembrance inspired by Sai Baba's teachings on patience, charity, and unity.",
            preparationMinutes = 8,
            durationLabelTe = "10–15 నిమిషాలు",
            durationLabelEn = "10–15 min",
            materials = commonBasicSamagri(),
            preparationInstructionsTe = "శ్రీ సాయిబాబా చిత్రపటం ముందు శుభ్రంగా దీపం, పుష్పాలు మరియు సాధారణ నైవేద్యం సిద్ధం చేయండి.",
            preparationInstructionsEn = "Prepare a clean lamp, flowers, and simple fruit or sweet offering before the photograph.",
            steps = standardSimpleSteps(
                "శాంత చిత్తంతో సాయి నామస్మరణ చేసి శ్రద్ధ, సహనం విలువలను ధ్యానించండి.",
                "Spend a few calm minutes in Sai namasmarana reflecting on patience, service, and harmony.",
                "bhajan_sai_namasmarana"
            ),
            linkedDevotionalIds = listOf("bhajan_sai_namasmarana", "sloka_guru_brahma"),
            closingPrayerTe = "సర్వులలో దైవత్వాన్ని చూసే ప్రేమ, సహనం పెరుగుగాక.",
            closingPrayerEn = "May compassion, patience, and kindness toward all guide our day.",
            regionalVariationsTe = "చాలా కుటుంబాలు గురువారం సాయంత్రం హారతి మరియు అన్నదానం/దానధర్మాలతో ఆచరిస్తారు.",
            regionalVariationsEn = "Many households observe Thursday prayers together with charity or sharing food with others.",
            sourceAttribution = "Communal Sai Namasmarana Tradition (Editorial Summary)",
            verificationStatus = VerificationStatus.EDITORIAL_SUMMARY,
            keywords = listOf("sai", "shirdi", "thursday", "సాయి", "సాయిబాబా")
        ),
        PoojaEntry(
            id = "pooja_tulasi",
            titleTe = "తులసి పూజ",
            titleEn = "Tulasi Pooja",
            deity = Deity.VISHNU,
            category = PoojaCategory.HOUSEHOLD_WORSHIP,
            significanceTe = "ఇంటి ఆవరణలోని తులసి మొక్కను ప్రకృతి, స్వచ్ఛత మరియు సాంప్రదాయ కుటుంబ క్షేమ ప్రతీకగా గౌరవించే పూజ.",
            significanceEn = "Household reverence for the Tulasi plant, honoring nature, purity, and daily serenity.",
            preparationMinutes = 5,
            durationLabelTe = "5–10 నిమిషాలు",
            durationLabelEn = "5–10 min",
            materials = listOf(
                SamagriItem("water_kalash", "శుభ్రమైన నీరు", "Clean water for plant", isRequired = true),
                SamagriItem("turmeric", "పసుపు", "Turmeric", isRequired = false),
                SamagriItem("kumkum", "కుంకుమ", "Kumkum", isRequired = false),
                SamagriItem("lamp_oil", "దీపం (సాయంత్రం)", "Oil/ghee lamp (evening)", isRequired = false),
                SamagriItem("flowers", "పుష్పాలు", "Flowers", isRequired = false)
            ),
            preparationInstructionsTe = "తులసి కోట చుట్టూ శుభ్రపరచి, అవసరమైనంత శుభ్రమైన నీటిని పోసి సిద్ధంగా ఉండండి.",
            preparationInstructionsEn = "Tidy the space around the Tulasi pot and keep clean water ready (avoid over-watering).",
            steps = listOf(
                PoojaStep(1, "నీటి సమర్పణ", "Watering the Plant", "ఉదయాన్నే తులసి మొక్కకు భక్తితో శుభ్రమైన నీటిని పోయండి.", "Water the Tulasi plant gently in the morning with gratitude."),
                PoojaStep(2, "పసుపు-కుంకుమ అలంకరణ", "Turmeric & Kumkum", "తులసి కోటకు పసుపు, కుంకుమ, పుష్పాలు ఉంచండి.", "Place a small dot of turmeric and kumkum on the planter and offer a flower."),
                PoojaStep(3, "దీపం & ప్రదక్షిణ", "Lamp & Reflection", "సాయంత్రం దీపం వెలిగించి 3 ప్రదక్షిణలు చేసి దీప శ్లోకం స్మరించండి.", "Light a small lamp in the evening and offer a quiet prayer of peace.", linkedDevotionalId = "sloka_deepam_shubham")
            ),
            linkedDevotionalIds = listOf("sloka_deepam_shubham", "mantra_vishnu_narayana"),
            closingPrayerTe = "ప్రకృతి మరియు కుటుంబం సదా సురక్షితంగా, శాంతిగా ఉండుగాక.",
            closingPrayerEn = "May nature and our household flourish in calm well-being.",
            regionalVariationsTe = "కార్తీక క్షీరాబ్ది ద్వాదశి నాడు ఉసిరి కొమ్మతో కలిపి తులసి దామోదర కల్యాణం జరుపుతారు.",
            regionalVariationsEn = "On Ksheerabdi Dwadashi in Karthika Masam, families celebrate Tulasi-Damodara worship with an amla branch.",
            sourceAttribution = "Traditional Telugu Household Worship (Editorial Summary)",
            verificationStatus = VerificationStatus.EDITORIAL_SUMMARY,
            keywords = listOf("tulasi", "plant", "household", "తులసి", "కోట")
        ),
        PoojaEntry(
            id = "pooja_deepa_aradhana",
            titleTe = "దీపారాధన",
            titleEn = "Deepa Aradhana",
            deity = Deity.LAKSHMI,
            category = PoojaCategory.DAILY_POOJA,
            significanceTe = "ఉదయం లేదా సంధ్యా వేళలో దీపం వెలిగించి అజ్ఞానాంధకారాన్ని తొలగించి సద్బుద్ధిని కోరుకునే సులభ పూజ.",
            significanceEn = "Simple morning or twilight lamp lighting symbolizing inner clarity, warmth, and peaceful reflection.",
            preparationMinutes = 3,
            durationLabelTe = "5 నిమిషాలు",
            durationLabelEn = "5 min",
            materials = listOf(
                SamagriItem("lamp_oil", "ప్రమిద & నువ్వుల నూనె / నెయ్యి", "Lamp & sesame oil / ghee", isRequired = true),
                SamagriItem("wicks", "పత్తి వత్తులు (2 జతలు)", "Cotton wicks", isRequired = true),
                SamagriItem("turmeric", "పసుపు", "Turmeric", isRequired = false),
                SamagriItem("kumkum", "కుంకుమ", "Kumkum", isRequired = false),
                SamagriItem("flowers", "పుష్పాలు", "Flowers", isRequired = false)
            ),
            preparationInstructionsTe = "గాలి తక్కువగా ఉన్న సురక్షితమైన ప్రదేశంలో, పిల్లలకు మరియు కర్టెన్లకు దూరంగా దీపం ఉంచండి.",
            preparationInstructionsEn = "Place the lamp on a flat, non-flammable surface away from curtains, fans, and young children.",
            steps = listOf(
                PoojaStep(1, "ప్రమిద అలంకరణ", "Prepare the Lamp", "శుభ్రమైన ప్రమిదను ఉంచి పసుపు, కుంకుమ, పుష్పం సమర్పించండి.", "Place a clean lamp on a plate, apply turmeric/kumkum, and add a small flower nearby."),
                PoojaStep(2, "దీప ప్రజ్జ్వలన", "Light the Lamp", "నూనె లేదా నెయ్యి పోసి వత్తిని వెలిగించి 'శుభం కరోతి కల్యాణం' పఠించండి.", "Fill with oil or ghee, light the wick carefully, and recite the traditional Deepa Sloka.", linkedDevotionalId = "sloka_deepam_shubham"),
                PoojaStep(3, "మౌన ప్రార్థన", "Quiet Gratitude", "ఒక నిమిషం ప్రశాంతంగా కృతజ్ఞతలు తెలిపి హారతి చూపండి.", "Spend a calm minute in gratitude and close peacefully.")
            ),
            linkedDevotionalIds = listOf("sloka_deepam_shubham", "harathi_karpura_gauram"),
            closingPrayerTe = "దీపజ్యోతి నమోస్తుతే — ఇంట సదా వెలుగు, శాంతి ఉండుగాక.",
            closingPrayerEn = "Salutations to the gentle light — may peace and clarity fill this home.",
            regionalVariationsTe = "కార్తీక మాసంలో సాయంత్రం తులసి కోట వద్ద మరియు ప్రధాన ద్వారం ఇరువైపులా దీపాలు వెలిగిస్తారు.",
            regionalVariationsEn = "During Karthika Masam, homes traditionally light lamps at the entrance and near the Tulasi planter.",
            sourceAttribution = "Traditional Deepa Sloka Practice (Editorial Summary)",
            verificationStatus = VerificationStatus.EDITORIAL_SUMMARY,
            keywords = listOf("deepam", "diya", "lamp", "evening", "దీపారాధన", "సంధ్యా")
        ),
        PoojaEntry(
            id = "pooja_ayyappa",
            titleTe = "శ్రీ అయ్యప్ప స్వామి పూజ",
            titleEn = "Ayyappa Swamy Pooja",
            deity = Deity.AYYAPPA,
            category = PoojaCategory.SPECIAL_OCCASION,
            significanceTe = "క్రమశిక్షణ, వినయం మరియు సమభావాన్ని బోధించే శ్రీ అయ్యప్ప స్వామి శరణుఘోష ఆరాధనకు ప్రాథమిక మార్గదర్శిని.",
            significanceEn = "Introductory household prayer guide honoring Lord Ayyappa's values of discipline, humility, and equality.",
            preparationMinutes = 10,
            durationLabelTe = "15–20 నిమిషాలు",
            durationLabelEn = "15–20 min",
            materials = commonBasicSamagri(),
            preparationInstructionsTe = "శుభ్రమైన దీపం, పుష్పాలు సిద్ధం చేసి పెద్దల/గురుస్వాముల సూచనల ప్రకారం ఆచరించండి.",
            preparationInstructionsEn = "Prepare a clean lamp and flowers. For formal Mandala Deeksha observances, follow your Guruswamy's guidance.",
            steps = standardSimpleSteps(
                "శాంతంగా 'స్వామియే శరణం అయ్యప్ప' శరణుఘోష స్మరిస్తూ నమస్కరించండి.",
                "Offer quiet remembrance with the traditional invocation 'Swamiye Saranam Ayyappa'.",
                "bhajan_ayyappa_saranam"
            ),
            linkedDevotionalIds = listOf("bhajan_ayyappa_saranam", "sloka_asato_ma"),
            closingPrayerTe = "స్వామియే శరణం అయ్యప్ప — అందరిలో సమభావం మరియు శాంతి నెలకొనుగాక.",
            closingPrayerEn = "Swamiye Saranam Ayyappa — may discipline, humility, and harmony prevail.",
            regionalVariationsTe = "మండల దీక్ష మరియు శబరిమల యాత్రా విధానాలు గురుస్వామి సంప్రదాయం మరియు ఆరోగ్య స్థితిని బట్టి మారుతాయి.",
            regionalVariationsEn = "Formal Mandala Deeksha and pilgrimage customs differ by Guruswamy lineage and individual health considerations.",
            sourceAttribution = "Introductory Ayyappa Devotional Tradition (Editorial Summary)",
            guideCompleteness = PoojaGuideCompleteness.INTRODUCTORY_GUIDE,
            verificationStatus = VerificationStatus.EDITORIAL_SUMMARY,
            keywords = listOf("ayyappa", "saranam", "sabarimala", "అయ్యప్ప", "శరణం")
        ),
        PoojaEntry(
            id = "pooja_satyanarayana",
            titleTe = "శ్రీ సత్యనారాయణ స్వామి పూజ",
            titleEn = "Satyanarayana Swamy Pooja",
            deity = Deity.VISHNU,
            category = PoojaCategory.SPECIAL_OCCASION,
            significanceTe = "గృహప్రవేశం, వివాహం, పౌర్ణమి మరియు శుభ సందర్భాలలో సత్యం మరియు కృతజ్ఞతకు ప్రతీకగా నిర్వహించే సంప్రదాయ వ్రత పూజ.",
            significanceEn = "Introductory preparation checklist for Satyanarayana Vratham, traditionally held on Purnima and family milestones. Full kalasha/katha procedure is best performed with a family purohit.",
            preparationMinutes = 30,
            durationLabelTe = "45–90 నిమిషాలు (పూర్తి వ్రతం)",
            durationLabelEn = "45–90 min (full ritual)",
            materials = commonBasicSamagri() + listOf(
                SamagriItem("kalash_pot", "రాగి / వెండి కలశం", "Copper or silver kalash", isRequired = true),
                SamagriItem("mango_leaves", "మామిడి ఆకులు", "Mango leaves", isRequired = true),
                SamagriItem("betel", "తమలపాకులు & వక్కలు", "Betel leaves & nuts", isRequired = true),
                SamagriItem("blouse_piece", "కొత్త రవిక గుడ్డ / వస్త్రం", "Blouse piece / clean cloth", isRequired = false),
                SamagriItem("sapad_prasad", "రవ్వ ప్రసాదం (గోధుమ నూక, నెయ్యి, బెల్లం)", "Suji/wheat prasadam ingredients", isRequired = false),
                SamagriItem("panchamrutam", "పంచామృతం (పాలు, పెరుగు, నెయ్యి, తేనె, బెల్లం)", "Panchamrutam ingredients", isRequired = false),
                SamagriItem("rice_plate", "బియ్యం & పీట", "Rice & wooden platform (Peeta)", isRequired = true)
            ),
            preparationInstructionsTe = "ఇది సన్నాహక మార్గదర్శిని మాత్రమే. పూర్తి వ్రత కల్పం, ఐదు కథల పారాయణం మరియు కలశ స్థాపనకు మీ కుటుంబ పురోహితుల సూచన తీసుకోండి.",
            preparationInstructionsEn = "This entry provides an introductory preparation checklist. For complete Kalasha installation, Pancha-katha recitation, and Sankalpa, consult your family purohit or traditional printed Vratha Kalpam.",
            steps = listOf(
                PoojaStep(1, "మంటపం & కలశ సన్నాహం", "Altar & Kalasha Preparation", "పీటపై శుభ్రమైన వస్త్రం, బియ్యం పోసి కలశం, మామిడి ఆకులు, కొబ్బరికాయను సిద్ధం చేయండి.", "Cover a low platform with clean cloth and rice, and keep the kalasha, mango leaves, and coconut ready."),
                PoojaStep(2, "దీపారాధన & విఘ్నేశ్వర పూజ", "Lamp & Ganesha Prayer", "దీపం వెలిగించి గణేశ స్మరణతో శుభ ప్రారంభం చేయండి.", "Light the lamp and begin with Ganesha invocation.", linkedDevotionalId = "sloka_ganesha_shuklambaradharam"),
                PoojaStep(3, "ప్రధాన వ్రత కల్పం (పురోహిత / గ్రంథ మార్గదర్శనంలో)", "Main Vratham & Katha", "మీ కుటుంబ సంప్రదాయం ప్రకారం అష్టాక్షరి స్మరణ, వ్రత పూజ మరియు ఐదు సత్యనారాయణ కథలను పఠించండి.", "Proceed with the traditional Vratham sequence and reading of the five Kathas per your family text or purohit.", linkedDevotionalId = "mantra_vishnu_narayana"),
                PoojaStep(4, "హారతి & ప్రసాద వితరణ", "Harathi & Prasadam", "మంగళ హారతి చూపి, ప్రసాదాన్ని కుటుంబ సభ్యులు మరియు అతిథులతో పంచుకోండి.", "Offer closing harathi and share prasadam respectfully with family and guests.", linkedDevotionalId = "harathi_karpura_gauram")
            ),
            linkedDevotionalIds = listOf("sloka_ganesha_shuklambaradharam", "mantra_vishnu_narayana", "harathi_karpura_gauram"),
            closingPrayerTe = "సత్యం, ధర్మం మరియు కృతజ్ఞత సదా మన ఇంట నివసించుగాక.",
            closingPrayerEn = "May truthfulness, gratitude, and goodwill remain present in the household.",
            regionalVariationsTe = "ఆంధ్రప్రదేశ్ (అన్నవరం సంప్రదాయం) మరియు తెలంగాణలో రవ్వ ప్రసాద తయారీ మరియు కథల సంప్రదాయం ప్రాంతాన్ని బట్టి స్వల్పంగా మారుతుంది.",
            regionalVariationsEn = "Prasadam preparation and recital style vary across regions (including Annavaram traditions in Andhra Pradesh).",
            sourceAttribution = "Introductory Preparation Guide — Consult family purohit / standard printed Vratha Kalpam for full ritual",
            guideCompleteness = PoojaGuideCompleteness.INTRODUCTORY_GUIDE,
            verificationStatus = VerificationStatus.EDITORIAL_SUMMARY,
            keywords = listOf("satyanarayana", "vratham", "annavaram", "purnima", "సత్యనారాయణ", "వ్రతం")
        )
    )

    private val byId: Map<String, PoojaEntry> = entries.associateBy { it.id }

    fun getById(id: String): PoojaEntry? = byId[id]

    /**
     * Deterministic, offline daily suggested pooja based on weekday (no AI/network calls).
     */
    fun suggestedForDate(date: LocalDate): PoojaEntry {
        val targetId = when (date.dayOfWeek) {
            DayOfWeek.MONDAY -> "pooja_shiva"
            DayOfWeek.TUESDAY -> "pooja_hanuman"
            DayOfWeek.WEDNESDAY -> "pooja_ganesh"
            DayOfWeek.THURSDAY -> "pooja_sai_baba"
            DayOfWeek.FRIDAY -> "pooja_lakshmi"
            DayOfWeek.SATURDAY -> "pooja_venkateswara"
            DayOfWeek.SUNDAY -> "pooja_deepa_aradhana"
        }
        return byId[targetId] ?: entries.first()
    }

    fun search(
        query: String = "",
        category: PoojaCategory? = null,
        favoritesOnly: Boolean = false,
        favoriteIds: Set<String> = emptySet(),
        recentIds: List<String>? = null
    ): List<PoojaEntry> {
        val base = if (recentIds != null) recentIds.mapNotNull { byId[it] } else entries
        val norm = DevotionalCatalog.normalizeForSearch(query)
        return base.filter { p ->
            val catOk = category == null || p.category == category
            val favOk = !favoritesOnly || favoriteIds.contains(p.id)
            val qOk = norm.isEmpty() ||
                DevotionalCatalog.normalizeForSearch(p.titleTe).contains(norm) ||
                DevotionalCatalog.normalizeForSearch(p.titleEn).contains(norm) ||
                DevotionalCatalog.normalizeForSearch(p.category.titleTe).contains(norm) ||
                DevotionalCatalog.normalizeForSearch(p.category.titleEn).contains(norm) ||
                p.deity?.let {
                    DevotionalCatalog.normalizeForSearch(it.nameTe).contains(norm) ||
                        DevotionalCatalog.normalizeForSearch(it.nameEn).contains(norm)
                } == true ||
                p.keywords.any { DevotionalCatalog.normalizeForSearch(it).contains(norm) }
            catOk && favOk && qOk
        }
    }

    fun formatShareableChecklist(
        poojaTitle: String,
        materials: List<SamagriItem>,
        checkedIds: Set<String>,
        isTelugu: Boolean
    ): String = buildString {
        appendLine(if (isTelugu) "పూజా సామగ్రి జాబితా: $poojaTitle" else "Pooja Samagri Checklist: $poojaTitle")
        appendLine()
        val req = materials.filter { it.isRequired }
        val opt = materials.filterNot { it.isRequired }
        if (req.isNotEmpty()) {
            appendLine(if (isTelugu) "అవసరమైనవి:" else "Required:")
            req.forEach { item ->
                val mark = if (item.id in checkedIds) "[x]" else "[ ]"
                appendLine("$mark ${item.bilingualLabel()}")
            }
        }
        if (opt.isNotEmpty()) {
            appendLine()
            appendLine(if (isTelugu) "ఐచ్ఛికమైనవి:" else "Optional:")
            opt.forEach { item ->
                val mark = if (item.id in checkedIds) "[x]" else "[ ]"
                appendLine("$mark ${item.bilingualLabel()}")
            }
        }
        appendLine()
        append("- Shubhodayam")
    }

    fun validateCatalog(): List<String> {
        val errors = mutableListOf<String>()
        val seenIds = mutableSetOf<String>()
        val disallowed = Regex(
            "(guaranteed cure|cures cancer|guaranteed wealth|guaranteed fertility|instant riches)",
            RegexOption.IGNORE_CASE
        )
        entries.forEach { p ->
            if (p.id.isBlank()) errors.add("Blank pooja id")
            if (!seenIds.add(p.id)) errors.add("Duplicate pooja id: ${p.id}")
            if (p.titleTe.isBlank() || p.titleEn.isBlank()) errors.add("Missing bilingual title: ${p.id}")
            if (p.significanceTe.isBlank() || p.significanceEn.isBlank()) errors.add("Missing significance: ${p.id}")
            if (p.steps.isEmpty()) errors.add("Missing pooja steps: ${p.id}")
            p.steps.forEachIndexed { idx, step ->
                if (step.stepNumber != idx + 1) errors.add("Out-of-order step in ${p.id}")
                if (step.linkedDevotionalId != null && DevotionalCatalog.getById(step.linkedDevotionalId) == null) {
                    errors.add("Broken step devotional ref '${step.linkedDevotionalId}' in ${p.id}")
                }
            }
            p.linkedDevotionalIds.forEach { dId ->
                if (DevotionalCatalog.getById(dId) == null) {
                    errors.add("Broken linkedDevotionalId '$dId' in ${p.id}")
                }
            }
            if (p.sourceAttribution.isBlank()) errors.add("Missing sourceAttribution: ${p.id}")
            val text = "${p.significanceEn} ${p.preparationInstructionsEn} ${p.closingPrayerEn}"
            if (disallowed.containsMatchIn(text)) errors.add("Disallowed claim in ${p.id}")
        }
        return errors
    }
}
