package com.example.services

import com.example.astrology.birthprofile.BirthProfile
import com.example.astrology.birthprofile.BirthTimeAccuracy
import com.example.astrology.dasha.DashaUncertaintyEvaluator
import com.example.astrology.dasha.DashaYearConvention
import com.example.astrology.dasha.VimshottariDashaResult
import com.example.astrology.kundali.AscendantCalculationResult
import com.example.astrology.kundali.BoundaryStability
import com.example.astrology.kundali.GrahaId
import com.example.astrology.kundali.GrahaMotionStatus
import com.example.astrology.kundali.JanmaKundaliChart
import com.example.astrology.kundali.JanmaKundaliEngine
import com.example.astrology.kundali.JanmaKundaliResult
import com.example.astrology.transit.PlanetaryTransitEngine
import com.example.astrology.transit.SaturnTransitClassification
import com.example.astrology.transit.TransitSnapshot
import com.example.data.model.Language
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * Availability classification for the structured astrology context sent to AI Pandit.
 */
enum class AstrologyContextAvailability(val wireValue: String) {
    FULL("FULL"),
    PARTIAL("PARTIAL"),
    UNKNOWN_TIME("UNKNOWN_TIME"),
    UNAVAILABLE("UNAVAILABLE"),
}

data class PanditPlanetContext(
    val graha: String,
    val rashi: String,
    val wholeSignHouse: Int?,
    val isRetrograde: Boolean,
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("graha", graha)
        put("rashi", rashi)
        if (wholeSignHouse != null && wholeSignHouse in 1..12) {
            put("wholeSignHouse", wholeSignHouse)
        }
        put("isRetrograde", isRetrograde)
    }
}

data class PanditDashaContext(
    val mahadashaLord: String,
    val mahadashaStartDate: String,
    val mahadashaEndDate: String,
    val antardashaLord: String?,
    val antardashaStartDate: String?,
    val antardashaEndDate: String?,
    val yearConvention: String,
    val isSampledEstimate: Boolean,
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("mahadashaLord", mahadashaLord)
        put("mahadashaStartDate", mahadashaStartDate)
        put("mahadashaEndDate", mahadashaEndDate)
        if (antardashaLord != null) put("antardashaLord", antardashaLord)
        if (antardashaStartDate != null) put("antardashaStartDate", antardashaStartDate)
        if (antardashaEndDate != null) put("antardashaEndDate", antardashaEndDate)
        put("yearConvention", yearConvention)
        put("isSampledEstimate", isSampledEstimate)
    }
}

data class PanditTransitContext(
    val graha: String,
    val rashi: String,
    val houseFromMoon: Int?,
    val houseFromLagna: Int?,
    val isRetrograde: Boolean,
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("graha", graha)
        put("rashi", rashi)
        if (houseFromMoon != null && houseFromMoon in 1..12) put("houseFromMoon", houseFromMoon)
        if (houseFromLagna != null && houseFromLagna in 1..12) put("houseFromLagna", houseFromLagna)
        put("isRetrograde", isRetrograde)
    }
}

/**
 * Versioned, strongly typed, strictly ZERO-PII astrology context passed to `ai-proxy`
 * ONLY after explicit user opt-in consent.
 *
 * Explicitly EXCLUDES:
 * - Full name / display name / profile label
 * - Raw birth date / raw birth time
 * - Birthplace name, city, district, state, country, latitude, longitude, GPS, timezone
 * - Email, phone, device ID, auth token, internal profile ID
 * - Marriage partner / family / third-party birth info
 */
data class PanditAstrologyContext(
    val schemaVersion: String = SCHEMA_VERSION,
    val referenceDateIso: String,
    val calculationSystem: String = CALCULATION_SYSTEM,
    val ayanamsaDeg: Double,
    val birthTimeAccuracy: String,
    val availabilityStatus: AstrologyContextAvailability,
    val moonSign: String?,
    val moonSignStability: String,
    val nakshatra: String?,
    val nakshatraPada: Int?,
    val nakshatraStability: String,
    val lagnaSign: String?,
    val lagnaStability: String,
    val planets: List<PanditPlanetContext>,
    val currentDasha: PanditDashaContext?,
    val transits: List<PanditTransitContext>,
    val saturnTransitClassification: String?,
    val uncertaintyFlags: List<String>,
) {
    /**
     * Exact whitelisted JSON payload matching `supabase/functions/ai-proxy/pandit.ts`.
     */
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("schemaVersion", schemaVersion)
        put("referenceDateIso", referenceDateIso)
        put("calculationSystem", calculationSystem)
        put("ayanamsaDeg", ayanamsaDeg)
        put("birthTimeAccuracy", birthTimeAccuracy)
        put("availabilityStatus", availabilityStatus.wireValue)
        if (moonSign != null) put("moonSign", moonSign)
        put("moonSignStability", moonSignStability)
        if (nakshatra != null) put("nakshatra", nakshatra)
        if (nakshatraPada != null && nakshatraPada in 1..4) put("nakshatraPada", nakshatraPada)
        put("nakshatraStability", nakshatraStability)
        if (lagnaSign != null) put("lagnaSign", lagnaSign)
        put("lagnaStability", lagnaStability)
        if (planets.isNotEmpty()) {
            put("planets", JSONArray().apply { planets.forEach { put(it.toJsonObject()) } })
        }
        if (currentDasha != null) {
            put("currentDasha", currentDasha.toJsonObject())
        }
        if (transits.isNotEmpty()) {
            put("transits", JSONArray().apply { transits.forEach { put(it.toJsonObject()) } })
        }
        if (saturnTransitClassification != null) {
            put("saturnTransitClassification", saturnTransitClassification)
        }
        if (uncertaintyFlags.isNotEmpty()) {
            put("uncertaintyFlags", JSONArray().apply { uncertaintyFlags.forEach { put(it) } })
        }
    }

    /**
     * Human-readable preview of EXACTLY what calculated fields will be sent online.
     * Shown in the opt-in consent dialog before any personalized AI request is allowed.
     */
    fun toPreviewLines(language: Language): List<String> {
        val isTe = language == Language.TELUGU
        val lines = mutableListOf<String>()
        lines.add(
            if (isTe) "సూచన తేదీ: $referenceDateIso ($calculationSystem)"
            else "Reference date: $referenceDateIso ($calculationSystem)",
        )
        lines.add(
            if (isTe) "పుట్టిన సమయ ఖచ్చితత్వం: $birthTimeAccuracy · లభ్యత: ${availabilityStatus.wireValue}"
            else "Birth time accuracy: $birthTimeAccuracy · Availability: ${availabilityStatus.wireValue}",
        )
        if (moonSign != null) {
            lines.add(
                if (isTe) "చంద్ర రాశి: $moonSign ($moonSignStability)"
                else "Moon sign: $moonSign ($moonSignStability)",
            )
        }
        if (nakshatra != null) {
            val padaStr = nakshatraPada?.let { " Pada $it" }.orEmpty()
            lines.add(
                if (isTe) "నక్షత్రం: $nakshatra$padaStr ($nakshatraStability)"
                else "Nakshatra: $nakshatra$padaStr ($nakshatraStability)",
            )
        }
        if (lagnaSign != null) {
            lines.add(
                if (isTe) "లగ్నం: $lagnaSign ($lagnaStability)"
                else "Lagna: $lagnaSign ($lagnaStability)",
            )
        } else {
            lines.add(
                if (isTe) "లగ్నం: పంపబడదు ($lagnaStability)"
                else "Lagna: Withheld ($lagnaStability)",
            )
        }
        if (planets.isNotEmpty()) {
            val summary = planets.joinToString(", ") { p ->
                val h = p.wholeSignHouse?.let { " H$it" }.orEmpty()
                val r = if (p.isRetrograde) "(R)" else ""
                "${p.graha}:${p.rashi}$h$r"
            }
            lines.add(if (isTe) "గ్రహ స్థానాలు: $summary" else "Planetary signs/houses: $summary")
        }
        if (currentDasha != null) {
            val ad = currentDasha.antardashaLord?.let { " / $it" }.orEmpty()
            lines.add(
                if (isTe) "ప్రస్తుత దశ: ${currentDasha.mahadashaLord}$ad (${currentDasha.mahadashaStartDate}–${currentDasha.mahadashaEndDate})"
                else "Current Dasha: ${currentDasha.mahadashaLord}$ad (${currentDasha.mahadashaStartDate}–${currentDasha.mahadashaEndDate})",
            )
        }
        if (transits.isNotEmpty()) {
            val tSummary = transits.joinToString(", ") { t ->
                val hm = t.houseFromMoon?.let { " H${it}M" }.orEmpty()
                "${t.graha}:${t.rashi}$hm"
            }
            lines.add(if (isTe) "గోచారాలు: $tSummary" else "Transits: $tSummary")
        }
        lines.add(
            if (isTe) "పంపబడనివి: పేరు, పుట్టిన తేదీ/సమయం, ఊరు, GPS, ఇమెయిల్, ఫోన్, పరికర ID, కుటుంబ/భాగస్వామి వివరాలు."
            else "NOT sent: Name, raw DOB/birth time, birthplace, GPS coordinates, email, phone, device ID, tokens, profile ID, or partner/family details.",
        )
        return lines
    }

    /**
     * Compact non-PII summary card label for the AI Pandit screen.
     */
    fun toCompactBadgeLine(language: Language): String {
        val isTe = language == Language.TELUGU
        val parts = mutableListOf<String>()
        moonSign?.let { parts.add(if (isTe) "రాశి: $it" else "Moon: $it") }
        nakshatra?.let { n ->
            val p = nakshatraPada?.let { " P$it" }.orEmpty()
            parts.add(if (isTe) "నక్షత్రం: $n$p" else "Nak: $n$p")
        }
        lagnaSign?.let { parts.add(if (isTe) "లగ్నం: $it" else "Lagna: $it") }
        currentDasha?.let { d ->
            val ad = d.antardashaLord?.let { "–$it" }.orEmpty()
            parts.add(if (isTe) "దశ: ${d.mahadashaLord}$ad" else "Dasha: ${d.mahadashaLord}$ad")
        }
        return if (parts.isEmpty()) {
            if (isTe) "జాతక వివరాలు పరిమితంగా ఉన్నాయి" else "Limited chart data available"
        } else {
            parts.joinToString(" · ")
        }
    }

    /**
     * Offline personalized response built purely from deterministic local calculations
     * and curated educational guidance — NEVER substitutes an unrelated generic answer.
     */
    fun formatOfflineSummary(
        language: Language,
        category: PanditQuestionCategory?,
        panchangSummary: String? = null,
    ): String {
        val isTe = language == Language.TELUGU
        return buildString {
            appendLine(
                if (isTe) "AI ప్రస్తుతం అందుబాటులో లేదు. మీ పరికరంలోనే గణించిన ఖచ్చితమైన జ్యోతిష్య సమాచారం:"
                else "AI interpretation is temporarily unavailable. Here is your locally calculated horoscope information:",
            )
            appendLine()
            moonSign?.let {
                appendLine(if (isTe) "• జన్మ రాశి: $it ($moonSignStability)" else "• Moon sign (Janma Rashi): $it ($moonSignStability)")
            } ?: appendLine(if (isTe) "• జన్మ రాశి: అందుబాటులో లేదు ($moonSignStability)" else "• Moon sign: Unavailable ($moonSignStability)")
            nakshatra?.let { n ->
                val p = nakshatraPada?.let { " Pada $it" }.orEmpty()
                appendLine(if (isTe) "• నక్షత్రం: $n$p ($nakshatraStability)" else "• Nakshatra: $n$p ($nakshatraStability)")
            }
            lagnaSign?.let {
                appendLine(if (isTe) "• లగ్నం: $it ($lagnaStability)" else "• Lagna (Ascendant): $it ($lagnaStability)")
            } ?: appendLine(
                if (isTe) "• లగ్నం: ఖచ్చితమైన/స్థిరమైన పుట్టిన సమయం లేనందున చూపబడలేదు ($lagnaStability)"
                else "• Lagna: Withheld because birth time is unavailable or near a boundary ($lagnaStability)",
            )
            currentDasha?.let { d ->
                val adText = d.antardashaLord?.let { " / $it (${d.antardashaStartDate} – ${d.antardashaEndDate})" }.orEmpty()
                appendLine(
                    if (isTe) "• ప్రస్తుత వింశోత్తరి దశ: ${d.mahadashaLord} (${d.mahadashaStartDate} – ${d.mahadashaEndDate})$adText"
                    else "• Current Vimshottari Dasha: ${d.mahadashaLord} (${d.mahadashaStartDate} – ${d.mahadashaEndDate})$adText",
                )
            }
            if (transits.isNotEmpty()) {
                val tx = transits.take(4).joinToString(", ") { t ->
                    val hm = t.houseFromMoon?.let { " (${it}th from Moon)" }.orEmpty()
                    "${t.graha}: ${t.rashi}$hm"
                }
                appendLine(if (isTe) "• ప్రస్తుత గోచారాలు: $tx" else "• Key transits ($referenceDateIso): $tx")
            }
            saturnTransitClassification?.takeIf { it != SaturnTransitClassification.NONE.name }?.let {
                appendLine(if (isTe) "• శని గోచార వర్గీకరణ: $it" else "• Saturn transit classification: $it")
            }
            if (!panchangSummary.isNullOrBlank()) {
                appendLine()
                appendLine(if (isTe) "• నేటి పంచాంగం: $panchangSummary" else "• Today's Panchangam: $panchangSummary")
            }
            if (category != null) {
                appendLine()
                appendLine(if (isTe) "సాధారణ సంప్రదాయ మార్గదర్శనం (${category.label(language)}):" else "Curated guidance (${category.label(language)}):")
                appendLine(category.offlineGuidance(language))
            }
            if (uncertaintyFlags.isNotEmpty()) {
                appendLine()
                appendLine(
                    if (isTe) "గమనిక: సగటు లాహిరి అయనాంశం (IAE ధృవీకరణ పెండింగ్). భవిష్యత్ సంఘటనలకు హామీ లేదు."
                    else "Note: Preliminary Mean Lahiri Ayanamsa. Traditional reflection only — no guaranteed predictions.",
                )
            }
        }.trim()
    }

    companion object {
        const val SCHEMA_VERSION = "5b3-astro-ctx-v1"
        const val CALCULATION_SYSTEM = "MEAN_LAHIRI_PRELIMINARY_WHOLE_SIGN_MEAN_NODE"
        private const val DATE_FMT_PATTERN = "yyyy-MM-dd"
        private val ISO_DATE = DateTimeFormatter.ofPattern(DATE_FMT_PATTERN)

        val RASHI_WIRE_NAMES = listOf(
            "ARIES", "TAURUS", "GEMINI", "CANCER", "LEO", "VIRGO",
            "LIBRA", "SCORPIO", "SAGITTARIUS", "CAPRICORN", "AQUARIUS", "PISCES",
        )

        val NAKSHATRA_WIRE_NAMES = listOf(
            "ASHWINI", "BHARANI", "KRITTIKA", "ROHINI", "MRIGASHIRA", "ARDRA",
            "PUNARVASU", "PUSHYA", "ASHLESHA", "MAGHA", "PURVA_PHALGUNI", "UTTARA_PHALGUNI",
            "HASTA", "CHITRA", "SWATI", "VISHAKHA", "ANURADHA", "JYESHTHA",
            "MULA", "PURVA_ASHADHA", "UTTARA_ASHADHA", "SHRAVANA", "DHANISHTA", "SHATABHISHA",
            "PURVA_BHADRAPADA", "UTTARA_BHADRAPADA", "REVATI",
        )

        private val KEY_TRANSIT_GRAHAS = setOf(
            GrahaId.SUN, GrahaId.MOON, GrahaId.MARS, GrahaId.JUPITER, GrahaId.SATURN, GrahaId.RAHU, GrahaId.KETU,
        )

        /**
         * Exhaustive denylist checked defensively before network transmission and in privacy tests.
         */
        val FORBIDDEN_PII_KEYS = setOf(
            "name", "fullName", "displayName", "label", "profileLabel",
            "birthDate", "dob", "dateOfBirth", "rawBirthDate",
            "birthTime", "tob", "timeOfBirth", "rawBirthTime",
            "birthPlace", "birthplace", "placeName", "city", "district", "state", "country",
            "latitude", "longitude", "lat", "lng", "lon", "gps", "coordinates",
            "timeZoneId", "timezone", "tz",
            "email", "phone", "mobile", "deviceId", "token", "authToken", "jwt",
            "profileId", "userId", "id",
            "partner", "spouse", "family", "otherProfile", "matchProfile", "personB",
        )

        fun hasForbiddenPiiKeys(json: JSONObject): Boolean {
            val iter = json.keys()
            while (iter.hasNext()) {
                val key = iter.next()
                if (key in FORBIDDEN_PII_KEYS) return true
                val value = json.opt(key)
                when (value) {
                    is JSONObject -> if (hasForbiddenPiiKeys(value)) return true
                    is JSONArray -> {
                        for (i in 0 until value.length()) {
                            val elem = value.opt(i)
                            if (elem is JSONObject && hasForbiddenPiiKeys(elem)) return true
                        }
                    }
                }
            }
            return false
        }

        fun rashiWireName(index: Int): String =
            RASHI_WIRE_NAMES.getOrElse(index.coerceIn(0, 11)) { "ARIES" }

        fun nakshatraWireName(number: Int): String =
            NAKSHATRA_WIRE_NAMES.getOrElse((number - 1).coerceIn(0, 26)) { "ASHWINI" }

        /**
         * Builds a strictly whitelisted [PanditAstrologyContext] from local deterministic engines.
         * Never throws on missing/uncertain profiles; returns honest availability/stability flags.
         */
        fun buildFromProfile(
            profile: BirthProfile,
            referenceInstantUtc: Instant = Instant.now(),
            yearConvention: DashaYearConvention = DashaYearConvention.MEAN_JULIAN_365_25,
            kundaliEngine: JanmaKundaliEngine = JanmaKundaliEngine(),
            dashaEvaluator: DashaUncertaintyEvaluator = DashaUncertaintyEvaluator(),
            transitEngine: PlanetaryTransitEngine = PlanetaryTransitEngine(),
        ): PanditAstrologyContext {
            val refDateIso = LocalDate.ofInstant(referenceInstantUtc, ZoneOffset.UTC).format(ISO_DATE)
            val kundaliResult = kundaliEngine.generate(profile)
            val dashaResult = dashaEvaluator.evaluate(profile, referenceInstantUtc, yearConvention)
            val natalChart: JanmaKundaliChart? = (kundaliResult as? JanmaKundaliResult.FullChart)?.chart
            val transitSnapshot: TransitSnapshot = runCatching {
                transitEngine.computeSnapshot(
                    referenceInstantUtc = referenceInstantUtc,
                    displayTimeZoneId = "UTC",
                    natalChart = natalChart,
                )
            }.getOrNull() ?: return unavailableContext(
                refDateIso = refDateIso,
                birthTimeAccuracy = profile.birthTimeAccuracy,
                flag = "TRANSIT_UNAVAILABLE",
            )

            val ayanamsaRounded = ((transitSnapshot.ayanamsaDeg * 100.0).roundToInt() / 100.0)
            val flags = linkedSetOf("PRELIMINARY_LAHIRI")

            val transits = transitSnapshot.grahas
                .filter { it.id in KEY_TRANSIT_GRAHAS }
                .map { t ->
                    PanditTransitContext(
                        graha = t.id.name,
                        rashi = rashiWireName(t.rashi.index),
                        houseFromMoon = t.houseFromMoon,
                        houseFromLagna = t.houseFromLagna,
                        isRetrograde = t.motionStatus == GrahaMotionStatus.RETROGRADE,
                    )
                }

            return when (kundaliResult) {
                is JanmaKundaliResult.FullChart -> {
                    val chart = kundaliResult.chart
                    val unc = chart.uncertainty
                    if (profile.birthTimeAccuracy == BirthTimeAccuracy.APPROXIMATE) {
                        flags.add("APPROXIMATE_BIRTH_TIME")
                    }
                    val moonStable = unc.moonRashiStability == BoundaryStability.STABLE
                    val nakStable = unc.moonNakshatraStability == BoundaryStability.STABLE
                    val padaStable = unc.moonPadaStability == BoundaryStability.STABLE
                    val lagnaStable = chart.ascendant is AscendantCalculationResult.Computed &&
                        unc.lagnaStability == BoundaryStability.STABLE
                    if (!moonStable) flags.add("MOON_SIGN_UNCERTAIN")
                    if (!nakStable) flags.add("NAKSHATRA_UNCERTAIN")
                    if (!lagnaStable) flags.add("LAGNA_WITHHELD_UNSTABLE")

                    val planets = chart.grahas.map { g ->
                        val house = if (lagnaStable) {
                            val lagnaIdx = (chart.ascendant as AscendantCalculationResult.Computed).rashi.index
                            ((g.rashi.index - lagnaIdx) % 12 + 12) % 12 + 1
                        } else null
                        PanditPlanetContext(
                            graha = g.id.name,
                            rashi = rashiWireName(g.rashi.index),
                            wholeSignHouse = house,
                            isRetrograde = g.motionStatus == GrahaMotionStatus.RETROGRADE,
                        )
                    }

                    val dashaCtx = extractDashaContext(dashaResult, flags)
                    val availability = if (lagnaStable && moonStable && nakStable) {
                        AstrologyContextAvailability.FULL
                    } else {
                        AstrologyContextAvailability.PARTIAL
                    }

                    PanditAstrologyContext(
                        referenceDateIso = refDateIso,
                        ayanamsaDeg = ayanamsaRounded,
                        birthTimeAccuracy = profile.birthTimeAccuracy.name,
                        availabilityStatus = availability,
                        moonSign = if (moonStable) rashiWireName(chart.janmaRashi.index) else null,
                        moonSignStability = unc.moonRashiStability.name,
                        nakshatra = if (nakStable) nakshatraWireName(chart.janmaNakshatra.number) else null,
                        nakshatraPada = if (nakStable && padaStable) chart.janmaNakshatra.pada else null,
                        nakshatraStability = unc.moonNakshatraStability.name,
                        lagnaSign = if (lagnaStable) {
                            rashiWireName((chart.ascendant as AscendantCalculationResult.Computed).rashi.index)
                        } else null,
                        lagnaStability = unc.lagnaStability.name,
                        planets = planets,
                        currentDasha = dashaCtx,
                        transits = transits,
                        saturnTransitClassification = if (moonStable) transitSnapshot.saturnClassification?.name else null,
                        uncertaintyFlags = flags.toList(),
                    )
                }

                is JanmaKundaliResult.UnknownTimeSummary -> {
                    val s = kundaliResult.summary
                    flags.add("UNKNOWN_BIRTH_TIME")
                    flags.add("LAGNA_WITHHELD_UNSTABLE")
                    val moonRashi = s.stableMoonRashi
                    val moonNak = s.stableMoonNakshatra
                    if (moonRashi == null) flags.add("MOON_SIGN_UNCERTAIN")
                    if (moonNak == null) flags.add("NAKSHATRA_UNCERTAIN")
                    PanditAstrologyContext(
                        referenceDateIso = refDateIso,
                        ayanamsaDeg = ayanamsaRounded,
                        birthTimeAccuracy = BirthTimeAccuracy.UNKNOWN.name,
                        availabilityStatus = AstrologyContextAvailability.UNKNOWN_TIME,
                        moonSign = moonRashi?.let { rashiWireName(it.index) },
                        moonSignStability = s.uncertainty.moonRashiStability.name,
                        nakshatra = moonNak?.let { nakshatraWireName(it.number) },
                        nakshatraPada = s.stableMoonPada,
                        nakshatraStability = s.uncertainty.moonNakshatraStability.name,
                        lagnaSign = null,
                        lagnaStability = BoundaryStability.UNAVAILABLE.name,
                        planets = emptyList(),
                        currentDasha = null,
                        transits = transits,
                        saturnTransitClassification = null,
                        uncertaintyFlags = flags.toList(),
                    )
                }

                is JanmaKundaliResult.Blocked -> {
                    flags.add("PROFILE_NOT_READY")
                    PanditAstrologyContext(
                        referenceDateIso = refDateIso,
                        ayanamsaDeg = ayanamsaRounded,
                        birthTimeAccuracy = profile.birthTimeAccuracy.name,
                        availabilityStatus = AstrologyContextAvailability.UNAVAILABLE,
                        moonSign = null,
                        moonSignStability = BoundaryStability.UNAVAILABLE.name,
                        nakshatra = null,
                        nakshatraPada = null,
                        nakshatraStability = BoundaryStability.UNAVAILABLE.name,
                        lagnaSign = null,
                        lagnaStability = BoundaryStability.UNAVAILABLE.name,
                        planets = emptyList(),
                        currentDasha = null,
                        transits = transits,
                        saturnTransitClassification = null,
                        uncertaintyFlags = flags.toList(),
                    )
                }
            }
        }

        private fun extractDashaContext(
            dashaResult: VimshottariDashaResult,
            flags: MutableSet<String>,
        ): PanditDashaContext? {
            if (dashaResult !is VimshottariDashaResult.Computed) return null
            val unc = dashaResult.uncertainty
            if (!unc.areRangesProvenEnvelopes) {
                flags.add("SAMPLED_DASHA_ESTIMATE")
            }
            if (unc.startingLordStability != BoundaryStability.STABLE || unc.candidateStartingLords.size > 1) {
                flags.add("DASHA_NEAR_BOUNDARY")
            }
            val activeMaha = dashaResult.activeMahadasha ?: return null
            val activeAntar = dashaResult.activeAntardasha
            return PanditDashaContext(
                mahadashaLord = activeMaha.lord.name,
                mahadashaStartDate = LocalDate.ofInstant(activeMaha.startUtc, ZoneOffset.UTC).format(ISO_DATE),
                mahadashaEndDate = LocalDate.ofInstant(activeMaha.endUtc, ZoneOffset.UTC).format(ISO_DATE),
                antardashaLord = activeAntar?.lord?.name,
                antardashaStartDate = activeAntar?.let { LocalDate.ofInstant(it.startUtc, ZoneOffset.UTC).format(ISO_DATE) },
                antardashaEndDate = activeAntar?.let { LocalDate.ofInstant(it.endUtc, ZoneOffset.UTC).format(ISO_DATE) },
                yearConvention = dashaResult.timeline.yearConvention.name,
                isSampledEstimate = !unc.areRangesProvenEnvelopes,
            )
        }

        private fun unavailableContext(
            refDateIso: String,
            birthTimeAccuracy: BirthTimeAccuracy,
            flag: String,
        ) = PanditAstrologyContext(
            referenceDateIso = refDateIso,
            ayanamsaDeg = 0.0,
            birthTimeAccuracy = birthTimeAccuracy.name,
            availabilityStatus = AstrologyContextAvailability.UNAVAILABLE,
            moonSign = null,
            moonSignStability = BoundaryStability.UNAVAILABLE.name,
            nakshatra = null,
            nakshatraPada = null,
            nakshatraStability = BoundaryStability.UNAVAILABLE.name,
            lagnaSign = null,
            lagnaStability = BoundaryStability.UNAVAILABLE.name,
            planets = emptyList(),
            currentDasha = null,
            transits = emptyList(),
            saturnTransitClassification = null,
            uncertaintyFlags = listOf("PRELIMINARY_LAHIRI", flag),
        )
    }
}
