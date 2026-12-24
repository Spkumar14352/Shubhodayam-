package com.example.astrology.vedic

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pure traditional Telugu Panchangam rule definitions, cleanly separated from
 * astronomical coordinate calculations.
 */
object TraditionalPanchangamRules {

    const val UNAVAILABLE_TE = "అందుబాటులో లేదు"
    const val UNAVAILABLE_EN = "Unavailable"
    const val MISSING_TIME_SYMBOL = "—"

    /**
     * Standard Telugu 15-part daytime Muhurta indices (1-indexed from local sunrise to sunset)
     * designated as Durmuhurtham for each weekday.
     *
     * Saturday uses parts 1 and 2 as a single continuous double-length block right after sunrise.
     * Source: traditional Telugu Panchangam / 15-muhurta weekday convention.
     */
    fun durmuhurthamWindows(
        dayOfWeek: DayOfWeek,
        sunrise: LocalTime,
        sunset: LocalTime,
    ): List<Pair<LocalTime, LocalTime>> {
        val totalMinutes = Duration.between(sunrise, sunset).toMinutes()
        if (totalMinutes <= 0L) return emptyList()
        val muhurtaSeconds = Duration.between(sunrise, sunset).seconds / 15.0

        val ranges: List<Pair<Int, Int>> = when (dayOfWeek) {
            DayOfWeek.SUNDAY -> listOf(14 to 14)
            DayOfWeek.MONDAY -> listOf(9 to 9, 12 to 12)
            DayOfWeek.TUESDAY -> listOf(4 to 4)
            DayOfWeek.WEDNESDAY -> listOf(8 to 8)
            DayOfWeek.THURSDAY -> listOf(6 to 6, 12 to 12)
            DayOfWeek.FRIDAY -> listOf(4 to 4, 12 to 12)
            DayOfWeek.SATURDAY -> listOf(1 to 2)
        }

        return ranges.map { (startPart, endPart) ->
            val startSec = ((startPart - 1) * muhurtaSeconds).toLong()
            val endSec = (endPart * muhurtaSeconds).toLong()
            sunrise.plusSeconds(startSec) to sunrise.plusSeconds(endSec)
        }
    }

    fun formatWindows(
        windows: List<Pair<LocalTime, LocalTime>>,
        locale: Locale = Locale.getDefault(),
    ): String {
        if (windows.isEmpty()) return MISSING_TIME_SYMBOL
        val fmt = DateTimeFormatter.ofPattern("hh:mm a", locale)
        return windows.joinToString(", ") { (s, e) -> "${s.format(fmt)} - ${e.format(fmt)}" }
    }

    /**
     * Ayanam based on apparent **tropical** Sun longitude:
     * - `[90°, 270°)` (summer solstice -> winter solstice): Dakshinayanam.
     * - Otherwise (winter solstice -> summer solstice): Uttarayanam.
     */
    fun ayanamForTropicalSun(tropicalSunDeg: Double): Pair<String, String> {
        val norm = VedicAngleMath.normalizeDegrees(tropicalSunDeg)
        return if (norm >= 90.0 && norm < 270.0) {
            "దక్షిణాయనం" to "Dakshinayanam"
        } else {
            "ఉత్తరాయణం" to "Uttarayanam"
        }
    }

    /**
     * Six traditional Telugu Rutuvus mapped from the Amanta lunar month index (`0 = Chaitra .. 11 = Phalguna`).
     */
    fun rutuvuForLunarMonth(lunarMonthIndex: Int): Pair<String, String> =
        when (((lunarMonthIndex % 12) + 12) % 12) {
            0, 1 -> "వసంత ఋతువు" to "Vasanta Ruthuvu"
            2, 3 -> "గ్రీష్మ ఋతువు" to "Grishma Ruthuvu"
            4, 5 -> "వర్ష ఋతువు" to "Varsha Ruthuvu"
            6, 7 -> "శరద్ ఋతువు" to "Sharad Ruthuvu"
            8, 9 -> "హేమంత ఋతువు" to "Hemanta Ruthuvu"
            else -> "శిశిర ఋతువు" to "Shishira Ruthuvu"
        }

    /**
     * Complete 60-year Telugu Samvatsaram cycle (1 = Prabhava .. 60 = Akshaya).
     * Anchored using the Ugadi (Chaitra Shukla Pratipada) year:
     *   - Ugadi 2024 -> Krodhi (#38, index 37)
     *   - Ugadi 2025 -> Vishvavasu (#39, index 38)
     *   - Ugadi 2026 -> Parabhava (#40, index 39)
     * Formula: `index = ((ugadiYear - 1987) % 60 + 60) % 60`
     *   (1987 Ugadi = Prabhava, index 0; 2024 - 1987 = 37 = Krodhi; 2026 - 1987 = 39 = Parabhava).
     */
    val SAMVATSARAMS_60: List<Pair<String, String>> = listOf(
        "శ్రీ ప్రభవ" to "Sri Prabhava",
        "శ్రీ విభవ" to "Sri Vibhava",
        "శ్రీ శుక్ల" to "Sri Shukla",
        "శ్రీ ప్రమోదూత" to "Sri Pramoduta",
        "శ్రీ ప్రజోత్పత్తి" to "Sri Prajotpatti",
        "శ్రీ అంగీరస" to "Sri Angirasa",
        "శ్రీ శ్రీముఖ" to "Sri Shrimukha",
        "శ్రీ భావ" to "Sri Bhava",
        "శ్రీ యువ" to "Sri Yuva",
        "శ్రీ ధాత" to "Sri Dhata",
        "శ్రీ ఈశ్వర" to "Sri Ishvara",
        "శ్రీ బహుధాన్య" to "Sri Bahudhanya",
        "శ్రీ ప్రమాది" to "Sri Pramadi",
        "శ్రీ విక్రమ" to "Sri Vikrama",
        "శ్రీ వృష" to "Sri Vrisha",
        "శ్రీ చిత్రభాను" to "Sri Chitrabhanu",
        "శ్రీ స్వభాను" to "Sri Svabhanu",
        "శ్రీ తారణ" to "Sri Tarana",
        "శ్రీ పార్థివ" to "Sri Parthiva",
        "శ్రీ వ్యయ" to "Sri Vyaya",
        "శ్రీ సర్వజిత్తు" to "Sri Sarvajit",
        "శ్రీ సర్వధారి" to "Sri Sarvadhari",
        "శ్రీ విరోధి" to "Sri Virodhi",
        "శ్రీ వికృతి" to "Sri Vikruti",
        "శ్రీ ఖర" to "Sri Khara",
        "శ్రీ నందన" to "Sri Nandana",
        "శ్రీ విజయ" to "Sri Vijaya",
        "శ్రీ జయ" to "Sri Jaya",
        "శ్రీ మన్మథ" to "Sri Manmadha",
        "శ్రీ దుర్ముఖి" to "Sri Durmukhi",
        "శ్రీ హేవిళంబి" to "Sri Hevilambi",
        "శ్రీ విళంబి" to "Sri Vilambi",
        "శ్రీ వికారి" to "Sri Vikari",
        "శ్రీ శార్వరి" to "Sri Sharvari",
        "శ్రీ ప్లవ" to "Sri Plava",
        "శ్రీ శుభకృతు" to "Sri Shubhakrut",
        "శ్రీ శోభకృతు" to "Sri Shobhakrut",
        "శ్రీ క్రోధి" to "Sri Krodhi",
        "శ్రీ విశ్వావసు" to "Sri Vishvavasu",
        "శ్రీ పరాభవ" to "Sri Parabhava",
        "శ్రీ ప్లవంగ" to "Sri Plavanga",
        "శ్రీ కీలక" to "Sri Kilaka",
        "శ్రీ సౌమ్య" to "Sri Saumya",
        "శ్రీ సాధారణ" to "Sri Sadharana",
        "శ్రీ విరోధికృతు" to "Sri Virodhikrut",
        "శ్రీ పరిధావి" to "Sri Paridhavi",
        "శ్రీ ప్రమాదీచ" to "Sri Pramadicha",
        "శ్రీ ఆనంద" to "Sri Ananda",
        "శ్రీ రాక్షస" to "Sri Rakshasa",
        "శ్రీ నల" to "Sri Nala",
        "శ్రీ పింగళ" to "Sri Pingala",
        "శ్రీ కాళయుక్తి" to "Sri Kalayukti",
        "శ్రీ సిద్ధార్థి" to "Sri Siddharthi",
        "శ్రీ రౌద్రి" to "Sri Raudri",
        "శ్రీ దుర్మతి" to "Sri Durmati",
        "శ్రీ దుందుభి" to "Sri Dundubhi",
        "శ్రీ రుధిరోద్గారి" to "Sri Rudhirodgari",
        "శ్రీ రక్తాక్షి" to "Sri Raktakshi",
        "శ్రీ క్రోధన" to "Sri Krodhana",
        "శ్రీ అక్షయ" to "Sri Akshaya",
    )

    /**
     * Resolves the Telugu Samvatsaram for a given date and its Amanta lunar month index (`0=Chaitra..11=Phalguna`).
     * Jan–Mar dates that still fall in Magha/Phalguna (or late Pushya/Margashira) belong to the *previous*
     * Ugadi year (since Ugadi resets the cycle at Chaitra Shukla Pratipada in March/April).
     */
    fun samvatsaramForDateAndLunarMonth(
        date: LocalDate,
        lunarMonthIndex: Int,
        isAdhika: Boolean,
    ): Pair<String, String> {
        // Months 9..11 (Pushya, Magha, Phalguna) occurring in Jan–Apr always precede that year's Ugadi.
        // Chaitra (0) in Jan/Feb doesn't happen in practice; only Dec/Jan late months matter.
        val ugadiYear = if (date.monthValue <= 4 && lunarMonthIndex >= 8) {
            date.year - 1
        } else if (date.monthValue <= 2 && !isAdhika) {
            date.year - 1
        } else {
            date.year
        }
        val idx = ((ugadiYear - 1987) % 60 + 60) % 60
        val (te, en) = SAMVATSARAMS_60[idx]
        return "$te నామ సంవత్సరం" to "$en Nama Samvatsaram"
    }
}
