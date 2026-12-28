package com.example.astrology.kundali

import com.example.astrology.engine.EphemerisBody
import com.example.astrology.engine.EphemerisProvider
import com.example.astrology.vedic.LahiriAyanamsaCalculator
import com.example.astrology.vedic.NakshatraClassification
import com.example.astrology.vedic.RashiClassification
import com.example.astrology.vedic.VedicAngleMath
import com.example.astrology.vedic.VedicClassifier
import java.time.Duration
import java.time.Instant
import kotlin.math.abs
import kotlin.math.ceil

/**
 * Conservatively bounded adaptive interval scanner & bisection transition detector.
 *
 * Replaces fixed 5-point sampling (Phase 5B.2-C) with sub-interval stepping,
 * wraparound-safe unwrapped angular deltas, kinematic speed upper-bounds,
 * safety margins for Mean Lahiri (±17″ nutation + ~57″ anchor convention),
 * and binary bisection down to <= 15 seconds on any boundary crossing.
 */
class IntervalBoundaryAnalyzer(
    private val ephemerisProvider: EphemerisProvider,
) {
    data class MoonIntervalReport(
        val rashiStability: BoundaryStability,
        val nakshatraStability: BoundaryStability,
        val padaStability: BoundaryStability,
        val candidateRashis: List<RashiClassification>,
        val candidateNakshatras: List<NakshatraClassification>,
        val candidatePadas: List<Int>,
        val transitions: List<BoundaryTransition>,
        val stepSeconds: Long,
    )

    data class LagnaIntervalReport(
        val stability: BoundaryStability,
        val candidateRashis: List<RashiClassification>,
        val transitions: List<BoundaryTransition>,
        val stepSeconds: Long,
        val sawUndefined: Boolean,
        val sawHighLatitudeReversalOrJump: Boolean,
    )

    data class NavamsaIntervalReport(
        val d9LagnaStability: BoundaryStability,
        val d9MoonStability: BoundaryStability,
        val candidateD9LagnaRashis: List<RashiClassification>,
        val candidateD9MoonRashis: List<RashiClassification>,
        val transitions: List<BoundaryTransition>,
        val coordinateSensitiveLagna: Boolean,
        val stepSeconds: Long,
    )

    /**
     * Checks whether a city/town centroid coordinate offset (`±0.05°` ≈ ±5.5 km) can shift
     * the **D9 Navamsa Lagna** even for an exact birth time.
     */
    fun isD9LagnaCoordinateSensitive(
        instant: Instant,
        latitudeDeg: Double,
        longitudeDeg: Double,
        deltaDeg: Double = CENTROID_COORD_UNCERTAINTY_DEG,
    ): Boolean {
        val base = lagnaResult(instant, latitudeDeg, longitudeDeg) as? AscendantCalculationResult.Computed
            ?: return false
        val baseD9 = NavamsaCalculator.classify(base.siderealAscendantDeg).d9Rashi.index
        val offsets = listOf(
            deltaDeg to 0.0,
            -deltaDeg to 0.0,
            0.0 to deltaDeg,
            0.0 to -deltaDeg,
        )
        return offsets.any { (dLat, dLon) ->
            val lat = (latitudeDeg + dLat).coerceIn(-89.8, 89.8)
            val lon = (longitudeDeg + dLon).coerceIn(-180.0, 180.0)
            val alt = lagnaResult(instant, lat, lon) as? AscendantCalculationResult.Computed
                ?: return@any true
            NavamsaCalculator.classify(alt.siderealAscendantDeg).d9Rashi.index != baseD9
        }
    }

    /**
     * Evaluates D9 Navamsa Lagna & Moon stability over `[startUtc, endUtc]`.
     * Uses tighter stepping (`<= 60 s` for Lagna, `<= 180 s` for Moon) and explicit
     * `3°20′` Navamsa boundary margins — never infers D9 stability from D1 stability.
     */
    fun analyzeNavamsaInterval(
        startUtc: Instant,
        endUtc: Instant,
        latitudeDeg: Double,
        longitudeDeg: Double,
        isApproximateBirthplace: Boolean,
    ): NavamsaIntervalReport {
        val totalSeconds = Duration.between(startUtc, endUtc).seconds.coerceAtLeast(0L)
        val coordSensitive = isApproximateBirthplace &&
            isD9LagnaCoordinateSensitive(startUtc.plusSeconds(totalSeconds / 2), latitudeDeg, longitudeDeg)

        if (totalSeconds == 0L) {
            val mDeg = moonSiderealDeg(startUtc)
            val mD9 = NavamsaCalculator.classify(mDeg, GrahaId.MOON, boundaryThresholdDeg = D9_EXACT_MARGIN_DEG)
            val asc = lagnaResult(startUtc, latitudeDeg, longitudeDeg)
            val (lStab, lCand) = when (asc) {
                is AscendantCalculationResult.Undefined -> BoundaryStability.UNAVAILABLE to emptyList()
                is AscendantCalculationResult.Computed -> {
                    val lD9 = NavamsaCalculator.classify(asc.siderealAscendantDeg, null, boundaryThresholdDeg = D9_EXACT_MARGIN_DEG)
                    val s = if (lD9.nearBoundary || coordSensitive) BoundaryStability.UNCERTAIN else BoundaryStability.STABLE
                    s to listOf(lD9.d9Rashi)
                }
            }
            return NavamsaIntervalReport(
                d9LagnaStability = lStab,
                d9MoonStability = if (mD9.nearBoundary) BoundaryStability.UNCERTAIN else BoundaryStability.STABLE,
                candidateD9LagnaRashis = lCand,
                candidateD9MoonRashis = listOf(mD9.d9Rashi),
                transitions = emptyList(),
                coordinateSensitiveLagna = coordSensitive,
                stepSeconds = 0L,
            )
        }

        val targetStep = if (abs(latitudeDeg) >= 60.0) 30L else 60L
        val steps = maxOf(
            MIN_SUB_INTERVALS,
            ceil(totalSeconds.toDouble() / targetStep.toDouble()).toInt(),
        ).coerceAtMost(MAX_LAGNA_STEPS)
        val effectiveStepSec = ceil(totalSeconds.toDouble() / steps.toDouble()).toLong().coerceAtLeast(1L)

        val d9LagnaRashis = linkedMapOf<Int, RashiClassification>()
        val d9MoonRashis = linkedMapOf<Int, RashiClassification>()
        val transitions = mutableListOf<BoundaryTransition>()
        var lagnaSawUndefined = false
        var lagnaUncertain = coordSensitive || effectiveStepSec > targetStep * 2
        var moonUncertain = effectiveStepSec > MAX_SAFE_MOON_STEP_SECONDS

        var prevTime = startUtc
        var prevMoon = NavamsaCalculator.classify(moonSiderealDeg(prevTime), GrahaId.MOON, D9_INTERVAL_MARGIN_DEG)
        d9MoonRashis[prevMoon.d9Rashi.index] = prevMoon.d9Rashi
        if (prevMoon.nearBoundary) moonUncertain = true

        var prevAsc = lagnaResult(prevTime, latitudeDeg, longitudeDeg)
        var prevLagnaD9 = (prevAsc as? AscendantCalculationResult.Computed)?.let {
            NavamsaCalculator.classify(it.siderealAscendantDeg, null, D9_INTERVAL_MARGIN_DEG)
        }
        if (prevLagnaD9 == null) lagnaSawUndefined = true else {
            d9LagnaRashis[prevLagnaD9.d9Rashi.index] = prevLagnaD9.d9Rashi
            if (prevLagnaD9.nearBoundary) lagnaUncertain = true
        }

        for (i in 1..steps) {
            val curTime = if (i == steps) endUtc else startUtc.plusSeconds((totalSeconds * i) / steps)
            val dtSec = Duration.between(prevTime, curTime).seconds.coerceAtLeast(1L)

            val curMoon = NavamsaCalculator.classify(moonSiderealDeg(curTime), GrahaId.MOON, D9_INTERVAL_MARGIN_DEG)
            d9MoonRashis[curMoon.d9Rashi.index] = curMoon.d9Rashi
            val maxMoonMove = MAX_MOON_DEG_PER_SECOND * dtSec + D9_INTERVAL_MARGIN_DEG
            if (curMoon.nearBoundary || maxMoonMove >= prevMoon.distanceToBoundaryDeg) {
                moonUncertain = true
            }
            if (prevMoon.globalNavamsaIndex != curMoon.globalNavamsaIndex) {
                val (ws, we) = bisectMoonTransition(prevTime, curTime) { d -> NavamsaCalculator.classify(d).globalNavamsaIndex }
                transitions.add(
                    BoundaryTransition(
                        category = "D9_MOON",
                        fromLabelEn = prevMoon.d9Rashi.nameEn,
                        toLabelEn = curMoon.d9Rashi.nameEn,
                        fromLabelTe = prevMoon.d9Rashi.nameTe,
                        toLabelTe = curMoon.d9Rashi.nameTe,
                        windowStartUtc = ws,
                        windowEndUtc = we,
                    ),
                )
            }

            val curAsc = lagnaResult(curTime, latitudeDeg, longitudeDeg)
            val curLagnaD9 = (curAsc as? AscendantCalculationResult.Computed)?.let {
                NavamsaCalculator.classify(it.siderealAscendantDeg, null, D9_INTERVAL_MARGIN_DEG)
            }
            if (curLagnaD9 == null) {
                lagnaSawUndefined = true
            } else {
                d9LagnaRashis[curLagnaD9.d9Rashi.index] = curLagnaD9.d9Rashi
                if (curLagnaD9.nearBoundary) lagnaUncertain = true
                if (prevAsc is AscendantCalculationResult.Computed) {
                    val computedCurAsc = curAsc as AscendantCalculationResult.Computed
                    val ascDelta = abs(VedicAngleMath.signedDeltaDegrees(prevAsc.siderealAscendantDeg, computedCurAsc.siderealAscendantDeg))
                    if (ascDelta >= NavamsaCalculator.NAVAMSA_SPAN_DEG * 0.85) {
                        lagnaUncertain = true
                    }
                }
                if (prevLagnaD9 != null && prevLagnaD9.globalNavamsaIndex != curLagnaD9.globalNavamsaIndex) {
                    val (ws, we) = bisectD9LagnaTransition(prevTime, curTime, latitudeDeg, longitudeDeg)
                    transitions.add(
                        BoundaryTransition(
                            category = "D9_LAGNA",
                            fromLabelEn = prevLagnaD9.d9Rashi.nameEn,
                            toLabelEn = curLagnaD9.d9Rashi.nameEn,
                            fromLabelTe = prevLagnaD9.d9Rashi.nameTe,
                            toLabelTe = curLagnaD9.d9Rashi.nameTe,
                            windowStartUtc = ws,
                            windowEndUtc = we,
                        ),
                    )
                }
            }

            prevTime = curTime
            prevMoon = curMoon
            prevAsc = curAsc
            prevLagnaD9 = curLagnaD9
        }

        val lStab = when {
            lagnaSawUndefined -> BoundaryStability.UNAVAILABLE
            d9LagnaRashis.size > 1 -> BoundaryStability.CHANGES
            lagnaUncertain -> BoundaryStability.UNCERTAIN
            else -> BoundaryStability.STABLE
        }
        val mStab = when {
            d9MoonRashis.size > 1 -> BoundaryStability.CHANGES
            moonUncertain -> BoundaryStability.UNCERTAIN
            else -> BoundaryStability.STABLE
        }
        return NavamsaIntervalReport(
            d9LagnaStability = lStab,
            d9MoonStability = mStab,
            candidateD9LagnaRashis = d9LagnaRashis.values.toList(),
            candidateD9MoonRashis = d9MoonRashis.values.toList(),
            transitions = transitions,
            coordinateSensitiveLagna = coordSensitive,
            stepSeconds = effectiveStepSec,
        )
    }

    private fun bisectD9LagnaTransition(
        tStart: Instant,
        tEnd: Instant,
        latitudeDeg: Double,
        longitudeDeg: Double,
    ): Pair<Instant, Instant> {
        var lo = tStart
        var hi = tEnd
        val loRes = lagnaResult(lo, latitudeDeg, longitudeDeg) as? AscendantCalculationResult.Computed
            ?: return lo to hi
        val loIdx = NavamsaCalculator.classify(loRes.siderealAscendantDeg).globalNavamsaIndex
        repeat(MAX_BISECTION_STEPS) {
            val span = Duration.between(lo, hi).seconds
            if (span <= BISECTION_TOLERANCE_SECONDS) return lo to hi
            val mid = lo.plusSeconds(span / 2)
            val midRes = lagnaResult(mid, latitudeDeg, longitudeDeg) as? AscendantCalculationResult.Computed
                ?: return lo to hi
            if (NavamsaCalculator.classify(midRes.siderealAscendantDeg).globalNavamsaIndex == loIdx) lo = mid else hi = mid
        }
        return lo to hi
    }

    private fun moonSiderealDeg(instant: Instant): Double {
        val snap = ephemerisProvider.computeSnapshot(instant)
        val ay = LahiriAyanamsaCalculator.calculateDegrees(snap.julianDayTt)
        return LahiriAyanamsaCalculator.tropicalToSidereal(
            snap.positions.getValue(EphemerisBody.MOON).tropicalLongitudeDeg,
            ay,
        )
    }

    private fun lagnaResult(instant: Instant, latitudeDeg: Double, longitudeDeg: Double): AscendantCalculationResult {
        val snap = ephemerisProvider.computeSnapshot(instant)
        val ay = LahiriAyanamsaCalculator.calculateDegrees(snap.julianDayTt)
        return AscendantCalculator.calculate(
            gastHours = snap.gastHours,
            julianDayTt = snap.julianDayTt,
            latitudeDeg = latitudeDeg,
            longitudeDeg = longitudeDeg,
            ayanamsaDeg = ay,
        )
    }

    /**
     * Evaluates Moon Rashi, Nakshatra, and Pada stability over `[startUtc, endUtc]`.
     * Uses a conservative lunar speed bound (`16.0°/day`, exceeding perigee max ~15.4°/day)
     * plus `SAFETY_MARGIN_DEG` (`0.05°` = 180″).
     */
    fun analyzeMoonInterval(
        startUtc: Instant,
        endUtc: Instant,
        targetStepSeconds: Long = MOON_TARGET_STEP_SECONDS,
    ): MoonIntervalReport {
        val totalSeconds = Duration.between(startUtc, endUtc).seconds.coerceAtLeast(0L)
        if (totalSeconds == 0L) {
            val deg = moonSiderealDeg(startUtc)
            val r = VedicClassifier.classifyRashi(deg)
            val n = VedicClassifier.classifyNakshatra(deg)
            val b = VedicClassifier.detectBoundaryUncertainty(deg, thresholdDeg = EXACT_SAFETY_MARGIN_DEG)
            return MoonIntervalReport(
                rashiStability = if (b.nearRashiBoundary) BoundaryStability.UNCERTAIN else BoundaryStability.STABLE,
                nakshatraStability = if (b.nearNakshatraBoundary) BoundaryStability.UNCERTAIN else BoundaryStability.STABLE,
                padaStability = if (b.nearPadaBoundary) BoundaryStability.UNCERTAIN else BoundaryStability.STABLE,
                candidateRashis = listOf(r),
                candidateNakshatras = listOf(n),
                candidatePadas = listOf(n.pada),
                transitions = emptyList(),
                stepSeconds = 0L,
            )
        }

        val steps = maxOf(
            MIN_SUB_INTERVALS,
            ceil(totalSeconds.toDouble() / targetStepSeconds.toDouble()).toInt(),
        ).coerceAtMost(MAX_MOON_STEPS)
        val effectiveStepSec = ceil(totalSeconds.toDouble() / steps.toDouble()).toLong().coerceAtLeast(1L)
        val stepLimitExceeded = effectiveStepSec > MAX_SAFE_MOON_STEP_SECONDS

        val rashis = linkedMapOf<Int, RashiClassification>()
        val naks = linkedMapOf<Int, NakshatraClassification>()
        val padas = linkedSetOf<Int>()
        val transitions = mutableListOf<BoundaryTransition>()

        var rashiUncertain = stepLimitExceeded
        var nakUncertain = stepLimitExceeded
        var padaUncertain = stepLimitExceeded

        var prevTime = startUtc
        var prevDeg = moonSiderealDeg(prevTime)
        recordMoonPoint(prevDeg, rashis, naks, padas)

        if (distanceToBoundary(prevDeg, VedicAngleMath.RASHI_SPAN_DEG) <= SAFETY_MARGIN_DEG) rashiUncertain = true
        if (distanceToBoundary(prevDeg, VedicAngleMath.NAKSHATRA_SPAN_DEG) <= SAFETY_MARGIN_DEG) nakUncertain = true
        if (distanceToBoundary(prevDeg, VedicAngleMath.PADA_SPAN_DEG) <= SAFETY_MARGIN_DEG) padaUncertain = true

        for (i in 1..steps) {
            val curTime = if (i == steps) endUtc else startUtc.plusSeconds((totalSeconds * i) / steps)
            val dtSec = Duration.between(prevTime, curTime).seconds.coerceAtLeast(1L)
            val curDeg = moonSiderealDeg(curTime)
            recordMoonPoint(curDeg, rashis, naks, padas)

            val signedDelta = VedicAngleMath.signedDeltaDegrees(prevDeg, curDeg)
            val maxPossibleMove = MAX_MOON_DEG_PER_SECOND * dtSec + SAFETY_MARGIN_DEG

            // Conservative proximity checks: if either endpoint OR max possible reach touches a boundary,
            // do NOT claim stability even if both endpoints lie in the same bucket.
            val prevRashiDist = distanceToBoundary(prevDeg, VedicAngleMath.RASHI_SPAN_DEG)
            val prevNakDist = distanceToBoundary(prevDeg, VedicAngleMath.NAKSHATRA_SPAN_DEG)
            val prevPadaDist = distanceToBoundary(prevDeg, VedicAngleMath.PADA_SPAN_DEG)

            val curRashiDist = distanceToBoundary(curDeg, VedicAngleMath.RASHI_SPAN_DEG)
            val curNakDist = distanceToBoundary(curDeg, VedicAngleMath.NAKSHATRA_SPAN_DEG)
            val curPadaDist = distanceToBoundary(curDeg, VedicAngleMath.PADA_SPAN_DEG)

            if (curRashiDist <= SAFETY_MARGIN_DEG || maxPossibleMove >= prevRashiDist && maxPossibleMove >= abs(signedDelta) + curRashiDist) {
                rashiUncertain = true
            }
            if (curNakDist <= SAFETY_MARGIN_DEG || maxPossibleMove >= prevNakDist && maxPossibleMove >= abs(signedDelta) + curNakDist) {
                nakUncertain = true
            }
            if (curPadaDist <= SAFETY_MARGIN_DEG || maxPossibleMove >= prevPadaDist && maxPossibleMove >= abs(signedDelta) + curPadaDist) {
                padaUncertain = true
            }

            // Detect wraparound-safe crossings (including exact 359.9° -> 0.1° boundary).
            val prevR = VedicClassifier.classifyRashi(prevDeg)
            val curR = VedicClassifier.classifyRashi(curDeg)
            if (prevR.index != curR.index || abs(signedDelta) >= VedicAngleMath.RASHI_SPAN_DEG) {
                val (wStart, wEnd) = bisectMoonTransition(prevTime, curTime) { d -> VedicClassifier.classifyRashi(d).index }
                transitions.add(
                    BoundaryTransition(
                        category = "MOON_RASHI",
                        fromLabelEn = prevR.nameEn,
                        toLabelEn = curR.nameEn,
                        fromLabelTe = prevR.nameTe,
                        toLabelTe = curR.nameTe,
                        windowStartUtc = wStart,
                        windowEndUtc = wEnd,
                    ),
                )
            }

            val prevN = VedicClassifier.classifyNakshatra(prevDeg)
            val curN = VedicClassifier.classifyNakshatra(curDeg)
            if (prevN.number != curN.number || abs(signedDelta) >= VedicAngleMath.NAKSHATRA_SPAN_DEG) {
                val (wStart, wEnd) = bisectMoonTransition(prevTime, curTime) { d -> VedicClassifier.classifyNakshatra(d).number }
                transitions.add(
                    BoundaryTransition(
                        category = "MOON_NAKSHATRA",
                        fromLabelEn = prevN.nameEn,
                        toLabelEn = curN.nameEn,
                        fromLabelTe = prevN.nameTe,
                        toLabelTe = curN.nameTe,
                        windowStartUtc = wStart,
                        windowEndUtc = wEnd,
                    ),
                )
            }

            if (prevN.number != curN.number || prevN.pada != curN.pada || abs(signedDelta) >= VedicAngleMath.PADA_SPAN_DEG) {
                val (wStart, wEnd) = bisectMoonTransition(prevTime, curTime) { d ->
                    val n = VedicClassifier.classifyNakshatra(d)
                    (n.number - 1) * 4 + n.pada
                }
                transitions.add(
                    BoundaryTransition(
                        category = "MOON_PADA",
                        fromLabelEn = "${prevN.nameEn} P${prevN.pada}",
                        toLabelEn = "${curN.nameEn} P${curN.pada}",
                        fromLabelTe = "${prevN.nameTe} పా.${prevN.pada}",
                        toLabelTe = "${curN.nameTe} పా.${curN.pada}",
                        windowStartUtc = wStart,
                        windowEndUtc = wEnd,
                    ),
                )
            }

            // Conservative check: if max possible motion could theoretically cross a boundary
            // from prevDeg even inside a single step, mark uncertain unless already confirmed CHANGES.
            if (maxPossibleMove >= prevRashiDist && prevR.index == curR.index && maxPossibleMove > SAFETY_MARGIN_DEG) {
                rashiUncertain = true
            }
            if (maxPossibleMove >= prevNakDist && prevN.number == curN.number && maxPossibleMove > SAFETY_MARGIN_DEG) {
                nakUncertain = true
            }
            if (maxPossibleMove >= prevPadaDist && prevN.number == curN.number && prevN.pada == curN.pada && maxPossibleMove > SAFETY_MARGIN_DEG) {
                padaUncertain = true
            }

            prevTime = curTime
            prevDeg = curDeg
        }

        // Only allow STABLE when we have a single observed value AND no conservative margin risk.
        val rashiStability = when {
            rashis.size > 1 -> BoundaryStability.CHANGES
            rashiUncertain -> BoundaryStability.UNCERTAIN
            else -> BoundaryStability.STABLE
        }
        val nakStability = when {
            naks.size > 1 -> BoundaryStability.CHANGES
            nakUncertain -> BoundaryStability.UNCERTAIN
            else -> BoundaryStability.STABLE
        }
        val padaStability = when {
            naks.size > 1 || padas.size > 1 -> BoundaryStability.CHANGES
            padaUncertain -> BoundaryStability.UNCERTAIN
            else -> BoundaryStability.STABLE
        }

        return MoonIntervalReport(
            rashiStability = rashiStability,
            nakshatraStability = nakStability,
            padaStability = padaStability,
            candidateRashis = rashis.values.toList(),
            candidateNakshatras = naks.values.toList(),
            candidatePadas = padas.toList(),
            transitions = transitions,
            stepSeconds = effectiveStepSec,
        )
    }

    /**
     * Evaluates Ascendant (Lagna) stability over `[startUtc, endUtc]`.
     * Handles polar undefined guards, high-latitude rapid jumps/reversals, and 0°/360° wraparound.
     */
    fun analyzeLagnaInterval(
        startUtc: Instant,
        endUtc: Instant,
        latitudeDeg: Double,
        longitudeDeg: Double,
    ): LagnaIntervalReport {
        val totalSeconds = Duration.between(startUtc, endUtc).seconds.coerceAtLeast(0L)
        val isPolar = abs(latitudeDeg) >= 89.9
        if (isPolar) {
            return LagnaIntervalReport(
                stability = BoundaryStability.UNAVAILABLE,
                candidateRashis = emptyList(),
                transitions = emptyList(),
                stepSeconds = 0L,
                sawUndefined = true,
                sawHighLatitudeReversalOrJump = false,
            )
        }

        if (totalSeconds == 0L) {
            return when (val asc = lagnaResult(startUtc, latitudeDeg, longitudeDeg)) {
                is AscendantCalculationResult.Undefined -> LagnaIntervalReport(
                    stability = BoundaryStability.UNAVAILABLE,
                    candidateRashis = emptyList(),
                    transitions = emptyList(),
                    stepSeconds = 0L,
                    sawUndefined = true,
                    sawHighLatitudeReversalOrJump = false,
                )
                is AscendantCalculationResult.Computed -> {
                    val b = VedicClassifier.detectBoundaryUncertainty(asc.siderealAscendantDeg, EXACT_SAFETY_MARGIN_DEG)
                    LagnaIntervalReport(
                        stability = if (b.nearRashiBoundary) BoundaryStability.UNCERTAIN else BoundaryStability.STABLE,
                        candidateRashis = listOf(asc.rashi),
                        transitions = emptyList(),
                        stepSeconds = 0L,
                        sawUndefined = false,
                        sawHighLatitudeReversalOrJump = asc.isHighLatitude,
                    )
                }
            }
        }

        val isHighLat = abs(latitudeDeg) >= 60.0
        val isArctic = abs(latitudeDeg) >= 66.5
        val targetStep = if (isHighLat) LAGNA_HIGH_LAT_STEP_SECONDS else LAGNA_TARGET_STEP_SECONDS
        val steps = maxOf(
            MIN_SUB_INTERVALS,
            ceil(totalSeconds.toDouble() / targetStep.toDouble()).toInt(),
        ).coerceAtMost(MAX_LAGNA_STEPS)
        val effectiveStepSec = ceil(totalSeconds.toDouble() / steps.toDouble()).toLong().coerceAtLeast(1L)
        val stepLimitExceeded = effectiveStepSec > targetStep * 2

        val rashis = linkedMapOf<Int, RashiClassification>()
        val transitions = mutableListOf<BoundaryTransition>()
        var sawUndefined = false
        var sawHighLatJumpOrReversal = false
        var uncertain = stepLimitExceeded || (isArctic && effectiveStepSec > 90L)

        var prevTime = startUtc
        var prevRes = lagnaResult(prevTime, latitudeDeg, longitudeDeg)
        if (prevRes is AscendantCalculationResult.Computed) {
            rashis[prevRes.rashi.index] = prevRes.rashi
            if (distanceToBoundary(prevRes.siderealAscendantDeg, VedicAngleMath.RASHI_SPAN_DEG) <= SAFETY_MARGIN_DEG) {
                uncertain = true
            }
        } else {
            sawUndefined = true
        }

        for (i in 1..steps) {
            val curTime = if (i == steps) endUtc else startUtc.plusSeconds((totalSeconds * i) / steps)
            val curRes = lagnaResult(curTime, latitudeDeg, longitudeDeg)

            if (curRes !is AscendantCalculationResult.Computed) {
                sawUndefined = true
                prevTime = curTime
                prevRes = curRes
                continue
            }

            rashis[curRes.rashi.index] = curRes.rashi
            if (distanceToBoundary(curRes.siderealAscendantDeg, VedicAngleMath.RASHI_SPAN_DEG) <= SAFETY_MARGIN_DEG) {
                uncertain = true
            }

            if (prevRes is AscendantCalculationResult.Computed) {
                val signedDelta = VedicAngleMath.signedDeltaDegrees(prevRes.siderealAscendantDeg, curRes.siderealAscendantDeg)
                if (isArctic && (abs(signedDelta) >= 12.0 || signedDelta < -0.5)) {
                    sawHighLatJumpOrReversal = true
                    uncertain = true
                }
                if (abs(signedDelta) >= 15.0) {
                    // Rapid transition — refine via bisection to capture intermediate Rashis.
                    collectRapidLagnaIntermediateRashis(
                        tStart = prevTime,
                        tEnd = curTime,
                        latitudeDeg = latitudeDeg,
                        longitudeDeg = longitudeDeg,
                        outRashis = rashis,
                        outTransitions = transitions,
                        onUndefined = { sawUndefined = true },
                    )
                    if (isArctic) uncertain = true
                } else if (prevRes.rashi.index != curRes.rashi.index) {
                    val (wStart, wEnd) = bisectLagnaTransition(prevTime, curTime, latitudeDeg, longitudeDeg)
                    transitions.add(
                        BoundaryTransition(
                            category = "LAGNA",
                            fromLabelEn = prevRes.rashi.nameEn,
                            toLabelEn = curRes.rashi.nameEn,
                            fromLabelTe = prevRes.rashi.nameTe,
                            toLabelTe = curRes.rashi.nameTe,
                            windowStartUtc = wStart,
                            windowEndUtc = wEnd,
                        ),
                    )
                } else {
                    // Conservative guard: if Lagna is close enough to a boundary relative to step travel,
                    // avoid claiming STABLE.
                    val approxMaxStepDeg = (abs(signedDelta) * 1.5) + SAFETY_MARGIN_DEG
                    val minDist = minOf(
                        distanceToBoundary(prevRes.siderealAscendantDeg, VedicAngleMath.RASHI_SPAN_DEG),
                        distanceToBoundary(curRes.siderealAscendantDeg, VedicAngleMath.RASHI_SPAN_DEG),
                    )
                    if (minDist <= approxMaxStepDeg && isHighLat) {
                        uncertain = true
                    }
                }
            }

            prevTime = curTime
            prevRes = curRes
        }

        val stability = when {
            sawUndefined -> BoundaryStability.UNAVAILABLE
            rashis.size > 1 -> BoundaryStability.CHANGES
            uncertain -> BoundaryStability.UNCERTAIN
            else -> BoundaryStability.STABLE
        }

        return LagnaIntervalReport(
            stability = stability,
            candidateRashis = rashis.values.toList(),
            transitions = transitions,
            stepSeconds = effectiveStepSec,
            sawUndefined = sawUndefined,
            sawHighLatitudeReversalOrJump = sawHighLatJumpOrReversal,
        )
    }

    private fun collectRapidLagnaIntermediateRashis(
        tStart: Instant,
        tEnd: Instant,
        latitudeDeg: Double,
        longitudeDeg: Double,
        outRashis: MutableMap<Int, RashiClassification>,
        outTransitions: MutableList<BoundaryTransition>,
        onUndefined: () -> Unit,
        depth: Int = 0,
    ) {
        if (depth >= 8 || Duration.between(tStart, tEnd).seconds <= BISECTION_TOLERANCE_SECONDS) {
            return
        }
        val mid = tStart.plusSeconds(Duration.between(tStart, tEnd).seconds / 2)
        val a = lagnaResult(tStart, latitudeDeg, longitudeDeg)
        val m = lagnaResult(mid, latitudeDeg, longitudeDeg)
        val b = lagnaResult(tEnd, latitudeDeg, longitudeDeg)
        if (a !is AscendantCalculationResult.Computed || m !is AscendantCalculationResult.Computed || b !is AscendantCalculationResult.Computed) {
            onUndefined()
            return
        }
        outRashis[m.rashi.index] = m.rashi
        if (a.rashi.index != m.rashi.index || abs(VedicAngleMath.signedDeltaDegrees(a.siderealAscendantDeg, m.siderealAscendantDeg)) >= 10.0) {
            collectRapidLagnaIntermediateRashis(tStart, mid, latitudeDeg, longitudeDeg, outRashis, outTransitions, onUndefined, depth + 1)
            if (a.rashi.index != m.rashi.index && depth >= 7) {
                outTransitions.add(
                    BoundaryTransition("LAGNA", a.rashi.nameEn, m.rashi.nameEn, a.rashi.nameTe, m.rashi.nameTe, tStart, mid),
                )
            }
        }
        if (m.rashi.index != b.rashi.index || abs(VedicAngleMath.signedDeltaDegrees(m.siderealAscendantDeg, b.siderealAscendantDeg)) >= 10.0) {
            collectRapidLagnaIntermediateRashis(mid, tEnd, latitudeDeg, longitudeDeg, outRashis, outTransitions, onUndefined, depth + 1)
            if (m.rashi.index != b.rashi.index && depth >= 7) {
                outTransitions.add(
                    BoundaryTransition("LAGNA", m.rashi.nameEn, b.rashi.nameEn, m.rashi.nameTe, b.rashi.nameTe, mid, tEnd),
                )
            }
        }
    }

    private fun bisectMoonTransition(
        tStart: Instant,
        tEnd: Instant,
        bucket: (Double) -> Int,
    ): Pair<Instant, Instant> {
        var lo = tStart
        var hi = tEnd
        val loBucket = bucket(moonSiderealDeg(lo))
        repeat(MAX_BISECTION_STEPS) {
            val span = Duration.between(lo, hi).seconds
            if (span <= BISECTION_TOLERANCE_SECONDS) return lo to hi
            val mid = lo.plusSeconds(span / 2)
            if (bucket(moonSiderealDeg(mid)) == loBucket) lo = mid else hi = mid
        }
        return lo to hi
    }

    private fun bisectLagnaTransition(
        tStart: Instant,
        tEnd: Instant,
        latitudeDeg: Double,
        longitudeDeg: Double,
    ): Pair<Instant, Instant> {
        var lo = tStart
        var hi = tEnd
        val loRes = lagnaResult(lo, latitudeDeg, longitudeDeg) as? AscendantCalculationResult.Computed
            ?: return lo to hi
        val loIdx = loRes.rashi.index
        repeat(MAX_BISECTION_STEPS) {
            val span = Duration.between(lo, hi).seconds
            if (span <= BISECTION_TOLERANCE_SECONDS) return lo to hi
            val mid = lo.plusSeconds(span / 2)
            val midRes = lagnaResult(mid, latitudeDeg, longitudeDeg) as? AscendantCalculationResult.Computed
                ?: return lo to hi
            if (midRes.rashi.index == loIdx) lo = mid else hi = mid
        }
        return lo to hi
    }

    private fun recordMoonPoint(
        deg: Double,
        rashis: MutableMap<Int, RashiClassification>,
        naks: MutableMap<Int, NakshatraClassification>,
        padas: MutableSet<Int>,
    ) {
        val r = VedicClassifier.classifyRashi(deg)
        val n = VedicClassifier.classifyNakshatra(deg)
        rashis[r.index] = r
        naks[n.number] = n
        padas.add(n.pada)
    }

    private fun distanceToBoundary(siderealDeg: Double, spanDeg: Double): Double {
        val norm = VedicAngleMath.normalizeDegrees(siderealDeg)
        val rem = norm % spanDeg
        return minOf(rem, spanDeg - rem)
    }

    companion object {
        const val MAX_MOON_DEG_PER_DAY = 16.0 // Strictly above perigee lunar max (~15.4°/day)
        const val MAX_MOON_DEG_PER_SECOND = MAX_MOON_DEG_PER_DAY / 86_400.0
        const val SAFETY_MARGIN_DEG = 0.05 // 180″ covering Mean vs True Lahiri + discretization
        const val EXACT_SAFETY_MARGIN_DEG = 0.1 // 360″ conservative boundary guard for exact inputs
        const val MOON_TARGET_STEP_SECONDS = 300L // 5 min steps (<= 0.056° Moon motion per step)
        const val MAX_SAFE_MOON_STEP_SECONDS = 900L // 15 min hard cap before marking uncertain
        const val LAGNA_TARGET_STEP_SECONDS = 180L // 3 min steps for mid/low latitudes
        const val LAGNA_HIGH_LAT_STEP_SECONDS = 60L // 1 min steps for |lat| >= 60°
        const val MIN_SUB_INTERVALS = 24
        const val MAX_MOON_STEPS = 400
        const val MAX_LAGNA_STEPS = 1200
        const val MAX_BISECTION_STEPS = 10
        const val BISECTION_TOLERANCE_SECONDS = 15L
        const val CENTROID_COORD_UNCERTAINTY_DEG = 0.05 // ~5.5 km city/town centroid sensitivity check
        const val D9_EXACT_MARGIN_DEG = 0.05 // 3′ Navamsa boundary guard for exact inputs
        const val D9_INTERVAL_MARGIN_DEG = 0.05 // 3′ Navamsa boundary guard across intervals
    }
}
