package com.example.astrology.birthprofile

import com.example.astrology.birthplace.BirthplaceInputValidator
import com.example.astrology.engine.AstronomyEngineProvider
import com.example.astrology.engine.EphemerisProvider
import com.example.astrology.engine.HistoricalTimeZoneConverter
import com.example.astrology.engine.LocalTimeResolution
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Validates a [BirthProfile] and resolves its UTC birth instant and [BirthChartInput]
 * by reusing Phase 5B.2-A's [HistoricalTimeZoneConverter] and [EphemerisProvider].
 *
 * Guarantees:
 * - Never fabricates a birth time when accuracy is [BirthTimeAccuracy.UNKNOWN].
 * - Never silently guesses ambiguous DST fall-back times or invalid spring-forward gaps.
 * - Rejects impossible coordinates and future or out-of-range dates.
 * - Flags pre-1906 Indian birth dates for historical timezone offset verification.
 * - Performs NO full Janma Kundali generation in Phase 5B.2-B.
 */
class BirthChartReadinessValidator(
    private val ephemerisProvider: EphemerisProvider = AstronomyEngineProvider,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
) {
    fun evaluate(profile: BirthProfile): CalculationReadiness {
        val today = todayProvider()

        // 1. Validate date bounds (reject future dates and out-of-range epochs).
        if (profile.birthDate.isAfter(today)) {
            return CalculationReadiness.UnsupportedCalculationDate(
                messageEn = "Birth date cannot be in the future.",
                messageTe = "పుట్టిన తేదీ భవిష్యత్తులో ఉండకూడదు.",
            )
        }
        if (profile.birthDate.isBefore(MIN_SUPPORTED_DATE) || profile.birthDate.isAfter(MAX_SUPPORTED_DATE)) {
            return CalculationReadiness.UnsupportedCalculationDate(
                messageEn = "Birth date must be between ${MIN_SUPPORTED_DATE.year} and ${MAX_SUPPORTED_DATE.year}.",
                messageTe = "పుట్టిన తేదీ ${MIN_SUPPORTED_DATE.year} మరియు ${MAX_SUPPORTED_DATE.year} మధ్య ఉండాలి.",
            )
        }

        // 2. Validate birthplace name and coordinates.
        val bp = profile.birthplace
        if (bp.name.trim().isEmpty() || !BirthplaceInputValidator.isValidCoordinate(bp.latitude, bp.longitude)) {
            return CalculationReadiness.InvalidBirthplace(
                messageEn = "Birthplace name or coordinates are invalid (latitude -90..90, longitude -180..180).",
                messageTe = "జన్మస్థలం పేరు లేదా అక్షాంశ/రేఖాంశాలు సరికాదు.",
            )
        }

        // 3. Validate IANA timezone identifier even when birth time is unknown.
        if (!BirthplaceInputValidator.isValidTimeZoneId(bp.timeZoneId)) {
            return CalculationReadiness.UnresolvedTimeZone(
                isAmbiguous = false,
                isGap = false,
                zoneId = bp.timeZoneId.trim(),
                messageEn = "Unrecognized or missing IANA timezone identifier.",
                messageTe = "గుర్తించబడని లేదా లోపించిన IANA టైమ్‌జోన్ గుర్తింపు.",
            )
        }

        // 4. Validate birth time availability — never fabricate 12:00 PM or midnight.
        val localTime = profile.effectiveBirthTime()
        if (profile.birthTimeAccuracy == BirthTimeAccuracy.UNKNOWN || localTime == null) {
            return CalculationReadiness.BirthTimeUnknown(
                messageEn = "Birth time is unknown. No time has been fabricated; exact-time chart calculations are blocked.",
                messageTe = "పుట్టిన సమయం తెలియదు. ఎలాంటి సమయం ఊహించబడలేదు; ఖచ్చితమైన సమయం అవసరమయ్యే గణనలు నిలిపివేయబడ్డాయి.",
            )
        }

        // 4. Validate and resolve historical IANA timezone (never silently guess ambiguous DST).
        val localDateTime = LocalDateTime.of(profile.birthDate, localTime)
        val explicitOffset = profile.explicitZoneOffset()
        val resolution = HistoricalTimeZoneConverter.resolve(
            localDateTime = localDateTime,
            zoneIdString = bp.timeZoneId,
            explicitOffset = explicitOffset,
        )

        val validResolution = when (resolution) {
            is LocalTimeResolution.Valid -> resolution
            is LocalTimeResolution.Ambiguous -> {
                return CalculationReadiness.UnresolvedTimeZone(
                    isAmbiguous = true,
                    isGap = false,
                    zoneId = resolution.zoneId,
                    earlierOffset = resolution.earlierOffset,
                    laterOffset = resolution.laterOffset,
                    messageEn = "This local birth time occurred twice in ${resolution.zoneId} (${resolution.earlierOffset} and ${resolution.laterOffset}). Select the exact UTC offset.",
                    messageTe = "ఈ స్థానిక సమయం ${resolution.zoneId} లో రెండుసార్లు వచ్చింది (${resolution.earlierOffset} మరియు ${resolution.laterOffset}). ఖచ్చితమైన UTC ఆఫ్‌సెట్‌ను ఎంచుకోండి.",
                )
            }
            is LocalTimeResolution.InvalidGap -> {
                return CalculationReadiness.UnresolvedTimeZone(
                    isAmbiguous = false,
                    isGap = true,
                    zoneId = resolution.zoneId,
                    earlierOffset = resolution.offsetBefore,
                    laterOffset = resolution.offsetAfter,
                    messageEn = "This local birth time does not exist in ${resolution.zoneId} due to a forward clock jump (${resolution.offsetBefore} to ${resolution.offsetAfter}).",
                    messageTe = "గడియారం ముందుకు జరగడం వల్ల (${resolution.offsetBefore} నుండి ${resolution.offsetAfter}) ఈ స్థానిక సమయం ${resolution.zoneId} లో లేదు.",
                )
            }
            is LocalTimeResolution.InvalidZone -> {
                return CalculationReadiness.UnresolvedTimeZone(
                    isAmbiguous = false,
                    isGap = false,
                    zoneId = bp.timeZoneId.trim(),
                    messageEn = "Unrecognized or missing IANA timezone identifier.",
                    messageTe = "గుర్తించబడని లేదా లోపించిన IANA టైమ్‌జోన్ గుర్తింపు.",
                )
            }
        }

        // 5. Compute Julian Day (UT) using the verified Phase 5B.2-A ephemeris interface.
        val jdUt = ephemerisProvider.computeSnapshot(validResolution.utcInstant).julianDayUt
        val isPre1906India = isUnverifiedPre1906IndiaOffset(profile.birthDate, bp.timeZoneId, bp.country)

        val chartInput = BirthChartInput(
            profileId = profile.id,
            utcInstant = validResolution.utcInstant,
            localDate = profile.birthDate,
            localTime = localTime,
            timeZoneId = validResolution.zonedDateTime.zone.id,
            appliedOffsetSeconds = validResolution.offsetSeconds,
            isDaylightSaving = validResolution.isDaylightSaving,
            latitudeDeg = bp.latitude,
            longitudeDeg = bp.longitude,
            isApproximateBirthplace = bp.precision.isApproximateCentroid,
            birthTimeAccuracy = profile.birthTimeAccuracy,
            uncertaintyMinutes = if (profile.birthTimeAccuracy == BirthTimeAccuracy.APPROXIMATE) {
                (profile.uncertaintyMinutes ?: DEFAULT_APPROX_UNCERTAINTY_MIN).coerceIn(1, 720)
            } else {
                null
            },
            julianDayUt = jdUt,
            requiresHistoricalReview = isPre1906India,
            birthplaceUncertaintyRadiusKm = bp.effectiveUncertaintyRadiusKm(),
        )

        if (isPre1906India) {
            return CalculationReadiness.HistoricalVerificationRequired(
                input = chartInput,
                messageEn = "Pre-1906 Indian birth dates used regional local mean times (e.g., Madras/Bombay/Calcutta time) before IST adoption. Historical offset requires independent verification.",
                messageTe = "1906కు ముందు భారతదేశంలో ప్రాంతీయ స్థానిక సగటు సమయాలు అమలులో ఉండేవి. ఈ చారిత్రక టైమ్‌జోన్ ఆఫ్‌సెట్‌కు ప్రత్యేక ధృవీకరణ అవసరం.",
            )
        }

        if (profile.birthTimeAccuracy == BirthTimeAccuracy.APPROXIMATE) {
            val mins = chartInput.uncertaintyMinutes ?: DEFAULT_APPROX_UNCERTAINTY_MIN
            return CalculationReadiness.ApproximateBirthTime(
                input = chartInput,
                uncertaintyMinutes = mins,
                messageEn = "Birth time is marked approximate (±$mins min). Future Lagna, Bhava, and Dasha calculations may shift near boundary transitions.",
                messageTe = "పుట్టిన సమయం సుమారుగా నమోదు చేయబడింది (±$mins నిమిషాలు). లగ్నం, భావాలు, దశా సరిహద్దులు మారవచ్చు.",
            )
        }

        return CalculationReadiness.Ready(chartInput)
    }

    /**
     * Populates [BirthProfile.resolvedUtcInstant] and [BirthProfile.resolvedOffsetSeconds]
     * strictly when timezone resolution succeeds without ambiguity or gap.
     */
    fun resolveProfileTimestamps(profile: BirthProfile): BirthProfile {
        val localTime = profile.effectiveBirthTime() ?: return profile.copy(
            resolvedUtcInstant = null,
            resolvedOffsetSeconds = null,
        )
        return when (
            val res = HistoricalTimeZoneConverter.resolve(
                localDateTime = LocalDateTime.of(profile.birthDate, localTime),
                zoneIdString = profile.birthplace.timeZoneId,
                explicitOffset = profile.explicitZoneOffset(),
            )
        ) {
            is LocalTimeResolution.Valid -> profile.copy(
                resolvedUtcInstant = res.utcInstant,
                resolvedOffsetSeconds = res.offsetSeconds,
            )
            else -> profile.copy(
                resolvedUtcInstant = null,
                resolvedOffsetSeconds = null,
            )
        }
    }

    companion object {
        val MIN_SUPPORTED_DATE: LocalDate = LocalDate.of(1800, 1, 1)
        val MAX_SUPPORTED_DATE: LocalDate = LocalDate.of(2200, 12, 31)
        val INDIA_IST_STANDARDIZATION_DATE: LocalDate = LocalDate.of(1906, 1, 1)
        const val DEFAULT_APPROX_UNCERTAINTY_MIN = 30

        fun isUnverifiedPre1906IndiaOffset(
            birthDate: LocalDate,
            zoneId: String,
            country: String,
        ): Boolean {
            if (!birthDate.isBefore(INDIA_IST_STANDARDIZATION_DATE)) return false
            val z = zoneId.trim().lowercase()
            val c = country.trim().lowercase()
            return z == "asia/kolkata" || z == "asia/calcutta" || c == "india" || c == "భారతదేశం"
        }
    }
}
