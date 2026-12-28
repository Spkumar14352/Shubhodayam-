package com.example.astrology.birthprofile

import com.example.astrology.birthplace.SelectedBirthplace
import com.example.data.model.Language
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.UUID

/**
 * Explicitly captures the certainty of a profile's local birth time.
 * Never fabricates 12:00 PM or midnight when birth time is [UNKNOWN].
 */
enum class BirthTimeAccuracy(
    val labelEn: String,
    val labelTe: String,
    val warningEn: String,
    val warningTe: String,
) {
    EXACT(
        labelEn = "Exact birth time",
        labelTe = "ఖచ్చితమైన పుట్టిన సమయం",
        warningEn = "Suitable for exact birth-time calculations when date, birthplace, and timezone are valid.",
        warningTe = "తేదీ, జన్మస్థలం, టైమ్‌జోన్ సరిగ్గా ఉన్నప్పుడు ఖచ్చితమైన గణనలకు సిద్ధంగా ఉంది.",
    ),
    APPROXIMATE(
        labelEn = "Approximate birth time",
        labelTe = "సుమారు పుట్టిన సమయం",
        warningEn = "Birth time has an uncertainty window. Lagna, Bhava cusps, and Dasha boundaries may shift near transitions.",
        warningTe = "పుట్టిన సమయంలో అనిశ్చితి ఉంది. లగ్నం, భావాలు మరియు దశా సరిహద్దులు మారవచ్చు.",
    ),
    UNKNOWN(
        labelEn = "Unknown birth time",
        labelTe = "పుట్టిన సమయం తెలియదు",
        warningEn = "No time is assumed or fabricated. Calculations requiring exact birth time (such as Lagna and houses) are blocked.",
        warningTe = "సమయం ఊహించబడదు లేదా కల్పించబడదు. లగ్నం, భావాలు వంటి ఖచ్చితమైన సమయం అవసరమయ్యే గణనలు నిలిపివేయబడతాయి.",
    );

    fun label(language: Language): String =
        if (language == Language.TELUGU) labelTe else labelEn

    fun warning(language: Language): String =
        if (language == Language.TELUGU) warningTe else warningEn
}

/**
 * Privacy-first local birth profile record for Phase 5B.2-B.
 *
 * Privacy boundaries:
 * - Stored strictly on-device with Android Keystore AES-256-GCM encryption.
 * - No gender or unnecessary personal identifiers collected.
 * - Birthplace is independent from current GPS, Panchangam city, and Temple Directory origin.
 * - Optional [linkedFamilyProfileId] is a read-only reference to existing FamilyProfile data.
 */
data class BirthProfile(
    val id: String = UUID.randomUUID().toString(),
    val displayName: String,
    val relationship: String? = null,
    val linkedFamilyProfileId: String? = null,
    val birthDate: LocalDate,
    val birthTime: LocalTime? = null,
    val birthTimeAccuracy: BirthTimeAccuracy = BirthTimeAccuracy.EXACT,
    val uncertaintyMinutes: Int? = null,
    val birthplace: SelectedBirthplace,
    val explicitUtcOffsetSeconds: Int? = null,
    val resolvedUtcInstant: Instant? = null,
    val resolvedOffsetSeconds: Int? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
) {
    /** Returns the explicit [ZoneOffset] if stored and valid, otherwise null. */
    fun explicitZoneOffset(): ZoneOffset? =
        explicitUtcOffsetSeconds?.let { runCatching { ZoneOffset.ofTotalSeconds(it) }.getOrNull() }

    /**
     * Never exposes a fabricated local time when accuracy is [BirthTimeAccuracy.UNKNOWN].
     */
    fun effectiveBirthTime(): LocalTime? =
        if (birthTimeAccuracy == BirthTimeAccuracy.UNKNOWN) null else birthTime

    /** Safe non-PII diagnostic summary for tests or redacted UI badges. */
    fun redactedTag(): String =
        "profile(idLen=${id.length}, schema=$schemaVersion, accuracy=$birthTimeAccuracy, hasInstant=${resolvedUtcInstant != null})"

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        val UNCERTAINTY_PRESET_MINUTES = listOf(15, 30, 60, 120)
    }
}

/**
 * Typed readiness result preventing downstream astrology features from running on
 * incomplete, ambiguous, invalid, or unverified birth inputs.
 */
sealed interface CalculationReadiness {
    data class Ready(
        val input: BirthChartInput,
    ) : CalculationReadiness

    data class ApproximateBirthTime(
        val input: BirthChartInput,
        val uncertaintyMinutes: Int,
        val messageEn: String,
        val messageTe: String,
    ) : CalculationReadiness

    data class BirthTimeUnknown(
        val messageEn: String,
        val messageTe: String,
    ) : CalculationReadiness

    data class InvalidBirthplace(
        val messageEn: String,
        val messageTe: String,
    ) : CalculationReadiness

    data class UnresolvedTimeZone(
        val isAmbiguous: Boolean,
        val isGap: Boolean,
        val zoneId: String,
        val earlierOffset: ZoneOffset? = null,
        val laterOffset: ZoneOffset? = null,
        val messageEn: String,
        val messageTe: String,
    ) : CalculationReadiness

    data class HistoricalVerificationRequired(
        val input: BirthChartInput,
        val messageEn: String,
        val messageTe: String,
    ) : CalculationReadiness

    data class UnsupportedCalculationDate(
        val messageEn: String,
        val messageTe: String,
    ) : CalculationReadiness

    fun label(language: Language): String = when (this) {
        is Ready -> if (language == Language.TELUGU) "ఖచ్చితమైన గణనకు సిద్ధం" else "Ready"
        is ApproximateBirthTime -> if (language == Language.TELUGU) "సుమారు సమయం" else "Approximate Birth Time"
        is BirthTimeUnknown -> if (language == Language.TELUGU) "సమయం తెలియదు" else "Birth Time Unknown"
        is InvalidBirthplace -> if (language == Language.TELUGU) "జన్మస్థలం సరికాదు" else "Invalid Birthplace"
        is UnresolvedTimeZone -> if (language == Language.TELUGU) "టైమ్‌జోన్ నిర్ధారణ అవసరం" else "Unresolved Timezone"
        is HistoricalVerificationRequired -> if (language == Language.TELUGU) "చారిత్రక ధృవీకరణ అవసరం" else "Historical Verification Required"
        is UnsupportedCalculationDate -> if (language == Language.TELUGU) "తేదీ మద్దతు లేదు" else "Unsupported Date"
    }

    fun message(language: Language): String = when (this) {
        is Ready -> if (language == Language.TELUGU) {
            "ఖచ్చితమైన తేదీ, సమయం, స్థానం మరియు UTC తక్షణ సమయం నిర్ధారించబడ్డాయి."
        } else {
            "Verified date, local time, birthplace coordinates, and UTC instant are ready for future chart calculations."
        }
        is ApproximateBirthTime -> if (language == Language.TELUGU) messageTe else messageEn
        is BirthTimeUnknown -> if (language == Language.TELUGU) messageTe else messageEn
        is InvalidBirthplace -> if (language == Language.TELUGU) messageTe else messageEn
        is UnresolvedTimeZone -> if (language == Language.TELUGU) messageTe else messageEn
        is HistoricalVerificationRequired -> if (language == Language.TELUGU) messageTe else messageEn
        is UnsupportedCalculationDate -> if (language == Language.TELUGU) messageTe else messageEn
    }

    /** Only [Ready] guarantees full exact-birth-time calculation eligibility. */
    val isReadyForExactCalculations: Boolean get() = this is Ready

    /** Approximate or historical-review inputs retain a valid resolved [BirthChartInput]. */
    val inputOrNull: BirthChartInput?
        get() = when (this) {
            is Ready -> input
            is ApproximateBirthTime -> input
            is HistoricalVerificationRequired -> input
            else -> null
        }
}

/**
 * Validated, immutable astronomical input bundle handed off to future Phase 5B.2-C+ modules.
 * Deliberately does NOT compute Lagna, Bhavas, D1/D9 charts, or Dasha predictions in Phase 5B.2-B.
 */
data class BirthChartInput(
    val profileId: String,
    val utcInstant: Instant,
    val localDate: LocalDate,
    val localTime: LocalTime,
    val timeZoneId: String,
    val appliedOffsetSeconds: Int,
    val isDaylightSaving: Boolean,
    val latitudeDeg: Double,
    val longitudeDeg: Double,
    val isApproximateBirthplace: Boolean,
    val birthTimeAccuracy: BirthTimeAccuracy,
    val uncertaintyMinutes: Int?,
    val julianDayUt: Double,
    val requiresHistoricalReview: Boolean = false,
    /** Documented heuristic centroid radius in km (not a guaranteed street-level accuracy bound). */
    val birthplaceUncertaintyRadiusKm: Double? = null,
)
