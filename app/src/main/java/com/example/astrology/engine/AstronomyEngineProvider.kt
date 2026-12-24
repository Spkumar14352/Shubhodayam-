package com.example.astrology.engine

import com.example.astrology.vedic.VedicAngleMath
import io.github.cosinekitty.astronomy.Aberration
import io.github.cosinekitty.astronomy.Body
import io.github.cosinekitty.astronomy.Direction
import io.github.cosinekitty.astronomy.Observer
import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.eclipticGeoMoon
import io.github.cosinekitty.astronomy.geoVector
import io.github.cosinekitty.astronomy.rotationEqjEct
import io.github.cosinekitty.astronomy.searchRiseSet
import io.github.cosinekitty.astronomy.siderealTime
import io.github.cosinekitty.astronomy.sunPosition
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Offline production ephemeris provider backed by Don Cross's Astronomy Engine
 * (`io.github.cosinekitty:astronomy:2.1.19`, MIT License).
 *
 * Promoted from the Phase 5B.1 isolated `AstronomyEngineProbe`.
 * - Computes UT & TT Julian days, Delta-T (from public `Time.tt - Time.ut`), GAST,
 *   apparent geocentric tropical ecliptic coordinates (true equinox of date),
 *   central-difference angular velocity (deg/day), retrograde flags, and real
 *   topocentric sunrise/sunset/moonrise/moonset events.
 * - Zero network calls, zero external ephemeris data files, zero location permissions.
 */
object AstronomyEngineProvider : EphemerisProvider {

    override val engineId: String = "cosinekitty-astronomy-engine"
    override val engineVersion: String = "2.1.19"

    private const val UNIX_EPOCH_JD = 2440587.5
    private const val J2000_JD = 2451545.0
    private const val MS_PER_DAY = 86_400_000.0
    private const val SECONDS_PER_DAY = 86_400.0

    // ±30 minutes central difference for smooth instantaneous apparent angular velocity.
    private val VELOCITY_HALF_STEP: Duration = Duration.ofMinutes(30)
    private const val VELOCITY_SPAN_DAYS = 1.0 / 24.0 // 60 minutes total

    private const val MIN_LATITUDE_DEG = -90.0
    private const val MAX_LATITUDE_DEG = 90.0
    private const val MIN_LONGITUDE_DEG = -180.0
    private const val MAX_LONGITUDE_DEG = 180.0

    override fun computeSnapshot(utcInstant: Instant): EphemerisSnapshot {
        val time = toAstroTime(utcInstant)
        val jdUt = UNIX_EPOCH_JD + utcInstant.toEpochMilli() / MS_PER_DAY
        // Note: `deltaT(ut)` is internal in astronomy:2.1.19, so derive via public Time.tt / Time.ut.
        val deltaTSeconds = (time.tt - time.ut) * SECONDS_PER_DAY
        val jdTt = J2000_JD + time.tt
        val gastHours = siderealTime(time)

        val timeBefore = toAstroTime(utcInstant.minus(VELOCITY_HALF_STEP))
        val timeAfter = toAstroTime(utcInstant.plus(VELOCITY_HALF_STEP))
        val eqjToEct = rotationEqjEct(time)
        val eqjToEctBefore = rotationEqjEct(timeBefore)
        val eqjToEctAfter = rotationEqjEct(timeAfter)

        val positions = EphemerisBody.entries.associateWith { body ->
            val current = computeRawPosition(body, time, eqjToEct)
            val beforeLon = computeRawPosition(body, timeBefore, eqjToEctBefore).first
            val afterLon = computeRawPosition(body, timeAfter, eqjToEctAfter).first
            val deltaLon = VedicAngleMath.signedDeltaDegrees(beforeLon, afterLon)
            val speedDegPerDay = deltaLon / VELOCITY_SPAN_DAYS
            val isRetrograde = body.supportsRetrograde && speedDegPerDay < 0.0

            BodyEphemerisPosition(
                body = body,
                tropicalLongitudeDeg = current.first,
                eclipticLatitudeDeg = current.second,
                distanceAu = current.third,
                speedDegPerDay = speedDegPerDay,
                isRetrograde = isRetrograde,
            )
        }

        return EphemerisSnapshot(
            utcInstant = utcInstant,
            julianDayUt = jdUt,
            deltaTSeconds = deltaTSeconds,
            julianDayTt = jdTt,
            gastHours = gastHours,
            positions = positions,
            engineId = engineId,
            engineVersion = engineVersion,
        )
    }

    override fun computeRiseSet(
        localDate: LocalDate,
        latitudeDeg: Double,
        longitudeDeg: Double,
        zoneId: ZoneId,
    ): LocalRiseSetResult {
        require(latitudeDeg.isFinite() && latitudeDeg in MIN_LATITUDE_DEG..MAX_LATITUDE_DEG) {
            "Latitude out of bounds [-90, 90]: $latitudeDeg"
        }
        require(longitudeDeg.isFinite() && longitudeDeg in MIN_LONGITUDE_DEG..MAX_LONGITUDE_DEG) {
            "Longitude out of bounds [-180, 180]: $longitudeDeg"
        }

        val dayStartUtc = localDate.atStartOfDay(zoneId).toInstant()
        val nextDayStartUtc = localDate.plusDays(1).atStartOfDay(zoneId).toInstant()
        val observer = Observer(latitudeDeg, longitudeDeg, 0.0)

        val windowDays = Duration.between(dayStartUtc, nextDayStartUtc).toMillis() / MS_PER_DAY
        // Add a small margin past midnight so boundary events aren't missed, then strictly filter
        // to [dayStartUtc, nextDayStartUtc).
        val searchLimitDays = (windowDays + 0.05).coerceAtLeast(1.05)
        val searchStart = toAstroTime(dayStartUtc)

        fun findInWindow(body: Body, direction: Direction): Instant? {
            val found = searchRiseSet(body, observer, direction, searchStart, searchLimitDays) ?: return null
            val instant = Instant.ofEpochMilli(found.toMillisecondsSince1970())
            return instant.takeIf { !it.isBefore(dayStartUtc) && it.isBefore(nextDayStartUtc) }
        }

        return LocalRiseSetResult(
            localDate = localDate,
            zoneId = zoneId,
            latitudeDeg = latitudeDeg,
            longitudeDeg = longitudeDeg,
            sunriseUtc = findInWindow(Body.Sun, Direction.Rise),
            sunsetUtc = findInWindow(Body.Sun, Direction.Set),
            moonriseUtc = findInWindow(Body.Moon, Direction.Rise),
            moonsetUtc = findInWindow(Body.Moon, Direction.Set),
            engineId = engineId,
            engineVersion = engineVersion,
        )
    }

    /** Convert UTC [Instant] to Julian Day (UT). */
    fun toJulianDayUt(utcInstant: Instant): Double =
        UNIX_EPOCH_JD + utcInstant.toEpochMilli() / MS_PER_DAY

    /**
     * Lightweight apparent tropical geocentric ecliptic longitudes for Sun and Moon plus JD (TT),
     * avoiding unnecessary planetary/velocity evaluations during Tithi/Nakshatra/New Moon searches.
     */
    fun computeSunMoonTropical(utcInstant: Instant): Triple<Double, Double, Double> {
        val time = toAstroTime(utcInstant)
        val sunLon = VedicAngleMath.normalizeDegrees(sunPosition(time).elon)
        val moonLon = VedicAngleMath.normalizeDegrees(eclipticGeoMoon(time).lon)
        val jdTt = J2000_JD + time.tt
        return Triple(sunLon, moonLon, jdTt)
    }

    private fun toAstroTime(utcInstant: Instant): Time =
        Time.fromMillisecondsSince1970(utcInstant.toEpochMilli())

    private fun computeRawPosition(
        body: EphemerisBody,
        time: Time,
        eqjToEct: io.github.cosinekitty.astronomy.RotationMatrix,
    ): Triple<Double, Double, Double> = when (body) {
        EphemerisBody.SUN -> {
            val ecl = sunPosition(time)
            Triple(VedicAngleMath.normalizeDegrees(ecl.elon), ecl.elat, ecl.vec.length())
        }
        EphemerisBody.MOON -> {
            val sph = eclipticGeoMoon(time)
            Triple(VedicAngleMath.normalizeDegrees(sph.lon), sph.lat, sph.dist)
        }
        else -> {
            val astroBody = when (body) {
                EphemerisBody.MERCURY -> Body.Mercury
                EphemerisBody.VENUS -> Body.Venus
                EphemerisBody.MARS -> Body.Mars
                EphemerisBody.JUPITER -> Body.Jupiter
                EphemerisBody.SATURN -> Body.Saturn
                else -> error("Unhandled body: $body")
            }
            val vecEqj = geoVector(astroBody, time, Aberration.Corrected)
            val vecEct = eqjToEct.rotate(vecEqj)
            val lon = VedicAngleMath.normalizeDegrees(Math.toDegrees(atan2(vecEct.y, vecEct.x)))
            val xy = sqrt(vecEct.x * vecEct.x + vecEct.y * vecEct.y)
            val lat = Math.toDegrees(atan2(vecEct.z, xy))
            Triple(lon, lat, vecEct.length())
        }
    }
}
