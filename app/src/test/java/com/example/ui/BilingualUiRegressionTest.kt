package com.example.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.ads.AdMobConfig
import com.example.ads.AdsManager
import com.example.ads.AdsUiState
import com.example.data.model.CityData
import com.example.data.model.FallbackRadioStations
import com.example.data.model.Language
import com.example.data.model.LiveCricketMatch
import com.example.data.model.RasiData
import com.example.data.model.RssArticle
import com.example.data.model.ThemeMode
import com.example.data.repository.NewsSourceType
import com.example.screens.AiPanditSubScreen
import com.example.screens.CricketSubScreen
import com.example.screens.NewsScreen
import com.example.screens.RadioScreen
import com.example.screens.SettingsSubScreen
import com.example.services.RadioPlayerState
import com.example.ui.theme.ShubhodayaTheme
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BilingualUiRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun tearDown() {
        AdsManager.resetForTest()
    }

    @Test
    fun newsScreenRendersBilingualBadgesAndRetryOnOfflineFallback() {
        var retried = false
        val sampleArticle = RssArticle(
            id = "a1",
            title = "తెలుగు వార్త శీర్షిక",
            link = "https://www.eenadu.net/test",
            pubDate = "2026-08-15",
            description = "సారాంశం",
            sourceName = "Eenadu",
            category = "Telugu"
        )

        composeRule.setContent {
            ShubhodayaTheme(darkTheme = false) {
                NewsScreen(
                    language = Language.TELUGU,
                    selectedCategory = "Telugu",
                    articles = listOf(sampleArticle),
                    isLoading = false,
                    lastUpdatedFormatted = "ఇప్పుడే",
                    sourceType = NewsSourceType.SAMPLE_FALLBACK,
                    errorMessage = "ఆఫ్‌లైన్ నమూనా డేటా",
                    bookmarkedIds = emptySet(),
                    onSelectCategory = {},
                    onRefresh = { retried = true },
                    onToggleBookmark = {},
                    onShareNews = { _, _ -> }
                )
            }
        }

        composeRule.onNodeWithTag("news_source_badge").assertIsDisplayed()
        composeRule.onNodeWithText("నమూనా").assertIsDisplayed()
        composeRule.onNodeWithTag("news_error_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("news_retry_button").performClick()
        assertTrue("Retry button should trigger onRefresh", retried)
    }

    @Test
    fun radioScreenDisplaysErrorBannerAndRetryWithoutCrashingInEnglish() {
        var cleared = false
        var retried = false
        val station = FallbackRadioStations.popularTeluguStations.first()

        composeRule.setContent {
            ShubhodayaTheme(darkTheme = false) {
                RadioScreen(
                    language = Language.ENGLISH,
                    selectedCategory = "ALL",
                    stations = FallbackRadioStations.popularTeluguStations,
                    isLoading = false,
                    playerState = RadioPlayerState(
                        currentStation = station,
                        isPlaying = false,
                        errorMessage = "Stream unavailable over HTTPS."
                    ),
                    onSelectCategory = {},
                    onSelectStation = { retried = true },
                    onTogglePlay = {},
                    onClearError = { cleared = true },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("radio_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("radio_error_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("radio_retry_btn").performClick()
        assertTrue("Radio retry should invoke onSelectStation", retried)
        assertTrue("Radio retry should clear previous error", cleared)

        cleared = false
        composeRule.onNodeWithContentDescription("Dismiss error").performClick()
        assertTrue("Dismiss should invoke onClearError", cleared)
    }

    @Test
    fun cricketSubScreenShowsDemoLabelAndRetryWhenLiveScoresUnavailable() {
        var refreshed = false
        val demoMatch = LiveCricketMatch(
            id = "m1",
            name = "India vs Australia",
            matchType = "odi",
            status = "India 240/3",
            venue = "Hyderabad",
            date = "2026-08-15",
            dateTimeGMT = "2026-08-15T09:00:00",
            matchStarted = true,
            matchEnded = false,
            teams = listOf("India", "Australia"),
            teamInfo = emptyList(),
            score = emptyList()
        )

        composeRule.setContent {
            ShubhodayaTheme(darkTheme = false) {
                CricketSubScreen(
                    language = Language.ENGLISH,
                    matches = listOf(demoMatch),
                    isLoading = false,
                    minutesAgo = 0L,
                    infoMessage = "Showing offline demo matches",
                    onRefresh = { refreshed = true },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("cricket_subscreen").assertIsDisplayed()
        composeRule.onNodeWithText("Demo Data (Live scores unavailable)").assertIsDisplayed()
        composeRule.onNodeWithTag("cricket_retry_btn").performClick()
        assertTrue("Cricket retry button should trigger refresh", refreshed)
    }

    @Test
    fun settingsSubScreenConditionallyDisplaysAdPrivacyOption() {
        AdsManager.resetForTest(
            customConfig = AdMobConfig.resolve(true, false, "", "", "", ""),
            state = AdsUiState(
                isAdsConfigured = true,
                isConsentFlowCompleted = true,
                canRequestAds = true,
                privacyOptionsRequired = true
            )
        )

        composeRule.setContent {
            ShubhodayaTheme(darkTheme = false) {
                SettingsSubScreen(
                    language = Language.ENGLISH,
                    selectedCity = CityData.defaultCity,
                    selectedRasi = RasiData.allRasis.first(),
                    themeMode = ThemeMode.SYSTEM,
                    notificationsEnabled = true,
                    onLanguageChange = {},
                    onCityChange = {},
                    onRasiChange = {},
                    onThemeModeChange = {},
                    onNotificationsToggle = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_subscreen").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("setting_ad_privacy_btn"))
        composeRule.onNodeWithTag("setting_ad_privacy_btn").assertIsDisplayed()
    }

    @Test
    fun aiPanditSubScreenDisplaysCulturalGuidanceDisclaimerInTelugu() {
        composeRule.setContent {
            ShubhodayaTheme(darkTheme = false) {
                AiPanditSubScreen(
                    language = Language.TELUGU,
                    messages = emptyList(),
                    isThinking = false,
                    onSendMessage = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("ai_pandit_subscreen").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_pandit_disclaimer").assertIsDisplayed()
        composeRule.onNodeWithText("AI వేద పండితుడు").assertIsDisplayed()
    }
}
