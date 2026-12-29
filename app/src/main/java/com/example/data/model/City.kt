package com.example.data.model

import com.example.data.temple.GeoDistanceEngine
import java.text.Normalizer
import java.time.ZoneId

/**
 * Verified geographic locality reference (WGS-84) used offline for Panchangam solar/lunar
 * calculations and manual Temple Discovery origin selection.
 *
 * Source attribution: Wikipedia / GeoNames city & district headquarters WGS-84 coordinates.
 * Coverage scope: Major AP & Telangana cities/district HQs plus 4 metro cities (not village-level).
 */
data class City(
    val id: String,
    val nameEn: String,
    val nameTe: String,
    val stateEn: String,
    val stateTe: String,
    val latitude: Double,
    val longitude: Double,
    val districtEn: String = nameEn,
    val districtTe: String = nameTe,
    val aliases: List<String> = emptyList(),
    val sourceAttribution: String = "Wikipedia / GeoNames WGS-84 locality reference",
    val timeZoneId: String = "Asia/Kolkata"
) {
    /** Authoritative IANA timezone for this city (defaults safely to Asia/Kolkata for Indian cities). */
    fun zoneId(): ZoneId =
        runCatching { ZoneId.of(timeZoneId) }.getOrElse { DEFAULT_ZONE_ID }

    companion object {
        val DEFAULT_ZONE_ID: ZoneId = ZoneId.of("Asia/Kolkata")
    }
}

object CityData {
    val cities = listOf(
        // Existing 14 verified entries (preserved verbatim with optional aliases/district metadata)
        City("hyd", "Hyderabad", "హైదరాబాద్", "Telangana", "తెలంగాణ", 17.3850, 78.4867, "Hyderabad", "హైదరాబాద్", listOf("hyd", "secunderabad", "భాగ్యనగరం", "సికింద్రాబాద్")),
        City("vja", "Vijayawada", "విజయవాడ", "Andhra Pradesh", "ఆంధ్రప్రదేశ్", 16.5062, 80.6480, "NTR", "ఎన్టీఆర్", listOf("vja", "bezwada", "బెజవాడ", "ntr")),
        City("vzg", "Visakhapatnam", "విశాఖపట్నం", "Andhra Pradesh", "ఆంధ్రప్రదేశ్", 17.6868, 83.2185, "Visakhapatnam", "విశాఖపట్నం", listOf("vizag", "vzg", "వైజాగ్", "waltair")),
        City("tpt", "Tirupati", "తిరుపతి", "Andhra Pradesh", "ఆంధ్రప్రదేశ్", 13.6288, 79.4192, "Tirupati", "తిరుపతి", listOf("tpt", "tirumala", "తిరుమల")),
        City("gnt", "Guntur", "గుంటూరు", "Andhra Pradesh", "ఆంధ్రప్రదేశ్", 16.3067, 80.4365, "Guntur", "గుంటూరు", listOf("gnt")),
        City("wgl", "Warangal", "వరంగల్", "Telangana", "తెలంగాణ", 17.9689, 79.5941, "Warangal", "వరంగల్", listOf("wgl", "hanamkonda", "hanumakonda", "ఓరుగల్లు", "హనుమకొండ")),
        City("nlr", "Nellore", "నెల్లూరు", "Andhra Pradesh", "ఆంధ్రప్రదేశ్", 14.4426, 79.9865, "SPSR Nellore", "ఎస్పీఎస్ఆర్ నెల్లూరు", listOf("nlr", "spsr")),
        City("knl", "Kurnool", "కర్నూలు", "Andhra Pradesh", "ఆంధ్రప్రదేశ్", 15.8281, 78.0373, "Kurnool", "కర్నూలు", listOf("knl")),
        City("rjy", "Rajahmundry", "రాజమండ్రి", "Andhra Pradesh", "ఆంధ్రప్రదేశ్", 17.0005, 81.8040, "East Godavari", "తూర్పు గోదావరి", listOf("rjy", "rajamahendravaram", "రాజమహేంద్రవరం")),
        City("kkd", "Kakinada", "కాకినాడ", "Andhra Pradesh", "ఆంధ్రప్రదేశ్", 16.9891, 82.2475, "Kakinada", "కాకినాడ", listOf("kkd")),

        // Phase 5A.3-C verified Andhra Pradesh district headquarters & major towns
        City("ong", "Ongole", "ఒంగోలు", "Andhra Pradesh", "ఆంధ్రప్రదేశ్", 15.5036, 80.0445, "Prakasam", "ప్రకాశం", listOf("ong", "prakasam", "ప్రకాశం")),
        City("kdp", "Kadapa", "కడప", "Andhra Pradesh", "ఆంధ్రప్రదేశ్", 14.4698, 78.8240, "YSR Kadapa", "వైఎస్ఆర్ కడప", listOf("cuddapah", "ysr", "kdp", "వైఎస్ఆర్")),
        City("skl", "Srikakulam", "శ్రీకాకుళం", "Andhra Pradesh", "ఆంధ్రప్రదేశ్", 18.3000, 83.9000, "Srikakulam", "శ్రీకాకుళం", listOf("skl", "chicacole")),
        City("vzm", "Vizianagaram", "విజయనగరం", "Andhra Pradesh", "ఆంధ్రప్రదేశ్", 18.1067, 83.3956, "Vizianagaram", "విజయనగరం", listOf("vzm")),
        City("elr", "Eluru", "ఏలూరు", "Andhra Pradesh", "ఆంధ్రప్రదేశ్", 16.7117, 81.1031, "Eluru", "ఏలూరు", listOf("elr", "west godavari")),
        City("mtm", "Machilipatnam", "మచిలీపట్నం", "Andhra Pradesh", "ఆంధ్రప్రదేశ్", 16.1813, 81.1302, "Krishna", "కృష్ణా", listOf("mtm", "masulipatnam", "bandar", "బందరు", "కృష్ణా")),
        City("nrt", "Narasaraopet", "నరసరావుపేట", "Andhra Pradesh", "ఆంధ్రప్రదేశ్", 16.2349, 80.0493, "Palnadu", "పల్నాడు", listOf("nrt", "palnadu", "narasaraopeta", "పల్నాడు")),
        City("atp", "Anantapur", "అనంతపురం", "Andhra Pradesh", "ఆంధ్రప్రదేశ్", 14.6707, 77.5907, "Anantapur", "అనంతపురం", listOf("atp", "ananthapuramu", "అనంతపురము")),
        City("ctr", "Chittoor", "చిత్తూరు", "Andhra Pradesh", "ఆంధ్రప్రదేశ్", 13.2160, 79.0980, "Chittoor", "చిత్తూరు", listOf("ctr")),
        City("ndl", "Nandyal", "నంద్యాల", "Andhra Pradesh", "ఆంధ్రప్రదేశ్", 15.4800, 78.4800, "Nandyal", "నంద్యాల", listOf("ndl", "nandyala")),

        // Phase 5A.3-C verified Telangana district headquarters
        City("kmm", "Khammam", "ఖమ్మం", "Telangana", "తెలంగాణ", 17.2473, 80.1514, "Khammam", "ఖమ్మం", listOf("kmm")),
        City("nzb", "Nizamabad", "నిజామాబాద్", "Telangana", "తెలంగాణ", 18.6725, 78.0941, "Nizamabad", "నిజామాబాద్", listOf("nzb", "indur", "ఇందూరు")),
        City("krm", "Karimnagar", "కరీంనగర్", "Telangana", "తెలంగాణ", 18.4392, 79.1286, "Karimnagar", "కరీంనగర్", listOf("krm", "elgandal")),
        City("adb", "Adilabad", "ఆదిలాబాద్", "Telangana", "తెలంగాణ", 19.6700, 78.5300, "Adilabad", "ఆదిలాబాద్", listOf("adb")),

        // Metro cities (preserved from original catalogue)
        City("blr", "Bengaluru", "బెంగళూరు", "Karnataka", "కర్ణాటక", 12.9716, 77.5946, "Bengaluru Urban", "బెంగళూరు", listOf("bangalore", "blr")),
        City("chn", "Chennai", "చెన్నై", "Tamil Nadu", "తమిళనాడు", 13.0827, 80.2707, "Chennai", "చెన్నై", listOf("madras", "chn")),
        City("mum", "Mumbai", "ముంబై", "Maharashtra", "మహారాష్ట్ర", 19.0760, 72.8777, "Mumbai", "ముంబై", listOf("bombay", "mum")),
        City("del", "Delhi", "ఢిల్లీ", "Delhi NCR", "ఢిల్లీ ఎన్సీఆర్", 28.7041, 77.1025, "New Delhi", "న్యూఢిల్లీ", listOf("new delhi", "ncr", "del"))
    )

    val defaultCity: City = cities.first()

    fun getById(id: String?): City? = id?.let { target -> cities.firstOrNull { it.id == target } }

    fun normalize(text: String): String =
        Normalizer.normalize(text.trim(), Normalizer.Form.NFC).lowercase()

    /** Offline search across English, Telugu, district, state, and common aliases. */
    fun search(query: String): List<City> {
        val norm = normalize(query)
        if (norm.isEmpty()) return cities
        return cities.filter { c ->
            normalize(c.nameEn).contains(norm) ||
                normalize(c.nameTe).contains(norm) ||
                normalize(c.districtEn).contains(norm) ||
                normalize(c.districtTe).contains(norm) ||
                normalize(c.stateEn).contains(norm) ||
                normalize(c.stateTe).contains(norm) ||
                c.aliases.any { normalize(it).contains(norm) }
        }
    }

    /**
     * Pure offline nearest-city label helper (zero network or reverse geocoder calls).
     * Returns the closest verified city within [maxDistanceKm], or null if outside range.
     */
    fun findNearestCity(lat: Double, lon: Double, maxDistanceKm: Double = 35.0): City? {
        if (!GeoDistanceEngine.isValidCoordinate(lat, lon)) return null
        return cities
            .mapNotNull { city ->
                val d = GeoDistanceEngine.haversineKm(lat, lon, city.latitude, city.longitude) ?: return@mapNotNull null
                if (d <= maxDistanceKm) city to d else null
            }
            .minByOrNull { it.second }
            ?.first
    }
}
