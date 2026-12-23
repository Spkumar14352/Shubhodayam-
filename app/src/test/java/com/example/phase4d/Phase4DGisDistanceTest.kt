package com.example.phase4d

import com.example.data.model.CityData
import com.example.data.model.Language
import com.example.data.temple.GeoDistanceEngine
import com.example.data.temple.PilgrimageStop
import com.example.data.temple.TempleCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase4DGisDistanceTest {

    private val hyderabad = CityData.defaultCity

    @Test
    fun haversineComputesAccurateStraightLineDistancesAndHandlesEdgeCases() {
        assertEquals(0.0, GeoDistanceEngine.haversineKm(17.3850, 78.4867, 17.3850, 78.4867)!!, 1e-9)
        assertNull(GeoDistanceEngine.haversineKm(Double.NaN, 78.0, 17.0, 78.0))
        assertNull(GeoDistanceEngine.haversineKm(Double.POSITIVE_INFINITY, 78.0, 17.0, 78.0))
        assertFalse(GeoDistanceEngine.isValidCoordinate(95.0, 78.0))
        assertFalse(GeoDistanceEngine.isValidCoordinate(17.0, 190.0))
        assertTrue(GeoDistanceEngine.isValidCoordinate(17.3850, 78.4867))

        // Hyderabad -> Yadadri (~53 km straight-line)
        val yadadri = TempleCatalog.getById("ts_yadadri_narasimha")!!
        val hydToYadadri = GeoDistanceEngine.haversineKm(
            hyderabad.latitude, hyderabad.longitude, yadadri.latitude, yadadri.longitude
        )!!
        assertTrue("Expected ~50-58 km Hyderabad->Yadadri, got $hydToYadadri", hydToYadadri in 48.0..60.0)

        // Hyderabad -> Tirumala (~415-430 km straight-line)
        val tirumala = TempleCatalog.getById("ap_tirumala_venkateswara")!!
        val hydToTirumala = GeoDistanceEngine.haversineKm(
            hyderabad.latitude, hyderabad.longitude, tirumala.latitude, tirumala.longitude
        )!!
        assertTrue("Expected ~400-440 km Hyderabad->Tirumala, got $hydToTirumala", hydToTirumala in 400.0..440.0)
    }

    @Test
    fun bearingCardinalDirectionFormattingAndMapsUrisWork() {
        assertEquals("N", GeoDistanceEngine.cardinalDirection(0.0, Language.ENGLISH))
        assertEquals("E", GeoDistanceEngine.cardinalDirection(90.0, Language.ENGLISH))
        assertEquals("S", GeoDistanceEngine.cardinalDirection(180.0, Language.ENGLISH))
        assertEquals("W", GeoDistanceEngine.cardinalDirection(270.0, Language.ENGLISH))
        assertEquals("ఉత్తరం", GeoDistanceEngine.cardinalDirection(359.0, Language.TELUGU))

        assertEquals("450 m", GeoDistanceEngine.formatDistance(0.45, Language.ENGLISH))
        assertEquals("450 మీ.", GeoDistanceEngine.formatDistance(0.45, Language.TELUGU))
        assertEquals("12.3 km", GeoDistanceEngine.formatDistance(12.34, Language.ENGLISH))
        assertEquals("250 km", GeoDistanceEngine.formatDistance(250.4, Language.ENGLISH))

        val srisailam = TempleCatalog.getById("ap_srisailam_mallikarjuna")!!
        assertTrue(GeoDistanceEngine.buildGeoUri(srisailam)!!.startsWith("geo:16.073600,78.868700"))
        assertTrue(GeoDistanceEngine.buildDirectionsWebUrl(srisailam)!!.startsWith("https://www.google.com/maps/dir/?api=1&destination="))
        assertTrue(GeoDistanceEngine.buildMapPinWebUrl(srisailam)!!.startsWith("https://www.google.com/maps/search/?api=1&query="))
    }

    @Test
    fun optimizeStopOrderReducesOrMatchesTotalStraightLineDistanceFromHyderabad() {
        val lookup = TempleCatalog.entries.associateBy { it.id }
        val unoptimized = listOf(
            PilgrimageStop("ap_tirumala_venkateswara"),
            PilgrimageStop("ts_hyderabad_birla_mandir"),
            PilgrimageStop("ap_srisailam_mallikarjuna"),
            PilgrimageStop("ts_yadadri_narasimha")
        )
        val beforeKm = GeoDistanceEngine.totalStraightLineKm(unoptimized, lookup, hyderabad.latitude, hyderabad.longitude)
        val optimized = GeoDistanceEngine.optimizeStopOrder(unoptimized, lookup, hyderabad.latitude, hyderabad.longitude)
        val afterKm = GeoDistanceEngine.totalStraightLineKm(optimized, lookup, hyderabad.latitude, hyderabad.longitude)

        assertEquals("ts_hyderabad_birla_mandir", optimized.first().templeId)
        assertTrue("Optimized route ($afterKm) should be <= unoptimized ($beforeKm)", afterKm <= beforeKm)
        assertEquals(unoptimized.map { it.templeId }.toSet(), optimized.map { it.templeId }.toSet())
    }
}
