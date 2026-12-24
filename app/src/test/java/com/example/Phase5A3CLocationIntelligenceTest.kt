package com.example

import com.example.data.model.CityData
import com.example.data.model.Language
import com.example.data.temple.GeoDistanceEngine
import com.example.data.temple.PilgrimagePlan
import com.example.data.temple.PilgrimageStop
import com.example.data.temple.TempleCatalog
import com.example.data.temple.TempleRadiusFilter
import com.example.data.temple.TempleSortMode
import com.example.location.DeviceLocationFix
import com.example.location.LocationAccuracyLevel
import com.example.location.LocationFailureReason
import com.example.location.LocationFetchResult
import com.example.location.LocationProvider
import com.example.location.LocationRequestMode
import com.example.location.TempleDiscoveryOrigin
import com.example.location.TempleLocationCoordinator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 5A.3-C automated JVM tests using deterministic fake LocationProvider
 * and known public city/temple coordinates (zero personal GPS coordinates).
 *
 * NOTE: These unit tests verify software logic, GIS math, state transitions,
 * and privacy invariants only. Real GPS hardware validation requires a physical device.
 */
class Phase5A3CLocationIntelligenceTest {

    private class FakeLocationProvider(
        var coarseGranted: Boolean = true,
        var fineGranted: Boolean = true,
        var servicesEnabled: Boolean = true,
        var handler: suspend (LocationRequestMode, Long) -> LocationFetchResult = { mode, _ ->
            LocationFetchResult.Success(
                DeviceLocationFix(
                    latitude = 16.5062,
                    longitude = 80.6480,
                    accuracyMeters = if (mode == LocationRequestMode.PRECISE) 12f else 900f,
                    timestampMs = 1_000_000L,
                    accuracyLevel = if (mode == LocationRequestMode.PRECISE) {
                        LocationAccuracyLevel.PRECISE
                    } else {
                        LocationAccuracyLevel.APPROXIMATE
                    },
                    providerName = "fake"
                )
            )
        }
    ) : LocationProvider {
        override fun hasCoarsePermission(): Boolean = coarseGranted
        override fun hasFinePermission(): Boolean = fineGranted
        override fun isLocationEnabled(): Boolean = servicesEnabled
        override suspend fun getCurrentLocation(
            mode: LocationRequestMode,
            timeoutMs: Long
        ): LocationFetchResult = handler(mode, timeoutMs)
    }

    @Test
    fun cityCatalogue_has28UniqueVerifiedEntriesAndSupportsBilingualSearch() {
        assertEquals(28, CityData.cities.size)
        assertEquals(28, CityData.cities.map { it.id }.toSet().size)
        CityData.cities.forEach { city ->
            assertTrue("Invalid coords for ${city.id}", GeoDistanceEngine.isValidCoordinate(city.latitude, city.longitude))
            assertTrue(city.nameEn.isNotBlank() && city.nameTe.isNotBlank())
            assertTrue(city.districtEn.isNotBlank() && city.districtTe.isNotBlank())
            assertTrue(city.sourceAttribution.isNotBlank())
        }

        // Verify newly added AP & TS cities
        val requiredIds = listOf("ong", "kdp", "skl", "vzm", "elr", "mtm", "nrt", "atp", "ctr", "ndl", "kmm", "nzb", "krm", "adb")
        requiredIds.forEach { assertNotNull("Missing city $it", CityData.getById(it)) }

        // English, Telugu, district, and alias search
        assertTrue(CityData.search("Ongole").any { it.id == "ong" })
        assertTrue(CityData.search("కడప").any { it.id == "kdp" })
        assertTrue(CityData.search("Palnadu").any { it.id == "nrt" })
        assertTrue(CityData.search("vizag").any { it.id == "vzg" })
        assertTrue(CityData.search("ఇందూరు").any { it.id == "nzb" })
        assertTrue(CityData.search("khammam").any { it.id == "kmm" })
        assertTrue(CityData.search("karimnagar").any { it.id == "krm" })
        assertTrue(CityData.search("adilabad").any { it.id == "adb" })
        assertTrue(CityData.search("nandyal").any { it.id == "ndl" })
        assertEquals(28, CityData.search("   ").size)
    }

    @Test
    fun findNearestCity_matchesOfflineReferenceWithinRadius() {
        // Near Vijayawada
        assertEquals("vja", CityData.findNearestCity(16.51, 80.65)?.id)
        // Near Khammam
        assertEquals("kmm", CityData.findNearestCity(17.25, 80.15)?.id)
        // Far away in the ocean / outside maxDistanceKm
        assertNull(CityData.findNearestCity(0.0, 0.0, maxDistanceKm = 35.0))
        // Invalid coordinates
        assertNull(CityData.findNearestCity(Double.NaN, 80.0))
        assertNull(CityData.findNearestCity(95.0, 80.0))
    }

    @Test
    fun haversine_matchesIndependentGreatCircleCalculations() {
        val hyd = CityData.getById("hyd")!!
        val vja = CityData.getById("vja")!!
        val tpt = CityData.getById("tpt")!!

        val hydToVja = GeoDistanceEngine.haversineKm(hyd.latitude, hyd.longitude, vja.latitude, vja.longitude)!!
        val vjaToHyd = GeoDistanceEngine.haversineKm(vja.latitude, vja.longitude, hyd.latitude, hyd.longitude)!!
        assertEquals(hydToVja, vjaToHyd, 1e-6)
        assertTrue("Expected ~249.6 km, got $hydToVja", hydToVja in 248.0..252.0)

        val hydToTpt = GeoDistanceEngine.haversineKm(hyd.latitude, hyd.longitude, tpt.latitude, tpt.longitude)!!
        assertTrue("Expected ~429.4 km, got $hydToTpt", hydToTpt in 427.0..432.0)

        assertEquals(0.0, GeoDistanceEngine.haversineKm(17.385, 78.4867, 17.385, 78.4867)!!, 0.0)
        assertNull(GeoDistanceEngine.haversineKm(Double.NaN, 78.0, 17.0, 78.0))
        assertNull(GeoDistanceEngine.haversineKm(17.0, Double.POSITIVE_INFINITY, 17.0, 78.0))
        assertNull(GeoDistanceEngine.haversineKm(-91.0, 78.0, 17.0, 78.0))
        assertNull(GeoDistanceEngine.haversineKm(17.0, 181.0, 17.0, 78.0))

        // Bearing from Hyderabad to Tirupati should be generally SSE (~166 deg)
        val bearing = GeoDistanceEngine.bearingDegrees(hyd.latitude, hyd.longitude, tpt.latitude, tpt.longitude)!!
        assertTrue("Expected SSE bearing ~166 deg, got $bearing", bearing in 160.0..172.0)
        assertEquals("S", GeoDistanceEngine.cardinalDirection(bearing, Language.ENGLISH))
    }

    @Test
    fun distanceFormatting_roundingAccuracyAndFreshness() {
        assertEquals(12.3, GeoDistanceEngine.roundDistanceKm(12.34)!!, 0.0)
        assertEquals(250.0, GeoDistanceEngine.roundDistanceKm(249.6)!!, 0.0)
        assertNull(GeoDistanceEngine.roundDistanceKm(-1.0))
        assertNull(GeoDistanceEngine.roundDistanceKm(Double.NaN))

        assertEquals("Approx. ±25 m", GeoDistanceEngine.formatDistanceAccuracy(25.2f, false, Language.ENGLISH))
        assertEquals("Approx. ±1.2 km", GeoDistanceEngine.formatDistanceAccuracy(1200f, true, Language.ENGLISH))
        assertEquals("సుమారు ±500 మీ.", GeoDistanceEngine.formatDistanceAccuracy(500f, true, Language.TELUGU))

        val now = 2_000_000L
        assertTrue(GeoDistanceEngine.isOriginFresh(now - 60_000L, now))
        assertFalse(GeoDistanceEngine.isOriginFresh(now - 20 * 60_000L, now))
        assertFalse(GeoDistanceEngine.isOriginFresh(0L, now))
        assertEquals("Updated just now", GeoDistanceEngine.formatFreshnessLabel(now - 5_000L, now, Language.ENGLISH))
        assertEquals("5m ago", GeoDistanceEngine.formatFreshnessLabel(now - 5 * 60_000L, now, Language.ENGLISH))
    }

    @Test
    fun coordinator_handlesApproximatePreciseAndRefresh() = runBlocking {
        val now = 1_000_000L
        var callCount = 0
        val provider = FakeLocationProvider { mode, _ ->
            callCount++
            if (callCount == 1) {
                LocationFetchResult.Success(
                    DeviceLocationFix(16.5062, 80.6480, 850f, now, LocationAccuracyLevel.APPROXIMATE)
                )
            } else {
                LocationFetchResult.Success(
                    DeviceLocationFix(13.6288, 79.4192, 15f, now + 1000L, LocationAccuracyLevel.PRECISE)
                )
            }
        }
        val coordinator = TempleLocationCoordinator(provider, clockMs = { now + 2000L })

        val approxRes = coordinator.fetchDeviceLocation(LocationRequestMode.APPROXIMATE)
        assertTrue(approxRes is LocationFetchResult.Success)
        val firstOrigin = coordinator.state.value.origin as TempleDiscoveryOrigin.DeviceLocation
        assertEquals(LocationAccuracyLevel.APPROXIMATE, firstOrigin.fix.accuracyLevel)
        assertEquals("vja", firstOrigin.nearestCity?.id)
        assertFalse(coordinator.state.value.isFetching)

        val preciseRes = coordinator.fetchDeviceLocation(LocationRequestMode.PRECISE)
        assertTrue(preciseRes is LocationFetchResult.Success)
        val secondOrigin = coordinator.state.value.origin as TempleDiscoveryOrigin.DeviceLocation
        assertEquals(LocationAccuracyLevel.PRECISE, secondOrigin.fix.accuracyLevel)
        assertEquals("tpt", secondOrigin.nearestCity?.id)
    }

    @Test
    fun coordinator_handlesDeniedPermanentlyDeniedDisabledUnavailableTimeoutInvalidStaleAndCancel() = runBlocking {
        val now = 5_000_000L

        // Denied
        val deniedCoordinator = TempleLocationCoordinator(
            FakeLocationProvider(coarseGranted = false, fineGranted = false),
            clockMs = { now }
        )
        assertEquals(
            LocationFailureReason.PERMISSION_DENIED,
            (deniedCoordinator.fetchDeviceLocation() as LocationFetchResult.Failure).reason
        )
        deniedCoordinator.onPermissionDenied(permanentlyDenied = true)
        assertEquals(LocationFailureReason.PERMANENTLY_DENIED, deniedCoordinator.state.value.lastError)

        // Services disabled
        val disabledCoordinator = TempleLocationCoordinator(
            FakeLocationProvider(servicesEnabled = false),
            clockMs = { now }
        )
        assertEquals(
            LocationFailureReason.SERVICES_DISABLED,
            (disabledCoordinator.fetchDeviceLocation() as LocationFetchResult.Failure).reason
        )

        // Provider unavailable & timeout
        val unavailableCoordinator = TempleLocationCoordinator(
            FakeLocationProvider { _, _ -> LocationFetchResult.Failure(LocationFailureReason.PROVIDER_UNAVAILABLE) },
            clockMs = { now }
        )
        assertEquals(
            LocationFailureReason.PROVIDER_UNAVAILABLE,
            (unavailableCoordinator.fetchDeviceLocation() as LocationFetchResult.Failure).reason
        )

        val timeoutCoordinator = TempleLocationCoordinator(
            FakeLocationProvider { _, _ -> LocationFetchResult.Failure(LocationFailureReason.TIMEOUT) },
            clockMs = { now }
        )
        assertEquals(
            LocationFailureReason.TIMEOUT,
            (timeoutCoordinator.fetchDeviceLocation() as LocationFetchResult.Failure).reason
        )

        // Invalid coordinates rejected
        val invalidCoordinator = TempleLocationCoordinator(
            FakeLocationProvider { _, _ ->
                LocationFetchResult.Success(
                    DeviceLocationFix(Double.NaN, 80.0, 10f, now, LocationAccuracyLevel.PRECISE)
                )
            },
            clockMs = { now }
        )
        assertEquals(
            LocationFailureReason.INVALID_COORDINATES,
            (invalidCoordinator.fetchDeviceLocation() as LocationFetchResult.Failure).reason
        )

        // Stale location rejected
        val staleCoordinator = TempleLocationCoordinator(
            FakeLocationProvider { _, _ ->
                LocationFetchResult.Success(
                    DeviceLocationFix(17.385, 78.4867, 20f, now - 30 * 60_000L, LocationAccuracyLevel.PRECISE)
                )
            },
            clockMs = { now }
        )
        assertEquals(
            LocationFailureReason.STALE_LOCATION,
            (staleCoordinator.fetchDeviceLocation() as LocationFetchResult.Failure).reason
        )

        // Cancellation handled without crashing
        val cancelCoordinator = TempleLocationCoordinator(
            FakeLocationProvider { _, _ -> throw CancellationException("cancelled") },
            clockMs = { now }
        )
        assertEquals(
            LocationFailureReason.CANCELLED,
            (cancelCoordinator.fetchDeviceLocation() as LocationFetchResult.Failure).reason
        )
        assertFalse(cancelCoordinator.state.value.isFetching)
    }

    @Test
    fun panchangamCityAndTempleOrigin_remainIndependent() = runBlocking {
        val now = 1_000_000L
        val provider = FakeLocationProvider { _, _ ->
            LocationFetchResult.Success(
                DeviceLocationFix(16.5062, 80.6480, 15f, now, LocationAccuracyLevel.PRECISE)
            )
        }
        val coordinator = TempleLocationCoordinator(provider, clockMs = { now })
        val hyd = CityData.getById("hyd")!!
        val tpt = CityData.getById("tpt")!!

        // Explicit manual override blocks Panchangam mirror
        coordinator.selectManualCity(tpt)
        coordinator.onPanchangCityChanged(hyd, hasExplicitTempleCityOverride = true)
        assertEquals("tpt", (coordinator.state.value.origin as TempleDiscoveryOrigin.ManualCity).city.id)

        // Active GPS fix is NOT overwritten when Panchangam city changes
        coordinator.fetchDeviceLocation(LocationRequestMode.PRECISE)
        coordinator.onPanchangCityChanged(hyd, hasExplicitTempleCityOverride = false)
        assertTrue(coordinator.state.value.origin is TempleDiscoveryOrigin.DeviceLocation)

        // Reset falls back cleanly to Panchangam city
        coordinator.clearToCity(hyd)
        assertEquals("hyd", (coordinator.state.value.origin as TempleDiscoveryOrigin.ManualCity).city.id)
    }

    @Test
    fun radiusFiltersAndEmptyNearbyResults_workCorrectly() {
        val vja = CityData.getById("vja")!!
        val del = CityData.getById("del")!!

        assertEquals(
            listOf(5.0, 10.0, 25.0, 50.0, 100.0, 150.0, 300.0, null),
            TempleRadiusFilter.entries.map { it.radiusKm }
        )

        // Nearest-first ordering from Vijayawada places Kanaka Durga Temple first
        val nearVja = TempleCatalog.filterAndSort(
            radiusFilter = TempleRadiusFilter.KM_10,
            sortMode = TempleSortMode.NEAREST,
            originLat = vja.latitude,
            originLon = vja.longitude
        )
        assertTrue(nearVja.isNotEmpty())
        assertEquals("ap_vijayawada_kanakadurga", nearVja.first().temple.id)
        for (i in 0 until nearVja.lastIndex) {
            assertTrue(nearVja[i].distanceKm <= nearVja[i + 1].distanceKm)
        }

        // Empty nearby results from Delhi within 50 km
        val nearDelhi = TempleCatalog.filterAndSort(
            radiusFilter = TempleRadiusFilter.KM_50,
            sortMode = TempleSortMode.NEAREST,
            originLat = del.latitude,
            originLon = del.longitude
        )
        assertTrue(nearDelhi.isEmpty())
    }

    @Test
    fun plannerDistanceRecalculationAndNavigationUrls_preservePrivacy() {
        val lookup = TempleCatalog.entries.associateBy { it.id }
        val plan = PilgrimagePlan(
            title = "AP Darshan",
            stops = listOf(
                PilgrimageStop("ap_vijayawada_kanakadurga"),
                PilgrimageStop("ap_tirumala_venkateswara")
            )
        )
        val hyd = CityData.getById("hyd")!!
        val vja = CityData.getById("vja")!!

        val fromHyd = GeoDistanceEngine.totalStraightLineKm(plan.stops, lookup, hyd.latitude, hyd.longitude)
        val fromVja = GeoDistanceEngine.totalStraightLineKm(plan.stops, lookup, vja.latitude, vja.longitude)
        assertTrue("Expected Vijayawada start to be shorter than Hyderabad start", fromVja < fromHyd)

        // External navigation URLs contain destination only — NEVER user origin coordinates
        val temple = TempleCatalog.getById("ap_tirumala_venkateswara")!!
        val dirUrl = GeoDistanceEngine.buildDirectionsWebUrl(temple)!!
        assertTrue(dirUrl.startsWith("https://www.google.com/maps/dir/?api=1&destination="))
        assertFalse(dirUrl.contains("origin="))
        assertFalse(dirUrl.contains("16.5062"))

        val invalidTemple = temple.copy(latitude = Double.NaN, longitude = 79.0)
        assertNull(GeoDistanceEngine.buildDirectionsWebUrl(invalidTemple))
        assertNull(GeoDistanceEngine.buildGeoUri(invalidTemple))
    }
}
