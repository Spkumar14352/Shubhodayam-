package com.example.phase4e

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ads.AdMobConfig
import com.example.data.model.CityData
import com.example.data.model.Language
import com.example.data.model.PanchangProvider
import com.example.data.model.RasiData
import com.example.data.temple.GeoDistanceEngine
import com.example.services.LocalNotificationScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase4ESecurityRegressionTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun personalAndMorningNotificationsEnforceLockScreenPrivacy() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = Shadows.shadowOf(nm)
        shadowNm.setNotificationsEnabled(true)
        nm.cancelAll()

        val scheduler = LocalNotificationScheduler(context)
        val postedPersonal = scheduler.showPersonalEventReminder(
            stableNotificationId = 1234,
            title = "Today: Ramesh Birthday",
            body = "Birthday • Private Family Detail",
            eventId = "evt_ramesh",
            eventDate = "2027-01-10",
            language = Language.ENGLISH
        )
        assertTrue(postedPersonal)

        val personalNotif = shadowNm.getNotification(1234)
        assertNotNull(personalNotif)
        assertEquals(Notification.VISIBILITY_PRIVATE, personalNotif.visibility)
        assertNotNull("Public lock-screen placeholder must be provided", personalNotif.publicVersion)
        val publicTitle = personalNotif.publicVersion.extras.getString(Notification.EXTRA_TITLE).orEmpty()
        assertFalse("Public lock-screen title must not expose family names", publicTitle.contains("Ramesh"))

        val panchang = PanchangProvider.getPanchangForDate(LocalDate.of(2026, 12, 22), CityData.defaultCity)
        assertTrue(scheduler.showMorningPanchangNotification(panchang, Language.ENGLISH, RasiData.allRasis.first()))
        val morningNotif = shadowNm.getNotification(LocalNotificationScheduler.NOTIFICATION_MORNING_ID)
        assertNotNull(morningNotif)
        assertEquals(Notification.VISIBILITY_PRIVATE, morningNotif.visibility)
        assertNotNull(morningNotif.publicVersion)
    }

    @Test
    fun httpsUrlValidatorBlocksUnsafeSchemesAndMalformedUrls() {
        assertTrue(GeoDistanceEngine.isValidHttpsUrl("https://www.tirumala.org/"))
        assertTrue(GeoDistanceEngine.isValidHttpsUrl("https://endowments.telangana.gov.in/"))
        assertFalse(GeoDistanceEngine.isValidHttpsUrl("http://insecure.example.com"))
        assertFalse(GeoDistanceEngine.isValidHttpsUrl("javascript:alert(1)"))
        assertFalse(GeoDistanceEngine.isValidHttpsUrl("file:///etc/passwd"))
        assertFalse(GeoDistanceEngine.isValidHttpsUrl("data:text/html,hi"))
        assertFalse(GeoDistanceEngine.isValidHttpsUrl("https://"))
        assertFalse(GeoDistanceEngine.isValidHttpsUrl(""))
        assertFalse(GeoDistanceEngine.isValidHttpsUrl(null))
    }

    @Test
    fun adMobDebugAndReleaseConfigRemainStrictlySeparated() {
        val debugCfg = AdMobConfig.resolve(
            isDebugBuild = true,
            isReleaseAppConfigured = true,
            rawAppId = "ca-app-pub-1234567890123456~1234567890",
            rawBannerUnitId = "ca-app-pub-1234567890123456/1111111111",
            rawInterstitialUnitId = "ca-app-pub-1234567890123456/2222222222",
            rawNativeUnitId = "ca-app-pub-1234567890123456/3333333333"
        )
        assertEquals(AdMobConfig.GOOGLE_TEST_APP_ID, debugCfg.appId)

        val unconfiguredRelease = AdMobConfig.resolve(
            isDebugBuild = false,
            isReleaseAppConfigured = false,
            rawAppId = AdMobConfig.GOOGLE_TEST_APP_ID,
            rawBannerUnitId = AdMobConfig.GOOGLE_TEST_BANNER_UNIT_ID,
            rawInterstitialUnitId = AdMobConfig.GOOGLE_TEST_INTERSTITIAL_UNIT_ID,
            rawNativeUnitId = AdMobConfig.GOOGLE_TEST_NATIVE_UNIT_ID
        )
        assertFalse(unconfiguredRelease.hasUsableAppId)
    }
}
