package com.example.data.temple

import com.example.data.model.Language
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure Kotlin great-circle (Haversine) GIS helper.
 * Calculates straight-line distances and initial compass bearings strictly on-device.
 * Does NOT fabricate road-driving distances or travel durations.
 */
object GeoDistanceEngine {
    const val EARTH_RADIUS_KM = 6371.0088

    fun isValidCoordinate(lat: Double, lon: Double): Boolean =
        lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0

    /** Great-circle straight-line distance in kilometers between two WGS-84 coordinates. */
    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        if (!isValidCoordinate(lat1, lon1) || !isValidCoordinate(lat2, lon2)) return 0.0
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

    /** Initial compass bearing in degrees [0, 360) from origin to destination. */
    fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        if (!isValidCoordinate(lat1, lon1) || !isValidCoordinate(lat2, lon2)) return 0.0
        if (lat1 == lat2 && lon1 == lon2) return 0.0

        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val dLon = Math.toRadians(lon2 - lon1)
        val y = sin(dLon) * cos(rLat2)
        val x = cos(rLat1) * sin(rLat2) - sin(rLat1) * cos(rLat2) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    fun cardinalDirection(bearingDeg: Double, language: Language): String {
        val norm = ((bearingDeg % 360.0) + 360.0) % 360.0
        val idx = (((norm + 22.5) / 45.0).toInt()) % 8
        return if (language == Language.TELUGU) {
            listOf("ఉత్తరం", "ఈశాన్యం", "తూర్పు", "ఆగ్నేయం", "దక్షిణం", "నైరుతి", "పడమర", "వాయువ్యం")[idx]
        } else {
            listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")[idx]
        }
    }

    fun formatDistance(distanceKm: Double, language: Language): String {
        val safe = distanceKm.coerceAtLeast(0.0)
        return if (safe < 1.0) {
            val meters = (safe * 1000.0).toInt()
            if (language == Language.TELUGU) "$meters మీ." else "$meters m"
        } else if (safe < 100.0) {
            val formatted = String.format(Locale.US, "%.1f", safe)
            if (language == Language.TELUGU) "$formatted కి.మీ." else "$formatted km"
        } else {
            val rounded = safe.toInt()
            if (language == Language.TELUGU) "$rounded కి.మీ." else "$rounded km"
        }
    }

    fun rankTemples(
        temples: List<TempleEntry>,
        originLat: Double,
        originLon: Double
    ): List<TempleWithDistance> = temples.map { t ->
        TempleWithDistance(
            temple = t,
            distanceKm = haversineKm(originLat, originLon, t.latitude, t.longitude),
            bearingDegrees = bearingDegrees(originLat, originLon, t.latitude, t.longitude)
        )
    }.sortedBy { it.distanceKm }

    /**
     * Greedy nearest-neighbor straight-line stop ordering starting from origin coordinates.
     * Transparently documented in UI as a straight-line ordering suggestion, not road routing.
     */
    fun optimizeStopOrder(
        stops: List<PilgrimageStop>,
        templeLookup: Map<String, TempleEntry>,
        originLat: Double,
        originLon: Double
    ): List<PilgrimageStop> {
        if (stops.size <= 1) return stops
        val remaining = stops.toMutableList()
        val ordered = mutableListOf<PilgrimageStop>()
        var curLat = originLat
        var curLon = originLon

        while (remaining.isNotEmpty()) {
            var bestIdx = 0
            var bestDist = Double.MAX_VALUE
            for (i in remaining.indices) {
                val t = templeLookup[remaining[i].templeId]
                val d = if (t != null) haversineKm(curLat, curLon, t.latitude, t.longitude) else Double.MAX_VALUE
                if (d < bestDist) {
                    bestDist = d
                    bestIdx = i
                }
            }
            val next = remaining.removeAt(bestIdx)
            ordered.add(next)
            templeLookup[next.templeId]?.let {
                curLat = it.latitude
                curLon = it.longitude
            }
        }
        return ordered
    }

    /** Total straight-line route distance from origin through each stop in sequence. */
    fun totalStraightLineKm(
        stops: List<PilgrimageStop>,
        templeLookup: Map<String, TempleEntry>,
        originLat: Double,
        originLon: Double
    ): Double {
        var total = 0.0
        var curLat = originLat
        var curLon = originLon
        for (stop in stops) {
            val t = templeLookup[stop.templeId] ?: continue
            total += haversineKm(curLat, curLon, t.latitude, t.longitude)
            curLat = t.latitude
            curLon = t.longitude
        }
        return total
    }

    /** Builds a zero-permission `geo:` URI for Android Maps apps. */
    fun buildGeoUri(temple: TempleEntry): String {
        val label = URLEncoder.encode(temple.nameEn, "UTF-8")
        val lat = String.format(Locale.US, "%.6f", temple.latitude)
        val lon = String.format(Locale.US, "%.6f", temple.longitude)
        return "geo:$lat,$lon?q=$lat,$lon($label)"
    }

    /** Builds an HTTPS Google Maps directions fallback URI for devices without a `geo:` handler. */
    fun buildDirectionsWebUrl(temple: TempleEntry): String {
        val lat = String.format(Locale.US, "%.6f", temple.latitude)
        val lon = String.format(Locale.US, "%.6f", temple.longitude)
        return "https://www.google.com/maps/dir/?api=1&destination=$lat,$lon"
    }

    /** Builds an HTTPS Google Maps pin URL fallback. */
    fun buildMapPinWebUrl(temple: TempleEntry): String {
        val lat = String.format(Locale.US, "%.6f", temple.latitude)
        val lon = String.format(Locale.US, "%.6f", temple.longitude)
        return "https://www.google.com/maps/search/?api=1&query=$lat,$lon"
    }
}
