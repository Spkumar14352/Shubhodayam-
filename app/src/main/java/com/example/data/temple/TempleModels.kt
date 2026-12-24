package com.example.data.temple

import com.example.data.model.Language
import java.time.LocalDate
import java.util.UUID

enum class TempleState(val code: String, val labelTe: String, val labelEn: String) {
    ANDHRA_PRADESH("AP", "ఆంధ్రప్రదేశ్", "Andhra Pradesh"),
    TELANGANA("TS", "తెలంగాణ", "Telangana");

    fun label(language: Language): String = if (language == Language.TELUGU) labelTe else labelEn
}

enum class TempleDeity(val labelTe: String, val labelEn: String) {
    VENKATESWARA("శ్రీ వేంకటేశ్వర స్వామి", "Sri Venkateswara"),
    SHIVA("పరమేశ్వరుడు (శివుడు)", "Lord Shiva"),
    DEVI("అమ్మవారు / శక్తి", "Goddess Devi / Shakti"),
    RAMA("శ్రీరాముడు", "Sri Rama"),
    NARASIMHA("శ్రీ లక్ష్మీ నరసింహ స్వామి", "Sri Lakshmi Narasimha"),
    GANESHA("శ్రీ వినాయకుడు", "Sri Ganesha"),
    SURYA("సూర్య భగవానుడు", "Lord Surya"),
    HANUMAN("శ్రీ ఆంజనేయ స్వామి", "Lord Hanuman"),
    VISHNU("శ్రీ మహావిష్ణువు", "Lord Vishnu"),
    SARASWATI("శ్రీ సరస్వతి దేవి", "Goddess Saraswati");

    fun label(language: Language): String = if (language == Language.TELUGU) labelTe else labelEn
}

enum class TempleCategory(val labelTe: String, val labelEn: String) {
    JYOTIRLINGA("జ్యోతిర్లింగం", "Jyotirlinga"),
    SHAKTI_PEETHA("శక్తి పీఠం", "Shakti Peetha"),
    PANCHARAMA("పంచారామం", "Pancharama"),
    SWAYAMBHU("స్వయంభూ క్షేత్రం", "Swayambhu Kshetram"),
    DIVYA_DESAM("దివ్య దేశం", "Divya Desam"),
    HILL_SHRINE("గిరి క్షేత్రం", "Hill Shrine"),
    RIVER_SHRINE("నదీ తీర క్షేత్రం", "River Shrine"),
    HISTORIC_HERITAGE("చారిత్రక ఆలయం", "Historic Heritage");

    fun label(language: Language): String = if (language == Language.TELUGU) labelTe else labelEn
}

enum class VerificationStatus(val labelTe: String, val labelEn: String) {
    OFFICIAL_SOURCE_LISTED("అధికారిక మూలం జాబితా", "Official Source Listed");

    fun label(language: Language): String = if (language == Language.TELUGU) labelTe else labelEn
}

enum class CoordinateAccuracy(val labelTe: String, val labelEn: String) {
    EXACT_PIN("ఖచ్చితమైన స్థానం", "Exact Pin"),
    APPROXIMATE_TOWN("సుమారు పట్టణ/క్షేత్ర స్థానం", "Approximate Town/Shrine"),
    UNVERIFIED("నిర్ధారించబడలేదు", "Unverified");

    fun label(language: Language): String = if (language == Language.TELUGU) labelTe else labelEn
}

enum class LocationVerificationStatus(val labelTe: String, val labelEn: String) {
    SOURCE_VERIFIED("మూలం నిర్ధారించబడింది", "Source Verified"),
    APPROXIMATE("సుమారుగా గుర్తించబడింది", "Approximate (Field Check Pending)"),
    UNVERIFIED("నిర్ధారించబడలేదు", "Unverified");

    fun label(language: Language): String = if (language == Language.TELUGU) labelTe else labelEn
}

data class TempleEntry(
    val id: String,
    val nameTe: String,
    val nameEn: String,
    val deity: TempleDeity,
    val state: TempleState,
    val districtTe: String,
    val districtEn: String,
    val townTe: String,
    val townEn: String,
    val latitude: Double,
    val longitude: Double,
    val categories: List<TempleCategory>,
    val significanceTe: String,
    val significanceEn: String,
    val majorFestivalsTe: List<String>,
    val majorFestivalsEn: List<String>,
    val visitingGuidanceTe: String,
    val visitingGuidanceEn: String,
    val officialSourceName: String,
    val officialSourceUrl: String,
    val alternateNamesTe: List<String> = emptyList(),
    val alternateNamesEn: List<String> = emptyList(),
    val verifiedAddressTe: String? = null,
    val verifiedAddressEn: String? = null,
    val verificationStatus: VerificationStatus = VerificationStatus.OFFICIAL_SOURCE_LISTED,
    val coordinateSource: String = "Approximate locality reference (not field-surveyed entrance pin)",
    val coordinateAccuracy: CoordinateAccuracy = CoordinateAccuracy.APPROXIMATE_TOWN,
    val locationVerificationStatus: LocationVerificationStatus = LocationVerificationStatus.APPROXIMATE,
    val uncertaintyMeters: Int? = null,
    val sourceVerifiedDateIso: String? = null,
    val lastReviewedIso: String? = null,
    val linkedDevotionalIds: List<String> = emptyList(),
    val linkedPoojaId: String? = null
) {
    fun name(language: Language): String = if (language == Language.TELUGU) nameTe else nameEn
    fun district(language: Language): String = if (language == Language.TELUGU) districtTe else districtEn
    fun town(language: Language): String = if (language == Language.TELUGU) townTe else townEn
    fun locationLine(language: Language): String = "${town(language)}, ${district(language)}, ${state.label(language)}"
    fun significance(language: Language): String = if (language == Language.TELUGU) significanceTe else significanceEn
    fun festivals(language: Language): List<String> = if (language == Language.TELUGU) majorFestivalsTe else majorFestivalsEn
    fun visitingGuidance(language: Language): String = if (language == Language.TELUGU) visitingGuidanceTe else visitingGuidanceEn
    fun hasValidCoordinates(): Boolean = GeoDistanceEngine.isValidCoordinate(latitude, longitude)
    fun needsLocationCaution(): Boolean = locationVerificationStatus != LocationVerificationStatus.SOURCE_VERIFIED ||
        coordinateAccuracy != CoordinateAccuracy.EXACT_PIN
}

enum class TempleSortMode(val labelTe: String, val labelEn: String) {
    NEAREST("సమీపం నుండి", "Nearest First"),
    NAME("పేరు క్రమం", "Name (A–Z)");

    fun label(language: Language): String = if (language == Language.TELUGU) labelTe else labelEn
}

enum class TempleRadiusFilter(val radiusKm: Double?, val labelTe: String, val labelEn: String) {
    KM_5(5.0, "5 కి.మీ.", "5 km"),
    KM_10(10.0, "10 కి.మీ.", "10 km"),
    KM_25(25.0, "25 కి.మీ.", "25 km"),
    KM_50(50.0, "50 కి.మీ.", "50 km"),
    KM_100(100.0, "100 కి.మీ.", "100 km"),
    KM_150(150.0, "150 కి.మీ.", "150 km"),
    KM_300(300.0, "300 కి.మీ.", "300 km"),
    ALL(null, "అన్నీ", "All");

    fun label(language: Language): String = if (language == Language.TELUGU) labelTe else labelEn
}

data class TempleWithDistance(
    val temple: TempleEntry,
    val distanceKm: Double,
    val bearingDegrees: Double
)

data class PilgrimageStop(
    val templeId: String,
    val dayNumber: Int = 1,
    val isVisited: Boolean = false,
    val note: String = ""
)

data class PilgrimagePlan(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val targetDateIso: String? = null,
    val notes: String = "",
    val stops: List<PilgrimageStop> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis()
) {
    fun isValid(): Boolean = id.isNotBlank() && title.trim().isNotEmpty()
    fun parsedTargetDate(): LocalDate? = targetDateIso?.trim()?.takeIf { it.isNotEmpty() }?.let {
        runCatching { LocalDate.parse(it) }.getOrNull()
    }
    val visitedCount: Int get() = stops.count { it.isVisited }
}

data class TempleUserState(
    val schemaVersion: Int = 2,
    val favoriteIds: Set<String> = emptySet(),
    val visitedDatesByTempleId: Map<String, String> = emptyMap(),
    val notesByTempleId: Map<String, String> = emptyMap(),
    val recentlyViewedIds: List<String> = emptyList()
) {
    fun isFavorite(templeId: String): Boolean = templeId in favoriteIds
    fun isVisited(templeId: String): Boolean = templeId in visitedDatesByTempleId
}

data class PilgrimagePlannerState(
    val schemaVersion: Int = 1,
    val plans: List<PilgrimagePlan> = emptyList(),
    val activePlanId: String? = null
) {
    val activePlan: PilgrimagePlan? get() = plans.firstOrNull { it.id == activePlanId }
}
