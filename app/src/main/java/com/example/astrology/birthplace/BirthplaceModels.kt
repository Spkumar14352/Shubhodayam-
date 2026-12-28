package com.example.astrology.birthplace

import com.example.data.model.Language
import java.time.ZoneId

/**
 * Origin and precision tier of a birthplace coordinate pair.
 * Never claims village-level or street-address precision for city centroids.
 */
enum class CoordinatePrecision(
    val labelEn: String,
    val labelTe: String,
    val isApproximateCentroid: Boolean,
) {
    CITY_CENTROID(
        labelEn = "Verified city centroid (not street-level)",
        labelTe = "ధృవీకరించబడిన నగర కేంద్రం (వీధి స్థాయి కాదు)",
        isApproximateCentroid = true,
    ),
    TOWN_CENTROID(
        labelEn = "Approximate town centroid (not street-level)",
        labelTe = "సుమారు పట్టణ కేంద్రం (వీధి స్థాయి కాదు)",
        isApproximateCentroid = true,
    ),
    MANUAL_USER_ENTRY(
        labelEn = "Unverified user-entered coordinates",
        labelTe = "ధృవీకరించబడని వినియోగదారు నమోదు చేసిన అక్షాంశ/రేఖాంశాలు",
        isApproximateCentroid = false,
    );

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn
}

enum class BirthplaceVerificationStatus(
    val labelEn: String,
    val labelTe: String,
) {
    VERIFIED_CROSSCHECKED(
        labelEn = "Cross-checked (≤5 km)",
        labelTe = "సరిపోల్చబడింది (≤5 కి.మీ.)",
    ),
    DISCREPANCY_FLAGGED(
        labelEn = "Centroid offset flagged (>5 km)",
        labelTe = "కేంద్ర బిందువు వ్యత్యాసం గుర్తించబడింది (>5 కి.మీ.)",
    ),
    UNVERIFIED(
        labelEn = "Pending external verification",
        labelTe = "బాహ్య ధృవీకరణ పెండింగ్‌లో ఉంది",
    ),
}

/**
 * Versioned offline-first birthplace catalog entry (WGS-84 datum).
 */
data class BirthplaceEntry(
    val id: String,
    val nameEn: String,
    val nameTe: String,
    val districtEn: String,
    val districtTe: String,
    val stateEn: String,
    val stateTe: String,
    val countryEn: String = "India",
    val countryTe: String = "భారతదేశం",
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String = "Asia/Kolkata",
    val aliases: List<String> = emptyList(),
    val precision: CoordinatePrecision = CoordinatePrecision.CITY_CENTROID,
    val recordId: String = "",
    val sourceUrl: String = "",
    val verifiedDate: String = BirthplaceCatalog.LAST_VERIFIED_DATE,
    val coordinateConvention: String = BirthplaceCatalog.DEFAULT_COORDINATE_CONVENTION,
    val precisionNote: String = BirthplaceCatalog.DEFAULT_PRECISION_NOTE,
    val verificationStatus: BirthplaceVerificationStatus = BirthplaceVerificationStatus.UNVERIFIED,
    val sourceRef: String = BirthplaceCatalog.DEFAULT_SOURCE_REF,
    val licenseInfo: String = BirthplaceCatalog.DEFAULT_LICENSE_INFO,
    val priorityRegion: Boolean = false,
    /** Documented heuristic centroid radius in km (NOT a guaranteed street-level bound). */
    val uncertaintyRadiusKm: Double? = null,
) {
    fun displayName(language: Language): String =
        if (language == Language.TELUGU) nameTe else nameEn

    fun subtitle(language: Language): String =
        if (language == Language.TELUGU) {
            "$districtTe • $stateTe"
        } else {
            "$districtEn • $stateEn"
        }

    fun toSelectedBirthplace(): SelectedBirthplace = SelectedBirthplace(
        catalogId = id,
        name = nameEn,
        nameTe = nameTe,
        district = districtEn,
        state = stateEn,
        country = countryEn,
        latitude = latitude,
        longitude = longitude,
        timeZoneId = timeZoneId,
        precision = precision,
        sourceRef = if (recordId.isNotBlank()) "Wikidata $recordId ($sourceUrl)" else sourceRef,
        isManual = false,
        uncertaintyRadiusKm = uncertaintyRadiusKm ?: if (precision == CoordinatePrecision.TOWN_CENTROID) 10.0 else 5.0,
    )
}

/**
 * Selected or manually entered birthplace stored inside a birth profile.
 * Strictly isolated from current GPS location, Panchangam city, and Temple Directory origin.
 */
data class SelectedBirthplace(
    val catalogId: String? = null,
    val name: String,
    val nameTe: String? = null,
    val district: String = "",
    val state: String = "",
    val country: String = "India",
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String,
    val precision: CoordinatePrecision = CoordinatePrecision.CITY_CENTROID,
    val sourceRef: String = BirthplaceCatalog.DEFAULT_SOURCE_REF,
    val isManual: Boolean = false,
    /** Optional documented centroid uncertainty radius (km). Null falls back to heuristic tier. */
    val uncertaintyRadiusKm: Double? = null,
) {
    fun effectiveUncertaintyRadiusKm(): Double? = when {
        uncertaintyRadiusKm != null && uncertaintyRadiusKm.isFinite() && uncertaintyRadiusKm > 0.0 -> uncertaintyRadiusKm
        precision == CoordinatePrecision.CITY_CENTROID -> 10.0
        precision == CoordinatePrecision.TOWN_CENTROID -> 15.0
        else -> null
    }
    fun displayName(language: Language): String =
        if (language == Language.TELUGU && !nameTe.isNullOrBlank()) nameTe else name

    fun locationSummary(language: Language): String {
        val parts = listOf(district, state, country).map { it.trim() }.filter { it.isNotEmpty() }
        return if (parts.isNotEmpty()) parts.joinToString(", ") else displayName(language)
    }

    fun coordinatesLabel(): String = "%.4f°N, %.4f°E".let {
        val latDir = if (latitude >= 0) "N" else "S"
        val lonDir = if (longitude >= 0) "E" else "W"
        String.format(java.util.Locale.US, "%.4f°%s, %.4f°%s", kotlin.math.abs(latitude), latDir, kotlin.math.abs(longitude), lonDir)
    }
}

sealed interface ManualBirthplaceValidation {
    data class Valid(val birthplace: SelectedBirthplace) : ManualBirthplaceValidation
    data class Invalid(val field: Field, val messageEn: String, val messageTe: String) : ManualBirthplaceValidation {
        enum class Field { NAME, LATITUDE, LONGITUDE, TIMEZONE }
        fun message(language: Language): String =
            if (language == Language.TELUGU) messageTe else messageEn
    }
}

object BirthplaceInputValidator {
    private const val KM_PER_DEG_LAT = 111.32

    /** Converts a radial uncertainty in km into (ΔlatDeg, ΔlonDeg) using WGS-84 spherical scaling. */
    fun coordinateOffsetDeg(latitudeDeg: Double, radiusKm: Double): Pair<Double, Double> {
        val safeKm = radiusKm.coerceAtLeast(0.0)
        val latOffset = (safeKm / KM_PER_DEG_LAT).coerceAtMost(2.0)
        val cosLat = kotlin.math.cos(Math.toRadians(latitudeDeg.coerceIn(-89.0, 89.0))).let { kotlin.math.abs(it).coerceAtLeast(0.05) }
        val lonOffset = (safeKm / (KM_PER_DEG_LAT * cosLat)).coerceAtMost(5.0)
        return latOffset to lonOffset
    }

    fun isValidCoordinate(lat: Double, lon: Double): Boolean =
        lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0

    fun isValidTimeZoneId(zoneId: String): Boolean {
        val trimmed = zoneId.trim()
        if (trimmed.isEmpty()) return false
        return try {
            ZoneId.of(trimmed)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun validateManualEntry(
        name: String,
        district: String = "",
        state: String = "",
        country: String = "",
        latitudeText: String,
        longitudeText: String,
        timeZoneId: String,
    ): ManualBirthplaceValidation {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            return ManualBirthplaceValidation.Invalid(
                field = ManualBirthplaceValidation.Invalid.Field.NAME,
                messageEn = "Enter a birthplace name.",
                messageTe = "జన్మస్థలం పేరును నమోదు చేయండి.",
            )
        }
        val lat = latitudeText.trim().toDoubleOrNull()
        if (lat == null || !lat.isFinite() || lat !in -90.0..90.0) {
            return ManualBirthplaceValidation.Invalid(
                field = ManualBirthplaceValidation.Invalid.Field.LATITUDE,
                messageEn = "Latitude must be a number between -90 and +90.",
                messageTe = "అక్షాంశం (Latitude) -90 నుండి +90 మధ్య ఉండాలి.",
            )
        }
        val lon = longitudeText.trim().toDoubleOrNull()
        if (lon == null || !lon.isFinite() || lon !in -180.0..180.0) {
            return ManualBirthplaceValidation.Invalid(
                field = ManualBirthplaceValidation.Invalid.Field.LONGITUDE,
                messageEn = "Longitude must be a number between -180 and +180.",
                messageTe = "రేఖాంశం (Longitude) -180 నుండి +180 మధ్య ఉండాలి.",
            )
        }
        val cleanTz = timeZoneId.trim()
        if (!isValidTimeZoneId(cleanTz)) {
            return ManualBirthplaceValidation.Invalid(
                field = ManualBirthplaceValidation.Invalid.Field.TIMEZONE,
                messageEn = "Enter a valid IANA timezone (for example, Asia/Kolkata or America/New_York).",
                messageTe = "చెల్లుబాటు అయ్యే IANA టైమ్‌జోన్ నమోదు చేయండి (ఉదా: Asia/Kolkata).",
            )
        }
        return ManualBirthplaceValidation.Valid(
            SelectedBirthplace(
                catalogId = null,
                name = cleanName,
                nameTe = null,
                district = district.trim(),
                state = state.trim(),
                country = country.trim(),
                latitude = lat,
                longitude = lon,
                timeZoneId = cleanTz,
                precision = CoordinatePrecision.MANUAL_USER_ENTRY,
                sourceRef = "manual_user_entry",
                isManual = true,
            ),
        )
    }
}
