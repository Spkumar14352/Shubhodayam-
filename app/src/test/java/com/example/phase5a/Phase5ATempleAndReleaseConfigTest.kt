package com.example.phase5a

import com.example.BuildConfig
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
class Phase5ATempleAndReleaseConfigTest {

    @Test
    fun templeCatalogRemovesUnsupportedFixedUncertaintyAndFlagsAllUnverifiedPinsForCaution() {
        val entries = TempleCatalog.entries
        assertEquals(24, entries.size)
        for (temple in entries) {
            assertNull(
                "Temple ${temple.id} must not claim unsupported fixed uncertaintyMeters (REL-006)",
                temple.uncertaintyMeters
            )
            assertNull(
                "Temple ${temple.id} must not fabricate sourceVerifiedDateIso",
                temple.sourceVerifiedDateIso
            )
            assertTrue(
                "Temple ${temple.id} must trigger directions caution while unverified",
                temple.needsLocationCaution()
            )
            assertTrue(
                "Temple ${temple.id} must disclose approximate locality reference",
                temple.coordinateSource.contains("Approximate", ignoreCase = true)
            )
            assertTrue(
                "Temple ${temple.id} must have valid lat/lon bounds",
                temple.hasValidCoordinates()
            )
            assertTrue(
                "Temple ${temple.id} official URL must be https",
                temple.officialSourceUrl.startsWith("https://")
            )
        }
    }

    @Test
    fun rc1BuildConfigVersioningAndDebugAdMobTestIdsAreAccurate() {
        assertEquals("com.spk.shubhodaya", BuildConfig.APPLICATION_ID)
        assertEquals(2, BuildConfig.VERSION_CODE)
        assertEquals("1.0.0-rc1", BuildConfig.VERSION_NAME)
        assertTrue(BuildConfig.DEBUG)
        assertFalse(BuildConfig.ADMOB_RELEASE_APP_CONFIGURED)
        assertTrue(
            "Debug AdMob banner ID must use Google sample test publisher",
            BuildConfig.ADMOB_BANNER_UNIT_ID.startsWith("ca-app-pub-3940256099942544/")
        )
        assertTrue(
            "Debug AdMob interstitial ID must use Google sample test publisher",
            BuildConfig.ADMOB_INTERSTITIAL_UNIT_ID.startsWith("ca-app-pub-3940256099942544/")
        )
        assertTrue(
            "Debug AdMob native ID must use Google sample test publisher",
            BuildConfig.ADMOB_NATIVE_UNIT_ID.startsWith("ca-app-pub-3940256099942544/")
        )
        assertFalse(
            "Supabase URL must never embed service_role tokens",
            BuildConfig.SUPABASE_URL.contains("service_role", ignoreCase = true)
        )
    }
}
