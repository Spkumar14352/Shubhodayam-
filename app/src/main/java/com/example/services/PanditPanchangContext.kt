package com.example.services

import com.example.data.model.City
import com.example.data.model.Language
import com.example.data.model.PanchangData
import org.json.JSONObject
import java.time.format.DateTimeFormatter

/**
 * Privacy-safe, structured Panchangam calculation context passed to AI Pandit.
 * Intentionally excludes GPS latitude/longitude coordinates.
 * Contains ONLY genuinely distinct fields computed by the Panchangam engine.
 */
data class PanchangPromptContext(
    val date: String,
    val city: String,
    val cityTelugu: String,
    val state: String,
    val timeZone: String,
    val samvatsaram: String,
    val ayanam: String,
    val rutuvu: String,
    val maasam: String,
    val paksham: String,
    val vaaram: String,
    val tithi: String,
    val tithiEndTime: String,
    val nakshatra: String,
    val nakshatraEndTime: String,
    val yogam: String,
    val karana: String,
    val sunrise: String,
    val sunset: String,
    val moonrise: String,
    val moonset: String,
    val rahuKalam: String,
    val yamagandam: String,
    val gulikaKalam: String,
    val abhijitMuhurtham: String
) {
    /** Display label disclosing exact date, city, and time zone used for context. */
    fun displayLabel(language: Language): String {
        val cityLabel = if (language == Language.TELUGU && cityTelugu.isNotBlank()) cityTelugu else city
        val tzShort = if (timeZone == "Asia/Kolkata") "IST" else timeZone
        return "$date • $cityLabel • $tzShort"
    }

    /** Serializes to JSON without any GPS coordinates (latitude/longitude omitted by design). */
    fun toJsonObject(): JSONObject = JSONObject().apply {
        putNonBlank("date", date)
        putNonBlank("city", city)
        putNonBlank("state", state)
        putNonBlank("timeZone", timeZone)
        putNonBlank("samvatsaram", samvatsaram)
        putNonBlank("ayanam", ayanam)
        putNonBlank("rutuvu", rutuvu)
        putNonBlank("maasam", maasam)
        putNonBlank("paksham", paksham)
        putNonBlank("vaaram", vaaram)
        putNonBlank("tithi", tithi)
        putNonBlank("tithiEndTime", tithiEndTime)
        putNonBlank("nakshatra", nakshatra)
        putNonBlank("nakshatraEndTime", nakshatraEndTime)
        putNonBlank("yogam", yogam)
        putNonBlank("karana", karana)
        putNonBlank("sunrise", sunrise)
        putNonBlank("sunset", sunset)
        putNonBlank("moonrise", moonrise)
        putNonBlank("moonset", moonset)
        putNonBlank("rahuKalam", rahuKalam)
        putNonBlank("yamagandam", yamagandam)
        putNonBlank("gulikaKalam", gulikaKalam)
        putNonBlank("abhijitMuhurtham", abhijitMuhurtham)
    }

    fun toCompactSummary(): String = buildString {
        append("Date=").append(date)
        append(", City=").append(city)
        append(", TZ=").append(timeZone)
        if (tithi.isNotBlank()) append(", Tithi=").append(tithi)
        if (nakshatra.isNotBlank()) append(", Nakshatra=").append(nakshatra)
        if (sunrise.isNotBlank()) append(", Sunrise=").append(sunrise)
        if (sunset.isNotBlank()) append(", Sunset=").append(sunset)
        if (rahuKalam.isNotBlank()) append(", Rahu=").append(rahuKalam)
        if (yamagandam.isNotBlank()) append(", Yamagandam=").append(yamagandam)
        if (gulikaKalam.isNotBlank()) append(", Gulika=").append(gulikaKalam)
        if (abhijitMuhurtham.isNotBlank()) append(", Abhijit=").append(abhijitMuhurtham)
    }

    /** Formats verified calculated Panchangam data for offline date/timing questions. */
    fun formatVerifiedOfflineSummary(isTelugu: Boolean, focus: TimingFocus): String {
        val cityLabel = if (isTelugu && cityTelugu.isNotBlank()) cityTelugu else city
        val tzShort = if (timeZone == "Asia/Kolkata") "IST" else timeZone
        val header = if (isTelugu) {
            "గణించిన పంచాంగం ($date • $cityLabel • $tzShort):"
        } else {
            "Calculated Panchangam ($date • $cityLabel • $tzShort):"
        }

        val lines = mutableListOf(header)
        when (focus) {
            TimingFocus.RAHU -> {
                if (rahuKalam.isNotBlank()) {
                    lines += if (isTelugu) "రాహుకాలం: $rahuKalam" else "Rahu Kalam: $rahuKalam"
                }
                lines += if (isTelugu) {
                    "సంప్రదాయం ప్రకారం కొత్త పనులు, ప్రయాణాలు లేదా ముఖ్యమైన ఒప్పందాలను రాహుకాలంలో ప్రారంభించడం నివారిస్తారు."
                } else {
                    "Traditionally, new ventures, journeys, and major agreements are avoided during Rahu Kalam."
                }
            }
            TimingFocus.ABHIJIT -> {
                if (abhijitMuhurtham.isNotBlank()) {
                    lines += if (isTelugu) "అభిజిత్ ముహూర్తం: $abhijitMuhurtham" else "Abhijit Muhurtham: $abhijitMuhurtham"
                }
                if (rahuKalam.isNotBlank()) {
                    lines += if (isTelugu) "రాహుకాలం: $rahuKalam" else "Rahu Kalam: $rahuKalam"
                }
            }
            TimingFocus.FULL -> {
                if (vaaram.isNotBlank() || maasam.isNotBlank()) {
                    val mParts = listOf(maasam, paksham, vaaram).filter { it.isNotBlank() }.joinToString(" • ")
                    lines += mParts
                }
                if (tithi.isNotBlank()) {
                    val end = tithiEndTime.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                    lines += if (isTelugu) "తిథి: $tithi$end" else "Tithi: $tithi$end"
                }
                if (nakshatra.isNotBlank()) {
                    val end = nakshatraEndTime.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                    lines += if (isTelugu) "నక్షత్రం: $nakshatra$end" else "Nakshatra: $nakshatra$end"
                }
                if (sunrise.isNotBlank() || sunset.isNotBlank()) {
                    lines += if (isTelugu) {
                        "సూర్యోదయం: $sunrise • సూర్యాస్తమయం: $sunset"
                    } else {
                        "Sunrise: $sunrise • Sunset: $sunset"
                    }
                }
                if (rahuKalam.isNotBlank()) {
                    lines += if (isTelugu) "రాహుకాలం: $rahuKalam" else "Rahu Kalam: $rahuKalam"
                }
                if (yamagandam.isNotBlank()) {
                    lines += if (isTelugu) "యమగండం: $yamagandam" else "Yamagandam: $yamagandam"
                }
                if (gulikaKalam.isNotBlank()) {
                    lines += if (isTelugu) "గుళిక కాలం: $gulikaKalam" else "Gulika Kalam: $gulikaKalam"
                }
                if (abhijitMuhurtham.isNotBlank()) {
                    lines += if (isTelugu) "అభిజిత్ ముహూర్తం: $abhijitMuhurtham" else "Abhijit Muhurtham: $abhijitMuhurtham"
                }
            }
        }
        return lines.joinToString("\n")
    }

    enum class TimingFocus { FULL, RAHU, ABHIJIT }

    companion object {
        private val DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE

        fun from(
            panchang: PanchangData,
            city: City,
            language: Language,
            timeZone: String = "Asia/Kolkata"
        ): PanchangPromptContext {
            val te = language == Language.TELUGU
            return PanchangPromptContext(
                date = panchang.date.format(DATE_FORMATTER),
                city = city.nameEn,
                cityTelugu = city.nameTe,
                state = if (te) city.stateTe else city.stateEn,
                timeZone = timeZone,
                samvatsaram = if (te) panchang.samvatsaramTe else panchang.samvatsaramEn,
                ayanam = if (te) panchang.ayanamTe else panchang.ayanamEn,
                rutuvu = if (te) panchang.rutuvuTe else panchang.rutuvuEn,
                maasam = if (te) panchang.maasamTe else panchang.maasamEn,
                paksham = if (te) panchang.pakshamTe else panchang.pakshamEn,
                vaaram = if (te) panchang.vaaramTe else panchang.vaaramEn,
                tithi = if (te) panchang.tithiTe else panchang.tithiEn,
                tithiEndTime = if (te) panchang.tithiEndTimeTe else panchang.tithiEndTimeEn,
                nakshatra = if (te) panchang.nakshatramTe else panchang.nakshatramEn,
                nakshatraEndTime = if (te) panchang.nakshatraEndTimeTe else panchang.nakshatraEndTimeEn,
                yogam = if (te) panchang.yogamTe else panchang.yogamEn,
                karana = if (te) panchang.karanaTe else panchang.karanaEn,
                sunrise = panchang.sunrise,
                sunset = panchang.sunset,
                moonrise = panchang.moonrise,
                moonset = panchang.moonset,
                rahuKalam = panchang.rahuKalam,
                yamagandam = panchang.yamagandam,
                gulikaKalam = panchang.gulikaKalam,
                abhijitMuhurtham = panchang.abhijitMuhurtham
            )
        }

        private val UNAVAILABLE_MARKERS = setOf("—", "-", "n/a", "unavailable", "అందుబాటులో లేదు")

        private fun JSONObject.putNonBlank(key: String, value: String) {
            val cleaned = value.trim()
            if (cleaned.isNotEmpty() && cleaned.lowercase() !in UNAVAILABLE_MARKERS) {
                put(key, cleaned)
            }
        }
    }
}
