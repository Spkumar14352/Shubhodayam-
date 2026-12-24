package com.example.data.model

enum class ChannelCategory(val key: String, val titleTe: String, val titleEn: String) {
    FAVORITES("Favorites", "ఇష్టమైనవి", "Favorites"),
    ALL("All", "అన్నీ", "All"),
    DEVOTIONAL("Devotional", "భక్తి & ఆధ్యాత్మికం", "Devotional"),
    TELUGU_NEWS("Telugu News", "తెలుగు వార్తలు", "Telugu News"),
    NATIONAL_NEWS("National News", "జాతీయ వార్తలు", "National News"),
    ENTERTAINMENT("Entertainment", "వినోదం", "Entertainment")
}

data class Channel(
    val id: String,
    val name: String,
    val nameTelugu: String,
    val category: String,
    val youtubeChannelId: String,
    val logoUrl: String = "",
    val enabled: Boolean = youtubeChannelId.isNotBlank(),
    val isVerified: Boolean = youtubeChannelId.isNotBlank(),
    val verificationNote: String = ""
) {
    fun getInitials(): String {
        val words = name.trim().split(" ")
        return when {
            words.size >= 2 -> "${words[0].take(1)}${words[1].take(1)}".uppercase()
            name.length >= 2 -> name.take(2).uppercase()
            else -> name.uppercase()
        }
    }
}

/**
 * Curated official YouTube broadcast catalogue.
 * Only channels with verified official `UC...` IDs are enabled (`enabledChannels`).
 * Unconfigured channels remain disabled until their official IDs are verified via YouTube Data API.
 */
object ChannelsData {
    private val CHANNEL_ID_REGEX = Regex("^UC[A-Za-z0-9_-]{22}$")

    val allChannels = listOf(
        // --- Devotional ---
        Channel(
            id = "bhakthi_tv",
            name = "Bhakthi TV",
            nameTelugu = "భక్తి టీవీ",
            category = "Devotional",
            youtubeChannelId = "UCSzOZ97LOpU-_AVlGfmD4rQ",
            enabled = true,
            isVerified = true,
            verificationNote = "Official @bhakthitv channel ID verified"
        ),
        Channel(
            id = "svbc_ttd",
            name = "SVBC TTD Live",
            nameTelugu = "ఎస్వీబీసీ (తిరుమల లైవ్)",
            category = "Devotional",
            youtubeChannelId = "UCS2Y83GD-fc7qqgNW5uj41g",
            enabled = true,
            isVerified = true,
            verificationNote = "Official SVBC TTD channel ID verified"
        ),
        Channel(
            id = "dd_yadagiri",
            name = "DD Yadagiri Devotional",
            nameTelugu = "డీడీ యాదగిరి",
            category = "Devotional",
            youtubeChannelId = "",
            enabled = false,
            isVerified = false,
            verificationNote = "Disabled: official UC channel ID not yet verified (@DoordarshanYADAGIRI)"
        ),
        Channel(
            id = "hindu_dharmam",
            name = "Hindu Dharmam TV",
            nameTelugu = "హిందూ ధర్మం టీవీ",
            category = "Devotional",
            youtubeChannelId = "",
            enabled = false,
            isVerified = false,
            verificationNote = "Disabled: official UC channel ID not yet verified (@HinduDharmam)"
        ),

        // --- Telugu News ---
        Channel(
            id = "tv9_telugu",
            name = "TV9 Telugu",
            nameTelugu = "టీవీ9 తెలుగు",
            category = "Telugu News",
            youtubeChannelId = "UCPXTXMecYqnRKNdqdVOGSFg",
            enabled = true,
            isVerified = true,
            verificationNote = "Official @TV9TeluguLive channel ID verified"
        ),
        Channel(
            id = "ntv_telugu",
            name = "NTV Telugu",
            nameTelugu = "ఎన్‌టీవీ తెలుగు",
            category = "Telugu News",
            youtubeChannelId = "UCumtYpCY26F6Jr3satUgMvA",
            enabled = true,
            isVerified = true,
            verificationNote = "Official @NTVTeluguLive channel ID verified"
        ),
        Channel(
            id = "abn_andhrajyothy",
            name = "ABN Andhra Jyothi",
            nameTelugu = "ఏబీఎన్ ఆంధ్రజ్యోతి",
            category = "Telugu News",
            youtubeChannelId = "UC_2irx_BQR7RsBKmUV9fePQ",
            enabled = true,
            isVerified = true,
            verificationNote = "Official @abntelugutv channel ID verified"
        ),
        Channel(
            id = "v6_news",
            name = "V6 News",
            nameTelugu = "వి6 న్యూస్",
            category = "Telugu News",
            youtubeChannelId = "UCDCMjD1XIAsCZsYHNMGVcog",
            enabled = true,
            isVerified = true,
            verificationNote = "Official @V6NewsTelugu channel ID verified"
        ),
        Channel(
            id = "sakshi_tv",
            name = "Sakshi TV",
            nameTelugu = "సాక్షి టీవీ",
            category = "Telugu News",
            youtubeChannelId = "UCQ_FATLW83q-4xJ2fsi8qAw",
            enabled = true,
            isVerified = true,
            verificationNote = "Official @SakshiTVLIVE channel ID verified"
        ),

        // --- National News ---
        Channel(
            id = "dd_india",
            name = "DD India Live",
            nameTelugu = "డీడీ ఇండియా",
            category = "National News",
            youtubeChannelId = "UCGDQNvybfDDeGTf4GtigXaw",
            enabled = true,
            isVerified = true,
            verificationNote = "Official DD India channel ID verified (PIB)"
        ),
        Channel(
            id = "sansad_tv",
            name = "Sansad TV",
            nameTelugu = "సంసద్ టీవీ",
            category = "National News",
            youtubeChannelId = "UCISgnSNwqQ2i8lhCun3KtQg",
            enabled = true,
            isVerified = true,
            verificationNote = "Official Sansad TV channel ID verified"
        ),
        Channel(
            id = "ndtv_india",
            name = "NDTV India",
            nameTelugu = "ఎన్డీటీవీ ఇండియా",
            category = "National News",
            youtubeChannelId = "UC9CYT9gSNLevX5ey2_6CK0Q",
            enabled = true,
            isVerified = true,
            verificationNote = "Official NDTV India channel ID verified"
        ),

        // --- Entertainment ---
        Channel(
            id = "etv_cinema",
            name = "ETV Cinema",
            nameTelugu = "ఈటీవీ సినిమా",
            category = "Entertainment",
            youtubeChannelId = "UC3Dvbf4eEov7YORy5nEioTA",
            enabled = true,
            isVerified = true,
            verificationNote = "Official ETV Cinema channel ID verified (Wikidata)"
        ),
        Channel(
            id = "gemini_comedy",
            name = "Gemini Comedy",
            nameTelugu = "జెమిని కామెడీ",
            category = "Entertainment",
            youtubeChannelId = "",
            enabled = false,
            isVerified = false,
            verificationNote = "Disabled: official UC channel ID not configured"
        ),
        Channel(
            id = "maa_gold",
            name = "Star Maa Gold",
            nameTelugu = "స్టార్ మా గోల్డ్",
            category = "Entertainment",
            youtubeChannelId = "",
            enabled = false,
            isVerified = false,
            verificationNote = "Disabled: official UC channel ID not configured"
        )
    )

    /** Only enabled channels with a valid, verified official YouTube UC channel ID. */
    val enabledChannels: List<Channel>
        get() = allChannels.filter {
            it.enabled && it.isVerified && CHANNEL_ID_REGEX.matches(it.youtubeChannelId)
        }

    fun getById(id: String): Channel =
        enabledChannels.find { it.id == id }
            ?: enabledChannels.firstOrNull()
            ?: allChannels.first()
}
