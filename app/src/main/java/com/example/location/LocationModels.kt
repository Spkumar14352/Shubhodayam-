package com.example.location

import com.example.data.model.City
import com.example.data.model.Language
import com.example.data.temple.GeoDistanceEngine

enum class LocationAccuracyLevel {
    PRECISE,
    APPROXIMATE
}

enum class LocationRequestMode {
    APPROXIMATE,
    PRECISE
}

enum class LocationFailureReason {
    PERMISSION_DENIED,
    PERMANENTLY_DENIED,
    SERVICES_DISABLED,
    PROVIDER_UNAVAILABLE,
    TIMEOUT,
    INVALID_COORDINATES,
    STALE_LOCATION,
    CANCELLED,
    UNKNOWN
}

/**
 * In-memory foreground device location snapshot.
 * Intentionally never logged or persisted to disk, Supabase, Gemini, or AdMob.
 */
data class DeviceLocationFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float? = null,
    val timestampMs: Long,
    val accuracyLevel: LocationAccuracyLevel,
    val providerName: String = "android_location"
) {
    fun isValid(): Boolean =
        GeoDistanceEngine.isValidCoordinate(latitude, longitude) &&
            (accuracyMeters == null || (accuracyMeters.isFinite() && accuracyMeters >= 0f))

    fun isFresh(nowMs: Long, maxAgeMs: Long = DEFAULT_MAX_AGE_MS): Boolean {
        if (timestampMs <= 0L || nowMs < timestampMs) return timestampMs > 0L
        return (nowMs - timestampMs) <= maxAgeMs
    }

    companion object {
        const val DEFAULT_MAX_AGE_MS = 15L * 60L * 1000L // 15 minutes
    }
}

sealed interface LocationFetchResult {
    data class Success(val fix: DeviceLocationFix) : LocationFetchResult
    data class Failure(val reason: LocationFailureReason) : LocationFetchResult
}

/**
 * Separate origin model for Temple Discovery & Pilgrimage Planner.
 * Changing this origin NEVER silently alters the selected Panchangam city.
 */
sealed interface TempleDiscoveryOrigin {
    val latitude: Double?
    val longitude: Double?
    val hasValidCoordinates: Boolean

    fun displayLabel(language: Language): String
    fun sourceLabel(language: Language): String

    data class DeviceLocation(
        val fix: DeviceLocationFix,
        val nearestCity: City? = null
    ) : TempleDiscoveryOrigin {
        override val latitude: Double = fix.latitude
        override val longitude: Double = fix.longitude
        override val hasValidCoordinates: Boolean = fix.isValid()

        override fun displayLabel(language: Language): String {
            val base = if (language == Language.TELUGU) "ప్రస్తుత స్థానం" else "Current Location"
            val city = nearestCity ?: return base
            val nearLabel = if (language == Language.TELUGU) "${city.nameTe} సమీపం" else "Near ${city.nameEn}"
            return "$base • $nearLabel"
        }

        override fun sourceLabel(language: Language): String {
            val isTe = language == Language.TELUGU
            return when (fix.accuracyLevel) {
                LocationAccuracyLevel.PRECISE -> if (isTe) "GPS • ఖచ్చితం" else "GPS • Precise"
                LocationAccuracyLevel.APPROXIMATE -> if (isTe) "GPS • సుమారు" else "GPS • Approximate"
            }
        }
    }

    data class ManualCity(val city: City) : TempleDiscoveryOrigin {
        override val latitude: Double = city.latitude
        override val longitude: Double = city.longitude
        override val hasValidCoordinates: Boolean = GeoDistanceEngine.isValidCoordinate(city.latitude, city.longitude)

        override fun displayLabel(language: Language): String =
            if (language == Language.TELUGU) city.nameTe else city.nameEn

        override fun sourceLabel(language: Language): String =
            if (language == Language.TELUGU) "మాన్యువల్ నగరం" else "Manual City"
    }

    data class LocationUnavailable(val reason: LocationFailureReason? = null) : TempleDiscoveryOrigin {
        override val latitude: Double? = null
        override val longitude: Double? = null
        override val hasValidCoordinates: Boolean = false

        override fun displayLabel(language: Language): String =
            if (language == Language.TELUGU) "స్థానం అందుబాటులో లేదు" else "Location Unavailable"

        override fun sourceLabel(language: Language): String =
            if (language == Language.TELUGU) "నగరాన్ని ఎంచుకోండి" else "Select a city"
    }
}

/**
 * Testable foreground-only location provider abstraction.
 * Implementations must never request background location or persist/log precise coordinates.
 */
interface LocationProvider {
    fun hasCoarsePermission(): Boolean
    fun hasFinePermission(): Boolean
    fun isLocationEnabled(): Boolean
    suspend fun getCurrentLocation(
        mode: LocationRequestMode,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS
    ): LocationFetchResult

    companion object {
        const val DEFAULT_TIMEOUT_MS = 10_000L
    }
}
