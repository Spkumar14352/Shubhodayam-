package com.example.phase4e

import com.example.data.model.CityData
import com.example.data.temple.GeoDistanceEngine
import com.example.data.temple.PilgrimageStop
import com.example.data.temple.TempleCatalog
import com.example.data.temple.TempleCategory
import com.example.data.temple.TempleState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase4EGisQualityTest {

    private val hyd = CityData.defaultCity

    @Test
    fun invalidCoordinatesNeverReturnZeroAndAreExcludedFromRankingsAndTotals() {
        assertNull(GeoDistanceEngine.haversineKm(Double.NaN, 78.0, 17.0, 78.0))
        assertNull(GeoDistanceEngine.haversineKm(17.0, Double.NEGATIVE_INFINITY, 17.0, 78.0))
        assertNull(GeoDistanceEngine.haversineKm(91.0, 78.0, 17.0, 78.0))
        assertNull(GeoDistanceEngine.haversineKm(17.0, -181.0, 17.0, 78.0))
        assertNull(GeoDistanceEngine.bearingDegrees(95.0, 78.0, 17.0, 78.0))

        val badTemple = TempleCatalog.entries.first().copy(id = "bad_coord", latitude = Double.NaN, longitude = 78.0)
        assertNull(GeoDistanceEngine.buildGeoUri(badTemple))
        assertNull(GeoDistanceEngine.buildDirectionsWebUrl(badTemple))
        assertNull(GeoDistanceEngine.buildMapPinWebUrl(badTemple))

        val validTemple = TempleCatalog.getById("ts_yadadri_narasimha")!!
        val ranked = GeoDistanceEngine.rankTemples(listOf(badTemple, validTemple), hyd.latitude, hyd.longitude)
        assertEquals(listOf("ts_yadadri_narasimha"), ranked.map { it.temple.id })
        assertTrue(GeoDistanceEngine.rankTemples(listOf(validTemple), Double.NaN, hyd.longitude).isEmpty())

        val lookup = mapOf(badTemple.id to badTemple, validTemple.id to validTemple)
        val ordered = GeoDistanceEngine.optimizeStopOrder(
            listOf(PilgrimageStop(badTemple.id), PilgrimageStop(validTemple.id)),
            lookup,
            hyd.latitude,
            hyd.longitude
        )
        assertEquals("Valid stop must precede unplaceable stop", validTemple.id, ordered.first().templeId)
        assertEquals(badTemple.id, ordered.last().templeId)
    }

    @Test
    fun antimeridianAndDeterministicTieBreakingBehaveCorrectly() {
        val dist = GeoDistanceEngine.haversineKm(0.0, 179.5, 0.0, -179.5)!!
        assertTrue("Expected ~111 km across antimeridian, got $dist", dist in 105.0..118.0)

        val base = TempleCatalog.entries.first()
        val tB = base.copy(id = "z_temple", latitude = 17.5, longitude = 78.5)
        val tA = base.copy(id = "a_temple", latitude = 17.5, longitude = 78.5)
        val ranked = GeoDistanceEngine.rankTemples(listOf(tB, tA), 17.5, 78.5)
        assertEquals(listOf("a_temple", "z_temple"), ranked.map { it.temple.id })
    }

    @Test
    fun districtCategoryAlternateNamesAndHonestProvenanceWork() {
        val byAlias = TempleCatalog.filterAndSort(
            query = "Visa Balaji",
            originLat = hyd.latitude,
            originLon = hyd.longitude
        )
        assertEquals(listOf("ts_hyderabad_chilkur_balaji"), byAlias.map { it.temple.id })

        val byTeAlias = TempleCatalog.filterAndSort(
            query = "యాదగిరిగుట్ట",
            originLat = hyd.latitude,
            originLon = hyd.longitude
        )
        assertEquals(listOf("ts_yadadri_narasimha"), byTeAlias.map { it.temple.id })

        val jyotirlinga = TempleCatalog.filterAndSort(
            categoryFilter = TempleCategory.JYOTIRLINGA,
            originLat = hyd.latitude,
            originLon = hyd.longitude
        )
        assertEquals(listOf("ap_srisailam_mallikarjuna"), jyotirlinga.map { it.temple.id })

        val nandyal = TempleCatalog.filterAndSort(
            stateFilter = TempleState.ANDHRA_PRADESH,
            districtFilter = "Nandyal",
            originLat = hyd.latitude,
            originLon = hyd.longitude
        )
        assertEquals(2, nandyal.size)

        // Ensure no fabricated live verification dates exist in offline catalog.
        assertTrue(TempleCatalog.entries.all { it.sourceVerifiedDateIso == null })
        assertTrue(TempleCatalog.validateCatalog().isEmpty())
    }
}
