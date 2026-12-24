package com.example.data.temple

import com.example.data.model.Language
import java.net.URI
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure Kotlin great-circle (Haversine) GIS helper.
 * Calculates straight-line distances and initial compass bearings strictly on-device.
 * Invalid, NaN, infinite, or out-of-range WGS-84 coordinates return null (never 0.0)
 * and are excluded from spatial rankings and route distance totals.
 * Does NOT fabricate road-driving distances or travel durations.
 */
object GeoDistanceEngine {
    const val EARTH_RADIUS_KM = 6371.0088

    fun isValidCoordinate(lat: Double, lon: Double): Boolean =
        lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0

    fun isValidHttpsUrl(rawUrl: String?): Boolean {
        val candidate = rawUrl?.trim().orEmpty()
        if (candidate.isEmpty()) return false
        return runCatching {
            val uri = URI(candidate)
            uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
        }.getOrDefault(false)
    }

    /**
     * Great-circle straight-line distance in kilometers between two WGS-84 coordinates.
     * Returns `null` if either coordinate is NaN, infinite, or outside [-90..90] / [-180..180].
     */
    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double? {
        if (!isValidCoordinate(lat1, lon1) || !isValidCoordinate(lat2, lon2)) return null
        if (lat1 == lat2 && lon1 == lon2) return 0.0

        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val sinLat = sin(dLat / 2.0)
        val sinLon = sin(dLon / 2.0)
        val a = (sinLat * sinLat) + cos(rLat1) * cos(rLat2) * (sinLon * sinLon)
        val clamped = a.coerceIn(0.0, 1.0)
        val c = 2.0 * atan2(sqrt(clamped), sqrt(1.0 - clamped))
        return EARTH_RADIUS_KM * c
    }

    /**
     * Initial compass bearing in degrees [0, 360) from origin to destination.
     * Returns `null` if either coordinate is invalid.
     */
    fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double? {
        if (!isValidCoordinate(lat1, lon1) || !isValidCoordinate(lat2, lon2)) return null
        if (lat1 == lat2 && lon1 == lon2) return 0.0

        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val dLon = Math.toRadians(lon2 - lon1)
        val y = sin(dLon) * cos(rLat2)
        val x = cos(rLat1) * sin(rLat2) - sin(rLat1) * cos(rLat2) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    fun cardinalDirection(bearingDeg: Double, language: Language): String {
        if (!bearingDeg.isFinite()) return if (language == Language.TELUGU) "—" else "—"
        val norm = ((bearingDeg % 360.0) + 360.0) % 360.0
        val idx = (((norm + 22.5) / 45.0).toInt()) % 8
        return if (language == Language.TELUGU) {
            listOf("ఉత్తరం", "ఈశాన్యం", "తూర్పు", "ఆగ్నేయం", "దక్షిణం", "నైరుతి", "పడమర", "వాయువ్యం")[idx]
        } else {
            listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")[idx]
        }
    }

    fun formatDistance(distanceKm: Double, language: Language): String {
        if (!distanceKm.isFinite() || distanceKm < 0.0) {
            return if (language == Language.TELUGU) "అందుబాటులో లేదు" else "N/A"
        }
        return if (distanceKm < 1.0) {
            val meters = (distanceKm * 1000.0).toInt()
            if (language == Language.TELUGU) "$meters మీ." else "$meters m"
        } else if (distanceKm < 100.0) {
            val formatted = String.format(Locale.US, "%.1f", distanceKm)
            if (language == Language.TELUGU) "$formatted కి.మీ." else "$formatted km"
        } else {
            val rounded = distanceKm.toInt()
            if (language == Language.TELUGU) "$rounded కి.మీ." else "$rounded km"
        }
    }

    /**
     * Rounds a valid non-negative distance to a display-appropriate precision:
     * 0.1 km below 100 km, whole km at or above 100 km. Returns null for invalid input.
     */
    fun roundDistanceKm(distanceKm: Double): Double? {
        if (!distanceKm.isFinite() || distanceKm < 0.0) return null
        return if (distanceKm < 100.0) {
            kotlin.math.round(distanceKm * 10.0) / 10.0
        } else {
            kotlin.math.round(distanceKm)
        }
    }

    /**
     * Formats location fix accuracy honestly without exposing raw coordinates.
     */
    fun formatDistanceAccuracy(
        accuracyMeters: Float?,
        isApproximate: Boolean,
        language: Language
    ): String {
        val isTe = language == Language.TELUGU
        val validMeters = accuracyMeters?.takeIf { it.isFinite() && it >= 0f }
        return if (validMeters == null) {
            if (isApproximate) {
                if (isTe) "సుమారు స్థానం" else "Approximate location"
            } else {
                if (isTe) "ఖచ్చితమైన స్థానం" else "Precise location"
            }
        } else if (validMeters >= 1000f) {
            val km = String.format(Locale.US, "%.1f", validMeters / 1000f)
            if (isTe) "సుమారు ±$km కి.మీ." else "Approx. ±$km km"
        } else {
            val m = kotlin.math.round(validMeters).toInt()
            if (isTe) "సుమారు ±$m మీ." else "Approx. ±$m m"
        }
    }

    /**
     * Checks whether a location timestamp is fresh within [maxAgeMs].
     */
    fun isOriginFresh(
        timestampMs: Long,
        nowMs: Long,
        maxAgeMs: Long = 15L * 60L * 1000L
    ): Boolean {
        if (timestampMs <= 0L) return false
        if (nowMs < timestampMs) return true
        return (nowMs - timestampMs) <= maxAgeMs
    }

    /**
     * Formats a concise relative freshness label for an in-memory location fix.
     */
    fun formatFreshnessLabel(timestampMs: Long, nowMs: Long, language: Language): String {
        val isTe = language == Language.TELUGU
        if (timestampMs <= 0L) {
            return if (isTe) "సమయం అందుబాటులో లేదు" else "Time unavailable"
        }
        val ageMs = (nowMs - timestampMs).coerceAtLeast(0L)
        val minutes = ageMs / 60_000L
        return when {
            minutes < 1L -> if (isTe) "ఇప్పుడే అప్‌డేట్ అయింది" else "Updated just now"
            minutes < 60L -> if (isTe) "$minutes ని. క్రితం" else "${minutes}m ago"
            else -> {
                val hours = minutes / 60L
                if (isTe) "$hours గం. క్రితం" else "${hours}h ago"
            }
        }
    }

    /**
     * Ranks valid-coordinate temples by ascending straight-line distance from origin,
     * with deterministic tie-breaking by temple ID. Returns empty list if origin is invalid.
     */
    fun rankTemples(
        temples: List<TempleEntry>,
        originLat: Double,
        originLon: Double
    ): List<TempleWithDistance> {
        if (!isValidCoordinate(originLat, originLon)) return emptyList()
        return temples.mapNotNull { t ->
            val distance = haversineKm(originLat, originLon, t.latitude, t.longitude) ?: return@mapNotNull null
            val bearing = bearingDegrees(originLat, originLon, t.latitude, t.longitude) ?: 0.0
            TempleWithDistance(
                temple = t,
                distanceKm = distance,
                bearingDegrees = bearing
            )
        }.sortedWith(compareBy<TempleWithDistance> { it.distanceKm }.thenBy { it.temple.id })
    }

    /**
     * Greedy nearest-neighbor straight-line stop ordering starting from origin coordinates.
     * Transparently documented in UI as a heuristic straight-line suggestion, not an optimal road route.
     * Invalid-coordinate or unknown stops are preserved at the end rather than falsely treated as 0 km away.
     */
    fun optimizeStopOrder(
        stops: List<PilgrimageStop>,
        templeLookup: Map<String, TempleEntry>,
        originLat: Double,
        originLon: Double
    ): List<PilgrimageStop> {
        if (stops.size <= 1 || !isValidCoordinate(originLat, originLon)) return stops
        val validRemaining = mutableListOf<PilgrimageStop>()
        val unplaceable = mutableListOf<PilgrimageStop>()
        for (stop in stops) {
            val t = templeLookup[stop.templeId]
            if (t != null && isValidCoordinate(t.latitude, t.longitude)) {
                validRemaining.add(stop)
            } else {
                unplaceable.add(stop)
            }
        }
        val ordered = mutableListOf<PilgrimageStop>()
        var curLat = originLat
        var curLon = originLon

        while (validRemaining.isNotEmpty()) {
            var bestIdx = 0
            var bestDist = Double.POSITIVE_INFINITY
            var bestId = ""
            for (i in validRemaining.indices) {
                val stop = validRemaining[i]
                val t = templeLookup[stop.templeId] ?: continue
                val d = haversineKm(curLat, curLon, t.latitude, t.longitude) ?: continue
                if (d < bestDist || (d == bestDist && t.id < bestId)) {
                    bestDist = d
                    bestIdx = i
                    bestId = t.id
                }
            }
            val next = validRemaining.removeAt(bestIdx)
            ordered.add(next)
            templeLookup[next.templeId]?.let {
                if (isValidCoordinate(it.latitude, it.longitude)) {
                    curLat = it.latitude
                    curLon = it.longitude
                }
            }
        }
        return ordered + unplaceable
    }

    /**
     * Total straight-line route distance from origin through each valid stop in sequence.
     * Skips unknown or invalid-coordinate stops instead of corrupting the sum.
     */
    fun totalStraightLineKm(
        stops: List<PilgrimageStop>,
        templeLookup: Map<String, TempleEntry>,
        originLat: Double,
        originLon: Double
    ): Double {
        if (!isValidCoordinate(originLat, originLon)) return 0.0
        var total = 0.0
        var curLat = originLat
        var curLon = originLon
        for (stop in stops) {
            val t = templeLookup[stop.templeId] ?: continue
            val leg = haversineKm(curLat, curLon, t.latitude, t.longitude) ?: continue
            total += leg
            curLat = t.latitude
            curLon = t.longitude
        }
        return total
    }

    /** Builds a zero-permission `geo:` URI for Android Maps apps, or null for invalid coordinates. */
    fun buildGeoUri(temple: TempleEntry): String? {
        if (!isValidCoordinate(temple.latitude, temple.longitude)) return null
        val label = URLEncoder.encode(temple.nameEn, "UTF-8")
        val lat = String.format(Locale.US, "%.6f", temple.latitude)
        val lon = String.format(Locale.US, "%.6f", temple.longitude)
        return "geo:$lat,$lon?q=$lat,$lon($label)"
    }

    /** Builds an HTTPS Google Maps directions fallback URI, or null for invalid coordinates. */
    fun buildDirectionsWebUrl(temple: TempleEntry): String? {
        if (!isValidCoordinate(temple.latitude, temple.longitude)) return null
        val lat = String.format(Locale.US, "%.6f", temple.latitude)
        val lon = String.format(Locale.US, "%.6f", temple.longitude)
        return "https://www.google.com/maps/dir/?api=1&destination=$lat,$lon"
    }

    /** Builds an HTTPS Google Maps pin URL fallback, or null for invalid coordinates. */
    fun buildMapPinWebUrl(temple: TempleEntry): String? {
        if (!isValidCoordinate(temple.latitude, temple.longitude)) return null
        val lat = String.format(Locale.US, "%.6f", temple.latitude)
        val lon = String.format(Locale.US, "%.6f", temple.longitude)
        return "https://www.google.com/maps/search/?api=1&query=$lat,$lon"
    }
}
