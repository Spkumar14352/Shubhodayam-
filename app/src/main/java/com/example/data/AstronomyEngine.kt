package com.example.data

import com.example.astrology.engine.AstronomyEngineProvider
import com.example.astrology.engine.HistoricalTimeZoneConverter
import com.example.astrology.vedic.LahiriAyanamsaCalculator
import com.example.astrology.vedic.TraditionalPanchangamRules
import com.example.astrology.vedic.VedicAngleMath
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.floor

data class CelestialPositions(
    val tropicalSun: Double,
    val tropicalMoon: Double,
    val siderealSun: Double,
    val siderealMoon: Double,
    val ayanamsa: Double
)

data class SunMoonTimes(
    val sunrise: LocalTime,
    val sunset: LocalTime,
    val moonrise: LocalTime?,
    val moonset: LocalTime?,
    val sunriseStr: String,
    val sunsetStr: String,
    val moonriseStr: String,
    val moonsetStr: String
)

data class MuhurthamPeriod(
    val nameTe: String,
    val nameEn: String,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val displayStr: String,
    val isCurrentActive: Boolean = false
)

data class RealPanchangCalculation(
    val date: LocalDate,
    val cityLatitude: Double,
    val cityLongitude: Double,
    val vaaramTe: String,
    val vaaramEn: String,
    val tithiNumber: Int,
    val tithiTe: String,
    val tithiEn: String,
    val tithiEndTimeStrTe: String,
    val tithiEndTimeStrEn: String,
    val tithiEndDateTime: LocalDateTime,
    val pakshaTe: String,
    val pakshaEn: String,
    val nakshatraNumber: Int,
    val nakshatraTe: String,
    val nakshatraEn: String,
    val nakshatraEndTimeStrTe: String,
    val nakshatraEndTimeStrEn: String,
    val nakshatraEndDateTime: LocalDateTime,
    val yogaNumber: Int,
    val yogaTe: String,
    val yogaEn: String,
    val karanaIndex: Int,
    val karanaTe: String,
    val karanaEn: String,
    val sunMoonTimes: SunMoonTimes,
    val rahuKalam: MuhurthamPeriod,
    val yamagandam: MuhurthamPeriod,
    val gulikaKalam: MuhurthamPeriod,
    val abhijitMuhurtham: MuhurthamPeriod,
    val isInsideRahuKalam: Boolean,
    val samvatsaramTe: String = "",
    val samvatsaramEn: String = "",
    val ayanamTe: String = "",
    val ayanamEn: String = "",
    val rutuvuTe: String = "",
    val rutuvuEn: String = "",
    val maasamTe: String = "",
    val maasamEn: String = "",
    val durmuhurtham: MuhurthamPeriod = MuhurthamPeriod(
        nameTe = "దుర్ముహూర్తం",
        nameEn = "Durmuhurtham",
        startTime = LocalTime.MIDNIGHT,
        endTime = LocalTime.MIDNIGHT,
        displayStr = TraditionalPanchangamRules.MISSING_TIME_SYMBOL
    ),
    val amritKalamTe: String = TraditionalPanchangamRules.UNAVAILABLE_TE,
    val amritKalamEn: String = TraditionalPanchangamRules.UNAVAILABLE_EN,
    val isAmritKalamAvailable: Boolean = false,
)

object AstronomyEngine {
    val KOLKATA_ZONE: ZoneId = HistoricalTimeZoneConverter.ASIA_KOLKATA

    private fun normalizeDegrees(deg: Double): Double = VedicAngleMath.normalizeDegrees(deg)

    /**
     * Compute Julian Day (UT) from UTC LocalDateTime.
     */
    fun toJulianDay(utcDateTime: LocalDateTime): Double =
        AstronomyEngineProvider.toJulianDayUt(utcDateTime.toInstant(ZoneOffset.UTC))

    /**
     * Get apparent geocentric Sun & Moon ecliptic longitudes (Tropical & Lahiri Sidereal)
     * using `io.github.cosinekitty:astronomy:2.1.19` and validated IANA [zoneId] conversion.
     */
    fun getCelestialPositions(
        localDateTime: LocalDateTime,
        zoneId: ZoneId = KOLKATA_ZONE,
    ): CelestialPositions {
        val utcInstant = HistoricalTimeZoneConverter.requireInstant(localDateTime, zoneId)
        val (trueSunLong, trueMoonLong, jdTt) =
            AstronomyEngineProvider.computeSunMoonTropical(utcInstant)
        val ayanamsa = LahiriAyanamsaCalculator.calculateDegrees(jdTt)
        val siderealSun = LahiriAyanamsaCalculator.tropicalToSidereal(trueSunLong, ayanamsa)
        val siderealMoon = LahiriAyanamsaCalculator.tropicalToSidereal(trueMoonLong, ayanamsa)

        return CelestialPositions(
            tropicalSun = trueSunLong,
            tropicalMoon = trueMoonLong,
            siderealSun = siderealSun,
            siderealMoon = siderealMoon,
            ayanamsa = ayanamsa,
        )
    }

    fun getTithiNumber(siderealMoon: Double, siderealSun: Double): Int {
        val diff = normalizeDegrees(siderealMoon - siderealSun)
        return floor(diff / 12.0).toInt() + 1 // 1..30
    }

    fun getNakshatraNumber(siderealMoon: Double): Int {
        val span = 360.0 / 27.0 // 13.333333 degrees
        return floor(siderealMoon / span).toInt() + 1 // 1..27
    }

    fun getYogaNumber(siderealSun: Double, siderealMoon: Double): Int {
        val span = 360.0 / 27.0
        val sum = normalizeDegrees(siderealSun + siderealMoon)
        return floor(sum / span).toInt() + 1 // 1..27
    }

    fun getKaranaIndex(siderealMoon: Double, siderealSun: Double): Int {
        val diff = normalizeDegrees(siderealMoon - siderealSun)
        return floor(diff / 6.0).toInt() // 0..59
    }

    /**
     * Compute real astronomical Sunrise, Sunset, Moonrise, and Moonset for user's lat/long
     * on [date] in [zoneId] using `io.github.cosinekitty:astronomy:2.1.19`.
     * When no moonrise or moonset occurs on that calendar day, returns `null` / `"—"`.
     */
    fun computeSunMoonTimes(
        date: LocalDate,
        lat: Double,
        lon: Double,
        zoneId: ZoneId = KOLKATA_ZONE,
    ): SunMoonTimes {
        val rs = AstronomyEngineProvider.computeRiseSet(date, lat, lon, zoneId)
        val formatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault())

        val sunrise = rs.sunriseUtc?.atZone(zoneId)?.toLocalTime() ?: LocalTime.of(6, 0)
        val sunset = rs.sunsetUtc?.atZone(zoneId)?.toLocalTime() ?: LocalTime.of(18, 0)
        val moonrise = rs.moonriseUtc?.atZone(zoneId)?.toLocalTime()
        val moonset = rs.moonsetUtc?.atZone(zoneId)?.toLocalTime()

        return SunMoonTimes(
            sunrise = sunrise,
            sunset = sunset,
            moonrise = moonrise,
            moonset = moonset,
            sunriseStr = rs.sunriseUtc?.atZone(zoneId)?.toLocalTime()?.format(formatter)
                ?: TraditionalPanchangamRules.MISSING_TIME_SYMBOL,
            sunsetStr = rs.sunsetUtc?.atZone(zoneId)?.toLocalTime()?.format(formatter)
                ?: TraditionalPanchangamRules.MISSING_TIME_SYMBOL,
            moonriseStr = moonrise?.format(formatter) ?: TraditionalPanchangamRules.MISSING_TIME_SYMBOL,
            moonsetStr = moonset?.format(formatter) ?: TraditionalPanchangamRules.MISSING_TIME_SYMBOL,
        )
    }

    /**
     * Compute the end time of current Tithi and Nakshatra by stepping forward
     * in 10-minute increments, then refining to the minute.
     */
    fun findTithiEndTime(
        date: LocalDate,
        initialTithi: Int,
        startTime: LocalDateTime,
        zoneId: ZoneId = KOLKATA_ZONE,
    ): Pair<LocalDateTime, String> {
        val startInstant = HistoricalTimeZoneConverter.requireInstant(startTime, zoneId)
        val maxInstant = startInstant.plusSeconds(36L * 3600L)
        var cursor = startInstant

        while (cursor.isBefore(maxInstant)) {
            val nextCursor = cursor.plusSeconds(600L)
            val (sun, moon, jdTt) = AstronomyEngineProvider.computeSunMoonTropical(nextCursor)
            val ayanamsa = LahiriAyanamsaCalculator.calculateDegrees(jdTt)
            val tNum = getTithiNumber(
                LahiriAyanamsaCalculator.tropicalToSidereal(moon, ayanamsa),
                LahiriAyanamsaCalculator.tropicalToSidereal(sun, ayanamsa),
            )
            if (tNum != initialTithi) {
                var minuteCursor = cursor
                while (minuteCursor.isBefore(nextCursor)) {
                    val (s, m, tt) = AstronomyEngineProvider.computeSunMoonTropical(minuteCursor)
                    val a = LahiriAyanamsaCalculator.calculateDegrees(tt)
                    if (getTithiNumber(
                            LahiriAyanamsaCalculator.tropicalToSidereal(m, a),
                            LahiriAyanamsaCalculator.tropicalToSidereal(s, a),
                        ) != initialTithi
                    ) {
                        val local = LocalDateTime.ofInstant(minuteCursor, zoneId)
                        return Pair(local, formatEndTime(date, local))
                    }
                    minuteCursor = minuteCursor.plusSeconds(60L)
                }
                val local = LocalDateTime.ofInstant(nextCursor, zoneId)
                return Pair(local, formatEndTime(date, local))
            }
            cursor = nextCursor
        }

        val fallback = LocalDateTime.ofInstant(cursor, zoneId)
        return Pair(fallback, formatEndTime(date, fallback))
    }

    fun findNakshatraEndTime(
        date: LocalDate,
        initialNakshatra: Int,
        startTime: LocalDateTime,
        zoneId: ZoneId = KOLKATA_ZONE,
    ): Pair<LocalDateTime, String> {
        val startInstant = HistoricalTimeZoneConverter.requireInstant(startTime, zoneId)
        val maxInstant = startInstant.plusSeconds(36L * 3600L)
        var cursor = startInstant

        while (cursor.isBefore(maxInstant)) {
            val nextCursor = cursor.plusSeconds(600L)
            val (_, moon, jdTt) = AstronomyEngineProvider.computeSunMoonTropical(nextCursor)
            val ayanamsa = LahiriAyanamsaCalculator.calculateDegrees(jdTt)
            val nNum = getNakshatraNumber(LahiriAyanamsaCalculator.tropicalToSidereal(moon, ayanamsa))
            if (nNum != initialNakshatra) {
                var minuteCursor = cursor
                while (minuteCursor.isBefore(nextCursor)) {
                    val (_, m, tt) = AstronomyEngineProvider.computeSunMoonTropical(minuteCursor)
                    val a = LahiriAyanamsaCalculator.calculateDegrees(tt)
                    if (getNakshatraNumber(LahiriAyanamsaCalculator.tropicalToSidereal(m, a)) != initialNakshatra) {
                        val local = LocalDateTime.ofInstant(minuteCursor, zoneId)
                        return Pair(local, formatEndTime(date, local))
                    }
                    minuteCursor = minuteCursor.plusSeconds(60L)
                }
                val local = LocalDateTime.ofInstant(nextCursor, zoneId)
                return Pair(local, formatEndTime(date, local))
            }
            cursor = nextCursor
        }

        val fallback = LocalDateTime.ofInstant(cursor, zoneId)
        return Pair(fallback, formatEndTime(date, fallback))
    }

    private fun formatEndTime(baseDate: LocalDate, targetDateTime: LocalDateTime): String {
        val timeFmt = DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault())
        val formattedTime = targetDateTime.toLocalTime().format(timeFmt)
        return if (targetDateTime.toLocalDate().isAfter(baseDate)) {
            "రేపు $formattedTime (Next day)"
        } else {
            formattedTime
        }
    }

    /**
     * Calculate comprehensive Panchang for a date, location, and IANA [zoneId].
     */
    fun calculatePanchang(
        date: LocalDate,
        lat: Double,
        lon: Double,
        zoneId: ZoneId = KOLKATA_ZONE,
    ): RealPanchangCalculation {
        val sunMoon = computeSunMoonTimes(date, lat, lon, zoneId)
        val sunriseDateTime = LocalDateTime.of(date, sunMoon.sunrise)

        // Celestial positions at sunrise
        val positionsAtSunrise = getCelestialPositions(sunriseDateTime, zoneId)
        val tithiNum = getTithiNumber(positionsAtSunrise.siderealMoon, positionsAtSunrise.siderealSun)
        val nakshatraNum = getNakshatraNumber(positionsAtSunrise.siderealMoon)
        val yogaNum = getYogaNumber(positionsAtSunrise.siderealSun, positionsAtSunrise.siderealMoon)
        val karanaIdx = getKaranaIndex(positionsAtSunrise.siderealMoon, positionsAtSunrise.siderealSun)
        val (ayanamTe, ayanamEn) = TraditionalPanchangamRules.ayanamForTropicalSun(positionsAtSunrise.tropicalSun)

        // Tithi and Nakshatra end times
        val (tithiEndAt, tithiEndStr) = findTithiEndTime(date, tithiNum, sunriseDateTime, zoneId)
        val (nakshatraEndAt, nakshatraEndStr) = findNakshatraEndTime(date, nakshatraNum, sunriseDateTime, zoneId)

        val tithiEntry = PanchangNames.getTithi(tithiNum)
        val nakshatraEntry = PanchangNames.getNakshatra(nakshatraNum)
        val yogaEntry = PanchangNames.getYoga(yogaNum)
        val karanaEntry = PanchangNames.getKarana(karanaIdx)

        val pakshaTe = if (tithiNum <= 15) "శుక్ల పక్షం" else "కృష్ణ పక్షం"
        val pakshaEn = if (tithiNum <= 15) "Shukla Paksha" else "Krishna Paksha"

        val dayOfWeek = date.dayOfWeek.value // 1 (Mon) - 7 (Sun)
        val (vaaramTe, vaaramEn) = when (dayOfWeek) {
            1 -> Pair("సోమవారం", "Monday (Somavaram)")
            2 -> Pair("మంగళవారం", "Tuesday (Mangalavaram)")
            3 -> Pair("బుధవారం", "Wednesday (Budhavaram)")
            4 -> Pair("గురువారం", "Thursday (Guruvaram)")
            5 -> Pair("శుక్రవారం", "Friday (Sukravaram)")
            6 -> Pair("శనివారం", "Saturday (Sanivaram)")
            else -> Pair("ఆదివారం", "Sunday (Aadivaram)")
        }

        // Daytime 8 equal parts for Rahu, Yama, Gulika
        val sunriseMinutes = sunMoon.sunrise.hour * 60 + sunMoon.sunrise.minute
        val sunsetMinutes = sunMoon.sunset.hour * 60 + sunMoon.sunset.minute
        val dayDurationMinutes = (sunsetMinutes - sunriseMinutes).toDouble()
        val partDuration = dayDurationMinutes / 8.0

        // Day of week index (Sunday = 0, Monday = 1, ..., Saturday = 6)
        val dowIndex = if (dayOfWeek == 7) 0 else dayOfWeek

        // Rahu Kalam part (1-indexed)
        // Sun 8, Mon 2, Tue 7, Wed 5, Thu 6, Fri 4, Sat 3
        val rahuPart = when (dowIndex) {
            0 -> 8
            1 -> 2
            2 -> 7
            3 -> 5
            4 -> 6
            5 -> 4
            else -> 3
        }

        // Yamagandam part
        // Sun 5, Mon 4, Tue 3, Wed 2, Thu 1, Fri 7, Sat 6
        val yamaPart = when (dowIndex) {
            0 -> 5
            1 -> 4
            2 -> 3
            3 -> 2
            4 -> 1
            5 -> 7
            else -> 6
        }

        // Gulika Kalam part
        // Sun 7, Mon 6, Tue 5, Wed 4, Thu 3, Fri 2, Sat 1
        val gulikaPart = when (dowIndex) {
            0 -> 7
            1 -> 6
            2 -> 5
            3 -> 4
            4 -> 3
            5 -> 2
            else -> 1
        }

        fun getPeriod(part: Int, nameTe: String, nameEn: String): MuhurthamPeriod {
            val startM = (sunriseMinutes + (part - 1) * partDuration).toInt()
            val endM = (sunriseMinutes + part * partDuration).toInt()
            val st = LocalTime.of((startM / 60) % 24, startM % 60)
            val et = LocalTime.of((endM / 60) % 24, endM % 60)
            val fmt = DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault())
            return MuhurthamPeriod(
                nameTe = nameTe,
                nameEn = nameEn,
                startTime = st,
                endTime = et,
                displayStr = "${st.format(fmt)} - ${et.format(fmt)}"
            )
        }

        val rahuPeriod = getPeriod(rahuPart, "రాహుకాలం", "Rahu Kalam")
        val yamaPeriod = getPeriod(yamaPart, "యమగండం", "Yamagandam")
        val gulikaPeriod = getPeriod(gulikaPart, "గుళికా కాలం", "Gulika Kalam")

        // Abhijit Muhurtham: the 8th of 15 equal daytime parts (around midday)
        val muhurthaDuration = dayDurationMinutes / 15.0
        val abhijitStartM = (sunriseMinutes + 7 * muhurthaDuration).toInt()
        val abhijitEndM = (sunriseMinutes + 8 * muhurthaDuration).toInt()
        val abhijitStart = LocalTime.of((abhijitStartM / 60) % 24, abhijitStartM % 60)
        val abhijitEnd = LocalTime.of((abhijitEndM / 60) % 24, abhijitEndM % 60)
        val timeFmt = DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault())
        val abhijitPeriod = MuhurthamPeriod(
            nameTe = "అభిజిత్ ముహూర్తం",
            nameEn = "Abhijit Muhurtham",
            startTime = abhijitStart,
            endTime = abhijitEnd,
            displayStr = "${abhijitStart.format(timeFmt)} - ${abhijitEnd.format(timeFmt)}"
        )

        val durmuhurthamWindows = TraditionalPanchangamRules.durmuhurthamWindows(
            dayOfWeek = date.dayOfWeek,
            sunrise = sunMoon.sunrise,
            sunset = sunMoon.sunset,
        )
        val durmuhurthamPeriod = MuhurthamPeriod(
            nameTe = "దుర్ముహూర్తం",
            nameEn = "Durmuhurtham",
            startTime = durmuhurthamWindows.firstOrNull()?.first ?: sunMoon.sunrise,
            endTime = durmuhurthamWindows.firstOrNull()?.second ?: sunMoon.sunrise,
            displayStr = TraditionalPanchangamRules.formatWindows(durmuhurthamWindows),
        )

        // Check if current time is inside Rahu Kalam
        val nowLocal = LocalTime.now(zoneId)
        val isToday = date == LocalDate.now(zoneId)
        val isInsideRahu = isToday && nowLocal.isAfter(rahuPeriod.startTime) && nowLocal.isBefore(rahuPeriod.endTime)

        return RealPanchangCalculation(
            date = date,
            cityLatitude = lat,
            cityLongitude = lon,
            vaaramTe = vaaramTe,
            vaaramEn = vaaramEn,
            tithiNumber = tithiNum,
            tithiTe = tithiEntry.nameTe,
            tithiEn = tithiEntry.nameEn,
            tithiEndTimeStrTe = "రాత్రి/పగలు $tithiEndStr వరకు",
            tithiEndTimeStrEn = "ends by $tithiEndStr",
            tithiEndDateTime = tithiEndAt,
            pakshaTe = pakshaTe,
            pakshaEn = pakshaEn,
            nakshatraNumber = nakshatraNum,
            nakshatraTe = nakshatraEntry.nameTe,
            nakshatraEn = nakshatraEntry.nameEn,
            nakshatraEndTimeStrTe = "వరకు $nakshatraEndStr",
            nakshatraEndTimeStrEn = "ends by $nakshatraEndStr",
            nakshatraEndDateTime = nakshatraEndAt,
            yogaNumber = yogaNum,
            yogaTe = yogaEntry.nameTe,
            yogaEn = yogaEntry.nameEn,
            karanaIndex = karanaIdx,
            karanaTe = karanaEntry.nameTe,
            karanaEn = karanaEntry.nameEn,
            sunMoonTimes = sunMoon,
            rahuKalam = rahuPeriod,
            yamagandam = yamaPeriod,
            gulikaKalam = gulikaPeriod,
            abhijitMuhurtham = abhijitPeriod,
            isInsideRahuKalam = isInsideRahu,
            ayanamTe = ayanamTe,
            ayanamEn = ayanamEn,
            durmuhurtham = durmuhurthamPeriod,
            amritKalamTe = TraditionalPanchangamRules.UNAVAILABLE_TE,
            amritKalamEn = TraditionalPanchangamRules.UNAVAILABLE_EN,
            isAmritKalamAvailable = false,
        )
    }
}
