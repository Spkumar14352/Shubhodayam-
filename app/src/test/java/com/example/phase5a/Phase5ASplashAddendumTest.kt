package com.example.phase5a

import com.example.components.StartupCoordinator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase5ASplashAddendumTest {

    @Test
    fun coldLaunchShowsSplashUntilLocalReadyThenDismissesCleanly() {
        val coordinator = StartupCoordinator(maxSystemHoldMs = 1000L, maxOverlayDurationMs = 1150L)
        val initial = coordinator.onLaunchEvaluated(
            isWarmLaunch = false,
            isConfigurationChange = false,
            hasNotificationDeepLink = false,
            reducedMotion = false
        )
        assertTrue(initial.isSystemSplashHeld)
        assertTrue(initial.showBrandOverlay)
        assertNull(initial.skipReason)

        val ready = coordinator.markLocalReady()
        assertFalse(ready.isSystemSplashHeld)
        assertTrue(ready.showBrandOverlay)

        val done = coordinator.markOverlayCompleted()
        assertFalse(done.isSystemSplashHeld)
        assertFalse(done.showBrandOverlay)
    }

    @Test
    fun warmLaunchSkipsSplashOverlay() {
        val coordinator = StartupCoordinator()
        val state = coordinator.onLaunchEvaluated(
            isWarmLaunch = true,
            isConfigurationChange = false,
            hasNotificationDeepLink = false,
            reducedMotion = false
        )
        assertFalse(state.isSystemSplashHeld)
        assertFalse(state.showBrandOverlay)
        assertEquals("warm_launch", state.skipReason)
    }

    @Test
    fun configurationChangeSkipsSplashOverlay() {
        val coordinator = StartupCoordinator()
        val state = coordinator.onLaunchEvaluated(
            isWarmLaunch = false,
            isConfigurationChange = true,
            hasNotificationDeepLink = false,
            reducedMotion = false
        )
        assertFalse(state.isSystemSplashHeld)
        assertFalse(state.showBrandOverlay)
        assertEquals("config_change", state.skipReason)
    }

    @Test
    fun notificationDeepLinkSkipsSplashOverlayImmediately() {
        val coordinator = StartupCoordinator()
        val state = coordinator.onLaunchEvaluated(
            isWarmLaunch = false,
            isConfigurationChange = false,
            hasNotificationDeepLink = true,
            reducedMotion = false
        )
        assertFalse(state.isSystemSplashHeld)
        assertFalse(state.showBrandOverlay)
        assertEquals("notification_deep_link", state.skipReason)
    }

    @Test
    fun reducedMotionDisablesOverlayAndZeroesDuration() {
        val coordinator = StartupCoordinator()
        val state = coordinator.onLaunchEvaluated(
            isWarmLaunch = false,
            isConfigurationChange = false,
            hasNotificationDeepLink = false,
            reducedMotion = true
        )
        assertTrue(state.isSystemSplashHeld)
        assertFalse(state.showBrandOverlay)
        assertEquals(0L, coordinator.overlayDurationMs(reducedMotion = true))
    }

    @Test
    fun offlineStartupTimeoutReleasesSystemSplashAndOverlay() {
        val coordinator = StartupCoordinator(maxSystemHoldMs = 1000L, maxOverlayDurationMs = 1150L)
        coordinator.onLaunchEvaluated(
            isWarmLaunch = false,
            isConfigurationChange = false,
            hasNotificationDeepLink = false,
            reducedMotion = false
        )
        val mid = coordinator.checkTimeout(elapsedMs = 1000L)
        assertFalse(mid.isSystemSplashHeld)
        assertTrue(mid.showBrandOverlay)
        assertTrue(mid.isTimedOut)

        val ended = coordinator.checkTimeout(elapsedMs = 1150L)
        assertFalse(ended.isSystemSplashHeld)
        assertFalse(ended.showBrandOverlay)
        assertTrue(ended.isTimedOut)
    }

    @Test
    fun manifestHasSingleLauncherActivityWithSplashThemeAndNoDuplicateSplashActivity() {
        val candidates = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml")
        )
        val manifest = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate AndroidManifest.xml from ${File(".").absolutePath}")
        val xml = manifest.readText()

        val activityCount = Regex("<activity\\b").findAll(xml).count()
        assertEquals("Expected single Activity without duplicate splash Activity", 1, activityCount)
        assertTrue(xml.contains("android:name=\".MainActivity\""))
        assertTrue(xml.contains("android:theme=\"@style/Theme.Shubhodaya.Splash\""))
        assertFalse(xml.contains("SplashActivity"))
    }

    @Test
    fun splashTimingIsBetweenOneAndOnePointFiveSecondsWithSafeTimeout() {
        assertTrue(StartupCoordinator.DEFAULT_MAX_OVERLAY_MS in 1000L..1500L)
        assertTrue(StartupCoordinator.OVERLAY_SAFETY_TIMEOUT_MS > StartupCoordinator.DEFAULT_MAX_OVERLAY_MS)
        assertTrue(StartupCoordinator.DEFAULT_MAX_SYSTEM_HOLD_MS <= 1000L)
    }

    @Test
    fun themesAndSplashOverlayProvideSeamlessBrandedTempleSunriseLaunch() {
        val themeCandidates = listOf(
            File("src/main/res/values/themes.xml"),
            File("app/src/main/res/values/themes.xml")
        )
        val themesXml = themeCandidates.first { it.exists() }.readText()
        assertTrue(
            "Splash theme must set windowBackground to splash_teal_deep to avoid API 24-30 white flash",
            themesXml.contains("""name="android:windowBackground">@color/splash_teal_deep""")
        )
        assertTrue(themesXml.contains("""name="windowSplashScreenBackground">@color/splash_teal_deep"""))

        val splashCandidates = listOf(
            File("src/main/java/com/example/components/TempleSunriseSplash.kt"),
            File("app/src/main/java/com/example/components/TempleSunriseSplash.kt")
        )
        val splashSrc = splashCandidates.first { it.exists() }.readText()
        assertTrue(splashSrc.contains("0xFF062F30"))
        assertTrue(splashSrc.contains("0xFF144645"))
        assertTrue(splashSrc.contains("0xFFD6A344"))
        assertTrue(splashSrc.contains("0xFFFFF8E9"))
        assertTrue(splashSrc.contains("శుభోదయం"))
        assertTrue(splashSrc.contains("Shubhodayam"))
        assertTrue(splashSrc.contains("ప్రతి రోజు శుభంగా ప్రారంభించండి"))
        assertTrue(splashSrc.contains("Panchangam · Bhakti · Daily Life"))
        assertTrue(splashSrc.contains("శుభారంభం..."))
        assertTrue(splashSrc.contains("Made with devotion in India"))
        assertTrue(splashSrc.contains("WindowInsets.safeDrawing"))

        val activityCandidates = listOf(
            File("src/main/java/com/example/MainActivity.kt"),
            File("app/src/main/java/com/example/MainActivity.kt")
        )
        val activitySrc = activityCandidates.first { it.exists() }.readText()
        assertTrue(activitySrc.contains("setOnExitAnimationListener"))
        assertTrue(activitySrc.contains("onFirstFrameDrawn"))
        assertTrue(activitySrc.contains("if (!showBrandSplashOverlay)"))
        assertTrue(activitySrc.contains("OVERLAY_SAFETY_TIMEOUT_MS"))
    }
}
