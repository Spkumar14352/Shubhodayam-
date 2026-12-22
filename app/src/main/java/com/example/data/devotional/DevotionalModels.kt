package com.example.data.devotional

import com.example.data.model.Language

enum class DevotionalCategory(
    val id: String,
    val titleTe: String,
    val titleEn: String,
    val subtitleTe: String,
    val subtitleEn: String
) {
    SLOKAS("slokas", "శ్లోకాలు", "Slokas", "నిత్య పారాయణ శ్లోకాలు", "Traditional daily verses"),
    MANTRAS("mantras", "మంత్రాలు", "Mantras", "పవిత్ర వేద మంత్రాలు", "Sacred Vedic chants"),
    STOTRAMS("stotrams", "స్తోత్రాలు", "Stotrams", "స్తుతి మరియు ధ్యాన స్తోత్రాలు", "Hymns of devotion"),
    SUPRABHATAM("suprabhatam", "సుప్రభాతం", "Suprabhatam", "ఉషఃకాల మంగళ గీతాలు", "Morning awakening verses"),
    ASHTOTTARA("ashtottara", "నామావళి", "Namavali", "పవిత్ర నామ స్తుతులు", "Sacred name invocations"),
    BHAJANS("bhajans", "భజనలు", "Bhajans", "నామ సంకీర్తనలు", "Traditional devotional chants"),
    HARATHI("harathi", "హారతి", "Harathi", "మంగళ హారతి శ్లోకాలు", "Lamp & closing chants"),
    STORIES("stories", "పురాణ కథలు", "Devotional Stories", "పురాణ మరియు భక్తి కథలు", "Classic spiritual stories");

    fun label(language: Language): String = if (language == Language.TELUGU) titleTe else titleEn
}

enum class Deity(
    val id: String,
    val nameTe: String,
    val nameEn: String,
    val shortBadge: String
) {
    GANESHA("ganesha", "శ్రీ వినాయకుడు", "Lord Ganesha", "ॐ"),
    SHIVA("shiva", "శ్రీ శివుడు", "Lord Shiva", "శివ"),
    VISHNU("vishnu", "శ్రీ మహావిష్ణువు", "Lord Vishnu", "హరి"),
    VENKATESWARA("venkateswara", "శ్రీ వేంకటేశ్వరుడు", "Lord Venkateswara", "వేం"),
    HANUMAN("hanuman", "శ్రీ ఆంజనేయుడు", "Lord Hanuman", "రామ"),
    LAKSHMI("lakshmi", "శ్రీ మహాలక్ష్మి", "Goddess Lakshmi", "శ్రీ"),
    DURGA("durga", "శ్రీ దుర్గాదేవి", "Goddess Durga", "దేవి"),
    SARASWATI("saraswati", "శ్రీ సరస్వతీదేవి", "Goddess Saraswati", "వాక్"),
    AYYAPPA("ayyappa", "శ్రీ అయ్యప్పస్వామి", "Lord Ayyappa", "స్వా"),
    SAI_BABA("sai_baba", "శ్రీ సాయిబాబా", "Sai Baba", "సాయి");

    fun label(language: Language): String = if (language == Language.TELUGU) nameTe else nameEn
}

/** Classifies whether an entry provides a full traditional verse, an excerpt, or an original retelling. */
enum class DevotionalTextType(val labelTe: String, val labelEn: String) {
    COMPLETE_TEXT("పూర్తి పాఠం", "Complete Text"),
    EXCERPT("సంగ్రహ శ్లోకం", "Excerpt"),
    ORIGINAL_RETELLING("మూలాధారిత కథనం", "Original Retelling"),
    UNAVAILABLE("అందుబాటులో లేదు", "Unavailable");

    fun label(language: Language): String = if (language == Language.TELUGU) labelTe else labelEn
}

/** Evidence-based review status replacing blanket verification dates. */
enum class VerificationStatus(val labelTe: String, val labelEn: String) {
    TRADITIONAL_SOURCE_REVIEWED("సాంప్రదాయ మూల సమీక్ష", "Traditional Source Reviewed"),
    EDITORIAL_SUMMARY("సంపాదకీయ సారాంశం", "Editorial Summary"),
    PENDING_REVIEW("సమీక్షలో ఉంది", "Pending Review");

    fun label(language: Language): String = if (language == Language.TELUGU) labelTe else labelEn
}

/**
 * Metadata for optional authorized devotional audio.
 * Only HTTPS recordings with explicit licensing metadata may be marked [isAuthorized] = true.
 */
data class DevotionalAudioMeta(
    val audioUrl: String? = null,
    val durationLabel: String? = null,
    val performerOrSource: String? = null,
    val license: String = "Pending authorized recording",
    val sourceUrl: String? = null,
    val isSeekable: Boolean = true,
    val isAuthorized: Boolean = false
) {
    fun hasPlayableAuthorizedStream(): Boolean =
        isAuthorized &&
            !audioUrl.isNullOrBlank() &&
            audioUrl.trim().startsWith("https://", ignoreCase = true)
}

/**
 * Versioned offline-first devotional content entry.
 * Backward-compatible stable IDs preserve existing favorites and reading history.
 */
data class DevotionalEntry(
    val id: String,
    val catalogVersion: String = DevotionalCatalog.CATALOG_VERSION,
    val category: DevotionalCategory,
    val deity: Deity,
    val titleTe: String,
    val titleEn: String,
    val originalText: String,
    val transliteration: String = "",
    val meaningTe: String,
    val meaningEn: String,
    val contextTe: String,
    val contextEn: String,
    val sourceAttribution: String,
    val sourceReference: String = "",
    val license: String = "Public Domain (Traditional Text)",
    val textType: DevotionalTextType = DevotionalTextType.EXCERPT,
    val verificationStatus: VerificationStatus = VerificationStatus.PENDING_REVIEW,
    /** Set only when supporting source evidence has been explicitly recorded; null otherwise. */
    val verifiedDate: String? = null,
    val keywords: List<String> = emptyList(),
    val relatedIds: List<String> = emptyList(),
    val audioMeta: DevotionalAudioMeta? = null
) {
    fun title(language: Language): String = if (language == Language.TELUGU) titleTe else titleEn
    fun meaning(language: Language): String = if (language == Language.TELUGU) meaningTe else meaningEn
    fun context(language: Language): String = if (language == Language.TELUGU) contextTe else contextEn
}
