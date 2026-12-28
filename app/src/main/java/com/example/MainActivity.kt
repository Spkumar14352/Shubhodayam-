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

                                        TabItem.MORE -> MoreScreen(
                                            currentDestination = uiState.moreDestination,
                                            language = uiState.userPreferences.language,
                                            selectedCity = uiState.userPreferences.selectedCity,
                                            selectedRasi = uiState.userPreferences.selectedRasi,
                                            themeMode = uiState.userPreferences.themeMode,
                                            notificationsEnabled = uiState.userPreferences.notificationsEnabled,
                                            selectedRadioCategory = uiState.selectedRadioCategory,
                                            radioStations = uiState.radioStations,
                                            isRadioLoadingStations = uiState.isRadioLoadingStations,
                                            radioPlayerState = uiState.radioPlayerState,
                                            cricketMatches = uiState.cricketMatches,
                                            isCricketLoading = uiState.isCricketLoading,
                                            cricketMinutesAgo = uiState.cricketMinutesAgo,
                                            cricketMessage = uiState.cricketMessage,
                                            onRefreshCricket = { viewModel.loadCricketMatches(forceRefresh = true) },
                                            aiPanditMessages = uiState.aiPanditMessages,
                                            isPanditThinking = uiState.isPanditThinking,
                                            onNavigate = { dest -> viewModel.navigateToMoreDestination(dest) },
                                            onBack = {
                                                val wasProtected = uiState.moreDestination in setOf(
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
                                                val hasActiveGuidedSession = uiState.poojaCompanionState.activeSession != null
                                                viewModel.navigateBackFromMore()
                                                if (!wasProtected && !hasActiveGuidedSession && !uiState.radioPlayerState.isPlaying) {
                                                    com.example.ads.AdsManager.recordActionAndMaybeShowInterstitial(
                                                        activity = this@MainActivity,
                                                        isRadioPlaying = false
                                                    )
                                                }
                                            },
                                            onLanguageChange = { viewModel.setLanguage(it) },
                                            onCityChange = { viewModel.setCity(it) },
                                            onRasiChange = { viewModel.setRasi(it) },
                                            onThemeModeChange = { viewModel.setThemeMode(it) },
                                            onNotificationsToggle = { viewModel.setNotificationsEnabled(it) },
                                            morningNotifEnabled = uiState.userPreferences.morningNotificationEnabled,
                                            morningNotifTime = uiState.userPreferences.morningNotificationTime,
                                            rahuReminderEnabled = uiState.userPreferences.rahuKalamReminderEnabled,
                                            festivalReminderEnabled = uiState.userPreferences.festivalReminderEnabled,
                                            onMorningNotifToggle = { viewModel.setMorningNotificationEnabled(it) },
                                            onMorningTimeChange = { viewModel.setMorningNotificationTime(it) },
                                            onRahuReminderToggle = { viewModel.setRahuKalamReminderEnabled(it) },
                                            onFestivalReminderToggle = { viewModel.setFestivalReminderEnabled(it) },
                                            onTestNotification = { viewModel.triggerTestNotification(it) },
                                            onSelectRadioCategory = { viewModel.selectRadioCategory(it) },
                                            onSelectRadioStation = { viewModel.playRadioStation(it) },
                                            onToggleRadioPlay = { viewModel.toggleRadioPlay() },
                                            onStopRadio = { viewModel.stopRadio() },
                                            onClearRadioError = { viewModel.clearRadioError() },
                                            onSendPanditMessage = { viewModel.askAiPandit(it) },
                                            onRetryPanditMessage = { viewModel.retryAiPanditMessage(it) },
                                            onRegeneratePanditMessage = { viewModel.regenerateAiPanditMessage(it) },
                                            onClearPanditConversation = { viewModel.clearAiPanditConversation() },
                                            onCancelPanditRequest = { viewModel.cancelAiPanditRequest() },
                                            panditContextLabel = com.example.services.PanchangPromptContext.from(
                                                panchang = uiState.panchangData,
                                                city = uiState.userPreferences.selectedCity,
                                                language = uiState.userPreferences.language
                                            ).displayLabel(uiState.userPreferences.language),
                                            savedGreetingName = uiState.userPreferences.lastGreetingName,
                                            savedCreations = uiState.userPreferences.savedCreations,
                                            onSaveGreetingName = { viewModel.saveGreetingName(it) },
                                            onSaveCreation = { viewModel.addSavedCreation(it) },
                                            onDeleteCreation = { viewModel.deleteSavedCreation(it) },
                                            onShowMessage = { viewModel.showMessage(it) },
                                            babyNameShortlist = uiState.userPreferences.babyNameShortlist,
                                            onToggleBabyNameShortlist = { viewModel.toggleBabyNameShortlist(it) },
                                            onBabyNamesCardShared = { viewModel.onCardShared() },
                                            numerologyProfiles = uiState.userPreferences.numerologyProfiles,
                                            selectedNumerologyProfileId = uiState.userPreferences.selectedNumerologyProfileId,
                                            onSaveNumerologyProfile = { viewModel.saveNumerologyProfile(it) },
                                            onDeleteNumerologyProfile = { viewModel.deleteNumerologyProfile(it) },
                                            onSelectNumerologyProfile = { viewModel.selectNumerologyProfile(it) },
                                            onNumerologyCardShared = { viewModel.onCardShared() },
                                            eclipses = uiState.eclipses,
                                            onOpenLiveTv = { viewModel.selectTab(TabItem.LIVE_TV) },
                                            devotionalUserState = uiState.devotionalUserState,
                                            selectedDevotionalId = uiState.selectedDevotionalId,
                                            onSelectDevotionalEntry = { id -> viewModel.openDevotionalEntry(id) },
                                            onCloseDevotionalEntry = { viewModel.closeDevotionalEntry() },
                                            onToggleDevotionalFavorite = { id -> viewModel.toggleDevotionalFavorite(id) },
                                            onDevotionalTextSizeChange = { sp -> viewModel.setDevotionalTextSize(sp) },
                                            onDevotionalReadingModeChange = { enabled -> viewModel.setDevotionalReadingMode(enabled) },
                                            onPlayDevotionalAudio = { track, queue -> viewModel.playDevotionalTrack(track, queue) },
                                            onSeekAudioTo = { ms -> viewModel.seekAudioTo(ms) },
                                            onNextAudioTrack = { viewModel.nextAudioTrack() },
                                            onPreviousAudioTrack = { viewModel.previousAudioTrack() },
                                            onSetAudioSleepTimer = { mins -> viewModel.setAudioSleepTimer(mins) },
                                            poojaCompanionState = uiState.poojaCompanionState,
                                            selectedPoojaId = uiState.selectedPoojaId,
                                            startPoojaInGuidedMode = uiState.startPoojaInGuidedMode,
                                            onSelectPooja = { id, guided -> viewModel.openPoojaEntry(id, guided) },
                                            onClosePooja = { viewModel.closePoojaEntry() },
                                            onTogglePoojaFavorite = { id -> viewModel.togglePoojaFavorite(id) },
                                            onToggleFestivalFavorite = { id -> viewModel.toggleFestivalFavorite(id) },
                                            onToggleSamagri = { key, itemId -> viewModel.toggleSamagriItem(key, itemId) },
                                            onSetAllSamagri = { key, ids, checked -> viewModel.setAllSamagriChecked(key, ids, checked) },
                                            onAddCustomSamagri = { key, name, builtIn -> viewModel.addCustomSamagri(key, name, builtIn) },
                                            onRemoveCustomSamagri = { key, itemId -> viewModel.removeCustomSamagri(key, itemId) },
                                            onResetChecklist = { key -> viewModel.resetChecklist(key) },
                                            onUpdatePoojaSession = { id, idx, completed, awake ->
                                                viewModel.updateGuidedPoojaSession(id, idx, completed, awake)
                                            },
                                            onClearPoojaSession = { viewModel.clearGuidedPoojaSession() },
                                            onPoojaTextSizeChange = { sp -> viewModel.setPoojaTextSize(sp) },
                                            onPoojaReadingModeChange = { enabled -> viewModel.setPoojaReadingMode(enabled) },
                                            onUpdatePhase4BReminders = { rem -> viewModel.updatePhase4BReminders(rem) },
                                            userPreferences = uiState.userPreferences,
                                            familyAndEventsState = uiState.familyAndEventsState,
                                            reminderCenterState = uiState.reminderCenterState,
                                            onSelectActiveFamilyProfile = { viewModel.selectActiveFamilyProfile(it) },
                                            onSaveFamilyProfile = { viewModel.saveFamilyProfile(it) },
                                            onDeleteFamilyProfile = { viewModel.deleteFamilyProfile(it) },
                                            onImportFamilyFromNumerology = { viewModel.importFamilyFromNumerology() },
                                            onSavePersonalEvent = { viewModel.savePersonalEvent(it) },
                                            onDeletePersonalEvent = { viewModel.deletePersonalEvent(it) },
                                            onTogglePersonalEventEnabled = { viewModel.togglePersonalEventEnabled(it) },
                                            onClearAllLocalFamilyData = { viewModel.clearAllLocalFamilyData() },
                                            birthProfilesState = uiState.birthProfilesState,
                                            kundaliUiState = uiState.kundaliUiState,
                                            dashaUiState = uiState.dashaUiState,
                                            dashaYearConvention = uiState.dashaYearConvention,
                                            transitReferenceDate = uiState.transitReferenceDate,
                                            transitUiState = uiState.transitUiState,
                                            transitEventsUiState = uiState.transitEventsUiState,
                                            onSelectDashaYearConvention = { viewModel.setDashaYearConvention(it) },
                                            onRetryDasha = { viewModel.retryActiveDasha() },
                                            onSelectTransitDate = { viewModel.setTransitReferenceDate(it) },
                                            onSearchTransitEvents = { viewModel.searchTransitEvents(it) },
                                            onCancelTransitEventSearch = { viewModel.cancelTransitEventSearch() },
                                            compatibilityUiState = uiState.compatibilityUiState,
                                            compatibilityPersonAId = uiState.compatibilityPersonAId,
                                            compatibilityPersonBId = uiState.compatibilityPersonBId,
                                            compatibilityRoleMode = uiState.compatibilityRoleMode,
                                            compatibilityIncludeRegional = uiState.compatibilityIncludeRegional,
                                            compatibilityIncludeKuja = uiState.compatibilityIncludeKuja,
                                            onSelectCompatibilityA = { viewModel.selectCompatibilityProfileA(it) },
                                            onSelectCompatibilityB = { viewModel.selectCompatibilityProfileB(it) },
                                            onSelectCompatibilityRoleMode = { viewModel.setCompatibilityRoleMode(it) },
                                            onToggleCompatibilityRegional = { viewModel.setCompatibilityIncludeRegional(it) },
                                            onToggleCompatibilityKuja = { viewModel.setCompatibilityIncludeKuja(it) },
                                            onSwapCompatibility = { viewModel.swapCompatibilityProfiles() },
                                            onCompareCompatibility = { viewModel.compareCompatibilityProfiles() },
                                            onClearCompatibility = { viewModel.clearCompatibility() },
                                            onSelectActiveBirthProfile = { viewModel.selectActiveBirthProfile(it) },
                                            onSaveBirthProfile = { profile, cb -> viewModel.saveBirthProfile(profile, cb) },
                                            onDeleteBirthProfile = { id, cb -> viewModel.deleteBirthProfile(id, cb) },
                                            onClearAllBirthProfiles = { cb -> viewModel.clearAllBirthProfiles(cb) },
                                            onRetryLoadBirthProfiles = { viewModel.retryLoadBirthProfiles() },
                                            onResetLockedBirthProfileStorage = { confirmed, cb ->
                                                viewModel.resetLockedBirthProfileStorage(confirmed, cb)
                                            },
                                            onViewKundaliForProfile = { id -> viewModel.openKundaliForProfile(id) },
                                            onDismissBirthProfileError = { viewModel.clearBirthProfileErrorBanner() },
                                            onToggleFestivalSubscription = { viewModel.toggleFestivalSubscription(it) },
                                            onSetPersonalEventRemindersEnabled = { viewModel.setPersonalEventRemindersEnabled(it) },
                                            onSetShowUpcomingEventOnWidget = { viewModel.setShowUpcomingEventOnWidget(it) },
                                            onClearReminderHistory = { viewModel.clearReminderHistory() },
                                            onTriggerTestNotificationWithResult = { viewModel.triggerTestNotification(it) },
                                            templeUserState = uiState.templeUserState,
                                            pilgrimagePlannerState = uiState.pilgrimagePlannerState,
                                            selectedTempleId = uiState.selectedTempleId,
                                            onSelectTemple = { viewModel.openTemple(it) },
                                            onToggleTempleFavorite = { viewModel.toggleTempleFavorite(it) },
                                            onToggleTempleVisited = { viewModel.toggleTempleVisited(it) },
                                            onSaveTempleNote = { id, note -> viewModel.saveTempleNote(id, note) },
                                            onCreatePilgrimagePlan = { title, date, notes -> viewModel.createPilgrimagePlan(title, date, notes) },
                                            onCreatePlanWithTemple = { title, tId -> viewModel.createPlanWithTemple(title, tId) },
                                            onDeletePilgrimagePlan = { viewModel.deletePilgrimagePlan(it) },
                                            onSelectActivePilgrimagePlan = { viewModel.selectActivePilgrimagePlan(it) },
                                            onAddTempleToPlan = { pId, tId -> viewModel.addTempleToPlan(pId, tId) },
                                            onRemoveStopFromPlan = { pId, tId -> viewModel.removeStopFromPlan(pId, tId) },
                                            onMovePlanStopUp = { pId, tId -> viewModel.movePlanStopUp(pId, tId) },
                                            onMovePlanStopDown = { pId, tId -> viewModel.movePlanStopDown(pId, tId) },
                                            onTogglePlanStopVisited = { pId, tId -> viewModel.togglePlanStopVisited(pId, tId) },
                                            onOptimizePlanOrder = { pId, lat, lon -> viewModel.optimizePlanOrder(pId, lat, lon) },
                                            onClearTempleHistory = { viewModel.clearTempleHistory() },
                                            onAddPilgrimagePlanReminder = { viewModel.addPilgrimagePlanReminder(it) },
                                            onFormatPlanShareText = { plan, includeNotes -> viewModel.formatPlanShareText(plan, includeNotes) },
                                            templeOrigin = uiState.templeOrigin,
                                            isFetchingTempleLocation = uiState.isFetchingTempleLocation,
                                            templeLocationError = uiState.templeLocationError,
                                            onRequestCurrentLocation = { mode -> viewModel.requestCurrentDeviceLocation(mode) },
                                            onRefreshTempleLocation = { viewModel.refreshTempleLocation() },
                                            onCancelTempleLocationFetch = { viewModel.cancelTempleLocationFetch() },
                                            onTempleLocationPermissionDenied = { viewModel.onTempleLocationPermissionDenied(it) },
                                            onSelectTempleManualCity = { viewModel.selectTempleManualCity(it) },
                                            onClearTempleLocationPreference = { viewModel.clearTempleLocationPreference() },
                                            onApplyTempleCityToPanchangam = { viewModel.applyTempleCityToPanchangam(it) }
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
}
