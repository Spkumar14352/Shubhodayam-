package com.example.services

import com.example.data.model.Language

/**
 * Operating modes for AI Vedic Pandit.
 *
 * - [GENERAL]: Default mode. No birth profile or personal horoscope data leaves the device.
 * - [PERSONALIZED_ASTROLOGY]: Opt-in mode. Sends a strictly whitelisted, zero-PII structured
 *   astrology context derived from the user's selected birth profile after explicit consent.
 * - [DAILY_PERSONAL_GUIDANCE]: Opt-in mode combining today's Panchangam summary with the
 *   selected profile's calculated chart, active Dasha, and supported planetary transits.
 */
enum class PanditMode(
    val wireValue: String,
    val labelEn: String,
    val labelTe: String,
    val shortLabelEn: String,
    val shortLabelTe: String,
    val requiresConsent: Boolean,
) {
    GENERAL(
        wireValue = "GENERAL",
        labelEn = "General Vedic Pandit",
        labelTe = "సాధారణ వైదిక పండితుడు",
        shortLabelEn = "General",
        shortLabelTe = "సాధారణ",
        requiresConsent = false,
    ),
    PERSONALIZED_ASTROLOGY(
        wireValue = "PERSONALIZED_ASTROLOGY",
        labelEn = "Personalized Astrology",
        labelTe = "వ్యక్తిగత జ్యోతిష్యం",
        shortLabelEn = "Personalized",
        shortLabelTe = "వ్యక్తిగత",
        requiresConsent = true,
    ),
    DAILY_PERSONAL_GUIDANCE(
        wireValue = "DAILY_PERSONAL_GUIDANCE",
        labelEn = "Daily Personal Guidance",
        labelTe = "దైనందిన వ్యక్తిగత మార్గదర్శనం",
        shortLabelEn = "Daily Guidance",
        shortLabelTe = "దైనందిన",
        requiresConsent = true,
    );

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn

    fun shortLabel(language: Language): String =
        if (language == Language.TELUGU) shortLabelTe else shortLabelEn
}

/**
 * All 12 structured quick-question categories for Personalized AI Vedic Pandit.
 * Each category supports English, Telugu, and Roman Telugu prompt suggestions.
 */
enum class PanditQuestionCategory(
    val wireValue: String,
    val labelEn: String,
    val labelTe: String,
    val promptEn: String,
    val promptTe: String,
    val promptRomanTe: String,
    val offlineGuidanceEn: String,
    val offlineGuidanceTe: String,
) {
    CAREER(
        wireValue = "CAREER",
        labelEn = "Career & Work",
        labelTe = "ఉద్యోగం & వృత్తి",
        promptEn = "What traditional themes can I reflect on for my career and work direction right now?",
        promptTe = "ప్రస్తుతం నా ఉద్యోగం మరియు వృత్తి విషయంలో సంప్రదాయ జ్యోతిష్య పరంగా ఏ అంశాలు ఆలోచించవచ్చు?",
        promptRomanTe = "Prastutam na udyogam mariyu vrutti gurinchi sampradaya jyotishyam prakaram emi alochinchavachu?",
        offlineGuidanceEn = "Focus on skill building, steady effort, and clear communication with colleagues. Astrology cannot guarantee job outcomes or promotion dates.",
        offlineGuidanceTe = "నైపుణ్యాల పెంపు, నిరంతర శ్రమ, స్పష్టమైన సంభాషణపై దృష్టి పెట్టండి. జ్యోతిష్యం ఉద్యోగ ఫలితాలకు హామీ ఇవ్వదు.",
    ),
    BUSINESS(
        wireValue = "BUSINESS",
        labelEn = "Business & Enterprise",
        labelTe = "వ్యాపారం & సంస్థలు",
        promptEn = "How do my current calculated periods traditionally relate to business planning and patience?",
        promptTe = "నా ప్రస్తుత దశ మరియు గోచారాలు వ్యాపార ప్రణాళిక మరియు ఓర్పుకు సంప్రదాయంగా ఎలా సంబంధం కలిగి ఉంటాయి?",
        promptRomanTe = "Na prastuta dasha mariyu gocharalu vyapara pranalikaku sampradayanga ela sambandham unnayi?",
        offlineGuidanceEn = "Base business decisions on market research, budgets, and qualified financial/legal advisors rather than planetary periods alone.",
        offlineGuidanceTe = "వ్యాపార నిర్ణయాలను మార్కెట్ పరిశోధన, బడ్జెట్ మరియు అర్హత గల ఆర్థిక/న్యాయ సలహాదారుల ఆధారంగా తీసుకోండి.",
    ),
    RELATIONSHIPS(
        wireValue = "RELATIONSHIPS",
        labelEn = "Marriage & Relationships",
        labelTe = "వివాహం & సంబంధాలు",
        promptEn = "What reflective principles help support harmony in marriage and close relationships?",
        promptTe = "వివాహం మరియు సన్నిహిత సంబంధాలలో సామరస్యం పెంపొందించడానికి ఏ ఆధ్యాత్మిక సూత్రాలు సహాయపడతాయి?",
        promptRomanTe = "Vivaham mariyu sambandhalalo samarasym penpondinchadaniki ye adhyatmika suthrallu sahayapadathayi?",
        offlineGuidanceEn = "Healthy relationships grow from mutual respect, honest conversation, and shared values. Astrology cannot guarantee marriage dates or partner compatibility.",
        offlineGuidanceTe = "ఆరోగ్యకరమైన సంబంధాలు పరస్పర గౌరవం, నిజాయితీగల సంభాషణ మరియు విలువలపై ఆధారపడతాయి. జ్యోతిష్యం వివాహ తేదీలకు హామీ ఇవ్వదు.",
    ),
    EDUCATION(
        wireValue = "EDUCATION",
        labelEn = "Education & Growth",
        labelTe = "విద్య & వ్యక్తిగత అభివృద్ధి",
        promptEn = "How can I channel my current period constructively toward learning and personal development?",
        promptTe = "నా ప్రస్తుత కాలాన్ని అభ్యసనం మరియు వ్యక్తిగత అభివృద్ధి వైపు ఎలా నిర్మాణాత్మకంగా ఉపయోగించుకోవచ్చు?",
        promptRomanTe = "Na prastuta kalamlo chaduvu mariyu vyaktigata abhivruddhi kosam ela panicheyavachu?",
        offlineGuidanceEn = "Consistent daily study routines, curiosity, and mentorship remain the strongest foundations for learning and growth.",
        offlineGuidanceTe = "క్రమబద్ధమైన రోజువారీ అభ్యసనం, ఆసక్తి మరియు మార్గదర్శకత్వం విద్యలో అత్యుత్తమ పునాదులు.",
    ),
    FINANCE(
        wireValue = "FINANCE",
        labelEn = "Financial Reflection",
        labelTe = "ఆర్థిక ఆలోచనలు",
        promptEn = "What traditional mindset of discipline and prudence fits my current astrology overview?",
        promptTe = "నా ప్రస్తుత జ్యోతిష్య స్థితికి అనుగుణంగా ఆర్థిక క్రమశిక్షణ మరియు జాగ్రత్తపై సంప్రదాయ దృక్పథం ఏమిటి?",
        promptRomanTe = "Na prastuta jyotishya sthitiki anugunanga arthika kramashikshana gurinchi sampradaya alochana emiti?",
        offlineGuidanceEn = "For budgeting, debt, taxes, or investments, always consult a qualified financial advisor. Astrology offers mindset reflection only, not investment advice.",
        offlineGuidanceTe = "బడ్జెట్, పొదుపు లేదా పెట్టుబడుల కోసం అర్హత గల ఆర్థిక సలహాదారుని సంప్రదించండి. జ్యోతిష్యం పెట్టుబడి సలహా కాదు.",
    ),
    DASHA(
        wireValue = "DASHA",
        labelEn = "Mahadasha & Antardasha",
        labelTe = "మహాదశ & అంతర్దశ",
        promptEn = "Please explain what my current Mahadasha and Antardasha traditionally signify.",
        promptTe = "నా ప్రస్తుత మహాదశ మరియు అంతర్దశ సంప్రదాయ జ్యోతిష్యంలో దేనిని సూచిస్తాయో వివరించండి.",
        promptRomanTe = "Na prastuta Mahadasha mariyu Antardasha sampradaya jyotishyamlo emi suchisthayo vivarinchandi.",
        offlineGuidanceEn = "Vimshottari Dashas are traditional planetary time divisions calculated from the Moon's sidereal Nakshatra at birth. They frame reflection themes, not guaranteed events.",
        offlineGuidanceTe = "వింశోత్తరి దశలు జన్మ నక్షత్రం ఆధారంగా గణించిన సంప్రదాయ కాల విభజనలు మాత్రమే — ఇవి ఖచ్చితమైన సంఘటనల హామీలు కావు.",
    ),
    TRANSITS(
        wireValue = "TRANSITS",
        labelEn = "Planetary Transits",
        labelTe = "గ్రహ గోచారాలు",
        promptEn = "What do the current key planetary transits relative to my Moon sign traditionally represent?",
        promptTe = "నా జన్మ రాశి నుండి ప్రస్తుత ముఖ్య గ్రహ గోచారాలు సంప్రదాయంగా దేనిని సూచిస్తాయి?",
        promptRomanTe = "Na janma rashi nundi prastuta mukhya graha gocharalu sampradayanga emi suchisthayi?",
        offlineGuidanceEn = "Transits (Gochara) compare current astronomical planet signs with your natal Moon sign (and Lagna when reliable) as a symbolic cultural lens.",
        offlineGuidanceTe = "గోచారాలు ప్రస్తుత గ్రహ స్థానాలను మీ జన్మ రాశి (మరియు స్థిర లగ్నం) తో పోల్చి చూపే సంప్రదాయ సూచనలు.",
    ),
    DAILY_GUIDANCE(
        wireValue = "DAILY_GUIDANCE",
        labelEn = "Daily Spiritual Guidance",
        labelTe = "దైనందిన ఆధ్యాత్మిక మార్గదర్శనం",
        promptEn = "Give me calm, grounded daily spiritual guidance using today's Panchangam and my chart summary.",
        promptTe = "నేటి పంచాంగం మరియు నా జాతక సారాంశం ఆధారంగా శాంతమైన దైనందిన ఆధ్యాత్మిక మార్గదర్శనం ఇవ్వండి.",
        promptRomanTe = "Neti panchangam mariyu na jataka saramsham prakaram shantamaina rojuvari adhyatmika margadarshanam ivvandi.",
        offlineGuidanceEn = "Begin the day with quiet gratitude, a clear priority list, patience in conversations, and mindful rest.",
        offlineGuidanceTe = "రోజును కృతజ్ఞత, స్పష్టమైన ప్రాధాన్యతలు, సంభాషణలలో ఓర్పు మరియు ప్రశాంతమైన విశ్రాంతితో ప్రారంభించండి.",
    ),
    MONTHLY_OVERVIEW(
        wireValue = "MONTHLY_OVERVIEW",
        labelEn = "Monthly Overview",
        labelTe = "మాస అవలోకనం",
        promptEn = "What general reflective themes stand out for this month based on my current Dasha and transits?",
        promptTe = "నా ప్రస్తుత దశ మరియు గోచారాల ఆధారంగా ఈ నెలకు సంబంధించిన సాధారణ ఆలోచనా అంశాలు ఏమిటి?",
        promptRomanTe = "Na prastuta dasha mariyu gocharala prakaram ee nelaku sadharana alochana amshalu emiti?",
        offlineGuidanceEn = "Use this month to pace your commitments, check in on health routines with professionals when needed, and review ongoing goals calmly.",
        offlineGuidanceTe = "ఈ నెల మీ పనులను ప్రశాంతంగా సమీక్షించుకోవడానికి, క్రమబద్ధమైన దినచర్యను పాటించడానికి అనుకూలంగా ఉపయోగించుకోండి.",
    ),
    YEARLY_OVERVIEW(
        wireValue = "YEARLY_OVERVIEW",
        labelEn = "Yearly Overview",
        labelTe = "వార్షిక అవలోకనం",
        promptEn = "Share a balanced, non-predictive yearly reflection grounded in my active Mahadasha and major transits.",
        promptTe = "నా ప్రస్తుత మహాదశ మరియు ప్రధాన గోచారాల ఆధారంగా సమతుల్యమైన వార్షిక అవలోకనం అందించండి.",
        promptRomanTe = "Na prastuta Mahadasha mariyu pradhana gocharala adharanga samatulyamaina varshika avalokanam ivvandi.",
        offlineGuidanceEn = "Slow-moving periods and transits traditionally invite long-term steadiness, self-discipline, and realistic goal-setting over the year.",
        offlineGuidanceTe = "మహాదశలు మరియు ప్రధాన గోచారాలు సంవత్సరం పొడవునా దీర్ఘకాలిక స్థిరత్వం, స్వీయ క్రమశిక్షణ మరియు స్పష్టమైన లక్ష్యాలపై దృష్టిని సూచిస్తాయి.",
    ),
    HOROSCOPE_EXPLANATION(
        wireValue = "HOROSCOPE_EXPLANATION",
        labelEn = "Horoscope Explanation",
        labelTe = "జాతక వివరణ",
        promptEn = "Explain my Moon sign, Nakshatra, and Lagna (if reliable) in simple traditional terms.",
        promptTe = "నా జన్మ రాశి, నక్షత్రం మరియు లగ్నం (అందుబాటులో ఉంటే) గురించి సులభమైన సంప్రదాయ రీతిలో వివరించండి.",
        promptRomanTe = "Na janma rashi, nakshatram mariyu lagnam (unte) gurinchi sulabhamga vivarinchandi.",
        offlineGuidanceEn = "Moon sign (Janma Rashi) reflects traditional lunar classification, Nakshatra marks the Moon's 13°20′ lunar mansion, and Lagna is the eastern horizon sign when birth time is reliable.",
        offlineGuidanceTe = "జన్మ రాశి చంద్రుని స్థితిని, నక్షత్రం 13°20′ విభాగాన్ని, లగ్నం పుట్టిన సమయపు తూర్పు క్షితిజ రాశిని సూచిస్తాయి.",
    ),
    SPIRITUAL_PRACTICES(
        wireValue = "SPIRITUAL_PRACTICES",
        labelEn = "Spiritual Practices",
        labelTe = "సంప్రదాయ ఆధ్యాత్మిక సాధనలు",
        promptEn = "Suggest simple, respectful, no-cost traditional spiritual practices like mindfulness or prayer.",
        promptTe = "ధ్యానం, ప్రార్థన వంటి ఖర్చులేని సరళమైన సంప్రదాయ ఆధ్యాత్మిక సాధనలను సూచించండి.",
        promptRomanTe = "Dhyanam, prarthana lanti kharchuleni saralamaina sampradaya adhyatmika sadhanalanu suchinchandi.",
        offlineGuidanceEn = "Simple no-cost practices include quiet breath awareness, gratitude journaling, lighting a lamp safely if traditional for your home, reading sacred texts, or helping others.",
        offlineGuidanceTe = "ప్రశాంతమైన శ్వాస ధ్యానం, కృతజ్ఞత భావన, ఇష్టదైవ స్మరణ, ధార్మిక గ్రంథ పఠనం మరియు సేవాభావం ఉత్తమ ఖర్చులేని సాధనలు.",
    );

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn

    fun promptFor(language: Language): String =
        if (language == Language.TELUGU) promptTe else promptEn

    fun offlineGuidance(language: Language): String =
        if (language == Language.TELUGU) offlineGuidanceTe else offlineGuidanceEn
}
