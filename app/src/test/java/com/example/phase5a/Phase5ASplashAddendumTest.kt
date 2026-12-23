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
}
