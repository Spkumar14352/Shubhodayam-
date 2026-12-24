package com.example.astrology.engine

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

/**
 * Result of resolving a civil wall-clock [LocalDateTime] within an IANA [ZoneId].
 * Never silently guesses ambiguous DST fall-back times or non-existent spring-forward gaps.
 */
sealed interface LocalTimeResolution {
    data class Valid(
        val zonedDateTime: ZonedDateTime,
        val utcInstant: Instant,
        val offsetSeconds: Int,
        val isDaylightSaving: Boolean,
    ) : LocalTimeResolution

    data class Ambiguous(
        val zoneId: String,
        val localDateTime: LocalDateTime,
        val earlierOffset: ZoneOffset,
        val laterOffset: ZoneOffset,
        val reason: String,
    ) : LocalTimeResolution

    data class InvalidGap(
        val zoneId: String,
        val localDateTime: LocalDateTime,
        val offsetBefore: ZoneOffset,
        val offsetAfter: ZoneOffset,
        val reason: String,
    ) : LocalTimeResolution

    data class InvalidZone(
        val zoneId: String,
        val reason: String,
    ) : LocalTimeResolution
}

/**
 * Validated historical IANA time zone converter powered by `java.time.ZoneId`
 * (backed by `desugar_jdk_libs:2.1.5` down to API 24).
 *
 * Handles:
 * - `Asia/Kolkata` modern IST (`+05:30`), 1942–1945 Indian War Time (`+06:30`), and historical offsets.
 * - International time zones and DST transitions.
 * - Strict detection of ambiguous fall-back times and invalid spring-forward gaps.
 * - UTC date boundaries and leap years.
 */
object HistoricalTimeZoneConverter {

    const val ASIA_KOLKATA_ID = "Asia/Kolkata"
    val ASIA_KOLKATA: ZoneId = ZoneId.of(ASIA_KOLKATA_ID)

    fun resolve(
        localDateTime: LocalDateTime,
        zoneIdString: String,
        explicitOffset: ZoneOffset? = null,
    ): LocalTimeResolution {
        val zoneId = try {
            ZoneId.of(zoneIdString.trim())
        } catch (e: Exception) {
            return LocalTimeResolution.InvalidZone(
                zoneId = zoneIdString,
                reason = "Unrecognized IANA time zone ID: ${e.message}",
            )
        }
        return resolve(localDateTime, zoneId, explicitOffset)
    }

    fun resolve(
        localDateTime: LocalDateTime,
        zoneId: ZoneId,
        explicitOffset: ZoneOffset? = null,
    ): LocalTimeResolution {
        val rules = zoneId.rules
        val validOffsets = rules.getValidOffsets(localDateTime)

        return when (validOffsets.size) {
            1 -> {
                val offset = validOffsets[0]
                val zdt = ZonedDateTime.ofLocal(localDateTime, zoneId, offset)
                val instant = zdt.toInstant()
                LocalTimeResolution.Valid(
                    zonedDateTime = zdt,
                    utcInstant = instant,
                    offsetSeconds = offset.totalSeconds,
                    isDaylightSaving = rules.isDaylightSavings(instant),
                )
            }
            0 -> {
                val transition = rules.getTransition(localDateTime)
                val before = transition?.offsetBefore ?: rules.getOffset(localDateTime.atZone(zoneId).toInstant())
                val after = transition?.offsetAfter ?: before
                LocalTimeResolution.InvalidGap(
                    zoneId = zoneId.id,
                    localDateTime = localDateTime,
                    offsetBefore = before,
                    offsetAfter = after,
                    reason = "Local time $localDateTime does not exist in ${zoneId.id} due to a forward clock transition ($before -> $after).",
                )
            }
            else -> {
                // Ambiguous wall-clock time (e.g., DST fall-back). Never silently pick one.
                if (explicitOffset != null && explicitOffset in validOffsets) {
                    val zdt = ZonedDateTime.ofLocal(localDateTime, zoneId, explicitOffset)
                    val instant = zdt.toInstant()
                    LocalTimeResolution.Valid(
                        zonedDateTime = zdt,
                        utcInstant = instant,
                        offsetSeconds = explicitOffset.totalSeconds,
                        isDaylightSaving = rules.isDaylightSavings(instant),
                    )
                } else {
                    val earlier = validOffsets.first()
                    val later = validOffsets.last()
                    LocalTimeResolution.Ambiguous(
                        zoneId = zoneId.id,
                        localDateTime = localDateTime,
                        earlierOffset = earlier,
                        laterOffset = later,
                        reason = "Local time $localDateTime occurred twice in ${zoneId.id} ($earlier and $later); an explicit offset is required.",
                    )
                }
            }
        }
    }

    /**
     * Resolves a civil date/time for internal non-birth-chart calendar display (where
     * e.g. sunrise is already anchored unambiguously by `Instant` or we want `Asia/Kolkata`
     * start-of-day). Throws if the wall time is ambiguous or invalid without explicit offset.
     */
    fun requireInstant(localDateTime: LocalDateTime, zoneId: ZoneId): Instant =
        when (val res = resolve(localDateTime, zoneId)) {
            is LocalTimeResolution.Valid -> res.utcInstant
            is LocalTimeResolution.Ambiguous -> error(res.reason)
            is LocalTimeResolution.InvalidGap -> error(res.reason)
            is LocalTimeResolution.InvalidZone -> error(res.reason)
        }

    fun startOfDayUtc(date: LocalDate, zoneId: ZoneId): Instant =
        date.atStartOfDay(zoneId).toInstant()
}
