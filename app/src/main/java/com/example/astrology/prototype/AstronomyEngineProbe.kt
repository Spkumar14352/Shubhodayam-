package com.example.astrology.prototype

import io.github.cosinekitty.astronomy.Aberration
import io.github.cosinekitty.astronomy.Body
import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.eclipticGeoMoon
import io.github.cosinekitty.astronomy.geoVector
import io.github.cosinekitty.astronomy.rotationEqjEct
import io.github.cosinekitty.astronomy.siderealTime
import io.github.cosinekitty.astronomy.sunPosition
import java.time.Instant
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * PHASE 5B.1 ISOLATED TECHNICAL PROBE — NOT WIRED TO ANY UI.
 *
 * Verifies that the already-bundled MIT-licensed `io.github.cosinekitty:astronomy:2.1.19`
 * dependency can compute offline geocentric apparent tropical ecliptic longitudes (true
 * equinox of date), Greenwich Apparent Sidereal Time (GAST), and Delta-T (TT - UT) for
 * the classical Grahas (Sun through Saturn).
 *
 * IMPORTANT:
 * - Does NOT compute final Vedic/sidereal birth charts, Lagna, Bhavas, Rahu/Ketu, or Dashas.
 * - Independent cross-validation against JPL Horizons / Skyfield (DE421/DE440) and the
 *   Indian Astronomical Ephemeris is deferred to Phase 5B.2 before any user exposure.
 */
internal object AstronomyEngineProbe {

    private const val UNIX_EPOCH_JD = 2440587.5
    private const val MS_PER_DAY = 86_400_000.0
    private const val J2000_JD = 2451545.0

    enum class ClassicalBody(val astroBody: Body) {
        SUN(Body.Sun),
        MOON(Body.Moon),
        MERCURY(Body.Mercury),
        VENUS(Body.Venus),
        MARS(Body.Mars),
        JUPITER(Body.Jupiter),
        SATURN(Body.Saturn),
    }

    data class TropicalBodyPosition(
        val body: ClassicalBody,
        val longitudeDeg: Double,
        val latitudeDeg: Double,
        val distanceAu: Double,
    )

    data class ProbeSnapshot(
        val instantUtc: Instant,
        val julianDayUt: Double,
        val deltaTSeconds: Double,
        val julianDayTt: Double,
        val gastHours: Double,
        val positions: Map<ClassicalBody, TropicalBodyPosition>,
    )

    fun computeTropicalSnapshot(instantUtc: Instant): ProbeSnapshot {
        val time = Time.fromMillisecondsSince1970(instantUtc.toEpochMilli())
        val jdUt = UNIX_EPOCH_JD + instantUtc.toEpochMilli() / MS_PER_DAY
        // Astronomy Engine Time.tt is days since J2000.0 TT.
        val jdTt = J2000_JD + time.tt
        val deltaTSec = (time.tt - time.ut) * 86_400.0
        val gastHours = siderealTime(time)
        val eqjToEct = rotationEqjEct(time)

        val positions = ClassicalBody.entries.associateWith { classical ->
            when (classical) {
                ClassicalBody.SUN -> {
                    val ecl = sunPosition(time)
                    val dist = ecl.vec.length()
                    TropicalBodyPosition(
                        body = classical,
                        longitudeDeg = normalizeDegrees(ecl.elon),
                        latitudeDeg = ecl.elat,
                        distanceAu = dist,
                    )
                }
                ClassicalBody.MOON -> {
                    val sph = eclipticGeoMoon(time)
                    TropicalBodyPosition(
                        body = classical,
                        longitudeDeg = normalizeDegrees(sph.lon),
                        latitudeDeg = sph.lat,
                        distanceAu = sph.dist,
                    )
                }
                else -> {
                    val vecEqj = geoVector(classical.astroBody, time, Aberration.Corrected)
                    val vecEct = eqjToEct.rotate(vecEqj)
                    val lon = normalizeDegrees(Math.toDegrees(atan2(vecEct.y, vecEct.x)))
                    val xy = sqrt(vecEct.x * vecEct.x + vecEct.y * vecEct.y)
                    val lat = Math.toDegrees(atan2(vecEct.z, xy))
                    TropicalBodyPosition(
                        body = classical,
                        longitudeDeg = lon,
                        latitudeDeg = lat,
                        distanceAu = vecEct.length(),
                    )
                }
            }
        }

        return ProbeSnapshot(
            instantUtc = instantUtc,
            julianDayUt = jdUt,
            deltaTSeconds = deltaTSec,
            julianDayTt = jdTt,
            gastHours = gastHours,
            positions = positions,
        )
    }

    internal fun normalizeDegrees(deg: Double): Double {
        val rem = deg % 360.0
        return if (rem < 0.0) rem + 360.0 else rem
    }
}
