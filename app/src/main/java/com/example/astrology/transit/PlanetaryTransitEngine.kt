package com.example.astrology.transit

import com.example.astrology.engine.AstronomyEngineProvider
import com.example.astrology.engine.EphemerisBody
import com.example.astrology.engine.EphemerisProvider
import com.example.astrology.kundali.AscendantCalculationResult
import com.example.astrology.kundali.BoundaryStability
import com.example.astrology.kundali.GrahaId
import com.example.astrology.kundali.GrahaMotionStatus
import com.example.astrology.kundali.JanmaKundaliChart
import com.example.astrology.kundali.JanmaKundaliEngine
import com.example.astrology.vedic.LahiriAyanamsaCalculator
import com.example.astrology.vedic.VedicAngleMath
import com.example.astrology.vedic.VedicClassifier
import java.time.Duration
import java.time.Instant
import kotlin.math.abs

/**
 * Offline-first Gochara (planetary transit) engine reusing the verified
 * Phase 5B.2-A/C/D ephemeris, Mean Lahiri Ayanamsa, Mean Lunar Node, and classifier stack.
 */
class PlanetaryTransitEngine(
    private val ephemerisProvider: EphemerisProvider = AstronomyEngineProvider,
) {
    private val kundaliEngine = JanmaKundaliEngine(ephemerisProvider)

    /**
     * Computes current sidereal Navagraha positions at [referenceInstantUtc] and optionally
     * maps Whole-Sign transit houses relative to a validated [natalChart].
     *
     * Never mixes Moon-relative and Lagna-relative house numbers. If the natal chart's
     * Moon sign or Lagna is uncertain/unavailable, leaves that mapping null.
     */
    fun computeSnapshot(
        referenceInstantUtc: Instant = Instant.now(),
        displayTimeZoneId: String = "Asia/Kolkata",
        natalChart: JanmaKundaliChart? = null,
    ): TransitSnapshot {
        val snap = ephemerisProvider.computeSnapshot(referenceInstantUtc)
        val ayanamsaDeg = LahiriAyanamsaCalculator.calculateDegrees(snap.julianDayTt)
        val currentGrahas = kundaliEngine.computeNavagrahas(referenceInstantUtc, ayanamsaDeg)

        val canMapMoon = natalChart != null &&
            natalChart.uncertainty.moonRashiStability == BoundaryStability.STABLE
        val canMapLagna = natalChart != null &&
            natalChart.ascendant is AscendantCalculationResult.Computed &&
            natalChart.uncertainty.lagnaStability == BoundaryStability.STABLE

        val natalMoonIndex = if (canMapMoon) natalChart!!.janmaRashi.index else null
        val natalLagnaIndex = if (canMapLagna) {
            (natalChart!!.ascendant as AscendantCalculationResult.Computed).rashi.index
        } else null
        val natalById = natalChart?.grahas?.associateBy { it.id }.orEmpty()

        val transitPositions = currentGrahas.map { g ->
            TransitGrahaPosition(
                id = g.id,
                tropicalLongitudeDeg = g.tropicalLongitudeDeg,
                siderealLongitudeDeg = g.siderealLongitudeDeg,
                rashi = g.rashi,
                nakshatra = g.nakshatra,
                pada = g.nakshatra.pada,
                motionStatus = g.motionStatus,
                speedDegPerDay = g.speedDegPerDay,
                natalRashi = if (canMapMoon || canMapLagna) natalById[g.id]?.rashi else null,
                houseFromLagna = natalLagnaIndex?.let { wholeSignHouse(g.rashi.index, it) },
                houseFromMoon = natalMoonIndex?.let { wholeSignHouse(g.rashi.index, it) },
            )
        }

        val saturn = currentGrahas.first { it.id == GrahaId.SATURN }
        val saturnClass = natalMoonIndex?.let { classifySaturnTransit(it, saturn.rashi.index) }

        val (noteEn, noteTe) = when {
            natalChart == null ->
                "Showing general sidereal planetary positions. Select a birth profile for personalized Whole-Sign transit houses." to
                    "సాధారణ గ్రహ గోచార స్థానాలు చూపబడ్డాయి. వ్యక్తిగత భావాల కోసం జన్మ వివరాలు ఎంచుకోండి."
            !canMapMoon && !canMapLagna ->
                "Natal Moon sign and Lagna are uncertain or unavailable for this profile; personalized transit houses are withheld." to
                    "ఈ ప్రొఫైల్‌లో జన్మ రాశి మరియు లగ్నం అనిశ్చితంగా ఉన్నందున వ్యక్తిగత గోచార భావాలు చూపబడవు."
            canMapMoon && !canMapLagna ->
                "Whole-Sign transit houses are available from Janma Rashi only (natal Lagna is uncertain or unavailable)." to
                    "జన్మ రాశి నుండి మాత్రమే గోచార భావాలు చూపబడ్డాయి (లగ్నం అనిశ్చితం లేదా అందుబాటులో లేదు)."
            !canMapMoon && canMapLagna ->
                "Whole-Sign transit houses are available from natal Lagna only (natal Moon sign is uncertain)." to
                    "జన్మ లగ్నం నుండి మాత్రమే గోచార భావాలు చూపబడ్డాయి (జన్మ రాశి అనిశ్చితం)."
            else ->
                "Lagna-relative and Moon-relative Whole-Sign houses are tracked separately. Uses preliminary Mean Lahiri Ayanamsa." to
                    "లగ్న మరియు రాశి ఆధారిత భావాలు వేర్వేరుగా చూపబడ్డాయి. సగటు లాహిరి అయనాంశం ఉపయోగించబడింది."
        }

        return TransitSnapshot(
            referenceInstantUtc = referenceInstantUtc,
            displayTimeZoneId = displayTimeZoneId,
            ayanamsaDeg = ayanamsaDeg,
            grahas = transitPositions,
            hasPersonalizedMoonMapping = canMapMoon,
            hasPersonalizedLagnaMapping = canMapLagna,
            saturnClassification = saturnClass,
            mappingNoteEn = noteEn,
            mappingNoteTe = noteTe,
        )
    }

    /**
     * Searches bounded transit events (Rashi ingress, Nakshatra ingress for selected bodies,
     * retrograde/direct stations, and Mean Node sign changes) across `[rangeStartUtc, rangeEndUtc]`.
     *
     * Supports cooperative cancellation via [isCancelled] and flags retrograde repeat ingresses.
     */
    fun searchEvents(
        rangeStartUtc: Instant,
        rangeEndUtc: Instant,
        includeMoonNakshatra: Boolean = false,
        isCancelled: () -> Boolean = { false },
    ): TransitEventSearchResult {
        if (!rangeEndUtc.isAfter(rangeStartUtc)) {
            return TransitEventSearchResult.UnsupportedRange(
                messageEn = "End date must be after start date.",
                messageTe = "ముగింపు తేదీ ప్రారంభ తేదీ తర్వాత ఉండాలి.",
            )
        }
        val totalDays = Duration.between(rangeStartUtc, rangeEndUtc).toDays()
        if (totalDays > MAX_SEARCH_DAYS) {
            return TransitEventSearchResult.UnsupportedRange(
                messageEn = "Transit event search is bounded to $MAX_SEARCH_DAYS days per query to preserve battery and memory.",
                messageTe = "బ్యాటరీ మరియు మెమరీ రక్షణ కోసం ఒకసారికి గరిష్టంగా $MAX_SEARCH_DAYS రోజుల గోచార సంఘటనలే వెతకబడతాయి.",
            )
        }

        val events = mutableListOf<TransitEvent>()
        val bodies = GrahaId.entries

        for (gid in bodies) {
            if (isCancelled()) return TransitEventSearchResult.Cancelled
            val stepSec = stepSecondsFor(gid)
            val tolSec = toleranceSecondsFor(gid)
            val totalSec = Duration.between(rangeStartUtc, rangeEndUtc).seconds
            val steps = ((totalSec + stepSec - 1) / stepSec).toInt().coerceAtLeast(1)

            val visitedRashis = mutableSetOf<Int>()
            val visitedNaks = mutableSetOf<Int>()

            var prevT = rangeStartUtc
            var prevG = singleGraha(prevT, gid)
            visitedRashis.add(prevG.rashi.index)
            visitedNaks.add(prevG.nakshatra.number)

            for (i in 1..steps) {
                if (isCancelled()) return TransitEventSearchResult.Cancelled
                val curT = if (i == steps) rangeEndUtc else rangeStartUtc.plusSeconds(minOf(totalSec, i.toLong() * stepSec))
                val curG = singleGraha(curT, gid)

                // 1. Rashi ingress (wraparound-safe index comparison)
                if (prevG.rashi.index != curG.rashi.index) {
                    val crossing = bisectRashiCrossing(prevT, curT, gid, tolSec)
                    val isRepeat = visitedRashis.contains(curG.rashi.index)
                    visitedRashis.add(curG.rashi.index)
                    val type = if (gid.isPhysicalPlanet) TransitEventType.RASHI_INGRESS else TransitEventType.NODE_RASHI_INGRESS
                    events.add(
                        TransitEvent(
                            grahaId = gid,
                            eventType = type,
                            instantUtc = crossing,
                            fromLabelEn = prevG.rashi.nameEn,
                            toLabelEn = curG.rashi.nameEn,
                            fromLabelTe = prevG.rashi.nameTe,
                            toLabelTe = curG.rashi.nameTe,
                            isRepeatedByRetrograde = isRepeat,
                            toleranceSeconds = tolSec,
                        ),
                    )
                }

                // 2. Nakshatra ingress (skip Moon by default for 90+ day windows to prevent clutter)
                if ((gid != GrahaId.MOON || includeMoonNakshatra) && prevG.nakshatra.number != curG.nakshatra.number) {
                    val crossing = bisectNakshatraCrossing(prevT, curT, gid, tolSec)
                    val isRepeat = visitedNaks.contains(curG.nakshatra.number)
                    visitedNaks.add(curG.nakshatra.number)
                    events.add(
                        TransitEvent(
                            grahaId = gid,
                            eventType = TransitEventType.NAKSHATRA_INGRESS,
                            instantUtc = crossing,
                            fromLabelEn = prevG.nakshatra.nameEn,
                            toLabelEn = curG.nakshatra.nameEn,
                            fromLabelTe = prevG.nakshatra.nameTe,
                            toLabelTe = curG.nakshatra.nameTe,
                            isRepeatedByRetrograde = isRepeat,
                            toleranceSeconds = tolSec,
                        ),
                    )
                }

                // 3. Retrograde / Direct station (physical planets supporting retrograde only)
                if (gid.isPhysicalPlanet && gid != GrahaId.SUN && gid != GrahaId.MOON) {
                    val prevSpeed = prevG.speedDegPerDay
                    val curSpeed = curG.speedDegPerDay
                    if (prevSpeed != null && curSpeed != null) {
                        if (prevSpeed > 0.0 && curSpeed <= 0.0) {
                            val station = bisectStation(prevT, curT, gid, tolSec)
                            events.add(
                                TransitEvent(
                                    grahaId = gid,
                                    eventType = TransitEventType.STATION_RETROGRADE,
                                    instantUtc = station,
                                    fromLabelEn = "Direct (${curG.rashi.nameEn})",
                                    toLabelEn = "Retrograde (${curG.rashi.nameEn})",
                                    fromLabelTe = "మార్గి (${curG.rashi.nameTe})",
                                    toLabelTe = "వక్రం (${curG.rashi.nameTe})",
                                    isRepeatedByRetrograde = false,
                                    toleranceSeconds = tolSec,
                                ),
                            )
                        } else if (prevSpeed < 0.0 && curSpeed >= 0.0) {
                            val station = bisectStation(prevT, curT, gid, tolSec)
                            events.add(
                                TransitEvent(
                                    grahaId = gid,
                                    eventType = TransitEventType.STATION_DIRECT,
                                    instantUtc = station,
                                    fromLabelEn = "Retrograde (${curG.rashi.nameEn})",
                                    toLabelEn = "Direct (${curG.rashi.nameEn})",
                                    fromLabelTe = "వక్రం (${curG.rashi.nameTe})",
                                    toLabelTe = "మార్గి (${curG.rashi.nameTe})",
                                    isRepeatedByRetrograde = false,
                                    toleranceSeconds = tolSec,
                                ),
                            )
                        }
                    }
                }

                prevT = curT
                prevG = curG
            }
        }

        val sorted = events.sortedBy { it.instantUtc }
        return TransitEventSearchResult.Completed(
            rangeStartUtc = rangeStartUtc,
            rangeEndUtc = rangeEndUtc,
            events = sorted,
            maxToleranceSeconds = OUTER_TOLERANCE_SECONDS,
        )
    }

    private fun singleGraha(instant: Instant, gid: GrahaId) =
        kundaliEngine.computeNavagrahas(instant).first { it.id == gid }

    private fun bisectRashiCrossing(loInit: Instant, hiInit: Instant, gid: GrahaId, tolSec: Long): Instant {
        var lo = loInit
        var hi = hiInit
        val loSign = singleGraha(lo, gid).rashi.index
        repeat(24) {
            val span = Duration.between(lo, hi).seconds
            if (span <= tolSec) return lo.plusSeconds(span / 2)
            val mid = lo.plusSeconds(span / 2)
            if (singleGraha(mid, gid).rashi.index == loSign) lo = mid else hi = mid
        }
        return lo.plusSeconds(Duration.between(lo, hi).seconds / 2)
    }

    private fun bisectNakshatraCrossing(loInit: Instant, hiInit: Instant, gid: GrahaId, tolSec: Long): Instant {
        var lo = loInit
        var hi = hiInit
        val loNak = singleGraha(lo, gid).nakshatra.number
        repeat(24) {
            val span = Duration.between(lo, hi).seconds
            if (span <= tolSec) return lo.plusSeconds(span / 2)
            val mid = lo.plusSeconds(span / 2)
            if (singleGraha(mid, gid).nakshatra.number == loNak) lo = mid else hi = mid
        }
        return lo.plusSeconds(Duration.between(lo, hi).seconds / 2)
    }

    private fun bisectStation(loInit: Instant, hiInit: Instant, gid: GrahaId, tolSec: Long): Instant {
        var lo = loInit
        var hi = hiInit
        val loPos = (singleGraha(lo, gid).speedDegPerDay ?: 0.0) >= 0.0
        repeat(24) {
            val span = Duration.between(lo, hi).seconds
            if (span <= tolSec) return lo.plusSeconds(span / 2)
            val mid = lo.plusSeconds(span / 2)
            val midPos = (singleGraha(mid, gid).speedDegPerDay ?: 0.0) >= 0.0
            if (midPos == loPos) lo = mid else hi = mid
        }
        return lo.plusSeconds(Duration.between(lo, hi).seconds / 2)
    }

    private fun stepSecondsFor(gid: GrahaId): Long = when (gid) {
        GrahaId.MOON -> 7_200L      // 2 h
        GrahaId.MERCURY, GrahaId.VENUS, GrahaId.SUN -> 43_200L // 12 h
        GrahaId.MARS -> 86_400L     // 24 h
        GrahaId.JUPITER, GrahaId.SATURN, GrahaId.RAHU, GrahaId.KETU -> 172_800L // 48 h
    }

    private fun toleranceSecondsFor(gid: GrahaId): Long = when (gid) {
        GrahaId.MOON, GrahaId.MERCURY, GrahaId.VENUS, GrahaId.SUN -> FAST_TOLERANCE_SECONDS
        else -> OUTER_TOLERANCE_SECONDS
    }

    companion object {
        const val MAX_SEARCH_DAYS = 730L
        const val DEFAULT_SEARCH_DAYS = 90L
        const val FAST_TOLERANCE_SECONDS = 60L
        const val OUTER_TOLERANCE_SECONDS = 180L

        /** 1..12 Whole-Sign house counted inclusively from [referenceRashiIndex]. */
        fun wholeSignHouse(transitRashiIndex: Int, referenceRashiIndex: Int): Int =
            (((transitRashiIndex - referenceRashiIndex) % 12) + 12) % 12 + 1

        /** Traditional Moon-sign-relative Saturn transit classification (informational only). */
        fun classifySaturnTransit(moonRashiIndex: Int, saturnRashiIndex: Int): SaturnTransitClassification {
            val offset = (((saturnRashiIndex - moonRashiIndex) % 12) + 12) % 12
            return when (offset) {
                11 -> SaturnTransitClassification.SADE_SATI_PHASE_1
                0 -> SaturnTransitClassification.SADE_SATI_PHASE_2
                1 -> SaturnTransitClassification.SADE_SATI_PHASE_3
                3 -> SaturnTransitClassification.ARDHA_ASHTAMA_SHANI
                7 -> SaturnTransitClassification.ASHTAMA_SHANI
                else -> SaturnTransitClassification.NONE
            }
        }
    }
}
