package com.example

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Channel
import com.example.data.model.ChannelsData
import com.example.data.model.City
import com.example.data.model.CityData
import com.example.data.model.Festival
import com.example.data.model.Language
import com.example.data.model.MediaSampleData
import com.example.data.model.MoreDestination
import com.example.data.model.NewsItem
import com.example.data.model.PanchangData
import com.example.data.model.PanchangProvider
import com.example.data.model.RadioBrowserStation
import com.example.data.model.Rasi
import com.example.data.model.RasiData
import com.example.data.model.TabItem
import com.example.data.model.ThemeMode
import com.example.data.repository.RadioRepository
import com.example.data.repository.UserPreferences
import com.example.data.repository.UserPreferencesRepository
import com.example.services.RadioPlayerManager
import com.example.services.RadioPlayerState
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

data class AiPanditMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val timestamp: String = "ఇప్పుడే",
    val isOfflineFallback: Boolean = false,
    val isWelcome: Boolean = false,
    val sourceKind: com.example.services.PanditResponseSource = if (isOfflineFallback) {
        com.example.services.PanditResponseSource.SERVICE_UNAVAILABLE
    } else {
        com.example.services.PanditResponseSource.AI
    },
    val replyToQuestion: String? = null,
    val contextLabel: String? = null,
    val modelUsed: String? = null,
    val errorCode: String? = null,
    val isPersonalized: Boolean = false,
    val categoryLabel: String? = null
)

sealed interface KundaliUiState {
    data object Idle : KundaliUiState
    data class Loading(val profileId: String) : KundaliUiState
    data class Loaded(
        val result: com.example.astrology.kundali.JanmaKundaliResult,
        val profileId: String,
        val profileUpdatedAtMs: Long,
        val conventionVersion: String = com.example.astrology.kundali.KundaliMethodInfo.CONVENTION_VERSION,
    ) : KundaliUiState
}

sealed interface DashaUiState {
    data object Idle : DashaUiState
    data class Loading(val profileId: String) : DashaUiState
    data class Loaded(
        val result: com.example.astrology.dasha.VimshottariDashaResult,
        val profileId: String,
        val profileUpdatedAtMs: Long,
        val yearConvention: com.example.astrology.dasha.DashaYearConvention,
        val referenceDateEpochDay: Long,
        val conventionVersion: String = com.example.astrology.dasha.DashaTimeline.CONVENTION_VERSION,
    ) : DashaUiState
}

sealed interface TransitUiState {
    data object Idle : TransitUiState
    data class Loading(val referenceDateEpochDay: Long) : TransitUiState
    data class Loaded(
        val snapshot: com.example.astrology.transit.TransitSnapshot,
        val profileId: String?,
        val profileUpdatedAtMs: Long?,
        val referenceDateEpochDay: Long,
        val conventionVersion: String = com.example.astrology.transit.TransitSnapshot.CONVENTION_VERSION,
    ) : TransitUiState
}

sealed interface CompatibilityUiState {
    data object Idle : CompatibilityUiState
    data class Loading(val profileAId: String, val profileBId: String) : CompatibilityUiState
    data class Loaded(
        val result: com.example.astrology.compatibility.CompatibilityResult,
        val profileAId: String,
        val profileAUpdatedAtMs: Long,
        val profileBId: String,
        val profileBUpdatedAtMs: Long,
        val roleMode: com.example.astrology.compatibility.CompatibilityRoleMode,
        val conventionVersion: String = com.example.astrology.compatibility.CompatibilityComputationResult.CONVENTION_VERSION,
    ) : CompatibilityUiState
}

sealed interface TransitEventsUiState {
    data object Idle : TransitEventsUiState
    data class Searching(val daysForward: Int) : TransitEventsUiState
    data class Completed(
        val result: com.example.astrology.transit.TransitEventSearchResult.Completed,
        val referenceDateEpochDay: Long,
        val daysForward: Int,
    ) : TransitEventsUiState
    data object Cancelled : TransitEventsUiState
    data class Error(val messageEn: String, val messageTe: String) : TransitEventsUiState
}

data class MainUiState(
    val userPreferences: UserPreferences = UserPreferences(),
    val currentTab: TabItem = TabItem.HOME,
    val moreDestination: MoreDestination = MoreDestination.NONE,
    val onboardingStep: Int = 1,
    val panchangDate: LocalDate = LocalDate.now(),
    val panchangData: PanchangData = PanchangProvider.getPanchangForDate(LocalDate.now(), CityData.defaultCity),
    val selectedChannel: Channel = ChannelsData.enabledChannels.firstOrNull() ?: ChannelsData.allChannels.first(),
    val selectedLiveCategory: String = "ALL", // "FAVORITES", "ALL", "Devotional", "Telugu News", "National News", "Entertainment"
    /** Null until the first calculation finishes. */
    val eclipses: List<com.example.data.eclipses.Eclipse>? = null,
    val radioPlayerState: RadioPlayerState = RadioPlayerState(),
    val selectedRadioCategory: String = "POPULAR",
    val radioStations: List<RadioBrowserStation> = emptyList(),
    val isRadioLoadingStations: Boolean = false,
    val selectedNewsCategory: String = "Telugu", // "Telugu", "India", "Sports", "Devotional", "BOOKMARKS"
    val newsArticles: List<com.example.data.model.RssArticle> = emptyList(),
    val isNewsLoading: Boolean = false,
    val newsLastUpdatedFormatted: String = "",
    val newsSourceType: com.example.data.repository.NewsSourceType = com.example.data.repository.NewsSourceType.LIVE,
    val newsErrorMessage: String? = null,
    val cricketMatches: List<com.example.data.model.LiveCricketMatch> = emptyList(),
    val isCricketLoading: Boolean = false,
    val cricketMinutesAgo: Long = 0,
    val cricketMessage: String? = null,
    val readingArticle: com.example.data.model.RssArticle? = null,
    val readingNewsItem: NewsItem? = null,
    val selectedFestival: Festival? = null,
    val aiPanditMessages: List<AiPanditMessage> = emptyList(),
    val isPanditThinking: Boolean = false,
    val panditMode: com.example.services.PanditMode = com.example.services.PanditMode.GENERAL,
    val panditSelectedProfileId: String? = null,
    val panditSelectedCategory: com.example.services.PanditQuestionCategory? = null,
    val panditConsentGranted: Boolean = false,
    val panditConsentProfileId: String? = null,
    val panditAstrologySummaryLine: String? = null,
    val panditConsentPreviewLines: List<String> = emptyList(),
    val panditContextAvailability: com.example.services.AstrologyContextAvailability? = null,
    val snackbarMessage: String? = null,
    val isShareSheetVisible: Boolean = false,
    val shareTargetDate: LocalDate = LocalDate.now(),
    val devotionalUserState: com.example.data.repository.DevotionalUserState = com.example.data.repository.DevotionalUserState(),
    val selectedDevotionalId: String? = null,
    val poojaCompanionState: com.example.data.repository.PoojaCompanionState = com.example.data.repository.PoojaCompanionState(),
    val selectedPoojaId: String? = null,
    val startPoojaInGuidedMode: Boolean = false,
    val familyAndEventsState: com.example.data.repository.FamilyAndEventsState = com.example.data.repository.FamilyAndEventsState(),
    val birthProfilesState: com.example.astrology.birthprofile.BirthProfilesState = com.example.astrology.birthprofile.BirthProfilesState(),
    val kundaliUiState: KundaliUiState = KundaliUiState.Idle,
    val dashaUiState: DashaUiState = DashaUiState.Idle,
    val dashaYearConvention: com.example.astrology.dasha.DashaYearConvention = com.example.astrology.dasha.DashaYearConvention.MEAN_JULIAN_365_25,
    val transitReferenceDate: LocalDate = LocalDate.now(),
    val transitUiState: TransitUiState = TransitUiState.Idle,
    val transitEventsUiState: TransitEventsUiState = TransitEventsUiState.Idle,
    val compatibilityUiState: CompatibilityUiState = CompatibilityUiState.Idle,
    val compatibilityPersonAId: String? = null,
    val compatibilityPersonBId: String? = null,
    val compatibilityRoleMode: com.example.astrology.compatibility.CompatibilityRoleMode =
        com.example.astrology.compatibility.CompatibilityRoleMode.SHOW_BOTH_ORDERINGS,
    val compatibilityIncludeRegional: Boolean = true,
    val compatibilityIncludeKuja: Boolean = true,
    val reminderCenterState: com.example.data.repository.ReminderCenterState = com.example.data.repository.ReminderCenterState(),
    val homeDashboardConfig: com.example.data.phase4c.HomeDashboardConfig = com.example.data.phase4c.HomeDashboardConfig.default(),
    val panchangInitialViewMode: Int = 0,
    val templeUserState: com.example.data.temple.TempleUserState = com.example.data.temple.TempleUserState(),
    val pilgrimagePlannerState: com.example.data.temple.PilgrimagePlannerState = com.example.data.temple.PilgrimagePlannerState(),
    val selectedTempleId: String? = null,
    // Phase 5A.3-C: In-memory foreground origin kept strictly separate from Panchangam city
    val templeOrigin: com.example.location.TempleDiscoveryOrigin = com.example.location.TempleDiscoveryOrigin.ManualCity(CityData.defaultCity),
    val isFetchingTempleLocation: Boolean = false,
    val templeLocationError: com.example.location.LocationFailureReason? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    init {
        com.example.data.repository.SupabaseSessionProvider.init(application)
    }

    private val repository = UserPreferencesRepository(application)
    private val devotionalRepository = com.example.data.repository.DevotionalPreferencesRepository(application)
    private val poojaRepository = com.example.data.repository.PoojaCompanionRepository(application)
    private val familyRepository = com.example.data.repository.FamilyAndEventsRepository(application)
    private val birthProfilesRepository = com.example.astrology.birthprofile.BirthProfilesRepository.create(application)
    private val janmaKundaliEngine = com.example.astrology.kundali.JanmaKundaliEngine()
    private val dashaEvaluator = com.example.astrology.dasha.DashaUncertaintyEvaluator()
    private val transitEngine = com.example.astrology.transit.PlanetaryTransitEngine()
    private val compatibilityEngine = com.example.astrology.compatibility.CompatibilityEngine()
    private var kundaliComputeJob: kotlinx.coroutines.Job? = null
    private var dashaComputeJob: kotlinx.coroutines.Job? = null
    private var transitComputeJob: kotlinx.coroutines.Job? = null
    private var transitSearchJob: kotlinx.coroutines.Job? = null
    private var compatibilityComputeJob: kotlinx.coroutines.Job? = null
    // Ephemeral in-memory only — personalized AI conversations are NOT persisted by default.
    private val panditConversationsByKey = mutableMapOf<String, List<AiPanditMessage>>()
    private var cachedPanditAstrologyContext: Pair<String, com.example.services.PanditAstrologyContext>? = null
    private val reminderCenterRepository = com.example.data.repository.ReminderCenterRepository(application)
    private val unregisterLocalDataCleared: () -> Unit = com.example.data.repository.AccountDeletionRepository.registerOnLocalDataCleared {
        birthProfilesRepository.notifyExternalWipeCompleted()
        familyRepository.clearAllLocalData()
        invalidateKundali()
    }
    private val dashboardRepository = com.example.data.repository.HomeDashboardRepository(application)
    private val templeUserRepository = com.example.data.repository.TempleUserRepository(application)
    private val pilgrimagePlannerRepository = com.example.data.repository.PilgrimagePlannerRepository(application)
    val calendarPanchangCache = com.example.data.phase4c.CalendarPanchangCache()
    private val radioRepository = RadioRepository()
    private val radioPlayerManager = RadioPlayerManager(application)
    private val newsRepository = com.example.data.repository.NewsRepository(application)
    private val cricketRepository = com.example.data.repository.CricketRepository(application)
    private val notificationScheduler = com.example.services.LocalNotificationScheduler(application)
    private val aiPanditService = com.example.services.AiPanditService()
    private var panditRequestJob: kotlinx.coroutines.Job? = null
    private val locationProvider: com.example.location.LocationProvider = com.example.location.AndroidLocationProvider(application)
    private val templeLocationCoordinator = com.example.location.TempleLocationCoordinator(locationProvider)
    private var templeLocationJob: kotlinx.coroutines.Job? = null

    private val initialPrefs = repository.userPreferences.value
    private val initialTempleCity = initialPrefs.templeOriginCityId?.let(CityData::getById) ?: initialPrefs.selectedCity
    private val _uiState = MutableStateFlow(
        MainUiState(
            userPreferences = initialPrefs,
            panchangData = PanchangProvider.getPanchangForDate(LocalDate.now(), initialPrefs.selectedCity),
            templeOrigin = com.example.location.TempleDiscoveryOrigin.ManualCity(initialTempleCity)
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val widgetRefreshRequests = MutableStateFlow(0)
    private val eclipseRefreshRequests = MutableStateFlow(0)

    init {
        observeWidgetData()
        observeEclipses()
        observeMorningReminderSchedule()
        observeAdditionalNotificationSchedules()
        observeRahuAndFestivalReminders()

        // Collect user preferences
        viewModelScope.launch {
            repository.userPreferences.collect { prefs ->
                val panchang = PanchangProvider.getPanchangForDate(_uiState.value.panchangDate, prefs.selectedCity)
                _uiState.value = _uiState.value.copy(
                    userPreferences = prefs,
                    panchangData = panchang
                )
            }
        }

        // Collect radio player state
        viewModelScope.launch {
            radioPlayerManager.playerState.collect { pState ->
                _uiState.value = _uiState.value.copy(radioPlayerState = pState)
            }
        }

        // Collect devotional preferences & reading history
        viewModelScope.launch {
            devotionalRepository.state.collect { dState ->
                _uiState.value = _uiState.value.copy(devotionalUserState = dState)
            }
        }

        // Collect Phase 4B Pooja, Samagri, Session, and opt-in reminder state
        viewModelScope.launch {
            poojaRepository.state.collect { pState ->
                _uiState.value = _uiState.value.copy(poojaCompanionState = pState)
            }
        }

        observePhase4BReminders()

        // Collect Phase 4C Family Profiles, Personal Events, Reminder Center & Home Dashboard Config
        viewModelScope.launch {
            familyRepository.state.collect { fState ->
                _uiState.value = _uiState.value.copy(familyAndEventsState = fState)
            }
        }
        viewModelScope.launch {
            birthProfilesRepository.state.collect { bState ->
                val currentKundali = _uiState.value.kundaliUiState
                val matchedProfile = when (currentKundali) {
                    is KundaliUiState.Loaded -> bState.profiles.firstOrNull { it.id == currentKundali.profileId }
                    is KundaliUiState.Loading -> bState.profiles.firstOrNull { it.id == currentKundali.profileId }
                    KundaliUiState.Idle -> null
                }
                val isStale = when (currentKundali) {
                    is KundaliUiState.Loaded -> matchedProfile == null ||
                        matchedProfile.updatedAtMs != currentKundali.profileUpdatedAtMs ||
                        currentKundali.conventionVersion != com.example.astrology.kundali.KundaliMethodInfo.CONVENTION_VERSION ||
                        bState.hasLockedEncryptedData
                    is KundaliUiState.Loading -> matchedProfile == null || bState.hasLockedEncryptedData
                    KundaliUiState.Idle -> false
                }
                val currentDasha = _uiState.value.dashaUiState
                val matchedDashaProfile = when (currentDasha) {
                    is DashaUiState.Loaded -> bState.profiles.firstOrNull { it.id == currentDasha.profileId }
                    is DashaUiState.Loading -> bState.profiles.firstOrNull { it.id == currentDasha.profileId }
                    DashaUiState.Idle -> null
                }
                val isDashaStale = when (currentDasha) {
                    is DashaUiState.Loaded -> matchedDashaProfile == null ||
                        matchedDashaProfile.updatedAtMs != currentDasha.profileUpdatedAtMs ||
                        currentDasha.yearConvention != _uiState.value.dashaYearConvention ||
                        currentDasha.conventionVersion != com.example.astrology.dasha.DashaTimeline.CONVENTION_VERSION ||
                        bState.hasLockedEncryptedData
                    is DashaUiState.Loading -> matchedDashaProfile == null || bState.hasLockedEncryptedData
                    DashaUiState.Idle -> false
                }
                _uiState.value = _uiState.value.copy(
                    birthProfilesState = bState,
                    kundaliUiState = if (isStale) KundaliUiState.Idle else currentKundali,
                    dashaUiState = if (isDashaStale) DashaUiState.Idle else currentDasha,
                )
                if (isStale) {
                    kundaliComputeJob?.cancel()
                    dashaComputeJob?.cancel()
                    transitComputeJob?.cancel()
                    if (_uiState.value.moreDestination == MoreDestination.JANMA_KUNDALI &&
                        matchedProfile != null &&
                        !bState.hasLockedEncryptedData
                    ) {
                        computeKundaliForProfile(matchedProfile)
                    } else if (bState.hasLockedEncryptedData) {
                        invalidateKundali()
                    }
                } else if (isDashaStale) {
                    dashaComputeJob?.cancel()
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            birthProfilesRepository.retryLoadAsync()
        }
        viewModelScope.launch {
            reminderCenterRepository.state.collect { rState ->
                _uiState.value = _uiState.value.copy(reminderCenterState = rState)
            }
        }
        viewModelScope.launch {
            dashboardRepository.config.collect { cfg ->
                _uiState.value = _uiState.value.copy(homeDashboardConfig = cfg)
            }
        }
        observePhase4CReminders()

        // Collect Phase 4D Temple Directory & Pilgrimage Planner local-only state
        viewModelScope.launch {
            templeUserRepository.state.collect { tState ->
                _uiState.value = _uiState.value.copy(templeUserState = tState)
            }
        }
        viewModelScope.launch {
            pilgrimagePlannerRepository.state.collect { pState ->
                _uiState.value = _uiState.value.copy(pilgrimagePlannerState = pState)
            }
        }
        // Phase 5A.3-C: Sync non-coordinate initial temple origin (NO permission prompt on startup)
        templeLocationCoordinator.initializeFromPreferences(
            templeOriginCityId = initialPrefs.templeOriginCityId,
            panchangCity = initialPrefs.selectedCity
        )
        viewModelScope.launch {
            templeLocationCoordinator.state.collect { locState ->
                _uiState.update {
                    it.copy(
                        templeOrigin = locState.origin,
                        isFetchingTempleLocation = locState.isFetching,
                        templeLocationError = locState.lastError
                    )
                }
            }
        }

        // Load initial radio stations
        loadRadioStations("POPULAR")

        // Load initial news and cricket matches
        loadNews("Telugu", forceRefresh = false)
        loadCricketMatches(forceRefresh = false)

        initializeAiPandit()
    }

    /** Re-saves the widget's Panchang; called each time the app comes to the foreground. */
    fun refreshWidgetData() {
        widgetRefreshRequests.update { it + 1 }
    }

    private fun observeWidgetData() {
        // Saves on launch, on every refresh request, and when the language or city changes.
        viewModelScope.launch {
            combine(
                repository.userPreferences.map { it.language to it.selectedCity }.distinctUntilChanged(),
                widgetRefreshRequests
            ) { selection, _ -> selection }
                .collectLatest { (language, city) ->
                    withContext(Dispatchers.Default) {
                        WidgetUpdater.saveAndRefresh(getApplication<Application>(), language, city)
                    }
                }
        }

        viewModelScope.launch {
            while (true) {
                val now = LocalDateTime.now()
                val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay()
                delay(Duration.between(now, nextMidnight).toMillis() + 1_000)
                refreshWidgetData()
            }
        }
    }

    /** Recalculates eclipses and resets their reminders; called each time the app comes to the foreground. */
    fun refreshEclipses() {
        eclipseRefreshRequests.update { it + 1 }
    }

    private fun observeEclipses() {
        viewModelScope.launch {
            combine(
                repository.userPreferences
                    .map { Triple(it.selectedCity, it.language, it.notificationsEnabled) }
                    .distinctUntilChanged(),
                eclipseRefreshRequests
            ) { settings, _ -> settings }
                .collectLatest { (city, language, notificationsEnabled) ->
                    val eclipses = withContext(Dispatchers.Default) {
                        com.example.data.eclipses.EclipseCalculator.upcoming(
                            java.time.Instant.now(), city.latitude, city.longitude
                        )
                    }
                    _uiState.value = _uiState.value.copy(eclipses = eclipses)
                    com.example.services.EclipseReminders.schedule(
                        getApplication<Application>(), eclipses, language, notificationsEnabled
                    )
                }
        }
    }

    private fun observeMorningReminderSchedule() {
        viewModelScope.launch {
            repository.userPreferences
                .map { Triple(it.notificationsEnabled, it.morningNotificationEnabled, it.morningNotificationTime) }
                .distinctUntilChanged()
                .collectLatest { (notificationsEnabled, morningEnabled, morningTime) ->
                    com.example.services.DailyMorningReminderScheduler.syncSchedule(
                        context = getApplication<Application>(),
                        notificationsEnabled = notificationsEnabled,
                        morningEnabled = morningEnabled,
                        timeStr = morningTime
                    )
                }
        }
    }

    private fun observeAdditionalNotificationSchedules() {
        viewModelScope.launch {
            repository.userPreferences
                .map { Triple(it.notificationsEnabled, it.dailyHoroscopeNotificationEnabled, it.dailyHoroscopeNotificationTime) }
                .distinctUntilChanged()
                .collectLatest { (notificationsEnabled, horoscopeEnabled, horoscopeTime) ->
                    com.example.services.DailyHoroscopeReminderScheduler.syncSchedule(
                        context = getApplication<Application>(),
                        notificationsEnabled = notificationsEnabled,
                        horoscopeEnabled = horoscopeEnabled,
                        timeStr = horoscopeTime
                    )
                }
        }

        viewModelScope.launch {
            repository.userPreferences
                .map { Triple(it.notificationsEnabled, it.dailyNewsDigestEnabled, it.dailyNewsDigestTime) }
                .distinctUntilChanged()
                .collectLatest { (notificationsEnabled, newsEnabled, newsTime) ->
                    com.example.services.DailyNewsDigestScheduler.syncSchedule(
                        context = getApplication<Application>(),
                        notificationsEnabled = notificationsEnabled,
                        newsDigestEnabled = newsEnabled,
                        timeStr = newsTime
                    )
                }
        }

        viewModelScope.launch {
            repository.userPreferences
                .map {
                    listOf(
                        it.notificationsEnabled,
                        it.cricketMatchDayEnabled,
                        it.cricketPreMatchEnabled,
                        it.cricketMatchStartEnabled,
                        it.cricketMatchResultEnabled
                    )
                }
                .distinctUntilChanged()
                .collectLatest {
                    com.example.services.IndiaCricketReminderScheduler.syncSchedule(
                        context = getApplication<Application>(),
                        prefs = repository.userPreferences.value
                    )
                }
        }
    }

    private fun observeRahuAndFestivalReminders() {
        viewModelScope.launch {
            repository.userPreferences
                .map { Triple(it.notificationsEnabled, it.rahuKalamReminderEnabled, it.selectedCity) }
                .distinctUntilChanged()
                .collectLatest { (notificationsEnabled, rahuEnabled, city) ->
                    com.example.services.RahuKalamReminderScheduler.syncSchedule(
                        context = getApplication<Application>(),
                        notificationsEnabled = notificationsEnabled,
                        rahuEnabled = rahuEnabled,
                        city = city
                    )
                }
        }

        viewModelScope.launch {
            combine(
                repository.userPreferences.map { it.notificationsEnabled to it.festivalReminderEnabled }.distinctUntilChanged(),
                repository.userPreferences.map { it.selectedCity.id }.distinctUntilChanged()
            ) { (notificationsEnabled, festivalEnabled), cityId ->
                Triple(notificationsEnabled, festivalEnabled, cityId)
            }.collectLatest { (notificationsEnabled, festivalEnabled, cityId) ->
                com.example.services.FestivalReminderScheduler.syncSchedule(
                    context = getApplication<Application>(),
                    notificationsEnabled = notificationsEnabled,
                    festivalEnabled = festivalEnabled,
                    cityId = cityId
                )
            }
        }
    }

    private fun observePhase4BReminders() {
        viewModelScope.launch {
            combine(
                repository.userPreferences.map { it.notificationsEnabled to it.selectedCity.id }.distinctUntilChanged(),
                poojaRepository.state.map { it.reminders }.distinctUntilChanged()
            ) { (notificationsEnabled, cityId), rem -> Triple(notificationsEnabled, cityId, rem) }
                .collectLatest { (notificationsEnabled, cityId, rem) ->
                    com.example.services.Phase4BReminderScheduler.syncSchedule(
                        context = getApplication<Application>(),
                        notificationsEnabled = notificationsEnabled,
                        reminders = rem,
                        cityId = cityId
                    )
                }
        }
    }

    private fun observePhase4CReminders() {
        viewModelScope.launch {
            combine(
                repository.userPreferences.map { it.notificationsEnabled to it.selectedCity.id }.distinctUntilChanged(),
                reminderCenterRepository.state.map {
                    Triple(it.personalEventRemindersEnabled, it.personalEventReminderTime, it.subscribedFestivalBaseIds)
                }.distinctUntilChanged(),
                familyRepository.state.map { it.events }.distinctUntilChanged()
            ) { (notificationsEnabled, cityId), (personalEnabled, remTime, subIds), events ->
                listOf(notificationsEnabled, cityId, personalEnabled, remTime, subIds, events)
            }.collectLatest { values ->
                val notificationsEnabled = values[0] as Boolean
                val cityId = values[1] as String
                val personalEnabled = values[2] as Boolean
                val remTime = values[3] as String
                @Suppress("UNCHECKED_CAST")
                val subIds = values[4] as Set<String>
                @Suppress("UNCHECKED_CAST")
                val events = values[5] as List<com.example.data.phase4c.PersonalEvent>
                com.example.services.Phase4CReminderScheduler.syncSchedule(
                    context = getApplication<Application>(),
                    notificationsEnabled = notificationsEnabled,
                    personalEventsEnabled = personalEnabled,
                    reminderTime = remTime,
                    events = events,
                    subscribedFestivalIds = subIds,
                    cityId = cityId
                )
            }
        }
    }

    private fun panditConversationKey(mode: com.example.services.PanditMode, profileId: String?): String =
        "${mode.wireValue}:${if (mode == com.example.services.PanditMode.GENERAL) "general" else (profileId ?: "none")}"

    private fun welcomeMessageFor(
        mode: com.example.services.PanditMode,
        language: Language,
    ): AiPanditMessage {
        val isTelugu = language == Language.TELUGU
        val text = when (mode) {
            com.example.services.PanditMode.GENERAL -> if (isTelugu) {
                "నమస్కారం! నేను మీ శుభోదయ AI వేద పండితుడిని. వేదాలు, భగవద్గీత, పండుగలు, పూజా విధానాలు, వ్రతాలు, శ్లోకాలు, దేవాలయ చరిత్ర, మరియు నేటి పంచాంగం గురించి తెలుగు, ఇంగ్లీష్ లేదా రోమన్ తెలుగులో అడగవచ్చు."
            } else {
                "Namaste! I am your Shubhodayam AI Vedic Pandit. Ask me naturally in English, Telugu, or Roman Telugu about Vedas, Bhagavad Gita, festivals, pooja procedures, vrathams, slokas, temple history, or today's Panchangam."
            }
            com.example.services.PanditMode.PERSONALIZED_ASTROLOGY -> if (isTelugu) {
                "వ్యక్తిగత జ్యోతిష్య మోడ్ సిద్ధంగా ఉంది. మీరు సమ్మతి ఇచ్చిన తర్వాతే మీ జాతక సారాంశం (పేరు, పుట్టిన తేదీ/సమయం, GPS లేకుండా) పంపబడుతుంది."
            } else {
                "Personalized Astrology mode is active. Only structured calculated chart fields (never your name, DOB, birth time, or coordinates) are shared after your opt-in consent."
            }
            com.example.services.PanditMode.DAILY_PERSONAL_GUIDANCE -> if (isTelugu) {
                "దైనందిన వ్యక్తిగత మార్గదర్శన మోడ్ సిద్ధంగా ఉంది. నేటి పంచాంగం మరియు మీ స్థిర జ్యోతిష్య వివరాల ఆధారంగా శాంతమైన మార్గదర్శనం పొందండి."
            } else {
                "Daily Personal Guidance mode is active. Ask for calm, grounded daily reflection using today's Panchangam and your calculated horoscope summary."
            }
        }
        return AiPanditMessage(
            isUser = false,
            text = text,
            timestamp = "",
            isWelcome = true,
            sourceKind = if (mode == com.example.services.PanditMode.GENERAL) {
                com.example.services.PanditResponseSource.AI
            } else {
                com.example.services.PanditResponseSource.OFFLINE_CURATED_GUIDANCE
            },
            isPersonalized = mode != com.example.services.PanditMode.GENERAL,
        )
    }

    private fun initializeAiPandit() {
        panditRequestJob?.cancel()
        panditRequestJob = null
        val state = _uiState.value
        val mode = state.panditMode
        val welcome = welcomeMessageFor(mode, state.userPreferences.language)
        val key = panditConversationKey(mode, state.panditSelectedProfileId)
        panditConversationsByKey[key] = listOf(welcome)
        _uiState.value = state.copy(
            isPanditThinking = false,
            aiPanditMessages = listOf(welcome)
        )
    }

    fun clearAiPanditConversation() {
        initializeAiPandit()
    }

    fun clearAllPanditConversations() {
        panditRequestJob?.cancel()
        panditRequestJob = null
        panditConversationsByKey.clear()
        cachedPanditAstrologyContext = null
        val language = _uiState.value.userPreferences.language
        val welcome = welcomeMessageFor(com.example.services.PanditMode.GENERAL, language)
        panditConversationsByKey[panditConversationKey(com.example.services.PanditMode.GENERAL, null)] = listOf(welcome)
        _uiState.update {
            it.copy(
                panditMode = com.example.services.PanditMode.GENERAL,
                panditConsentGranted = false,
                panditConsentProfileId = null,
                panditAstrologySummaryLine = null,
                panditConsentPreviewLines = emptyList(),
                panditContextAvailability = null,
                aiPanditMessages = listOf(welcome),
                isPanditThinking = false,
            )
        }
    }

    fun cancelAiPanditRequest() {
        panditRequestJob?.cancel()
        panditRequestJob = null
        _uiState.update { it.copy(isPanditThinking = false) }
    }

    fun setPanditMode(newMode: com.example.services.PanditMode) {
        val snapshot = _uiState.value
        if (snapshot.panditMode == newMode) return
        // Persist current conversation in ephemeral map before switching.
        val oldKey = panditConversationKey(snapshot.panditMode, snapshot.panditSelectedProfileId)
        panditConversationsByKey[oldKey] = snapshot.aiPanditMessages
        panditRequestJob?.cancel()
        panditRequestJob = null

        val targetProfileId = snapshot.panditSelectedProfileId
            ?: snapshot.birthProfilesState.activeProfileId
            ?: snapshot.birthProfilesState.profiles.firstOrNull()?.id

        val newKey = panditConversationKey(newMode, targetProfileId)
        val restored = panditConversationsByKey[newKey]
            ?: listOf(welcomeMessageFor(newMode, snapshot.userPreferences.language))

        _uiState.update {
            it.copy(
                panditMode = newMode,
                panditSelectedProfileId = targetProfileId,
                aiPanditMessages = restored,
                isPanditThinking = false,
            )
        }
        if (newMode != com.example.services.PanditMode.GENERAL && targetProfileId != null) {
            refreshPanditAstrologyContext(targetProfileId)
        }
    }

    fun selectPanditProfile(profileId: String) {
        val snapshot = _uiState.value
        if (snapshot.panditSelectedProfileId == profileId && cachedPanditAstrologyContext?.first == profileId) return
        // Isolate conversations and cancel in-flight requests on profile switch.
        val oldKey = panditConversationKey(snapshot.panditMode, snapshot.panditSelectedProfileId)
        panditConversationsByKey[oldKey] = snapshot.aiPanditMessages
        panditRequestJob?.cancel()
        panditRequestJob = null
        cachedPanditAstrologyContext = null

        val consentStillValid = snapshot.panditConsentGranted && snapshot.panditConsentProfileId == profileId
        val newKey = panditConversationKey(snapshot.panditMode, profileId)
        val restored = if (snapshot.panditMode == com.example.services.PanditMode.GENERAL) {
            snapshot.aiPanditMessages
        } else {
            panditConversationsByKey[newKey]
                ?: listOf(welcomeMessageFor(snapshot.panditMode, snapshot.userPreferences.language))
        }

        _uiState.update {
            it.copy(
                panditSelectedProfileId = profileId,
                panditConsentGranted = consentStillValid,
                panditConsentProfileId = if (consentStillValid) profileId else null,
                panditAstrologySummaryLine = null,
                panditConsentPreviewLines = emptyList(),
                panditContextAvailability = null,
                aiPanditMessages = restored,
                isPanditThinking = false,
            )
        }
        refreshPanditAstrologyContext(profileId)
    }

    fun selectPanditCategory(category: com.example.services.PanditQuestionCategory?) {
        _uiState.update { it.copy(panditSelectedCategory = category) }
    }

    fun refreshPanditAstrologyContext(profileId: String? = null) {
        val state = _uiState.value
        val targetId = profileId
            ?: state.panditSelectedProfileId
            ?: state.birthProfilesState.activeProfileId
            ?: state.birthProfilesState.profiles.firstOrNull()?.id
            ?: run {
                cachedPanditAstrologyContext = null
                _uiState.update {
                    it.copy(
                        panditAstrologySummaryLine = null,
                        panditConsentPreviewLines = emptyList(),
                        panditContextAvailability = com.example.services.AstrologyContextAvailability.UNAVAILABLE,
                    )
                }
                return
            }
        val profile = state.birthProfilesState.profiles.firstOrNull { it.id == targetId } ?: return
        val language = state.userPreferences.language
        viewModelScope.launch {
            val ctx = withContext(Dispatchers.Default) {
                com.example.services.PanditAstrologyContext.buildFromProfile(
                    profile = profile,
                    referenceInstantUtc = java.time.Instant.now(),
                    yearConvention = _uiState.value.dashaYearConvention,
                    kundaliEngine = janmaKundaliEngine,
                    dashaEvaluator = dashaEvaluator,
                    transitEngine = transitEngine,
                )
            }
            if (_uiState.value.panditSelectedProfileId == targetId || _uiState.value.panditSelectedProfileId == null) {
                cachedPanditAstrologyContext = targetId to ctx
                _uiState.update {
                    it.copy(
                        panditSelectedProfileId = targetId,
                        panditAstrologySummaryLine = ctx.toCompactBadgeLine(language),
                        panditConsentPreviewLines = ctx.toPreviewLines(language),
                        panditContextAvailability = ctx.availabilityStatus,
                    )
                }
            }
        }
    }

    fun grantPersonalizedPanditConsent(targetMode: com.example.services.PanditMode = com.example.services.PanditMode.PERSONALIZED_ASTROLOGY) {
        val state = _uiState.value
        val targetProfileId = state.panditSelectedProfileId
            ?: state.birthProfilesState.activeProfileId
            ?: state.birthProfilesState.profiles.firstOrNull()?.id
            ?: return
        _uiState.update {
            it.copy(
                panditConsentGranted = true,
                panditConsentProfileId = targetProfileId,
                panditSelectedProfileId = targetProfileId,
            )
        }
        setPanditMode(targetMode)
    }

    fun revokePersonalizedPanditConsent() {
        clearAllPanditConversations()
    }

    fun setLanguage(language: Language) {
        repository.setLanguage(language)
    }

    fun toggleLanguage() {
        val next = if (_uiState.value.userPreferences.language == Language.TELUGU) Language.ENGLISH else Language.TELUGU
        repository.setLanguage(next)
    }

    fun setCity(city: City) {
        calendarPanchangCache.invalidateAll()
        repository.setCity(city)
        val panchang = PanchangProvider.getPanchangForDate(_uiState.value.panchangDate, city)
        _uiState.value = _uiState.value.copy(panchangData = panchang)
        templeLocationCoordinator.onPanchangCityChanged(
            city = city,
            hasExplicitTempleCityOverride = repository.userPreferences.value.templeOriginCityId != null
        )
    }

    fun setRasi(rasi: Rasi) {
        repository.setRasi(rasi)
    }

    fun setThemeMode(themeMode: ThemeMode) {
        repository.setThemeMode(themeMode)
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        repository.setNotificationsEnabled(enabled)
    }

    fun setMorningNotificationEnabled(enabled: Boolean) {
        repository.setMorningNotificationEnabled(enabled)
    }

    fun setMorningNotificationTime(time: String) {
        repository.setMorningNotificationTime(time)
    }

    fun setRahuKalamReminderEnabled(enabled: Boolean) {
        repository.setRahuKalamReminderEnabled(enabled)
    }

    fun setFestivalReminderEnabled(enabled: Boolean) {
        repository.setFestivalReminderEnabled(enabled)
    }

    fun setDailyHoroscopeNotificationEnabled(enabled: Boolean) {
        repository.setDailyHoroscopeNotificationEnabled(enabled)
    }

    fun setDailyHoroscopeNotificationTime(time: String) {
        repository.setDailyHoroscopeNotificationTime(time)
    }

    fun setDailyNewsDigestEnabled(enabled: Boolean) {
        repository.setDailyNewsDigestEnabled(enabled)
    }

    fun setDailyNewsDigestTime(time: String) {
        repository.setDailyNewsDigestTime(time)
    }

    fun setCricketMatchDayEnabled(enabled: Boolean) {
        repository.setCricketMatchDayEnabled(enabled)
    }

    fun setCricketPreMatchEnabled(enabled: Boolean) {
        repository.setCricketPreMatchEnabled(enabled)
    }

    fun setCricketMatchStartEnabled(enabled: Boolean) {
        repository.setCricketMatchStartEnabled(enabled)
    }

    fun setCricketMatchResultEnabled(enabled: Boolean) {
        repository.setCricketMatchResultEnabled(enabled)
    }

    fun triggerTestNotification(type: String): Boolean {
        val state = _uiState.value
        val verifiedArticles = if (type == "NEWS" &&
            state.newsSourceType != com.example.data.repository.NewsSourceType.SAMPLE_FALLBACK
        ) {
            state.newsArticles.take(3)
        } else {
            emptyList()
        }
        val verifiedIndiaMatch = if (type == "CRICKET") {
            val cached = cricketRepository.getCachedMatchesSnapshot()
            cached?.first?.firstOrNull {
                com.example.services.IndiaCricketAlertPolicy.isVerifiedIndiaInternationalMatch(it)
            }
        } else {
            null
        }
        val posted = notificationScheduler.triggerTestNotification(
            type = type,
            prefs = state.userPreferences,
            panchang = state.panchangData,
            recentArticles = verifiedArticles,
            verifiedMatch = verifiedIndiaMatch
        )
        reminderCenterRepository.recordExecution(
            com.example.data.phase4c.ReminderExecutionRecord(
                type = "TEST_$type",
                targetDate = LocalDate.now().toString(),
                status = if (posted) com.example.data.phase4c.NotificationDeliveryStatus.POSTED
                else com.example.data.phase4c.NotificationDeliveryStatus.SKIPPED_PERMISSION,
                summary = if (posted) "Manual test posted" else "OS permission denied or no event"
            )
        )
        return posted
    }

    fun handleNotificationDestination(destination: String?, eventDateIso: String? = null) {
        when (destination) {
            com.example.services.LocalNotificationScheduler.DEST_PANCHANG -> {
                _uiState.value = _uiState.value.copy(panchangInitialViewMode = 0)
                selectTab(TabItem.PANCHANG)
            }
            com.example.services.LocalNotificationScheduler.DEST_CALENDAR -> {
                val parsed = eventDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                if (parsed != null) selectPanchangDate(parsed)
                _uiState.value = _uiState.value.copy(panchangInitialViewMode = 1)
                selectTab(TabItem.PANCHANG)
            }
            com.example.services.LocalNotificationScheduler.DEST_HOROSCOPE -> {
                selectTab(TabItem.MORE)
                navigateToMoreDestination(MoreDestination.HOROSCOPE)
            }
            com.example.services.LocalNotificationScheduler.DEST_NEWS -> {
                selectTab(TabItem.NEWS)
            }
            com.example.services.LocalNotificationScheduler.DEST_CRICKET -> {
                selectTab(TabItem.MORE)
                navigateToMoreDestination(MoreDestination.CRICKET)
            }
            com.example.services.LocalNotificationScheduler.DEST_FESTIVALS -> {
                selectTab(TabItem.MORE)
                navigateToMoreDestination(MoreDestination.FESTIVALS)
            }
            com.example.services.LocalNotificationScheduler.DEST_GRAHANAM -> {
                selectTab(TabItem.MORE)
                navigateToMoreDestination(MoreDestination.GRAHANAM)
            }
            com.example.services.LocalNotificationScheduler.DEST_POOJA -> {
                openPoojaHub()
            }
            com.example.services.LocalNotificationScheduler.DEST_VRATHAMS -> {
                openVrathams()
            }
            com.example.services.LocalNotificationScheduler.DEST_FAMILY -> {
                selectTab(TabItem.MORE)
                navigateToMoreDestination(MoreDestination.MY_FAMILY)
            }
            com.example.services.LocalNotificationScheduler.DEST_REMINDERS -> {
                selectTab(TabItem.MORE)
                navigateToMoreDestination(MoreDestination.REMINDERS)
            }
        }
    }

    // --- Phase 4C Family Profiles, Personal Events, Reminder Center & Home Dashboard ---
    fun saveFamilyProfile(profile: com.example.data.phase4c.FamilyProfile) {
        familyRepository.upsertProfile(profile)
    }

    fun deleteFamilyProfile(profileId: String) {
        familyRepository.deleteProfile(profileId)
        viewModelScope.launch(Dispatchers.IO) {
            birthProfilesRepository.unlinkFamilyProfileAsync(profileId)
        }
    }

    fun selectActiveFamilyProfile(profileId: String) {
        familyRepository.selectActiveProfile(profileId)
    }

    // --- Phase 5B.2-C Hardened Encrypted Local Birth Profiles & Janma Kundali ---
    fun saveBirthProfile(
        profile: com.example.astrology.birthprofile.BirthProfile,
        onResult: (com.example.astrology.birthprofile.SaveBirthProfileResult) -> Unit = {},
    ) {
        viewModelScope.launch {
            val result = birthProfilesRepository.upsertProfileAsync(profile)
            onResult(result)
            if (result is com.example.astrology.birthprofile.SaveBirthProfileResult.Saved &&
                _uiState.value.moreDestination == MoreDestination.JANMA_KUNDALI
            ) {
                val activeId = _uiState.value.birthProfilesState.activeProfileId
                if (activeId == result.profile.id) {
                    computeKundaliForProfile(result.profile)
                }
            }
        }
    }

    fun deleteBirthProfile(profileId: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = birthProfilesRepository.deleteProfileAsync(profileId)
            onResult(ok)
        }
    }

    fun selectActiveBirthProfile(profileId: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = birthProfilesRepository.selectActiveProfileAsync(profileId)
            onResult(ok)
            if (ok && _uiState.value.moreDestination == MoreDestination.JANMA_KUNDALI) {
                _uiState.value.birthProfilesState.profiles.firstOrNull { it.id == profileId }?.let {
                    computeKundaliForProfile(it)
                }
            }
        }
    }

    fun clearAllBirthProfiles(onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = birthProfilesRepository.clearAllProfilesAsync()
            if (ok) invalidateKundali()
            onResult(ok)
        }
    }

    fun retryLoadBirthProfiles() {
        viewModelScope.launch(Dispatchers.IO) {
            birthProfilesRepository.retryLoadAsync()
        }
    }

    fun resetLockedBirthProfileStorage(userConfirmed: Boolean, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = birthProfilesRepository.resetLockedStorageAsync(userConfirmed)
            if (ok) invalidateKundali()
            onResult(ok)
        }
    }

    fun clearBirthProfileErrorBanner() {
        birthProfilesRepository.clearErrorBanner()
    }

    fun evaluateBirthProfileReadiness(
        profile: com.example.astrology.birthprofile.BirthProfile
    ): com.example.astrology.birthprofile.CalculationReadiness =
        birthProfilesRepository.evaluateReadiness(profile)

    fun openKundaliForProfile(profileId: String? = null) {
        val bState = _uiState.value.birthProfilesState
        val target = profileId?.let { id -> bState.profiles.firstOrNull { it.id == id } }
            ?: bState.activeProfile
            ?: bState.profiles.firstOrNull()
        selectTab(TabItem.MORE)
        navigateToMoreDestination(MoreDestination.JANMA_KUNDALI)
        if (target != null && !bState.hasLockedEncryptedData) {
            if (target.id != bState.activeProfileId) {
                viewModelScope.launch {
                    birthProfilesRepository.selectActiveProfileAsync(target.id)
                }
            }
            computeKundaliForProfile(target)
        } else {
            invalidateKundali()
        }
    }

    fun computeKundaliForProfile(profile: com.example.astrology.birthprofile.BirthProfile) {
        kundaliComputeJob?.cancel()
        val requestProfileId = profile.id
        val requestUpdatedAt = profile.updatedAtMs
        _uiState.value = _uiState.value.copy(
            kundaliUiState = KundaliUiState.Loading(profileId = requestProfileId),
        )
        kundaliComputeJob = viewModelScope.launch {
            val computed = withContext(Dispatchers.Default) {
                janmaKundaliEngine.generate(profile)
            }
            val latest = _uiState.value.birthProfilesState.profiles.firstOrNull { it.id == requestProfileId }
            if (latest == null || latest.updatedAtMs != requestUpdatedAt) {
                // Discard stale chart computed against an edited or deleted profile.
                return@launch
            }
            val loadedState = KundaliUiState.Loaded(
                result = computed,
                profileId = requestProfileId,
                profileUpdatedAtMs = requestUpdatedAt,
                conventionVersion = com.example.astrology.kundali.KundaliMethodInfo.CONVENTION_VERSION,
            )
            _uiState.value = _uiState.value.copy(kundaliUiState = loadedState)
            val fullChart = (computed as? com.example.astrology.kundali.JanmaKundaliResult.FullChart)?.chart
            computeDashaForProfile(latest)
            computeTransits(latest, fullChart)
        }
    }

    private fun transitInstantFor(date: LocalDate): java.time.Instant =
        if (date == LocalDate.now()) {
            java.time.Instant.now()
        } else {
            date.atTime(12, 0).toInstant(java.time.ZoneOffset.UTC)
        }

    fun setDashaYearConvention(convention: com.example.astrology.dasha.DashaYearConvention) {
        if (_uiState.value.dashaYearConvention == convention) return
        _uiState.value = _uiState.value.copy(
            dashaYearConvention = convention,
            dashaUiState = DashaUiState.Idle,
        )
        val bState = _uiState.value.birthProfilesState
        val target = bState.activeProfile ?: bState.profiles.firstOrNull()
        if (target != null && !bState.hasLockedEncryptedData) {
            computeDashaForProfile(target, convention)
        }
    }

    fun computeDashaForProfile(
        profile: com.example.astrology.birthprofile.BirthProfile,
        yearConvention: com.example.astrology.dasha.DashaYearConvention = _uiState.value.dashaYearConvention,
        referenceDate: LocalDate = _uiState.value.transitReferenceDate,
    ) {
        dashaComputeJob?.cancel()
        val requestProfileId = profile.id
        val requestUpdatedAt = profile.updatedAtMs
        val refEpochDay = referenceDate.toEpochDay()
        val refInstant = transitInstantFor(referenceDate)
        _uiState.value = _uiState.value.copy(
            dashaUiState = DashaUiState.Loading(profileId = requestProfileId),
        )
        dashaComputeJob = viewModelScope.launch {
            val evaluated = withContext(Dispatchers.Default) {
                dashaEvaluator.evaluate(profile, refInstant, yearConvention)
            }
            val latest = _uiState.value.birthProfilesState.profiles.firstOrNull { it.id == requestProfileId }
            if (latest == null ||
                latest.updatedAtMs != requestUpdatedAt ||
                _uiState.value.dashaYearConvention != yearConvention ||
                _uiState.value.transitReferenceDate.toEpochDay() != refEpochDay
            ) {
                return@launch
            }
            _uiState.value = _uiState.value.copy(
                dashaUiState = DashaUiState.Loaded(
                    result = evaluated,
                    profileId = requestProfileId,
                    profileUpdatedAtMs = requestUpdatedAt,
                    yearConvention = yearConvention,
                    referenceDateEpochDay = refEpochDay,
                ),
            )
        }
    }

    fun retryActiveDasha() {
        val bState = _uiState.value.birthProfilesState
        val target = bState.activeProfile ?: bState.profiles.firstOrNull() ?: return
        if (!bState.hasLockedEncryptedData) {
            computeDashaForProfile(target)
        }
    }

    fun setTransitReferenceDate(date: LocalDate) {
        _uiState.value = _uiState.value.copy(
            transitReferenceDate = date,
            transitEventsUiState = TransitEventsUiState.Idle,
        )
        transitSearchJob?.cancel()
        val bState = _uiState.value.birthProfilesState
        val active = if (!bState.hasLockedEncryptedData) bState.activeProfile ?: bState.profiles.firstOrNull() else null
        val fullChart = ((_uiState.value.kundaliUiState as? KundaliUiState.Loaded)?.result as? com.example.astrology.kundali.JanmaKundaliResult.FullChart)?.chart
        computeTransits(active, fullChart, date)
        if (active != null) {
            computeDashaForProfile(active, _uiState.value.dashaYearConvention, date)
        }
    }

    fun computeTransits(
        profile: com.example.astrology.birthprofile.BirthProfile? = null,
        natalChart: com.example.astrology.kundali.JanmaKundaliChart? = null,
        referenceDate: LocalDate = _uiState.value.transitReferenceDate,
    ) {
        transitComputeJob?.cancel()
        val refEpochDay = referenceDate.toEpochDay()
        val refInstant = transitInstantFor(referenceDate)
        val displayTz = profile?.birthplace?.timeZoneId ?: "Asia/Kolkata"
        val reqProfileId = profile?.id
        val reqUpdatedAt = profile?.updatedAtMs
        _uiState.value = _uiState.value.copy(
            transitUiState = TransitUiState.Loading(referenceDateEpochDay = refEpochDay),
        )
        transitComputeJob = viewModelScope.launch {
            val snap = withContext(Dispatchers.Default) {
                transitEngine.computeSnapshot(refInstant, displayTz, natalChart)
            }
            if (_uiState.value.transitReferenceDate.toEpochDay() != refEpochDay) return@launch
            _uiState.value = _uiState.value.copy(
                transitUiState = TransitUiState.Loaded(
                    snapshot = snap,
                    profileId = reqProfileId,
                    profileUpdatedAtMs = reqUpdatedAt,
                    referenceDateEpochDay = refEpochDay,
                ),
            )
        }
    }

    fun searchTransitEvents(daysForward: Int = 90) {
        transitSearchJob?.cancel()
        val refDate = _uiState.value.transitReferenceDate
        val refEpochDay = refDate.toEpochDay()
        val startUtc = transitInstantFor(refDate)
        val endUtc = startUtc.plusSeconds(daysForward.toLong() * 86_400L)
        _uiState.value = _uiState.value.copy(
            transitEventsUiState = TransitEventsUiState.Searching(daysForward = daysForward),
        )
        transitSearchJob = viewModelScope.launch {
            val searchResult = withContext(Dispatchers.Default) {
                transitEngine.searchEvents(
                    rangeStartUtc = startUtc,
                    rangeEndUtc = endUtc,
                    includeMoonNakshatra = false,
                    isCancelled = { !isActive },
                )
            }
            val nextState = when (searchResult) {
                is com.example.astrology.transit.TransitEventSearchResult.Completed ->
                    TransitEventsUiState.Completed(searchResult, refEpochDay, daysForward)
                com.example.astrology.transit.TransitEventSearchResult.Cancelled ->
                    TransitEventsUiState.Cancelled
                is com.example.astrology.transit.TransitEventSearchResult.UnsupportedRange ->
                    TransitEventsUiState.Error(searchResult.messageEn, searchResult.messageTe)
            }
            _uiState.value = _uiState.value.copy(transitEventsUiState = nextState)
        }
    }

    fun cancelTransitEventSearch() {
        transitSearchJob?.cancel()
        _uiState.value = _uiState.value.copy(transitEventsUiState = TransitEventsUiState.Cancelled)
    }

    fun selectCompatibilityProfileA(profileId: String?) {
        compatibilityComputeJob?.cancel()
        _uiState.value = _uiState.value.copy(
            compatibilityPersonAId = profileId,
            compatibilityUiState = CompatibilityUiState.Idle,
        )
    }

    fun selectCompatibilityProfileB(profileId: String?) {
        compatibilityComputeJob?.cancel()
        _uiState.value = _uiState.value.copy(
            compatibilityPersonBId = profileId,
            compatibilityUiState = CompatibilityUiState.Idle,
        )
    }

    fun setCompatibilityRoleMode(mode: com.example.astrology.compatibility.CompatibilityRoleMode) {
        _uiState.value = _uiState.value.copy(compatibilityRoleMode = mode)
        if (_uiState.value.compatibilityUiState is CompatibilityUiState.Loaded) {
            compareCompatibilityProfiles()
        }
    }

    fun setCompatibilityIncludeRegional(include: Boolean) {
        _uiState.value = _uiState.value.copy(compatibilityIncludeRegional = include)
        if (_uiState.value.compatibilityUiState is CompatibilityUiState.Loaded) {
            compareCompatibilityProfiles()
        }
    }

    fun setCompatibilityIncludeKuja(include: Boolean) {
        _uiState.value = _uiState.value.copy(compatibilityIncludeKuja = include)
        if (_uiState.value.compatibilityUiState is CompatibilityUiState.Loaded) {
            compareCompatibilityProfiles()
        }
    }

    fun swapCompatibilityProfiles() {
        val st = _uiState.value
        _uiState.value = st.copy(
            compatibilityPersonAId = st.compatibilityPersonBId,
            compatibilityPersonBId = st.compatibilityPersonAId,
        )
        if (st.compatibilityUiState is CompatibilityUiState.Loaded) {
            compareCompatibilityProfiles()
        }
    }

    fun clearCompatibility() {
        compatibilityComputeJob?.cancel()
        _uiState.value = _uiState.value.copy(
            compatibilityUiState = CompatibilityUiState.Idle,
            compatibilityPersonAId = null,
            compatibilityPersonBId = null,
        )
    }

    fun compareCompatibilityProfiles() {
        val st = _uiState.value
        if (st.birthProfilesState.hasLockedEncryptedData) {
            clearCompatibility()
            return
        }
        val idA = st.compatibilityPersonAId ?: return
        val idB = st.compatibilityPersonBId ?: return
        val profA = st.birthProfilesState.profiles.firstOrNull { it.id == idA } ?: return
        val profB = st.birthProfilesState.profiles.firstOrNull { it.id == idB } ?: return
        val updA = profA.updatedAtMs
        val updB = profB.updatedAtMs
        val mode = st.compatibilityRoleMode
        val incReg = st.compatibilityIncludeRegional
        val incKuja = st.compatibilityIncludeKuja

        compatibilityComputeJob?.cancel()
        _uiState.value = st.copy(
            compatibilityUiState = CompatibilityUiState.Loading(profA.id, profB.id),
        )
        compatibilityComputeJob = viewModelScope.launch {
            val res = withContext(Dispatchers.Default) {
                compatibilityEngine.compare(
                    personA = profA,
                    personB = profB,
                    roleMode = mode,
                    includeRegionalMatching = incReg,
                    includeKujaDosha = incKuja,
                )
            }
            val latest = _uiState.value
            val latestA = latest.birthProfilesState.profiles.firstOrNull { it.id == idA }
            val latestB = latest.birthProfilesState.profiles.firstOrNull { it.id == idB }
            if (latest.birthProfilesState.hasLockedEncryptedData ||
                latestA == null || latestA.updatedAtMs != updA ||
                latestB == null || latestB.updatedAtMs != updB ||
                latest.compatibilityPersonAId != idA ||
                latest.compatibilityPersonBId != idB
            ) {
                // Discard stale comparison computed before edit/delete/lock/reselection.
                return@launch
            }
            _uiState.value = latest.copy(
                compatibilityUiState = CompatibilityUiState.Loaded(
                    result = res,
                    profileAId = idA,
                    profileAUpdatedAtMs = updA,
                    profileBId = idB,
                    profileBUpdatedAtMs = updB,
                    roleMode = mode,
                ),
            )
        }
    }

    private fun invalidateKundali() {
        kundaliComputeJob?.cancel()
        dashaComputeJob?.cancel()
        transitComputeJob?.cancel()
        transitSearchJob?.cancel()
        compatibilityComputeJob?.cancel()
        // Phase 5B.3: Invalidate personalized AI context, cancel in-flight requests,
        // revoke stale consent, and clear isolated personalized chat history on profile mutation/lock/wipe.
        panditRequestJob?.cancel()
        panditRequestJob = null
        cachedPanditAstrologyContext = null
        panditConversationsByKey.keys
            .filter { !it.startsWith("${com.example.services.PanditMode.GENERAL.wireValue}:") }
            .toList()
            .forEach { panditConversationsByKey.remove(it) }
        val wasPersonalized = _uiState.value.panditMode != com.example.services.PanditMode.GENERAL
        val generalFallback = panditConversationsByKey[panditConversationKey(com.example.services.PanditMode.GENERAL, null)]
            ?: listOf(welcomeMessageFor(com.example.services.PanditMode.GENERAL, _uiState.value.userPreferences.language))
        _uiState.value = _uiState.value.copy(
            kundaliUiState = KundaliUiState.Idle,
            dashaUiState = DashaUiState.Idle,
            transitUiState = TransitUiState.Idle,
            transitEventsUiState = TransitEventsUiState.Idle,
            compatibilityUiState = CompatibilityUiState.Idle,
            panditConsentGranted = false,
            panditConsentProfileId = null,
            panditAstrologySummaryLine = null,
            panditConsentPreviewLines = emptyList(),
            panditContextAvailability = null,
            panditMode = if (wasPersonalized) com.example.services.PanditMode.GENERAL else _uiState.value.panditMode,
            aiPanditMessages = if (wasPersonalized) generalFallback else _uiState.value.aiPanditMessages,
            isPanditThinking = if (wasPersonalized) false else _uiState.value.isPanditThinking,
        )
    }

    fun importFamilyFromNumerology(): Int =
        familyRepository.importFromNumerology(_uiState.value.userPreferences.numerologyProfiles)

    fun savePersonalEvent(event: com.example.data.phase4c.PersonalEvent) {
        familyRepository.upsertEvent(event)
        refreshWidgetData()
    }

    fun deletePersonalEvent(eventId: String) {
        familyRepository.deleteEvent(eventId)
        refreshWidgetData()
    }

    fun togglePersonalEventEnabled(eventId: String) {
        familyRepository.toggleEventEnabled(eventId)
        refreshWidgetData()
    }

    fun clearAllLocalFamilyData() {
        familyRepository.clearAllLocalData()
        refreshWidgetData()
    }

    fun toggleFestivalSubscription(baseId: String) {
        reminderCenterRepository.toggleFestivalSubscription(baseId)
    }

    fun setPersonalEventRemindersEnabled(enabled: Boolean) {
        reminderCenterRepository.setPersonalEventRemindersEnabled(enabled)
    }

    fun setShowUpcomingEventOnWidget(show: Boolean) {
        reminderCenterRepository.setShowUpcomingEventOnWidget(show)
        refreshWidgetData()
    }

    fun clearReminderHistory() {
        reminderCenterRepository.clearExecutionHistory()
    }

    fun moveHomeSectionUp(id: com.example.data.phase4c.HomeSectionId) {
        dashboardRepository.moveUp(id)
    }

    fun moveHomeSectionDown(id: com.example.data.phase4c.HomeSectionId) {
        dashboardRepository.moveDown(id)
    }

    fun toggleHomeSectionVisibility(id: com.example.data.phase4c.HomeSectionId) {
        dashboardRepository.toggleVisibility(id)
    }

    fun resetHomeDashboard() {
        dashboardRepository.resetToDefault()
    }

    fun selectTab(tab: TabItem) {
        _uiState.value = _uiState.value.copy(
            currentTab = tab,
            moreDestination = MoreDestination.NONE
        )
    }

    fun navigateToMoreDestination(destination: MoreDestination) {
        _uiState.value = _uiState.value.copy(moreDestination = destination)
        if (destination == MoreDestination.JANMA_KUNDALI) {
            val bState = _uiState.value.birthProfilesState
            val target = bState.activeProfile ?: bState.profiles.firstOrNull()
            if (target != null && !bState.hasLockedEncryptedData) {
                computeKundaliForProfile(target)
            } else {
                invalidateKundali()
                computeTransits(null, null)
            }
        }
    }

    fun navigateBackFromMore() {
        _uiState.value = _uiState.value.copy(
            moreDestination = MoreDestination.NONE,
            selectedDevotionalId = null,
            selectedPoojaId = null,
            startPoojaInGuidedMode = false
        )
    }

    // --- Devotional Library & Reader Methods (Phase 4A) ---
    fun openDevotionalLibrary() {
        _uiState.value = _uiState.value.copy(
            currentTab = TabItem.MORE,
            moreDestination = MoreDestination.DEVOTIONAL,
            selectedDevotionalId = null
        )
    }

    fun openDevotionalEntry(entryId: String) {
        devotionalRepository.recordViewed(entryId)
        _uiState.value = _uiState.value.copy(
            currentTab = TabItem.MORE,
            moreDestination = MoreDestination.DEVOTIONAL,
            selectedDevotionalId = entryId
        )
    }

    fun closeDevotionalEntry() {
        _uiState.value = _uiState.value.copy(selectedDevotionalId = null)
    }

    fun toggleDevotionalFavorite(entryId: String) {
        devotionalRepository.toggleFavorite(entryId)
    }

    fun setDevotionalTextSize(sizeSp: Float) {
        devotionalRepository.setTextSizeSp(sizeSp)
    }

    fun setDevotionalReadingMode(enabled: Boolean) {
        devotionalRepository.setReadingMode(enabled)
    }

    fun playDevotionalTrack(
        track: com.example.services.AudioTrackItem,
        queue: List<com.example.services.AudioTrackItem> = listOf(track)
    ) {
        if (track.isValidPlayable()) {
            devotionalRepository.recordAudioPlayed(track.id)
        }
        radioPlayerManager.playDevotionalTrack(track, queue)
    }

    fun seekAudioTo(positionMs: Long) {
        radioPlayerManager.seekTo(positionMs)
    }

    fun nextAudioTrack() {
        radioPlayerManager.nextTrack()
    }

    fun previousAudioTrack() {
        radioPlayerManager.previousTrack()
    }

    fun setAudioSleepTimer(minutes: Int?) {
        radioPlayerManager.setSleepTimerMinutes(minutes)
    }

    // --- Pooja, Vratham & Festival Companion Methods (Phase 4B) ---
    fun openPoojaHub() {
        _uiState.value = _uiState.value.copy(
            currentTab = TabItem.MORE,
            moreDestination = MoreDestination.POOJA,
            selectedPoojaId = null,
            startPoojaInGuidedMode = false
        )
    }

    fun openPoojaEntry(poojaId: String, guidedMode: Boolean = false) {
        poojaRepository.recordPoojaViewed(poojaId)
        _uiState.value = _uiState.value.copy(
            currentTab = TabItem.MORE,
            moreDestination = MoreDestination.POOJA,
            selectedPoojaId = poojaId,
            startPoojaInGuidedMode = guidedMode
        )
    }

    fun closePoojaEntry() {
        _uiState.value = _uiState.value.copy(
            selectedPoojaId = null,
            startPoojaInGuidedMode = false
        )
    }

    fun openVrathams() {
        _uiState.value = _uiState.value.copy(
            currentTab = TabItem.MORE,
            moreDestination = MoreDestination.VRATHAMS
        )
    }

    fun togglePoojaFavorite(poojaId: String) {
        poojaRepository.togglePoojaFavorite(poojaId)
    }

    fun toggleFestivalFavorite(baseId: String) {
        poojaRepository.toggleFestivalFavorite(baseId)
    }

    fun toggleSamagriItem(checklistKey: String, itemId: String) {
        poojaRepository.toggleSamagriItem(checklistKey, itemId)
    }

    fun setAllSamagriChecked(checklistKey: String, itemIds: List<String>, checked: Boolean) {
        poojaRepository.setAllSamagriChecked(checklistKey, itemIds, checked)
    }

    fun addCustomSamagri(
        checklistKey: String,
        rawName: String,
        builtInItems: List<com.example.data.pooja.SamagriItem>
    ): Boolean = poojaRepository.addCustomSamagri(checklistKey, rawName, builtInItems)

    fun removeCustomSamagri(checklistKey: String, itemId: String) {
        poojaRepository.removeCustomSamagri(checklistKey, itemId)
    }

    fun resetChecklist(checklistKey: String) {
        poojaRepository.resetChecklist(checklistKey)
    }

    fun updateGuidedPoojaSession(
        poojaId: String,
        stepIndex: Int,
        completedSteps: Set<Int>,
        keepScreenAwake: Boolean
    ) {
        poojaRepository.startOrUpdateSession(poojaId, stepIndex, completedSteps, keepScreenAwake)
    }

    fun clearGuidedPoojaSession() {
        poojaRepository.clearSession()
    }

    fun setPoojaTextSize(sizeSp: Float) {
        poojaRepository.setTextSizeSp(sizeSp)
    }

    fun setPoojaReadingMode(enabled: Boolean) {
        poojaRepository.setReadingMode(enabled)
    }

    fun updatePhase4BReminders(updated: com.example.data.repository.Phase4BReminderPreferences) {
        poojaRepository.updateReminders(updated)
    }

    fun setOnboardingStep(step: Int) {
        _uiState.value = _uiState.value.copy(onboardingStep = step)
    }

    fun completeOnboarding() {
        repository.setHasCompletedOnboarding(true)
    }

    fun selectPanchangDate(date: LocalDate) {
        val panchang = PanchangProvider.getPanchangForDate(date, _uiState.value.userPreferences.selectedCity)
        _uiState.value = _uiState.value.copy(
            panchangDate = date,
            panchangData = panchang
        )
    }

    // --- Live TV Methods ---
    fun selectLiveCategory(category: String) {
        _uiState.value = _uiState.value.copy(selectedLiveCategory = category)
    }

    fun selectLiveChannel(channel: Channel) {
        _uiState.value = _uiState.value.copy(selectedChannel = channel)
    }

    fun toggleFavoriteChannel(channelId: String) {
        repository.toggleFavoriteChannel(channelId)
    }

    // --- Radio Browser API & Player Methods ---
    fun selectRadioCategory(categoryKey: String) {
        _uiState.value = _uiState.value.copy(selectedRadioCategory = categoryKey)
        loadRadioStations(categoryKey)
    }

    private fun loadRadioStations(categoryKey: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRadioLoadingStations = true)
            val stations = radioRepository.getStations(categoryKey)
            _uiState.value = _uiState.value.copy(
                radioStations = stations,
                isRadioLoadingStations = false
            )
        }
    }

    fun playRadioStation(station: RadioBrowserStation) {
        radioPlayerManager.playStation(station)
    }

    fun toggleRadioPlay() {
        radioPlayerManager.togglePlay()
    }

    fun stopRadio() {
        radioPlayerManager.stop()
    }

    fun clearRadioError() {
        radioPlayerManager.clearError()
    }

    // --- Real RSS News via rss2json ---
    fun selectNewsCategory(category: String) {
        _uiState.value = _uiState.value.copy(selectedNewsCategory = category)
        if (category != "BOOKMARKS") {
            loadNews(category, forceRefresh = false)
        }
    }

    fun refreshCurrentNews() {
        val cat = _uiState.value.selectedNewsCategory
        if (cat != "BOOKMARKS") {
            loadNews(cat, forceRefresh = true)
        }
    }

    fun loadNews(category: String, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isNewsLoading = true, newsErrorMessage = null)
            val result = newsRepository.loadNewsForCategory(category, forceRefresh = forceRefresh)
            val formattedTime = when {
                result.lastUpdatedMillis > 0L ->
                    java.text.SimpleDateFormat("hh:mm a, dd MMM", java.util.Locale.getDefault())
                        .format(java.util.Date(result.lastUpdatedMillis))
                result.sourceType == com.example.data.repository.NewsSourceType.SAMPLE_FALLBACK ->
                    "Sample Preview (Offline)"
                else -> "Just now"
            }
            _uiState.value = _uiState.value.copy(
                newsArticles = result.articles,
                isNewsLoading = false,
                newsLastUpdatedFormatted = formattedTime,
                newsSourceType = result.sourceType,
                newsErrorMessage = result.errorMessage
            )
        }
    }

    fun openArticle(article: com.example.data.model.RssArticle) {
        _uiState.value = _uiState.value.copy(readingArticle = article)
    }

    fun closeArticle() {
        _uiState.value = _uiState.value.copy(readingArticle = null)
    }

    // --- Cricket via CricketData.org (5-minute cache) ---
    fun loadCricketMatches(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isCricketLoading = true)
            when (val result = cricketRepository.getCurrentMatches(forceRefresh = forceRefresh)) {
                is com.example.data.repository.CricketResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        cricketMatches = result.matches,
                        cricketMinutesAgo = result.lastUpdatedMinutesAgo,
                        isCricketLoading = false,
                        cricketMessage = null
                    )
                    com.example.services.IndiaCricketReminderScheduler.onVerifiedMatchesFetched(
                        context = getApplication<Application>(),
                        matches = result.matches,
                        fetchTimeEpochMs = cricketRepository.getLastFetchTimeMillis(),
                        prefs = repository.userPreferences.value
                    )
                }
                is com.example.data.repository.CricketResult.MissingApiKey -> {
                    _uiState.value = _uiState.value.copy(
                        cricketMatches = com.example.data.model.CricketSampleData.sampleMatches,
                        cricketMinutesAgo = 0,
                        isCricketLoading = false,
                        cricketMessage = result.message
                    )
                }
                is com.example.data.repository.CricketResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        cricketMatches = result.fallbackMatches,
                        cricketMinutesAgo = 0,
                        isCricketLoading = false,
                        cricketMessage = result.message
                    )
                }
            }
        }
    }

    fun openNewsDetail(item: NewsItem) {
        _uiState.value = _uiState.value.copy(readingNewsItem = item)
    }

    fun closeNewsDetail() {
        _uiState.value = _uiState.value.copy(readingNewsItem = null)
    }

    fun toggleNewsBookmark(newsId: String) {
        repository.toggleBookmark(newsId)
    }

    fun openFestivalDetail(festival: Festival) {
        _uiState.value = _uiState.value.copy(selectedFestival = festival)
    }

    fun closeFestivalDetail() {
        _uiState.value = _uiState.value.copy(selectedFestival = null)
    }

    fun openSharePanchang(date: LocalDate = _uiState.value.panchangDate) {
        val targetPanchang = PanchangProvider.getPanchangForDate(date, _uiState.value.userPreferences.selectedCity)
        _uiState.value = _uiState.value.copy(
            isShareSheetVisible = true,
            shareTargetDate = date,
            panchangData = targetPanchang
        )
    }

    fun closeSharePanchang() {
        _uiState.value = _uiState.value.copy(isShareSheetVisible = false)
    }

    fun onCardShared() {
        repository.incrementCardsShared()
    }

    fun dismissSnackbar() {
        _uiState.value = _uiState.value.copy(snackbarMessage = null)
    }

    fun showMessage(msg: String) {
        _uiState.value = _uiState.value.copy(snackbarMessage = msg)
    }

    fun saveGreetingName(name: String) {
        repository.saveGreetingName(name)
    }

    fun addSavedCreation(creation: com.example.data.model.SavedGreeting) {
        repository.addSavedCreation(creation)
    }

    fun deleteSavedCreation(id: String) {
        repository.deleteSavedCreation(id)
    }

    fun toggleBabyNameShortlist(item: com.example.data.model.ShortlistedName) {
        repository.toggleBabyNameShortlist(item)
    }

    fun askAiPandit(
        question: String,
        categoryOverride: com.example.services.PanditQuestionCategory? = null,
    ) {
        val trimmed = question.trim()
        if (trimmed.isEmpty() || _uiState.value.isPanditThinking) return

        val snapshot = _uiState.value
        val language = snapshot.userPreferences.language
        val mode = snapshot.panditMode
        val category = categoryOverride ?: snapshot.panditSelectedCategory
        val priorHistory = buildPanditHistory(snapshot.aiPanditMessages)
        val userMsg = AiPanditMessage(
            isUser = true,
            text = trimmed.take(com.example.services.AiPanditService.MAX_QUESTION_CHARS),
            isPersonalized = mode != com.example.services.PanditMode.GENERAL,
            categoryLabel = category?.label(language),
        )
        _uiState.update {
            val updated = it.aiPanditMessages + userMsg
            panditConversationsByKey[panditConversationKey(mode, it.panditSelectedProfileId)] = updated
            it.copy(
                aiPanditMessages = updated,
                isPanditThinking = true,
                panditSelectedCategory = category,
            )
        }
        launchPanditRequest(
            question = userMsg.text,
            history = priorHistory,
            language = language,
            replaceMessageId = null,
            mode = mode,
            category = category,
            profileId = snapshot.panditSelectedProfileId,
            consentConfirmed = snapshot.panditConsentGranted &&
                snapshot.panditConsentProfileId != null &&
                snapshot.panditConsentProfileId == snapshot.panditSelectedProfileId,
        )
    }

    fun retryAiPanditMessage(messageId: String) {
        val snapshot = _uiState.value
        if (snapshot.isPanditThinking) return
        val idx = snapshot.aiPanditMessages.indexOfFirst { it.id == messageId }
        if (idx < 0) return
        val target = snapshot.aiPanditMessages[idx]
        val question = target.replyToQuestion?.takeIf { it.isNotBlank() } ?: return
        val beforeMessages = snapshot.aiPanditMessages.take(idx).dropLastWhile { it.isUser && it.text == question }
        val priorHistory = buildPanditHistory(beforeMessages)
        _uiState.update { it.copy(isPanditThinking = true) }
        launchPanditRequest(
            question = question,
            history = priorHistory,
            language = snapshot.userPreferences.language,
            replaceMessageId = messageId,
            mode = snapshot.panditMode,
            category = snapshot.panditSelectedCategory,
            profileId = snapshot.panditSelectedProfileId,
            consentConfirmed = snapshot.panditConsentGranted &&
                snapshot.panditConsentProfileId != null &&
                snapshot.panditConsentProfileId == snapshot.panditSelectedProfileId,
        )
    }

    fun regenerateAiPanditMessage(messageId: String) {
        retryAiPanditMessage(messageId)
    }

    private fun buildPanditHistory(messages: List<AiPanditMessage>): List<com.example.services.PanditHistoryTurn> {
        val turns = messages.mapNotNull { msg ->
            when {
                msg.isUser -> com.example.services.PanditHistoryTurn("user", msg.text)
                !msg.isWelcome && (
                    msg.sourceKind == com.example.services.PanditResponseSource.AI ||
                        msg.sourceKind == com.example.services.PanditResponseSource.AI_WITH_HOROSCOPE
                    ) -> com.example.services.PanditHistoryTurn("model", msg.text)
                else -> null
            }
        }
        return com.example.services.AiPanditService.sanitizeHistory(turns)
    }

    private fun launchPanditRequest(
        question: String,
        history: List<com.example.services.PanditHistoryTurn>,
        language: Language,
        replaceMessageId: String?,
        mode: com.example.services.PanditMode,
        category: com.example.services.PanditQuestionCategory?,
        profileId: String?,
        consentConfirmed: Boolean,
    ) {
        panditRequestJob?.cancel()
        panditRequestJob = viewModelScope.launch {
            val snapshot = _uiState.value
            val panchangContext = com.example.services.PanchangPromptContext.from(
                panchang = snapshot.panchangData,
                city = snapshot.userPreferences.selectedCity,
                language = language
            )
            val contextLabel = panchangContext.displayLabel(language)

            val astrologyContext = if (mode != com.example.services.PanditMode.GENERAL && profileId != null) {
                val cached = cachedPanditAstrologyContext?.takeIf { it.first == profileId }?.second
                if (cached != null) {
                    cached
                } else {
                    val profile = snapshot.birthProfilesState.profiles.firstOrNull { it.id == profileId }
                    if (profile != null) {
                        withContext(Dispatchers.Default) {
                            com.example.services.PanditAstrologyContext.buildFromProfile(
                                profile = profile,
                                referenceInstantUtc = java.time.Instant.now(),
                                yearConvention = snapshot.dashaYearConvention,
                                kundaliEngine = janmaKundaliEngine,
                                dashaEvaluator = dashaEvaluator,
                                transitEngine = transitEngine,
                            )
                        }.also { built ->
                            cachedPanditAstrologyContext = profileId to built
                        }
                    } else null
                }
            } else null

            val result = try {
                aiPanditService.ask(
                    question = question,
                    language = language,
                    userRasi = snapshot.userPreferences.selectedRasi,
                    panchangSummary = panchangContext.toCompactSummary(),
                    history = history,
                    panchangContext = panchangContext,
                    mode = mode,
                    category = category,
                    astrologyContext = astrologyContext,
                    consentConfirmed = consentConfirmed,
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                _uiState.update { it.copy(isPanditThinking = false) }
                throw e
            }

            // Discard stale reply if user switched mode or profile while request was in flight.
            val current = _uiState.value
            if (current.panditMode != mode || current.panditSelectedProfileId != profileId) {
                return@launch
            }

            val sourceKind = when (result) {
                is com.example.services.AiPanditResult.Success -> result.sourceKind
                is com.example.services.AiPanditResult.OfflineFallback -> result.sourceKind
            }
            val modelUsed = (result as? com.example.services.AiPanditResult.Success)?.modelUsed
            val errorCode = (result as? com.example.services.AiPanditResult.OfflineFallback)?.errorCode
            val panditMsg = AiPanditMessage(
                id = replaceMessageId ?: java.util.UUID.randomUUID().toString(),
                isUser = false,
                text = result.text,
                isOfflineFallback = result is com.example.services.AiPanditResult.OfflineFallback,
                sourceKind = sourceKind,
                replyToQuestion = question,
                contextLabel = if (mode != com.example.services.PanditMode.GENERAL) {
                    astrologyContext?.toCompactBadgeLine(language) ?: contextLabel
                } else contextLabel,
                modelUsed = modelUsed,
                errorCode = errorCode,
                isPersonalized = mode != com.example.services.PanditMode.GENERAL,
                categoryLabel = category?.label(language),
            )
            _uiState.update { state ->
                val updated = if (replaceMessageId != null) {
                    state.aiPanditMessages.map { if (it.id == replaceMessageId) panditMsg else it }
                } else {
                    state.aiPanditMessages + panditMsg
                }
                panditConversationsByKey[panditConversationKey(mode, profileId)] = updated
                state.copy(
                    aiPanditMessages = updated,
                    isPanditThinking = false
                )
            }
        }
    }

    fun saveNumerologyProfile(profile: com.example.data.model.NumerologyProfile) {
        repository.saveNumerologyProfile(profile)
    }

    fun deleteNumerologyProfile(profileId: String) {
        repository.deleteNumerologyProfile(profileId)
    }

    fun selectNumerologyProfile(profileId: String) {
        repository.selectNumerologyProfile(profileId)
    }

    // ==================== Phase 4D: Temple Directory & Pilgrimage Planner ====================
    fun openTempleDirectory() {
        _uiState.update {
            it.copy(
                currentTab = TabItem.MORE,
                moreDestination = MoreDestination.TEMPLES,
                selectedTempleId = null
            )
        }
    }

    fun openTemple(templeId: String?) {
        if (templeId != null) {
            templeUserRepository.recordTempleViewed(templeId)
        }
        _uiState.update {
            if (templeId == null) {
                it.copy(selectedTempleId = null)
            } else {
                it.copy(
                    currentTab = TabItem.MORE,
                    moreDestination = MoreDestination.TEMPLES,
                    selectedTempleId = templeId
                )
            }
        }
    }

    fun clearTempleHistory() {
        templeUserRepository.clearTempleHistory()
        val isTe = _uiState.value.userPreferences.language == Language.TELUGU
        showMessage(if (isTe) "ఇటీవల చూసిన ఆలయాల చరిత్ర తొలగించబడింది" else "Temple view history cleared")
    }

    fun openPilgrimagePlanner() {
        _uiState.update {
            it.copy(
                currentTab = TabItem.MORE,
                moreDestination = MoreDestination.PILGRIMAGE_PLANNER
            )
        }
    }

    fun toggleTempleFavorite(templeId: String) {
        val added = templeUserRepository.toggleFavorite(templeId)
        val isTe = _uiState.value.userPreferences.language == Language.TELUGU
        showMessage(
            if (added) {
                if (isTe) "ఇష్టమైన ఆలయాలలో చేర్చబడింది" else "Added to favorite temples"
            } else {
                if (isTe) "ఇష్టమైన ఆలయాల నుండి తొలగించబడింది" else "Removed from favorites"
            }
        )
    }

    fun toggleTempleVisited(templeId: String) {
        val visited = templeUserRepository.toggleVisited(templeId)
        val isTe = _uiState.value.userPreferences.language == Language.TELUGU
        showMessage(
            if (visited) {
                if (isTe) "దర్శించిన ఆలయంగా గుర్తించబడింది" else "Marked as visited"
            } else {
                if (isTe) "దర్శన గుర్తు తొలగించబడింది" else "Removed visited mark"
            }
        )
    }

    fun saveTempleNote(templeId: String, note: String) {
        templeUserRepository.saveNote(templeId, note)
    }

    fun createPilgrimagePlan(title: String, targetDateIso: String?, notes: String) {
        val created = pilgrimagePlannerRepository.createPlan(title, targetDateIso, notes)
        val isTe = _uiState.value.userPreferences.language == Language.TELUGU
        if (created != null) {
            showMessage(if (isTe) "యాత్ర ప్లాన్ సృష్టించబడింది" else "Pilgrimage plan created")
        } else {
            showMessage(if (isTe) "సరైన యాత్ర పేరు లేదా తేదీని ఇవ్వండి" else "Enter a valid plan title and date (YYYY-MM-DD)")
        }
    }

    fun createPlanWithTemple(title: String, templeId: String) {
        val created = pilgrimagePlannerRepository.createPlan(title)
        if (created != null) {
            pilgrimagePlannerRepository.addStop(created.id, templeId)
            val isTe = _uiState.value.userPreferences.language == Language.TELUGU
            showMessage(if (isTe) "కొత్త ప్లాన్‌లో ఆలయం చేర్చబడింది" else "Created plan & added temple")
        }
    }

    fun deletePilgrimagePlan(planId: String) {
        pilgrimagePlannerRepository.deletePlan(planId)
    }

    fun selectActivePilgrimagePlan(planId: String) {
        pilgrimagePlannerRepository.selectActivePlan(planId)
    }

    fun addTempleToPlan(planId: String, templeId: String) {
        val added = pilgrimagePlannerRepository.addStop(planId, templeId)
        val isTe = _uiState.value.userPreferences.language == Language.TELUGU
        if (added) {
            showMessage(if (isTe) "యాత్ర ప్లాన్‌లో చేర్చబడింది" else "Added stop to pilgrimage plan")
        }
    }

    fun removeStopFromPlan(planId: String, templeId: String) {
        pilgrimagePlannerRepository.removeStop(planId, templeId)
    }

    fun movePlanStopUp(planId: String, templeId: String) {
        pilgrimagePlannerRepository.moveStopUp(planId, templeId)
    }

    fun movePlanStopDown(planId: String, templeId: String) {
        pilgrimagePlannerRepository.moveStopDown(planId, templeId)
    }

    fun togglePlanStopVisited(planId: String, templeId: String) {
        pilgrimagePlannerRepository.toggleStopVisited(planId, templeId)
    }

    fun optimizePlanOrder(planId: String, originLat: Double, originLon: Double) {
        pilgrimagePlannerRepository.optimizeRouteByDistance(planId, originLat, originLon)
    }

    fun addPilgrimagePlanReminder(planId: String) {
        val plan = pilgrimagePlannerRepository.state.value.plans.firstOrNull { it.id == planId } ?: return
        val event = pilgrimagePlannerRepository.buildReminderEvent(plan, advanceOffsetDays = 1)
        val isTe = _uiState.value.userPreferences.language == Language.TELUGU
        if (event == null) {
            showMessage(if (isTe) "రిమైండర్ కోసం ముందుగా లక్ష్య తేదీని జోడించండి" else "Add a valid target date first")
            return
        }
        savePersonalEvent(event)
        showMessage(if (isTe) "యాత్ర రిమైండర్ క్యాలెండర్‌లో జోడించబడింది" else "Visit reminder added to Calendar & Reminders")
    }

    // ==================== Phase 5A.3-C: Foreground Temple Location Intelligence ====================
    fun hasTempleLocationPermission(): Boolean =
        locationProvider.hasCoarsePermission() || locationProvider.hasFinePermission()

    fun hasFineTempleLocationPermission(): Boolean =
        locationProvider.hasFinePermission()

    fun isDeviceLocationServiceEnabled(): Boolean =
        locationProvider.isLocationEnabled()

    fun requestCurrentDeviceLocation(
        mode: com.example.location.LocationRequestMode = com.example.location.LocationRequestMode.APPROXIMATE
    ) {
        templeLocationJob?.cancel()
        templeLocationJob = viewModelScope.launch {
            val result = templeLocationCoordinator.fetchDeviceLocation(mode = mode)
            if (result is com.example.location.LocationFetchResult.Failure) {
                val isTe = _uiState.value.userPreferences.language == Language.TELUGU
                val msg = when (result.reason) {
                    com.example.location.LocationFailureReason.SERVICES_DISABLED ->
                        if (isTe) "దయచేసి డివైస్ లోకేషన్ (GPS) ఆన్ చేయండి." else "Please turn on device Location (GPS)."
                    com.example.location.LocationFailureReason.TIMEOUT ->
                        if (isTe) "స్థానం పొందడానికి సమయం మించిపోయింది. నగరాన్ని మాన్యువల్‌గా ఎంచుకోవచ్చు."
                        else "Location request timed out. You can select a city manually."
                    com.example.location.LocationFailureReason.PROVIDER_UNAVAILABLE ->
                        if (isTe) "ఈ డివైస్‌లో లోకేషన్ ప్రొవైడర్ అందుబాటులో లేదు."
                        else "Location provider is unavailable on this device."
                    com.example.location.LocationFailureReason.PERMISSION_DENIED ->
                        if (isTe) "లోకేషన్ అనుమతి ఇవ్వబడలేదు. నగరాన్ని మాన్యువల్‌గా ఎంచుకోండి."
                        else "Location permission denied. Choose a city manually."
                    com.example.location.LocationFailureReason.PERMANENTLY_DENIED ->
                        if (isTe) "సెట్టింగ్స్‌లో లోకేషన్ అనుమతిని ఆన్ చేయండి లేదా నగరాన్ని ఎంచుకోండి."
                        else "Enable location permission in Settings or choose a city manually."
                    com.example.location.LocationFailureReason.STALE_LOCATION ->
                        if (isTe) "తాజా స్థానం లభించలేదు. మళ్లీ ప్రయత్నించండి."
                        else "No fresh location fix available. Please try again."
                    com.example.location.LocationFailureReason.CANCELLED -> null
                    else ->
                        if (isTe) "ప్రస్తుత స్థానం పొందడం సాధ్యం కాలేదు." else "Could not retrieve current location."
                }
                if (msg != null) showMessage(msg)
            }
        }
    }

    fun refreshTempleLocation() {
        val currentMode = templeLocationCoordinator.state.value.activeRequestMode
        requestCurrentDeviceLocation(currentMode)
    }

    fun cancelTempleLocationFetch() {
        templeLocationJob?.cancel()
        templeLocationJob = null
        templeLocationCoordinator.markCancelled()
    }

    fun onTempleLocationPermissionDenied(permanentlyDenied: Boolean) {
        templeLocationCoordinator.onPermissionDenied(permanentlyDenied)
    }

    fun selectTempleManualCity(city: City) {
        templeLocationJob?.cancel()
        repository.setTempleOriginCity(city)
        templeLocationCoordinator.selectManualCity(city)
    }

    fun clearTempleLocationPreference() {
        templeLocationJob?.cancel()
        repository.setTempleOriginCity(null)
        val panchangCity = _uiState.value.userPreferences.selectedCity
        templeLocationCoordinator.clearToCity(panchangCity)
        val isTe = _uiState.value.userPreferences.language == Language.TELUGU
        showMessage(
            if (isTe) "ఆలయాల స్థానం ${panchangCity.nameTe} కి మార్చబడింది"
            else "Temple origin reset to ${panchangCity.nameEn}"
        )
    }

    fun applyTempleCityToPanchangam(city: City) {
        setCity(city)
        val isTe = _uiState.value.userPreferences.language == Language.TELUGU
        showMessage(
            if (isTe) "పంచాంగం నగరం కూడా ${city.nameTe} గా మార్చబడింది"
            else "Panchangam city also updated to ${city.nameEn}"
        )
    }

    fun formatPlanShareText(plan: com.example.data.temple.PilgrimagePlan, includeNotes: Boolean = false): String {
        val prefs = _uiState.value.userPreferences
        val origin = _uiState.value.templeOrigin
        val fallbackCity = prefs.selectedCity
        val originLabel = if (origin.hasValidCoordinates) {
            if (origin is com.example.location.TempleDiscoveryOrigin.DeviceLocation) {
                if (prefs.language == Language.TELUGU) "ప్రస్తుత స్థానం" else "Current Location"
            } else {
                origin.displayLabel(prefs.language)
            }
        } else {
            if (prefs.language == Language.TELUGU) fallbackCity.nameTe else fallbackCity.nameEn
        }
        val originLat = origin.latitude ?: fallbackCity.latitude
        val originLon = origin.longitude ?: fallbackCity.longitude
        return pilgrimagePlannerRepository.formatShareItinerary(
            plan = plan,
            language = prefs.language,
            originCityName = originLabel,
            originLat = originLat,
            originLon = originLon,
            includeNotes = includeNotes
        )
    }

    override fun onCleared() {
        super.onCleared()
        unregisterLocalDataCleared()
        templeLocationJob?.cancel()
        radioPlayerManager.stop()
    }
}
