package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.components.BottomNavBar
import com.example.components.CityPickerDialog
import com.example.components.StartupCoordinator
import com.example.components.TempleSunriseColors
import com.example.components.TempleSunriseSplashOverlay
import com.example.components.TopHeaderBar
import com.example.data.model.MoreDestination
import com.example.data.model.TabItem
import com.example.data.model.ThemeMode
import com.example.screens.HomeScreen
import com.example.screens.LiveTvScreen
import com.example.screens.MoreScreen
import com.example.screens.NewsScreen
import com.example.screens.OnboardingScreen
import com.example.screens.PanchangScreen
import com.example.ui.theme.ShubhodayaTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    private val startupCoordinator = StartupCoordinator()
    private val splashTimeoutHandler = Handler(Looper.getMainLooper())
    private var showBrandSplashOverlay by mutableStateOf(false)
    private var isLocalStartupReady = false
    private var isSplashFrameDrawn = false
    private var hasInitializedAds = false

    override fun onStart() {
        super.onStart()
        viewModel.refreshWidgetData()
        viewModel.refreshEclipses()
        com.example.services.AiReportSyncScheduler.syncIfPending(applicationContext)
    }

    override fun onResume() {
        super.onResume()
        if (hasInitializedAds) {
            com.example.billing.EntitlementManager.refreshOnResume()
        }
    }

    override fun onDestroy() {
        splashTimeoutHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    // Eclipse reminders need the notification permission on Android 13 and later.
    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (!viewModel.uiState.value.userPreferences.notificationsEnabled) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTIFICATION_PERMISSION_REQUEST)
    }

    private companion object {
        const val NOTIFICATION_PERMISSION_REQUEST = 41
        val PROTECTED_MORE_DESTINATIONS = setOf(
            MoreDestination.DEVOTIONAL,
            MoreDestination.POOJA,
            MoreDestination.VRATHAMS,
            MoreDestination.MY_FAMILY,
            MoreDestination.BIRTH_PROFILES,
            MoreDestination.JANMA_KUNDALI,
            MoreDestination.MARRIAGE_COMPATIBILITY,
            MoreDestination.REMINDERS,
            MoreDestination.TEMPLES,
            MoreDestination.PILGRIMAGE_PLANNER
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Warm/deep-link return must never replay the cold-launch overlay.
        showBrandSplashOverlay = false
        isSplashFrameDrawn = true
        splashTimeoutHandler.removeCallbacksAndMessages(null)
        startupCoordinator.markOverlayCompleted()
        handleNotificationIntent(intent)
    }

    private fun hasNotificationDeepLink(intent: Intent?): Boolean =
        !intent?.getStringExtra(com.example.services.LocalNotificationScheduler.EXTRA_NOTIFICATION_DEST).isNullOrBlank()

    private fun handleNotificationIntent(intent: Intent?) {
        val dest = intent?.getStringExtra(com.example.services.LocalNotificationScheduler.EXTRA_NOTIFICATION_DEST)
        val eventDate = intent?.getStringExtra(com.example.services.LocalNotificationScheduler.EXTRA_EVENT_DATE)
        if (!dest.isNullOrBlank()) {
            viewModel.handleNotificationDestination(dest, eventDate)
            intent.removeExtra(com.example.services.LocalNotificationScheduler.EXTRA_NOTIFICATION_DEST)
            intent.removeExtra(com.example.services.LocalNotificationScheduler.EXTRA_EVENT_DATE)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        val deepLinkLaunch = hasNotificationDeepLink(intent)
        val isConfigChange = savedInstanceState != null
        val reducedMotion = StartupCoordinator.isReducedMotionEnabled(applicationContext)
        val initialLaunchState = startupCoordinator.onLaunchEvaluated(
            isWarmLaunch = false,
            isConfigurationChange = isConfigChange,
            hasNotificationDeepLink = deepLinkLaunch,
            reducedMotion = reducedMotion
        )
        showBrandSplashOverlay = initialLaunchState.showBrandOverlay
        isSplashFrameDrawn = !initialLaunchState.showBrandOverlay

        // Hold the system splash only until local state is ready AND Compose draws frame 1
        // of the opaque Temple Sunrise overlay (bounded by DEFAULT_MAX_SYSTEM_HOLD_MS).
        splashScreen.setKeepOnScreenCondition {
            (!isLocalStartupReady || !isSplashFrameDrawn) && startupCoordinator.state.isSystemSplashHeld
        }
        // Remove the system splash immediately so the user sees one seamless Temple Sunrise screen.
        splashScreen.setOnExitAnimationListener { splashViewProvider ->
            splashViewProvider.remove()
        }
        splashTimeoutHandler.postDelayed({
            isLocalStartupReady = true
            isSplashFrameDrawn = true
            startupCoordinator.checkTimeout(StartupCoordinator.DEFAULT_MAX_SYSTEM_HOLD_MS)
        }, StartupCoordinator.DEFAULT_MAX_SYSTEM_HOLD_MS)
        if (showBrandSplashOverlay) {
            splashTimeoutHandler.postDelayed({
                if (showBrandSplashOverlay) {
                    showBrandSplashOverlay = false
                    startupCoordinator.checkTimeout(StartupCoordinator.OVERLAY_SAFETY_TIMEOUT_MS)
                }
            }, StartupCoordinator.OVERLAY_SAFETY_TIMEOUT_MS)
        }

        // Initialize non-blocking local services; never wait on Supabase, feeds, or AdMob.
        com.example.data.repository.SupabaseSessionProvider.init(applicationContext)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        handleNotificationIntent(intent)

        // Preferences & initial Panchangam are hydrated synchronously in MainViewModel.init.
        isLocalStartupReady = true
        if (!showBrandSplashOverlay) {
            startupCoordinator.markLocalReady()
        }

        // Notification permission and AdMob/UMP consent are both deferred until after the
        // splash finishes so neither dialog can ever appear over or delay the launch screen.
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val snackbarHostState = remember { SnackbarHostState() }
            var showCityPicker by remember { mutableStateOf(false) }
            var calendarAddEventDate by remember { mutableStateOf<java.time.LocalDate?>(null) }

            val isDarkTheme = when (uiState.userPreferences.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            LaunchedEffect(showBrandSplashOverlay, isDarkTheme) {
                val useDarkBars = showBrandSplashOverlay || isDarkTheme
                if (useDarkBars) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        ),
                        navigationBarStyle = SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    )
                }
            }

            LaunchedEffect(showBrandSplashOverlay) {
                if (!showBrandSplashOverlay && !hasInitializedAds) {
                    hasInitializedAds = true
                    com.example.billing.EntitlementManager.initialize(this@MainActivity)
                    com.example.ads.AdsManager.initializeAndRequestConsent(this@MainActivity)
                }
            }

            uiState.snackbarMessage?.let { msg ->
                LaunchedEffect(msg) {
                    snackbarHostState.showSnackbar(
                        message = msg,
                        duration = SnackbarDuration.Short
                    )
                    viewModel.dismissSnackbar()
                }
            }

            ShubhodayaTheme(darkTheme = isDarkTheme) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (showBrandSplashOverlay) Modifier.background(TempleSunriseColors.DeepTeal)
                            else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (!showBrandSplashOverlay) {
                    Box(modifier = Modifier.widthIn(max = 600.dp)) {
                        if (!uiState.userPreferences.hasCompletedOnboarding) {
                            OnboardingScreen(
                                currentStep = uiState.onboardingStep,
                                selectedLanguage = uiState.userPreferences.language,
                                selectedCity = uiState.userPreferences.selectedCity,
                                selectedRasi = uiState.userPreferences.selectedRasi,
                                onLanguageChange = { viewModel.setLanguage(it) },
                                onCityChange = { viewModel.setCity(it) },
                                onRasiChange = { viewModel.setRasi(it) },
                                onStepChange = { viewModel.setOnboardingStep(it) },
                                onComplete = {
                                    viewModel.completeOnboarding()
                                    requestNotificationPermissionIfNeeded()
                                }
                            )
                        } else {
                            Scaffold(
                                topBar = {
                                    TopHeaderBar(
                                        selectedCity = uiState.userPreferences.selectedCity,
                                        currentLanguage = uiState.userPreferences.language,
                                        onToggleLanguage = { viewModel.toggleLanguage() },
                                        onCityClick = { showCityPicker = true },
                                        isDarkTheme = isDarkTheme,
                                        onToggleTheme = {
                                            val nextMode = if (isDarkTheme) ThemeMode.LIGHT else ThemeMode.DARK
                                            viewModel.setThemeMode(nextMode)
                                        },
                                        onSettingsClick = {
                                            viewModel.selectTab(TabItem.MORE)
                                            viewModel.navigateToMoreDestination(MoreDestination.SETTINGS)
                                        }
                                    )
                                },
                                bottomBar = {
                                    androidx.compose.foundation.layout.Column {
                                        // Persistent Audio Player Bar above bottom tabs
                                        com.example.components.BottomAudioPlayerBar(
                                            language = uiState.userPreferences.language,
                                            playerState = uiState.radioPlayerState,
                                            onTogglePlay = { viewModel.toggleRadioPlay() },
                                            onStop = { viewModel.stopRadio() },
                                            onClearError = { viewModel.clearRadioError() },
                                            onOpenRadioScreen = {
                                                val pState = uiState.radioPlayerState
                                                if (pState.audioMode == com.example.services.AudioPlaybackMode.DEVOTIONAL &&
                                                    pState.currentTrack != null
                                                ) {
                                                    viewModel.openDevotionalEntry(pState.currentTrack.id)
                                                } else {
                                                    viewModel.selectTab(com.example.data.model.TabItem.MORE)
                                                    viewModel.navigateToMoreDestination(com.example.data.model.MoreDestination.RADIO)
                                                }
                                            }
                                        )
                                        BottomNavBar(
                                            selectedTab = uiState.currentTab,
                                            currentLanguage = uiState.userPreferences.language,
                                            onTabSelected = { tab -> viewModel.selectTab(tab) }
                                        )
                                    }
                                },
                                snackbarHost = { SnackbarHost(snackbarHostState) },
                                modifier = Modifier.fillMaxSize()
                            ) { innerPadding ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                ) {
                                    when (uiState.currentTab) {
                                        TabItem.HOME -> HomeScreen(
                                            language = uiState.userPreferences.language,
                                            selectedCity = uiState.userPreferences.selectedCity,
                                            panchangData = uiState.panchangData,
                                            selectedRasi = uiState.userPreferences.selectedRasi,
                                            onNavigateTab = { tab -> viewModel.selectTab(tab) },
                                            onNavigateMore = { dest ->
                                                viewModel.selectTab(TabItem.MORE)
                                                viewModel.navigateToMoreDestination(dest)
                                            },
                                            onSelectChannel = { channel ->
                                                viewModel.selectLiveChannel(channel)
                                            },
                                            onOpenNewsDetail = { newsItem ->
                                                viewModel.openNewsDetail(newsItem)
                                            },
                                            onToggleBookmark = { newsId ->
                                                viewModel.toggleNewsBookmark(newsId)
                                            },
                                            bookmarkedIds = uiState.userPreferences.bookmarkedNewsIds,
                                            onOpenFestivalDetail = { festival ->
                                                viewModel.selectTab(TabItem.MORE)
                                                viewModel.navigateToMoreDestination(MoreDestination.FESTIVALS)
                                            },
                                            onSharePanchang = {
                                                viewModel.openSharePanchang(uiState.panchangDate)
                                            },
                                            eclipses = uiState.eclipses.orEmpty(),
                                            liveNewsArticles = uiState.newsArticles,
                                            onOpenRssArticle = { article ->
                                                viewModel.openArticle(article)
                                            },
                                            devotionalFavoriteIds = uiState.devotionalUserState.favoriteIds,
                                            onToggleDevotionalFavorite = { id ->
                                                viewModel.toggleDevotionalFavorite(id)
                                            },
                                            onOpenDevotionalEntry = { id ->
                                                viewModel.openDevotionalEntry(id)
                                            },
                                            poojaCompanionState = uiState.poojaCompanionState,
                                            onOpenPoojaEntry = { id, guided ->
                                                viewModel.openPoojaEntry(id, guided)
                                            },
                                            onOpenVrathams = {
                                                viewModel.openVrathams()
                                            },
                                            homeDashboardConfig = uiState.homeDashboardConfig,
                                            personalEvents = uiState.familyAndEventsState.events,
                                            onMoveHomeSectionUp = { viewModel.moveHomeSectionUp(it) },
                                            onMoveHomeSectionDown = { viewModel.moveHomeSectionDown(it) },
                                            onToggleHomeSectionVisibility = { viewModel.toggleHomeSectionVisibility(it) },
                                            onResetHomeDashboard = { viewModel.resetHomeDashboard() },
                                            templeUserState = uiState.templeUserState,
                                            onOpenTemples = { viewModel.openTempleDirectory() },
                                            onOpenTempleDetail = { id -> viewModel.openTemple(id) },
                                            onOpenPilgrimagePlanner = { viewModel.openPilgrimagePlanner() },
                                            templeOrigin = uiState.templeOrigin
                                        )

                                        TabItem.PANCHANG -> PanchangScreen(
                                            language = uiState.userPreferences.language,
                                            selectedCity = uiState.userPreferences.selectedCity,
                                            panchangData = uiState.panchangData,
                                            selectedDate = uiState.panchangDate,
                                            onSelectDate = { date -> viewModel.selectPanchangDate(date) },
                                            onSharePanchang = { date -> viewModel.openSharePanchang(date) },
                                            onCityClick = { showCityPicker = true },
                                            personalEvents = uiState.familyAndEventsState.events,
                                            calendarCache = viewModel.calendarPanchangCache,
                                            onAddEvent = { d -> calendarAddEventDate = d },
                                            onOpenFestival = {
                                                viewModel.selectTab(TabItem.MORE)
                                                viewModel.navigateToMoreDestination(MoreDestination.FESTIVALS)
                                            },
                                            initialViewMode = uiState.panchangInitialViewMode
                                        )

                                        TabItem.LIVE_TV -> LiveTvScreen(
                                            language = uiState.userPreferences.language,
                                            selectedChannel = uiState.selectedChannel,
                                            selectedCategory = uiState.selectedLiveCategory,
                                            favoriteChannelIds = uiState.userPreferences.favoriteChannelIds,
                                            onSelectCategory = { cat -> viewModel.selectLiveCategory(cat) },
                                            onSelectChannel = { channel -> viewModel.selectLiveChannel(channel) },
                                            onToggleFavorite = { channelId -> viewModel.toggleFavoriteChannel(channelId) }
                                        )

                                        TabItem.NEWS -> NewsScreen(
                                            language = uiState.userPreferences.language,
                                            selectedCategory = uiState.selectedNewsCategory,
                                            articles = uiState.newsArticles,
                                            isLoading = uiState.isNewsLoading,
                                            lastUpdatedFormatted = uiState.newsLastUpdatedFormatted,
                                            sourceType = uiState.newsSourceType,
                                            errorMessage = uiState.newsErrorMessage,
                                            bookmarkedIds = uiState.userPreferences.bookmarkedNewsIds,
                                            onSelectCategory = { cat -> viewModel.selectNewsCategory(cat) },
                                            onRefresh = { viewModel.refreshCurrentNews() },
                                            onToggleBookmark = { id -> viewModel.toggleNewsBookmark(id) },
                                            onShareNews = { title, link ->
                                                val sendIntent = Intent().apply {
                                                    action = Intent.ACTION_SEND
                                                    putExtra(Intent.EXTRA_TEXT, "$title\n$link\n- via Shubhodaya")
                                                    type = "text/plain"
                                                }
                                                val shareIntent = Intent.createChooser(sendIntent, null)
                                                startActivity(shareIntent)
                                            }
                                        )

                                        TabItem.MORE -> MoreTabHost(
                                            uiState = uiState,
                                            viewModel = viewModel
                                        )
                                    }

                                    calendarAddEventDate?.let { targetDate ->
                                        com.example.screens.PersonalEventEditorDialog(
                                            language = uiState.userPreferences.language,
                                            initialDate = targetDate,
                                            existing = null,
                                            profiles = uiState.familyAndEventsState.profiles,
                                            onDismiss = { calendarAddEventDate = null },
                                            onSave = { model ->
                                                viewModel.savePersonalEvent(model)
                                                calendarAddEventDate = null
                                            }
                                        )
                                    }

                                    if (uiState.isShareSheetVisible) {
                                        com.example.components.PanchangSharePreviewBottomSheet(
                                            panchang = uiState.panchangData,
                                            targetDate = uiState.shareTargetDate,
                                            language = uiState.userPreferences.language,
                                            cardsSharedCount = uiState.userPreferences.cardsShared,
                                            onDismiss = { viewModel.closeSharePanchang() },
                                            onCardShared = { viewModel.onCardShared() }
                                        )
                                    }

                                    if (showCityPicker) {
                                        CityPickerDialog(
                                            selectedCity = uiState.userPreferences.selectedCity,
                                            language = uiState.userPreferences.language,
                                            onSelectCity = { city -> viewModel.setCity(city) },
                                            onDismiss = { showCityPicker = false }
                                        )
                                    }

                                    uiState.readingArticle?.let { article ->
                                        com.example.screens.InAppArticleBrowserDialog(
                                            article = article,
                                            onDismiss = { viewModel.closeArticle() },
                                            onOpenExternal = {
                                                val safeUrl = com.example.data.repository.NewsRepository.sanitizeHttpUrl(article.link)
                                                if (safeUrl != null) {
                                                    try {
                                                        startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(safeUrl)))
                                                    } catch (_: android.content.ActivityNotFoundException) {
                                                        viewModel.showMessage(
                                                            if (uiState.userPreferences.language == com.example.data.model.Language.TELUGU) {
                                                                "బ్రౌజర్ అందుబాటులో లేదు"
                                                            } else {
                                                                "No browser app available"
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        )
                                    }

                                    uiState.readingNewsItem?.let { item ->
                                        val isTe = uiState.userPreferences.language == com.example.data.model.Language.TELUGU
                                        androidx.compose.material3.AlertDialog(
                                            onDismissRequest = { viewModel.closeNewsDetail() },
                                            title = {
                                                androidx.compose.material3.Text(
                                                    text = if (isTe) item.titleTe else item.titleEn,
                                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                                )
                                            },
                                            text = {
                                                androidx.compose.foundation.layout.Column {
                                                    androidx.compose.material3.Text(
                                                        text = "${if (isTe) item.categoryTe else item.categoryEn} • ${if (isTe) item.timeAgoTe else item.timeAgoEn} (${if (isTe) "నమూనా" else "Sample"})"
                                                    )
                                                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(top = 8.dp))
                                                    androidx.compose.material3.Text(
                                                        text = if (isTe) item.summaryTe else item.summaryEn
                                                    )
                                                }
                                            },
                                            confirmButton = {
                                                androidx.compose.material3.TextButton(
                                                    onClick = { viewModel.closeNewsDetail() }
                                                ) {
                                                    androidx.compose.material3.Text(if (isTe) "మూసివేయి" else "Close")
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }

                    TempleSunriseSplashOverlay(
                        visible = showBrandSplashOverlay,
                        language = uiState.userPreferences.language,
                        onFirstFrameDrawn = {
                            isSplashFrameDrawn = true
                            startupCoordinator.markLocalReady()
                        },
                        onDismiss = {
                            showBrandSplashOverlay = false
                            isSplashFrameDrawn = true
                            splashTimeoutHandler.removeCallbacksAndMessages(null)
                            startupCoordinator.markOverlayCompleted()
                        }
                    )
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun MoreTabHost(
        uiState: MainUiState,
        viewModel: MainViewModel
    ) {
        val actions = androidx.compose.runtime.remember(viewModel) { MoreTabActions(viewModel) }
        val prefs = uiState.userPreferences
        MoreScreen(
            currentDestination = uiState.moreDestination,
            language = prefs.language,
            selectedCity = prefs.selectedCity,
            selectedRasi = prefs.selectedRasi,
            themeMode = prefs.themeMode,
            notificationsEnabled = prefs.notificationsEnabled,
            selectedRadioCategory = uiState.selectedRadioCategory,
            radioStations = uiState.radioStations,
            isRadioLoadingStations = uiState.isRadioLoadingStations,
            radioPlayerState = uiState.radioPlayerState,
            cricketMatches = uiState.cricketMatches,
            isCricketLoading = uiState.isCricketLoading,
            cricketMinutesAgo = uiState.cricketMinutesAgo,
            cricketMessage = uiState.cricketMessage,
            onRefreshCricket = actions.onRefreshCricket,
            aiPanditMessages = uiState.aiPanditMessages,
            isPanditThinking = uiState.isPanditThinking,
            onNavigate = actions.onNavigate,
            onBack = {
                val wasProtected = uiState.moreDestination in PROTECTED_MORE_DESTINATIONS
                val hasActiveGuidedSession = uiState.poojaCompanionState.activeSession != null
                viewModel.navigateBackFromMore()
                if (!wasProtected && !hasActiveGuidedSession && !uiState.radioPlayerState.isPlaying) {
                    com.example.ads.AdsManager.recordActionAndMaybeShowInterstitial(
                        activity = this@MainActivity,
                        isRadioPlaying = false
                    )
                }
            },
            onLanguageChange = actions.onLanguageChange,
            onCityChange = actions.onCityChange,
            onRasiChange = actions.onRasiChange,
            onThemeModeChange = actions.onThemeModeChange,
            onNotificationsToggle = actions.onNotificationsToggle,
            morningNotifEnabled = prefs.morningNotificationEnabled,
            morningNotifTime = prefs.morningNotificationTime,
            rahuReminderEnabled = prefs.rahuKalamReminderEnabled,
            festivalReminderEnabled = prefs.festivalReminderEnabled,
            horoscopeNotifEnabled = prefs.dailyHoroscopeNotificationEnabled,
            horoscopeNotifTime = prefs.dailyHoroscopeNotificationTime,
            newsDigestEnabled = prefs.dailyNewsDigestEnabled,
            newsDigestTime = prefs.dailyNewsDigestTime,
            cricketMatchDayEnabled = prefs.cricketMatchDayEnabled,
            cricketPreMatchEnabled = prefs.cricketPreMatchEnabled,
            cricketMatchStartEnabled = prefs.cricketMatchStartEnabled,
            cricketMatchResultEnabled = prefs.cricketMatchResultEnabled,
            onMorningNotifToggle = actions.onMorningNotifToggle,
            onMorningTimeChange = actions.onMorningTimeChange,
            onRahuReminderToggle = actions.onRahuReminderToggle,
            onFestivalReminderToggle = actions.onFestivalReminderToggle,
            onHoroscopeNotifToggle = actions.onHoroscopeNotifToggle,
            onHoroscopeTimeChange = actions.onHoroscopeTimeChange,
            onNewsDigestToggle = actions.onNewsDigestToggle,
            onNewsDigestTimeChange = actions.onNewsDigestTimeChange,
            onCricketMatchDayToggle = actions.onCricketMatchDayToggle,
            onCricketPreMatchToggle = actions.onCricketPreMatchToggle,
            onCricketMatchStartToggle = actions.onCricketMatchStartToggle,
            onCricketMatchResultToggle = actions.onCricketMatchResultToggle,
            onTestNotification = actions.onTestNotification,
            onSelectRadioCategory = actions.onSelectRadioCategory,
            onSelectRadioStation = actions.onSelectRadioStation,
            onToggleRadioPlay = actions.onToggleRadioPlay,
            onStopRadio = actions.onStopRadio,
            onClearRadioError = actions.onClearRadioError,
            onSendPanditMessage = actions.onSendPanditMessage,
            onRetryPanditMessage = actions.onRetryPanditMessage,
            onRegeneratePanditMessage = actions.onRegeneratePanditMessage,
            onClearPanditConversation = actions.onClearPanditConversation,
            onCancelPanditRequest = actions.onCancelPanditRequest,
            panditContextLabel = com.example.services.PanchangPromptContext.from(
                panchang = uiState.panchangData,
                city = prefs.selectedCity,
                language = prefs.language
            ).displayLabel(prefs.language),
            panditMode = uiState.panditMode,
            panditSelectedProfileId = uiState.panditSelectedProfileId,
            panditSelectedCategory = uiState.panditSelectedCategory,
            panditAstrologySummaryLine = uiState.panditAstrologySummaryLine,
            panditConsentGranted = uiState.panditConsentGranted,
            panditConsentPreviewLines = uiState.panditConsentPreviewLines,
            onSelectPanditMode = actions.onSelectPanditMode,
            onSelectPanditProfile = actions.onSelectPanditProfile,
            onSelectCategoryAndSendPandit = actions.onSelectCategoryAndSendPandit,
            onRequestPanditConsentPreview = actions.onRequestPanditConsentPreview,
            onGrantPanditConsent = actions.onGrantPanditConsent,
            onRevokePanditConsent = actions.onRevokePanditConsent,
            savedGreetingName = prefs.lastGreetingName,
            savedCreations = prefs.savedCreations,
            onSaveGreetingName = actions.onSaveGreetingName,
            onSaveCreation = actions.onSaveCreation,
            onDeleteCreation = actions.onDeleteCreation,
            onShowMessage = actions.onShowMessage,
            babyNameShortlist = prefs.babyNameShortlist,
            onToggleBabyNameShortlist = actions.onToggleBabyNameShortlist,
            onBabyNamesCardShared = actions.onBabyNamesCardShared,
            numerologyProfiles = prefs.numerologyProfiles,
            selectedNumerologyProfileId = prefs.selectedNumerologyProfileId,
            onSaveNumerologyProfile = actions.onSaveNumerologyProfile,
            onDeleteNumerologyProfile = actions.onDeleteNumerologyProfile,
            onSelectNumerologyProfile = actions.onSelectNumerologyProfile,
            onNumerologyCardShared = actions.onNumerologyCardShared,
            eclipses = uiState.eclipses,
            onOpenLiveTv = actions.onOpenLiveTv,
            devotionalUserState = uiState.devotionalUserState,
            selectedDevotionalId = uiState.selectedDevotionalId,
            onSelectDevotionalEntry = actions.onSelectDevotionalEntry,
            onCloseDevotionalEntry = actions.onCloseDevotionalEntry,
            onToggleDevotionalFavorite = actions.onToggleDevotionalFavorite,
            onDevotionalTextSizeChange = actions.onDevotionalTextSizeChange,
            onDevotionalReadingModeChange = actions.onDevotionalReadingModeChange,
            onPlayDevotionalAudio = actions.onPlayDevotionalAudio,
            onSeekAudioTo = actions.onSeekAudioTo,
            onNextAudioTrack = actions.onNextAudioTrack,
            onPreviousAudioTrack = actions.onPreviousAudioTrack,
            onSetAudioSleepTimer = actions.onSetAudioSleepTimer,
            poojaCompanionState = uiState.poojaCompanionState,
            selectedPoojaId = uiState.selectedPoojaId,
            startPoojaInGuidedMode = uiState.startPoojaInGuidedMode,
            onSelectPooja = actions.onSelectPooja,
            onClosePooja = actions.onClosePooja,
            onTogglePoojaFavorite = actions.onTogglePoojaFavorite,
            onToggleFestivalFavorite = actions.onToggleFestivalFavorite,
            onToggleSamagri = actions.onToggleSamagri,
            onSetAllSamagri = actions.onSetAllSamagri,
            onAddCustomSamagri = actions.onAddCustomSamagri,
            onRemoveCustomSamagri = actions.onRemoveCustomSamagri,
            onResetChecklist = actions.onResetChecklist,
            onUpdatePoojaSession = actions.onUpdatePoojaSession,
            onClearPoojaSession = actions.onClearPoojaSession,
            onPoojaTextSizeChange = actions.onPoojaTextSizeChange,
            onPoojaReadingModeChange = actions.onPoojaReadingModeChange,
            onUpdatePhase4BReminders = actions.onUpdatePhase4BReminders,
            userPreferences = prefs,
            familyAndEventsState = uiState.familyAndEventsState,
            reminderCenterState = uiState.reminderCenterState,
            onSelectActiveFamilyProfile = actions.onSelectActiveFamilyProfile,
            onSaveFamilyProfile = actions.onSaveFamilyProfile,
            onDeleteFamilyProfile = actions.onDeleteFamilyProfile,
            onImportFamilyFromNumerology = actions.onImportFamilyFromNumerology,
            onSavePersonalEvent = actions.onSavePersonalEvent,
            onDeletePersonalEvent = actions.onDeletePersonalEvent,
            onTogglePersonalEventEnabled = actions.onTogglePersonalEventEnabled,
            onClearAllLocalFamilyData = actions.onClearAllLocalFamilyData,
            birthProfilesState = uiState.birthProfilesState,
            kundaliUiState = uiState.kundaliUiState,
            dashaUiState = uiState.dashaUiState,
            dashaYearConvention = uiState.dashaYearConvention,
            transitReferenceDate = uiState.transitReferenceDate,
            transitUiState = uiState.transitUiState,
            transitEventsUiState = uiState.transitEventsUiState,
            onSelectDashaYearConvention = actions.onSelectDashaYearConvention,
            onRetryDasha = actions.onRetryDasha,
            onSelectTransitDate = actions.onSelectTransitDate,
            onSearchTransitEvents = actions.onSearchTransitEvents,
            onCancelTransitEventSearch = actions.onCancelTransitEventSearch,
            compatibilityUiState = uiState.compatibilityUiState,
            compatibilityPersonAId = uiState.compatibilityPersonAId,
            compatibilityPersonBId = uiState.compatibilityPersonBId,
            compatibilityRoleMode = uiState.compatibilityRoleMode,
            compatibilityIncludeRegional = uiState.compatibilityIncludeRegional,
            compatibilityIncludeKuja = uiState.compatibilityIncludeKuja,
            onSelectCompatibilityA = actions.onSelectCompatibilityA,
            onSelectCompatibilityB = actions.onSelectCompatibilityB,
            onSelectCompatibilityRoleMode = actions.onSelectCompatibilityRoleMode,
            onToggleCompatibilityRegional = actions.onToggleCompatibilityRegional,
            onToggleCompatibilityKuja = actions.onToggleCompatibilityKuja,
            onSwapCompatibility = actions.onSwapCompatibility,
            onCompareCompatibility = actions.onCompareCompatibility,
            onClearCompatibility = actions.onClearCompatibility,
            onSelectActiveBirthProfile = actions.onSelectActiveBirthProfile,
            onSaveBirthProfile = actions.onSaveBirthProfile,
            onDeleteBirthProfile = actions.onDeleteBirthProfile,
            onClearAllBirthProfiles = actions.onClearAllBirthProfiles,
            onRetryLoadBirthProfiles = actions.onRetryLoadBirthProfiles,
            onResetLockedBirthProfileStorage = actions.onResetLockedBirthProfileStorage,
            onViewKundaliForProfile = actions.onViewKundaliForProfile,
            onDismissBirthProfileError = actions.onDismissBirthProfileError,
            onToggleFestivalSubscription = actions.onToggleFestivalSubscription,
            onSetPersonalEventRemindersEnabled = actions.onSetPersonalEventRemindersEnabled,
            onSetShowUpcomingEventOnWidget = actions.onSetShowUpcomingEventOnWidget,
            onClearReminderHistory = actions.onClearReminderHistory,
            onTriggerTestNotificationWithResult = actions.onTriggerTestNotificationWithResult,
            templeUserState = uiState.templeUserState,
            pilgrimagePlannerState = uiState.pilgrimagePlannerState,
            selectedTempleId = uiState.selectedTempleId,
            onSelectTemple = actions.onSelectTemple,
            onToggleTempleFavorite = actions.onToggleTempleFavorite,
            onToggleTempleVisited = actions.onToggleTempleVisited,
            onSaveTempleNote = actions.onSaveTempleNote,
            onCreatePilgrimagePlan = actions.onCreatePilgrimagePlan,
            onCreatePlanWithTemple = actions.onCreatePlanWithTemple,
            onDeletePilgrimagePlan = actions.onDeletePilgrimagePlan,
            onSelectActivePilgrimagePlan = actions.onSelectActivePilgrimagePlan,
            onAddTempleToPlan = actions.onAddTempleToPlan,
            onRemoveStopFromPlan = actions.onRemoveStopFromPlan,
            onMovePlanStopUp = actions.onMovePlanStopUp,
            onMovePlanStopDown = actions.onMovePlanStopDown,
            onTogglePlanStopVisited = actions.onTogglePlanStopVisited,
            onOptimizePlanOrder = actions.onOptimizePlanOrder,
            onClearTempleHistory = actions.onClearTempleHistory,
            onAddPilgrimagePlanReminder = actions.onAddPilgrimagePlanReminder,
            onFormatPlanShareText = actions.onFormatPlanShareText,
            templeOrigin = uiState.templeOrigin,
            isFetchingTempleLocation = uiState.isFetchingTempleLocation,
            templeLocationError = uiState.templeLocationError,
            onRequestCurrentLocation = actions.onRequestCurrentLocation,
            onRefreshTempleLocation = actions.onRefreshTempleLocation,
            onCancelTempleLocationFetch = actions.onCancelTempleLocationFetch,
            onTempleLocationPermissionDenied = actions.onTempleLocationPermissionDenied,
            onSelectTempleManualCity = actions.onSelectTempleManualCity,
            onClearTempleLocationPreference = actions.onClearTempleLocationPreference,
            onApplyTempleCityToPanchangam = actions.onApplyTempleCityToPanchangam
        )
    }

    private class MoreTabActions(viewModel: MainViewModel) {
        val onRefreshCricket: () -> Unit = { viewModel.loadCricketMatches(forceRefresh = true) }
        val onNavigate: (MoreDestination) -> Unit = { viewModel.navigateToMoreDestination(it) }
        val onLanguageChange: (com.example.data.model.Language) -> Unit = { viewModel.setLanguage(it) }
        val onCityChange: (com.example.data.model.City) -> Unit = { viewModel.setCity(it) }
        val onRasiChange: (com.example.data.model.Rasi) -> Unit = { viewModel.setRasi(it) }
        val onThemeModeChange: (com.example.data.model.ThemeMode) -> Unit = { viewModel.setThemeMode(it) }
        val onNotificationsToggle: (Boolean) -> Unit = { viewModel.setNotificationsEnabled(it) }
        val onMorningNotifToggle: (Boolean) -> Unit = { viewModel.setMorningNotificationEnabled(it) }
        val onMorningTimeChange: (String) -> Unit = { viewModel.setMorningNotificationTime(it) }
        val onRahuReminderToggle: (Boolean) -> Unit = { viewModel.setRahuKalamReminderEnabled(it) }
        val onFestivalReminderToggle: (Boolean) -> Unit = { viewModel.setFestivalReminderEnabled(it) }
        val onHoroscopeNotifToggle: (Boolean) -> Unit = { viewModel.setDailyHoroscopeNotificationEnabled(it) }
        val onHoroscopeTimeChange: (String) -> Unit = { viewModel.setDailyHoroscopeNotificationTime(it) }
        val onNewsDigestToggle: (Boolean) -> Unit = { viewModel.setDailyNewsDigestEnabled(it) }
        val onNewsDigestTimeChange: (String) -> Unit = { viewModel.setDailyNewsDigestTime(it) }
        val onCricketMatchDayToggle: (Boolean) -> Unit = { viewModel.setCricketMatchDayEnabled(it) }
        val onCricketPreMatchToggle: (Boolean) -> Unit = { viewModel.setCricketPreMatchEnabled(it) }
        val onCricketMatchStartToggle: (Boolean) -> Unit = { viewModel.setCricketMatchStartEnabled(it) }
        val onCricketMatchResultToggle: (Boolean) -> Unit = { viewModel.setCricketMatchResultEnabled(it) }
        val onTestNotification: (String) -> Unit = { viewModel.triggerTestNotification(it) }
        val onSelectRadioCategory: (String) -> Unit = { viewModel.selectRadioCategory(it) }
        val onSelectRadioStation: (com.example.data.model.RadioBrowserStation) -> Unit = { viewModel.playRadioStation(it) }
        val onToggleRadioPlay: () -> Unit = { viewModel.toggleRadioPlay() }
        val onStopRadio: () -> Unit = { viewModel.stopRadio() }
        val onClearRadioError: () -> Unit = { viewModel.clearRadioError() }
        val onSendPanditMessage: (String) -> Unit = { viewModel.askAiPandit(it) }
        val onRetryPanditMessage: (String) -> Unit = { viewModel.retryAiPanditMessage(it) }
        val onRegeneratePanditMessage: (String) -> Unit = { viewModel.regenerateAiPanditMessage(it) }
        val onClearPanditConversation: () -> Unit = { viewModel.clearAiPanditConversation() }
        val onCancelPanditRequest: () -> Unit = { viewModel.cancelAiPanditRequest() }
        val onSelectPanditMode: (com.example.services.PanditMode) -> Unit = { viewModel.setPanditMode(it) }
        val onSelectPanditProfile: (String) -> Unit = { viewModel.selectPanditProfile(it) }
        val onSelectCategoryAndSendPandit: (com.example.services.PanditQuestionCategory, String) -> Unit = { cat, q -> viewModel.askAiPandit(q, cat) }
        val onRequestPanditConsentPreview: () -> Unit = { viewModel.refreshPanditAstrologyContext() }
        val onGrantPanditConsent: (com.example.services.PanditMode) -> Unit = { viewModel.grantPersonalizedPanditConsent(it) }
        val onRevokePanditConsent: () -> Unit = { viewModel.revokePersonalizedPanditConsent() }
        val onSaveGreetingName: (String) -> Unit = { viewModel.saveGreetingName(it) }
        val onSaveCreation: (com.example.data.model.SavedGreeting) -> Unit = { viewModel.addSavedCreation(it) }
        val onDeleteCreation: (String) -> Unit = { viewModel.deleteSavedCreation(it) }
        val onShowMessage: (String) -> Unit = { viewModel.showMessage(it) }
        val onToggleBabyNameShortlist: (com.example.data.model.ShortlistedName) -> Unit = { viewModel.toggleBabyNameShortlist(it) }
        val onBabyNamesCardShared: () -> Unit = { viewModel.onCardShared() }
        val onSaveNumerologyProfile: (com.example.data.model.NumerologyProfile) -> Unit = { viewModel.saveNumerologyProfile(it) }
        val onDeleteNumerologyProfile: (String) -> Unit = { viewModel.deleteNumerologyProfile(it) }
        val onSelectNumerologyProfile: (String) -> Unit = { viewModel.selectNumerologyProfile(it) }
        val onNumerologyCardShared: () -> Unit = { viewModel.onCardShared() }
        val onOpenLiveTv: () -> Unit = { viewModel.selectTab(TabItem.LIVE_TV) }
        val onSelectDevotionalEntry: (String) -> Unit = { viewModel.openDevotionalEntry(it) }
        val onCloseDevotionalEntry: () -> Unit = { viewModel.closeDevotionalEntry() }
        val onToggleDevotionalFavorite: (String) -> Unit = { viewModel.toggleDevotionalFavorite(it) }
        val onDevotionalTextSizeChange: (Float) -> Unit = { viewModel.setDevotionalTextSize(it) }
        val onDevotionalReadingModeChange: (Boolean) -> Unit = { viewModel.setDevotionalReadingMode(it) }
        val onPlayDevotionalAudio: (com.example.services.AudioTrackItem, List<com.example.services.AudioTrackItem>) -> Unit = { track, queue -> viewModel.playDevotionalTrack(track, queue) }
        val onSeekAudioTo: (Long) -> Unit = { viewModel.seekAudioTo(it) }
        val onNextAudioTrack: () -> Unit = { viewModel.nextAudioTrack() }
        val onPreviousAudioTrack: () -> Unit = { viewModel.previousAudioTrack() }
        val onSetAudioSleepTimer: (Int?) -> Unit = { viewModel.setAudioSleepTimer(it) }
        val onSelectPooja: (String, Boolean) -> Unit = { id, guided -> viewModel.openPoojaEntry(id, guided) }
        val onClosePooja: () -> Unit = { viewModel.closePoojaEntry() }
        val onTogglePoojaFavorite: (String) -> Unit = { viewModel.togglePoojaFavorite(it) }
        val onToggleFestivalFavorite: (String) -> Unit = { viewModel.toggleFestivalFavorite(it) }
        val onToggleSamagri: (String, String) -> Unit = { key, itemId -> viewModel.toggleSamagriItem(key, itemId) }
        val onSetAllSamagri: (String, List<String>, Boolean) -> Unit = { key, ids, checked -> viewModel.setAllSamagriChecked(key, ids, checked) }
        val onAddCustomSamagri: (String, String, List<com.example.data.pooja.SamagriItem>) -> Boolean = { key, name, builtIn -> viewModel.addCustomSamagri(key, name, builtIn) }
        val onRemoveCustomSamagri: (String, String) -> Unit = { key, itemId -> viewModel.removeCustomSamagri(key, itemId) }
        val onResetChecklist: (String) -> Unit = { viewModel.resetChecklist(it) }
        val onUpdatePoojaSession: (String, Int, Set<Int>, Boolean) -> Unit = { id, idx, completed, awake -> viewModel.updateGuidedPoojaSession(id, idx, completed, awake) }
        val onClearPoojaSession: () -> Unit = { viewModel.clearGuidedPoojaSession() }
        val onPoojaTextSizeChange: (Float) -> Unit = { viewModel.setPoojaTextSize(it) }
        val onPoojaReadingModeChange: (Boolean) -> Unit = { viewModel.setPoojaReadingMode(it) }
        val onUpdatePhase4BReminders: (com.example.data.repository.Phase4BReminderPreferences) -> Unit = { viewModel.updatePhase4BReminders(it) }
        val onSelectActiveFamilyProfile: (String) -> Unit = { viewModel.selectActiveFamilyProfile(it) }
        val onSaveFamilyProfile: (com.example.data.phase4c.FamilyProfile) -> Unit = { viewModel.saveFamilyProfile(it) }
        val onDeleteFamilyProfile: (String) -> Unit = { viewModel.deleteFamilyProfile(it) }
        val onImportFamilyFromNumerology: () -> Int = { viewModel.importFamilyFromNumerology() }
        val onSavePersonalEvent: (com.example.data.phase4c.PersonalEvent) -> Unit = { viewModel.savePersonalEvent(it) }
        val onDeletePersonalEvent: (String) -> Unit = { viewModel.deletePersonalEvent(it) }
        val onTogglePersonalEventEnabled: (String) -> Unit = { viewModel.togglePersonalEventEnabled(it) }
        val onClearAllLocalFamilyData: () -> Unit = { viewModel.clearAllLocalFamilyData() }
        val onSelectDashaYearConvention: (com.example.astrology.dasha.DashaYearConvention) -> Unit = { viewModel.setDashaYearConvention(it) }
        val onRetryDasha: () -> Unit = { viewModel.retryActiveDasha() }
        val onSelectTransitDate: (java.time.LocalDate) -> Unit = { viewModel.setTransitReferenceDate(it) }
        val onSearchTransitEvents: (Int) -> Unit = { viewModel.searchTransitEvents(it) }
        val onCancelTransitEventSearch: () -> Unit = { viewModel.cancelTransitEventSearch() }
        val onSelectCompatibilityA: (String?) -> Unit = { viewModel.selectCompatibilityProfileA(it) }
        val onSelectCompatibilityB: (String?) -> Unit = { viewModel.selectCompatibilityProfileB(it) }
        val onSelectCompatibilityRoleMode: (com.example.astrology.compatibility.CompatibilityRoleMode) -> Unit = { viewModel.setCompatibilityRoleMode(it) }
        val onToggleCompatibilityRegional: (Boolean) -> Unit = { viewModel.setCompatibilityIncludeRegional(it) }
        val onToggleCompatibilityKuja: (Boolean) -> Unit = { viewModel.setCompatibilityIncludeKuja(it) }
        val onSwapCompatibility: () -> Unit = { viewModel.swapCompatibilityProfiles() }
        val onCompareCompatibility: () -> Unit = { viewModel.compareCompatibilityProfiles() }
        val onClearCompatibility: () -> Unit = { viewModel.clearCompatibility() }
        val onSelectActiveBirthProfile: (String) -> Unit = { viewModel.selectActiveBirthProfile(it) }
        val onSaveBirthProfile: (com.example.astrology.birthprofile.BirthProfile, (com.example.astrology.birthprofile.SaveBirthProfileResult) -> Unit) -> Unit = { profile, cb -> viewModel.saveBirthProfile(profile, cb) }
        val onDeleteBirthProfile: (String, (Boolean) -> Unit) -> Unit = { id, cb -> viewModel.deleteBirthProfile(id, cb) }
        val onClearAllBirthProfiles: ((Boolean) -> Unit) -> Unit = { cb -> viewModel.clearAllBirthProfiles(cb) }
        val onRetryLoadBirthProfiles: () -> Unit = { viewModel.retryLoadBirthProfiles() }
        val onResetLockedBirthProfileStorage: (Boolean, (Boolean) -> Unit) -> Unit = { confirmed, cb -> viewModel.resetLockedBirthProfileStorage(confirmed, cb) }
        val onViewKundaliForProfile: (String) -> Unit = { viewModel.openKundaliForProfile(it) }
        val onDismissBirthProfileError: () -> Unit = { viewModel.clearBirthProfileErrorBanner() }
        val onToggleFestivalSubscription: (String) -> Unit = { viewModel.toggleFestivalSubscription(it) }
        val onSetPersonalEventRemindersEnabled: (Boolean) -> Unit = { viewModel.setPersonalEventRemindersEnabled(it) }
        val onSetShowUpcomingEventOnWidget: (Boolean) -> Unit = { viewModel.setShowUpcomingEventOnWidget(it) }
        val onClearReminderHistory: () -> Unit = { viewModel.clearReminderHistory() }
        val onTriggerTestNotificationWithResult: (String) -> Boolean = { viewModel.triggerTestNotification(it) }
        val onSelectTemple: (String?) -> Unit = { viewModel.openTemple(it) }
        val onToggleTempleFavorite: (String) -> Unit = { viewModel.toggleTempleFavorite(it) }
        val onToggleTempleVisited: (String) -> Unit = { viewModel.toggleTempleVisited(it) }
        val onSaveTempleNote: (String, String) -> Unit = { id, note -> viewModel.saveTempleNote(id, note) }
        val onCreatePilgrimagePlan: (String, String?, String) -> Unit = { title, date, notes -> viewModel.createPilgrimagePlan(title, date, notes) }
        val onCreatePlanWithTemple: (String, String) -> Unit = { title, tId -> viewModel.createPlanWithTemple(title, tId) }
        val onDeletePilgrimagePlan: (String) -> Unit = { viewModel.deletePilgrimagePlan(it) }
        val onSelectActivePilgrimagePlan: (String) -> Unit = { viewModel.selectActivePilgrimagePlan(it) }
        val onAddTempleToPlan: (String, String) -> Unit = { pId, tId -> viewModel.addTempleToPlan(pId, tId) }
        val onRemoveStopFromPlan: (String, String) -> Unit = { pId, tId -> viewModel.removeStopFromPlan(pId, tId) }
        val onMovePlanStopUp: (String, String) -> Unit = { pId, tId -> viewModel.movePlanStopUp(pId, tId) }
        val onMovePlanStopDown: (String, String) -> Unit = { pId, tId -> viewModel.movePlanStopDown(pId, tId) }
        val onTogglePlanStopVisited: (String, String) -> Unit = { pId, tId -> viewModel.togglePlanStopVisited(pId, tId) }
        val onOptimizePlanOrder: (String, Double, Double) -> Unit = { pId, lat, lon -> viewModel.optimizePlanOrder(pId, lat, lon) }
        val onClearTempleHistory: () -> Unit = { viewModel.clearTempleHistory() }
        val onAddPilgrimagePlanReminder: (String) -> Unit = { viewModel.addPilgrimagePlanReminder(it) }
        val onFormatPlanShareText: (com.example.data.temple.PilgrimagePlan, Boolean) -> String = { plan, includeNotes -> viewModel.formatPlanShareText(plan, includeNotes) }
        val onRequestCurrentLocation: (com.example.location.LocationRequestMode) -> Unit = { viewModel.requestCurrentDeviceLocation(it) }
        val onRefreshTempleLocation: () -> Unit = { viewModel.refreshTempleLocation() }
        val onCancelTempleLocationFetch: () -> Unit = { viewModel.cancelTempleLocationFetch() }
        val onTempleLocationPermissionDenied: (Boolean) -> Unit = { viewModel.onTempleLocationPermissionDenied(it) }
        val onSelectTempleManualCity: (com.example.data.model.City) -> Unit = { viewModel.selectTempleManualCity(it) }
        val onClearTempleLocationPreference: () -> Unit = { viewModel.clearTempleLocationPreference() }
        val onApplyTempleCityToPanchangam: (com.example.data.model.City) -> Unit = { viewModel.applyTempleCityToPanchangam(it) }
    }
}
