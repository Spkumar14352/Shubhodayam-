package com.example.screens

import java.time.LocalDate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsCricket
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TempleHindu
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AiPanditMessage
import com.example.components.LiveStatusPill
import com.example.components.TempleSunriseHeroArt
import com.example.data.model.City
import com.example.data.model.Language
import com.example.data.model.MoreDestination
import com.example.data.model.Rasi
import com.example.data.model.ThemeMode
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.ShubhodayaSpacing
import com.example.ui.theme.muhurthamColors

private data class MoreFeatureTile(
    val id: String,
    val destination: MoreDestination?, // null indicates external tab shortcut like Live TV
    val titleTe: String,
    val titleEn: String,
    val keywords: String,
    val icon: ImageVector,
    val lightBg: Color,
    val darkBg: Color,
    val iconTintLight: Color,
    val iconTintDark: Color,
    val showLivePill: Boolean = false,
    val isPremiumHighlight: Boolean = false,
    val testTag: String
)

@Composable
fun MoreScreen(
    currentDestination: MoreDestination,
    language: Language,
    selectedCity: City,
    selectedRasi: Rasi,
    themeMode: ThemeMode,
    notificationsEnabled: Boolean,
    selectedRadioCategory: String,
    radioStations: List<com.example.data.model.RadioBrowserStation>,
    isRadioLoadingStations: Boolean,
    radioPlayerState: com.example.services.RadioPlayerState,
    cricketMatches: List<com.example.data.model.LiveCricketMatch>,
    isCricketLoading: Boolean,
    cricketMinutesAgo: Long,
    cricketMessage: String?,
    onRefreshCricket: () -> Unit,
    aiPanditMessages: List<AiPanditMessage>,
    isPanditThinking: Boolean,
    onNavigate: (MoreDestination) -> Unit,
    onBack: () -> Unit,
    onLanguageChange: (Language) -> Unit,
    onCityChange: (City) -> Unit,
    onRasiChange: (Rasi) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onNotificationsToggle: (Boolean) -> Unit,
    morningNotifEnabled: Boolean = true,
    morningNotifTime: String = "06:30",
    rahuReminderEnabled: Boolean = true,
    festivalReminderEnabled: Boolean = true,
    horoscopeNotifEnabled: Boolean = true,
    horoscopeNotifTime: String = "07:00",
    newsDigestEnabled: Boolean = true,
    newsDigestTime: String = "08:00",
    cricketMatchDayEnabled: Boolean = true,
    cricketPreMatchEnabled: Boolean = true,
    cricketMatchStartEnabled: Boolean = false,
    cricketMatchResultEnabled: Boolean = false,
    onMorningNotifToggle: (Boolean) -> Unit = {},
    onMorningTimeChange: (String) -> Unit = {},
    onRahuReminderToggle: (Boolean) -> Unit = {},
    onFestivalReminderToggle: (Boolean) -> Unit = {},
    onHoroscopeNotifToggle: (Boolean) -> Unit = {},
    onHoroscopeTimeChange: (String) -> Unit = {},
    onNewsDigestToggle: (Boolean) -> Unit = {},
    onNewsDigestTimeChange: (String) -> Unit = {},
    onCricketMatchDayToggle: (Boolean) -> Unit = {},
    onCricketPreMatchToggle: (Boolean) -> Unit = {},
    onCricketMatchStartToggle: (Boolean) -> Unit = {},
    onCricketMatchResultToggle: (Boolean) -> Unit = {},
    onTestNotification: (String) -> Unit = {},
    onSelectRadioCategory: (String) -> Unit,
    onSelectRadioStation: (com.example.data.model.RadioBrowserStation) -> Unit,
    onToggleRadioPlay: () -> Unit,
    onStopRadio: () -> Unit = {},
    onClearRadioError: () -> Unit = {},
    onSendPanditMessage: (String) -> Unit,
    onRetryPanditMessage: (String) -> Unit = {},
    onRegeneratePanditMessage: (String) -> Unit = {},
    onClearPanditConversation: () -> Unit = {},
    onCancelPanditRequest: () -> Unit = {},
    panditContextLabel: String = "",
    panditMode: com.example.services.PanditMode = com.example.services.PanditMode.GENERAL,
    panditSelectedProfileId: String? = null,
    panditSelectedCategory: com.example.services.PanditQuestionCategory? = null,
    panditAstrologySummaryLine: String? = null,
    panditConsentGranted: Boolean = false,
    panditConsentPreviewLines: List<String> = emptyList(),
    onSelectPanditMode: (com.example.services.PanditMode) -> Unit = {},
    onSelectPanditProfile: (String) -> Unit = {},
    onSelectCategoryAndSendPandit: (com.example.services.PanditQuestionCategory, String) -> Unit = { _, q -> onSendPanditMessage(q) },
    onRequestPanditConsentPreview: () -> Unit = {},
    onGrantPanditConsent: (com.example.services.PanditMode) -> Unit = {},
    onRevokePanditConsent: () -> Unit = {},
    savedGreetingName: String = "",
    savedCreations: List<com.example.data.model.SavedGreeting> = emptyList(),
    onSaveGreetingName: (String) -> Unit = {},
    onSaveCreation: (com.example.data.model.SavedGreeting) -> Unit = {},
    onDeleteCreation: (String) -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    babyNameShortlist: List<com.example.data.model.ShortlistedName> = emptyList(),
    onToggleBabyNameShortlist: (com.example.data.model.ShortlistedName) -> Unit = {},
    onBabyNamesCardShared: () -> Unit = {},
    numerologyProfiles: List<com.example.data.model.NumerologyProfile> = emptyList(),
    selectedNumerologyProfileId: String? = null,
    onSaveNumerologyProfile: (com.example.data.model.NumerologyProfile) -> Unit = {},
    onDeleteNumerologyProfile: (String) -> Unit = {},
    onSelectNumerologyProfile: (String) -> Unit = {},
    onNumerologyCardShared: () -> Unit = {},
    eclipses: List<com.example.data.eclipses.Eclipse>? = null,
    onOpenLiveTv: () -> Unit = {},
    devotionalUserState: com.example.data.repository.DevotionalUserState = com.example.data.repository.DevotionalUserState(),
    selectedDevotionalId: String? = null,
    onSelectDevotionalEntry: (String) -> Unit = {},
    onCloseDevotionalEntry: () -> Unit = {},
    onToggleDevotionalFavorite: (String) -> Unit = {},
    onDevotionalTextSizeChange: (Float) -> Unit = {},
    onDevotionalReadingModeChange: (Boolean) -> Unit = {},
    onPlayDevotionalAudio: (com.example.services.AudioTrackItem, List<com.example.services.AudioTrackItem>) -> Unit = { _, _ -> },
    onSeekAudioTo: (Long) -> Unit = {},
    onNextAudioTrack: () -> Unit = {},
    onPreviousAudioTrack: () -> Unit = {},
    onSetAudioSleepTimer: (Int?) -> Unit = {},
    poojaCompanionState: com.example.data.repository.PoojaCompanionState = com.example.data.repository.PoojaCompanionState(),
    selectedPoojaId: String? = null,
    startPoojaInGuidedMode: Boolean = false,
    onSelectPooja: (String, Boolean) -> Unit = { _, _ -> },
    onClosePooja: () -> Unit = {},
    onTogglePoojaFavorite: (String) -> Unit = {},
    onToggleFestivalFavorite: (String) -> Unit = {},
    onToggleSamagri: (String, String) -> Unit = { _, _ -> },
    onSetAllSamagri: (String, List<String>, Boolean) -> Unit = { _, _, _ -> },
    onAddCustomSamagri: (String, String, List<com.example.data.pooja.SamagriItem>) -> Boolean = { _, _, _ -> false },
    onRemoveCustomSamagri: (String, String) -> Unit = { _, _ -> },
    onResetChecklist: (String) -> Unit = {},
    onUpdatePoojaSession: (String, Int, Set<Int>, Boolean) -> Unit = { _, _, _, _ -> },
    onClearPoojaSession: () -> Unit = {},
    onPoojaTextSizeChange: (Float) -> Unit = {},
    onPoojaReadingModeChange: (Boolean) -> Unit = {},
    onUpdatePhase4BReminders: (com.example.data.repository.Phase4BReminderPreferences) -> Unit = {},
    userPreferences: com.example.data.repository.UserPreferences = com.example.data.repository.UserPreferences(),
    familyAndEventsState: com.example.data.repository.FamilyAndEventsState = com.example.data.repository.FamilyAndEventsState(),
    reminderCenterState: com.example.data.repository.ReminderCenterState = com.example.data.repository.ReminderCenterState(),
    onSelectActiveFamilyProfile: (String) -> Unit = {},
    onSaveFamilyProfile: (com.example.data.phase4c.FamilyProfile) -> Unit = {},
    onDeleteFamilyProfile: (String) -> Unit = {},
    onImportFamilyFromNumerology: () -> Int = { 0 },
    onSavePersonalEvent: (com.example.data.phase4c.PersonalEvent) -> Unit = {},
    onDeletePersonalEvent: (String) -> Unit = {},
    onTogglePersonalEventEnabled: (String) -> Unit = {},
    onClearAllLocalFamilyData: () -> Unit = {},
    birthProfilesState: com.example.astrology.birthprofile.BirthProfilesState = com.example.astrology.birthprofile.BirthProfilesState(),
    kundaliUiState: com.example.KundaliUiState = com.example.KundaliUiState.Idle,
    dashaUiState: com.example.DashaUiState = com.example.DashaUiState.Idle,
    dashaYearConvention: com.example.astrology.dasha.DashaYearConvention = com.example.astrology.dasha.DashaYearConvention.MEAN_JULIAN_365_25,
    transitReferenceDate: LocalDate = LocalDate.now(),
    transitUiState: com.example.TransitUiState = com.example.TransitUiState.Idle,
    transitEventsUiState: com.example.TransitEventsUiState = com.example.TransitEventsUiState.Idle,
    onSelectDashaYearConvention: (com.example.astrology.dasha.DashaYearConvention) -> Unit = {},
    onRetryDasha: () -> Unit = {},
    onSelectTransitDate: (LocalDate) -> Unit = {},
    onSearchTransitEvents: (Int) -> Unit = {},
    onCancelTransitEventSearch: () -> Unit = {},
    compatibilityUiState: com.example.CompatibilityUiState = com.example.CompatibilityUiState.Idle,
    compatibilityPersonAId: String? = null,
    compatibilityPersonBId: String? = null,
    compatibilityRoleMode: com.example.astrology.compatibility.CompatibilityRoleMode =
        com.example.astrology.compatibility.CompatibilityRoleMode.SHOW_BOTH_ORDERINGS,
    compatibilityIncludeRegional: Boolean = true,
    compatibilityIncludeKuja: Boolean = true,
    onSelectCompatibilityA: (String?) -> Unit = {},
    onSelectCompatibilityB: (String?) -> Unit = {},
    onSelectCompatibilityRoleMode: (com.example.astrology.compatibility.CompatibilityRoleMode) -> Unit = {},
    onToggleCompatibilityRegional: (Boolean) -> Unit = {},
    onToggleCompatibilityKuja: (Boolean) -> Unit = {},
    onSwapCompatibility: () -> Unit = {},
    onCompareCompatibility: () -> Unit = {},
    onClearCompatibility: () -> Unit = {},
    onSelectActiveBirthProfile: (String) -> Unit = {},
    onSaveBirthProfile: (
        com.example.astrology.birthprofile.BirthProfile,
        (com.example.astrology.birthprofile.SaveBirthProfileResult) -> Unit
    ) -> Unit = { _, cb ->
        cb(com.example.astrology.birthprofile.SaveBirthProfileResult.Failed(com.example.astrology.birthprofile.StorageError.ENCRYPTION_UNAVAILABLE))
    },
    onDeleteBirthProfile: (String, (Boolean) -> Unit) -> Unit = { _, cb -> cb(false) },
    onClearAllBirthProfiles: ((Boolean) -> Unit) -> Unit = { cb -> cb(false) },
    onRetryLoadBirthProfiles: () -> Unit = {},
    onResetLockedBirthProfileStorage: (Boolean, (Boolean) -> Unit) -> Unit = { _, cb -> cb(false) },
    onViewKundaliForProfile: (String) -> Unit = {},
    onDismissBirthProfileError: () -> Unit = {},
    onToggleFestivalSubscription: (String) -> Unit = {},
    onSetPersonalEventRemindersEnabled: (Boolean) -> Unit = {},
    onSetShowUpcomingEventOnWidget: (Boolean) -> Unit = {},
    onClearReminderHistory: () -> Unit = {},
    onTriggerTestNotificationWithResult: (String) -> Boolean = { false },
    templeUserState: com.example.data.temple.TempleUserState = com.example.data.temple.TempleUserState(),
    pilgrimagePlannerState: com.example.data.temple.PilgrimagePlannerState = com.example.data.temple.PilgrimagePlannerState(),
    selectedTempleId: String? = null,
    onSelectTemple: (String?) -> Unit = {},
    onToggleTempleFavorite: (String) -> Unit = {},
    onToggleTempleVisited: (String) -> Unit = {},
    onSaveTempleNote: (String, String) -> Unit = { _, _ -> },
    onCreatePilgrimagePlan: (String, String?, String) -> Unit = { _, _, _ -> },
    onCreatePlanWithTemple: (String, String) -> Unit = { _, _ -> },
    onDeletePilgrimagePlan: (String) -> Unit = {},
    onSelectActivePilgrimagePlan: (String) -> Unit = {},
    onAddTempleToPlan: (String, String) -> Unit = { _, _ -> },
    onRemoveStopFromPlan: (String, String) -> Unit = { _, _ -> },
    onMovePlanStopUp: (String, String) -> Unit = { _, _ -> },
    onMovePlanStopDown: (String, String) -> Unit = { _, _ -> },
    onTogglePlanStopVisited: (String, String) -> Unit = { _, _ -> },
    onOptimizePlanOrder: (String, Double, Double) -> Unit = { _, _, _ -> },
    onClearTempleHistory: () -> Unit = {},
    onAddPilgrimagePlanReminder: (String) -> Unit = {},
    onFormatPlanShareText: (com.example.data.temple.PilgrimagePlan, Boolean) -> String = { _, _ -> "" },
    templeOrigin: com.example.location.TempleDiscoveryOrigin? = null,
    isFetchingTempleLocation: Boolean = false,
    templeLocationError: com.example.location.LocationFailureReason? = null,
    onRequestCurrentLocation: (com.example.location.LocationRequestMode) -> Unit = {},
    onRefreshTempleLocation: () -> Unit = {},
    onCancelTempleLocationFetch: () -> Unit = {},
    onTempleLocationPermissionDenied: (Boolean) -> Unit = {},
    onSelectTempleManualCity: (City) -> Unit = {},
    onClearTempleLocationPreference: () -> Unit = {},
    onApplyTempleCityToPanchangam: (City) -> Unit = {},
    modifier: Modifier = Modifier
) {
    when (currentDestination) {
        MoreDestination.DEVOTIONAL -> DevotionalLibraryScreen(
            language = language,
            userState = devotionalUserState,
            selectedEntryId = selectedDevotionalId,
            playerState = radioPlayerState,
            onSelectEntry = onSelectDevotionalEntry,
            onCloseEntry = onCloseDevotionalEntry,
            onToggleFavorite = onToggleDevotionalFavorite,
            onTextSizeChange = onDevotionalTextSizeChange,
            onReadingModeChange = onDevotionalReadingModeChange,
            onPlayAudio = onPlayDevotionalAudio,
            onTogglePlay = onToggleRadioPlay,
            onSeekTo = onSeekAudioTo,
            onNextTrack = onNextAudioTrack,
            onPreviousTrack = onPreviousAudioTrack,
            onSetSleepTimer = onSetAudioSleepTimer,
            onBack = onBack
        )
        MoreDestination.POOJA -> PoojaVidhanamScreen(
            language = language,
            companionState = poojaCompanionState,
            selectedPoojaId = selectedPoojaId,
            startInGuidedMode = startPoojaInGuidedMode,
            onSelectPooja = onSelectPooja,
            onClosePooja = onClosePooja,
            onToggleFavorite = onTogglePoojaFavorite,
            onToggleSamagri = onToggleSamagri,
            onSetAllSamagri = onSetAllSamagri,
            onAddCustomSamagri = onAddCustomSamagri,
            onRemoveCustomSamagri = onRemoveCustomSamagri,
            onResetChecklist = onResetChecklist,
            onUpdateSession = onUpdatePoojaSession,
            onClearSession = onClearPoojaSession,
            onTextSizeChange = onPoojaTextSizeChange,
            onReadingModeChange = onPoojaReadingModeChange,
            onUpdateReminders = onUpdatePhase4BReminders,
            onOpenDevotionalEntry = { id ->
                onNavigate(MoreDestination.DEVOTIONAL)
                onSelectDevotionalEntry(id)
            },
            onOpenVrathams = { onNavigate(MoreDestination.VRATHAMS) },
            onBack = onBack
        )
        MoreDestination.VRATHAMS -> VrathamLibraryScreen(
            language = language,
            reminders = poojaCompanionState.reminders,
            onUpdateReminders = onUpdatePhase4BReminders,
            onOpenPooja = { id ->
                onNavigate(MoreDestination.POOJA)
                onSelectPooja(id, false)
            },
            onOpenDevotional = { id ->
                onNavigate(MoreDestination.DEVOTIONAL)
                onSelectDevotionalEntry(id)
            },
            onBack = onBack
        )
        MoreDestination.MY_FAMILY -> FamilyProfilesScreen(
            language = language,
            profiles = familyAndEventsState.profiles,
            activeProfileId = familyAndEventsState.activeProfileId,
            events = familyAndEventsState.events,
            numerologyProfileCount = numerologyProfiles.size,
            onBack = onBack,
            onSelectActive = onSelectActiveFamilyProfile,
            onSaveProfile = onSaveFamilyProfile,
            onDeleteProfile = onDeleteFamilyProfile,
            onImportFromNumerology = onImportFamilyFromNumerology,
            onSaveEvent = onSavePersonalEvent,
            onDeleteEvent = onDeletePersonalEvent,
            onToggleEventEnabled = onTogglePersonalEventEnabled,
            onClearAllLocalData = onClearAllLocalFamilyData
        )
        MoreDestination.REMINDERS -> ReminderCenterScreen(
            language = language,
            userPreferences = userPreferences,
            phase4BReminders = poojaCompanionState.reminders,
            reminderCenter = reminderCenterState,
            personalEvents = familyAndEventsState.events,
            onBack = onBack,
            onSetGlobalNotifications = onNotificationsToggle,
            onSetMorningEnabled = onMorningNotifToggle,
            onSetRahuEnabled = onRahuReminderToggle,
            onSetFestivalEveEnabled = onFestivalReminderToggle,
            onUpdatePhase4BReminders = onUpdatePhase4BReminders,
            onSetPersonalEventRemindersEnabled = onSetPersonalEventRemindersEnabled,
            onSetShowUpcomingEventOnWidget = onSetShowUpcomingEventOnWidget,
            onToggleFestivalSubscription = onToggleFestivalSubscription,
            onTriggerTestNotification = onTriggerTestNotificationWithResult,
            onClearHistory = onClearReminderHistory
        )
        MoreDestination.TEMPLES -> TempleDirectoryScreen(
            language = language,
            selectedCity = selectedCity,
            userState = templeUserState,
            plans = pilgrimagePlannerState.plans,
            selectedTempleId = selectedTempleId,
            onSelectTemple = onSelectTemple,
            onToggleFavorite = onToggleTempleFavorite,
            onToggleVisited = onToggleTempleVisited,
            onSaveNote = onSaveTempleNote,
            onAddToPlan = onAddTempleToPlan,
            onCreatePlanWithTemple = onCreatePlanWithTemple,
            onClearHistory = onClearTempleHistory,
            onOpenDevotionalEntry = { id ->
                onSelectDevotionalEntry(id)
                onNavigate(MoreDestination.DEVOTIONAL)
            },
            onOpenPoojaEntry = { id ->
                onSelectPooja(id, false)
                onNavigate(MoreDestination.POOJA)
            },
            onOpenPlanner = { onNavigate(MoreDestination.PILGRIMAGE_PLANNER) },
            onShowMessage = onShowMessage,
            onBack = onBack,
            templeOrigin = templeOrigin,
            isFetchingLocation = isFetchingTempleLocation,
            locationError = templeLocationError,
            recentLocationIds = userPreferences.recentLocationIds,
            hasLocationOverride = userPreferences.templeOriginCityId != null,
            onRequestCurrentLocation = onRequestCurrentLocation,
            onRefreshLocation = onRefreshTempleLocation,
            onCancelLocationFetch = onCancelTempleLocationFetch,
            onPermissionDenied = onTempleLocationPermissionDenied,
            onSelectManualCity = onSelectTempleManualCity,
            onClearLocationPreference = onClearTempleLocationPreference,
            onApplyCityToPanchangam = onApplyTempleCityToPanchangam
        )
        MoreDestination.PILGRIMAGE_PLANNER -> {
            var showPlannerLocationSelector by androidx.compose.runtime.remember {
                androidx.compose.runtime.mutableStateOf(false)
            }
            val plannerLocationRequester = com.example.components.rememberForegroundLocationRequester(
                language = language,
                onRequestLocation = onRequestCurrentLocation,
                onPermissionDenied = onTempleLocationPermissionDenied,
                onChooseManually = { showPlannerLocationSelector = true }
            )
            PilgrimagePlannerScreen(
                language = language,
                selectedCity = selectedCity,
                plannerState = pilgrimagePlannerState,
                onCreatePlan = onCreatePilgrimagePlan,
                onDeletePlan = onDeletePilgrimagePlan,
                onSelectPlan = onSelectActivePilgrimagePlan,
                onAddStop = onAddTempleToPlan,
                onRemoveStop = onRemoveStopFromPlan,
                onMoveStopUp = onMovePlanStopUp,
                onMoveStopDown = onMovePlanStopDown,
                onToggleStopVisited = onTogglePlanStopVisited,
                onOptimizeOrder = onOptimizePlanOrder,
                onOpenTempleDetail = { id ->
                    onSelectTemple(id)
                    onNavigate(MoreDestination.TEMPLES)
                },
                onAddPlanReminder = onAddPilgrimagePlanReminder,
                onFormatShareText = onFormatPlanShareText,
                onShowMessage = onShowMessage,
                onBack = onBack,
                templeOrigin = templeOrigin,
                onOpenLocationSelector = { showPlannerLocationSelector = true }
            )
            if (showPlannerLocationSelector) {
                com.example.components.SmartLocationSelectorDialog(
                    language = language,
                    activeOrigin = templeOrigin ?: com.example.location.TempleDiscoveryOrigin.ManualCity(selectedCity),
                    panchangCity = selectedCity,
                    recentLocationIds = userPreferences.recentLocationIds,
                    isFetchingLocation = isFetchingTempleLocation,
                    hasLocationOverride = userPreferences.templeOriginCityId != null,
                    onRequestCurrentLocation = { mode -> plannerLocationRequester.requestWithRationale(mode) },
                    onRefreshLocation = onRefreshTempleLocation,
                    onCancelLocationFetch = onCancelTempleLocationFetch,
                    onSelectManualCity = onSelectTempleManualCity,
                    onClearLocationPreference = onClearTempleLocationPreference,
                    onApplyCityToPanchangam = onApplyTempleCityToPanchangam,
                    onDismiss = { showPlannerLocationSelector = false }
                )
            }
        }
        MoreDestination.RADIO -> RadioScreen(
            language = language,
            selectedCategory = selectedRadioCategory,
            stations = radioStations,
            isLoading = isRadioLoadingStations,
            playerState = radioPlayerState,
            onSelectCategory = onSelectRadioCategory,
            onSelectStation = onSelectRadioStation,
            onTogglePlay = onToggleRadioPlay,
            onStop = onStopRadio,
            onClearError = onClearRadioError,
            onBack = onBack
        )
        MoreDestination.CRICKET -> CricketSubScreen(
            language = language,
            matches = cricketMatches,
            isLoading = isCricketLoading,
            minutesAgo = cricketMinutesAgo,
            infoMessage = cricketMessage,
            onRefresh = onRefreshCricket,
            onBack = onBack
        )
        MoreDestination.HOROSCOPE -> HoroscopeSubScreen(
            language = language,
            selectedRasi = selectedRasi,
            onSelectRasi = onRasiChange,
            onBack = onBack
        )
        MoreDestination.BIRTH_PROFILES -> com.example.screens.birthprofiles.BirthProfilesScreen(
            language = language,
            state = birthProfilesState,
            familyProfiles = familyAndEventsState.profiles,
            onBack = onBack,
            onSelectActive = onSelectActiveBirthProfile,
            onSaveProfile = onSaveBirthProfile,
            onDeleteProfile = onDeleteBirthProfile,
            onClearAllProfiles = onClearAllBirthProfiles,
            onRetryLoad = onRetryLoadBirthProfiles,
            onResetLockedStorage = onResetLockedBirthProfileStorage,
            onViewKundali = onViewKundaliForProfile,
            onDismissErrorBanner = onDismissBirthProfileError,
            onShowMessage = onShowMessage,
            onOpenPremium = { onNavigate(MoreDestination.PREMIUM) },
        )
        MoreDestination.JANMA_KUNDALI -> com.example.screens.kundali.JanmaKundaliScreen(
            language = language,
            birthProfilesState = birthProfilesState,
            kundaliUiState = kundaliUiState,
            onSelectProfile = onViewKundaliForProfile,
            onManageProfiles = { onNavigate(MoreDestination.BIRTH_PROFILES) },
            onBack = onBack,
            dashaUiState = dashaUiState,
            dashaYearConvention = dashaYearConvention,
            transitReferenceDate = transitReferenceDate,
            transitUiState = transitUiState,
            transitEventsUiState = transitEventsUiState,
            onSelectDashaYearConvention = onSelectDashaYearConvention,
            onRetryDasha = onRetryDasha,
            onSelectTransitDate = onSelectTransitDate,
            onSearchTransitEvents = onSearchTransitEvents,
            onCancelTransitEventSearch = onCancelTransitEventSearch,
            onOpenPremium = { onNavigate(MoreDestination.PREMIUM) },
        )
        MoreDestination.MARRIAGE_COMPATIBILITY -> com.example.screens.compatibility.CompatibilityScreen(
            language = language,
            birthProfilesState = birthProfilesState,
            compatibilityUiState = compatibilityUiState,
            selectedPersonAId = compatibilityPersonAId,
            selectedPersonBId = compatibilityPersonBId,
            roleMode = compatibilityRoleMode,
            includeRegional = compatibilityIncludeRegional,
            includeKuja = compatibilityIncludeKuja,
            onSelectPersonA = onSelectCompatibilityA,
            onSelectPersonB = onSelectCompatibilityB,
            onSelectRoleMode = onSelectCompatibilityRoleMode,
            onToggleRegional = onToggleCompatibilityRegional,
            onToggleKuja = onToggleCompatibilityKuja,
            onSwap = onSwapCompatibility,
            onCompare = onCompareCompatibility,
            onClear = onClearCompatibility,
            onManageProfiles = { onNavigate(MoreDestination.BIRTH_PROFILES) },
            onBack = onBack,
            onOpenPremium = { onNavigate(MoreDestination.PREMIUM) },
        )
        MoreDestination.AI_PANDIT -> AiPanditSubScreen(
            language = language,
            messages = aiPanditMessages,
            isThinking = isPanditThinking,
            contextLabel = panditContextLabel,
            onSendMessage = onSendPanditMessage,
            onRetryMessage = onRetryPanditMessage,
            onRegenerateMessage = onRegeneratePanditMessage,
            onClearConversation = onClearPanditConversation,
            onCancelRequest = onCancelPanditRequest,
            onShowMessage = onShowMessage,
            onBack = onBack,
            panditMode = panditMode,
            birthProfiles = birthProfilesState.profiles,
            selectedProfileId = panditSelectedProfileId,
            selectedCategory = panditSelectedCategory,
            astrologySummaryLine = panditAstrologySummaryLine,
            consentGranted = panditConsentGranted,
            consentPreviewLines = panditConsentPreviewLines,
            onSelectMode = onSelectPanditMode,
            onSelectProfile = onSelectPanditProfile,
            onSelectCategoryAndSend = onSelectCategoryAndSendPandit,
            onRequestConsentPreview = onRequestPanditConsentPreview,
            onGrantConsent = onGrantPanditConsent,
            onRevokeConsent = onRevokePanditConsent,
            onManageProfiles = { onNavigate(MoreDestination.BIRTH_PROFILES) },
            onOpenPremium = { onNavigate(MoreDestination.PREMIUM) },
        )
        MoreDestination.FESTIVALS -> FestivalsSubScreen(
            language = language,
            selectedCity = selectedCity,
            companionState = poojaCompanionState,
            onToggleFestivalFavorite = onToggleFestivalFavorite,
            onToggleChecklistItem = onToggleSamagri,
            onUpdateReminders = onUpdatePhase4BReminders,
            onOpenPooja = { id ->
                onNavigate(MoreDestination.POOJA)
                onSelectPooja(id, false)
            },
            onOpenDevotional = { id ->
                onNavigate(MoreDestination.DEVOTIONAL)
                onSelectDevotionalEntry(id)
            },
            onBack = onBack
        )
        MoreDestination.GREETINGS -> GreetingsScreen(
            language = language,
            savedUserName = savedGreetingName,
            savedCreations = savedCreations,
            onSaveUserName = onSaveGreetingName,
            onSaveCreation = onSaveCreation,
            onDeleteCreation = onDeleteCreation,
            onBack = onBack,
            onShowMessage = onShowMessage
        )
        MoreDestination.BABY_NAMES -> BabyNamesScreen(
            language = language,
            defaultCity = selectedCity,
            shortlist = babyNameShortlist,
            onToggleShortlist = onToggleBabyNameShortlist,
            onCardShared = onBabyNamesCardShared,
            onBack = onBack
        )
        MoreDestination.GRAHANAM -> GrahanamScreen(
            language = language,
            city = selectedCity,
            eclipses = eclipses,
            onCardShared = onBabyNamesCardShared,
            onBack = onBack
        )
        MoreDestination.MUHURTHAMS -> MuhurthamScreen(
            language = language,
            city = selectedCity,
            onCardShared = onBabyNamesCardShared,
            onBack = onBack
        )
        MoreDestination.SHUBHALEKHA -> ShubhalekhaScreen(
            language = language,
            city = selectedCity,
            onCardShared = onBabyNamesCardShared,
            onBack = onBack
        )
        MoreDestination.NUMEROLOGY -> NumerologyScreen(
            language = language,
            profiles = numerologyProfiles,
            selectedProfileId = selectedNumerologyProfileId,
            onSaveProfile = onSaveNumerologyProfile,
            onDeleteProfile = onDeleteNumerologyProfile,
            onSelectProfile = onSelectNumerologyProfile,
            onCardShared = onNumerologyCardShared,
            onBack = onBack
        )
        MoreDestination.UTILITIES -> com.example.utilities.UtilitiesScreen(
            language = language,
            onBack = onBack
        )
        MoreDestination.SETTINGS -> SettingsSubScreen(
            language = language,
            selectedCity = selectedCity,
            selectedRasi = selectedRasi,
            themeMode = themeMode,
            notificationsEnabled = notificationsEnabled,
            morningNotifEnabled = morningNotifEnabled,
            morningNotifTime = morningNotifTime,
            rahuReminderEnabled = rahuReminderEnabled,
            festivalReminderEnabled = festivalReminderEnabled,
            horoscopeNotifEnabled = horoscopeNotifEnabled,
            horoscopeNotifTime = horoscopeNotifTime,
            newsDigestEnabled = newsDigestEnabled,
            newsDigestTime = newsDigestTime,
            cricketMatchDayEnabled = cricketMatchDayEnabled,
            cricketPreMatchEnabled = cricketPreMatchEnabled,
            cricketMatchStartEnabled = cricketMatchStartEnabled,
            cricketMatchResultEnabled = cricketMatchResultEnabled,
            onLanguageChange = onLanguageChange,
            onCityChange = onCityChange,
            onRasiChange = onRasiChange,
            onThemeModeChange = onThemeModeChange,
            onNotificationsToggle = onNotificationsToggle,
            onMorningNotifToggle = onMorningNotifToggle,
            onMorningTimeChange = onMorningTimeChange,
            onRahuReminderToggle = onRahuReminderToggle,
            onFestivalReminderToggle = onFestivalReminderToggle,
            onHoroscopeNotifToggle = onHoroscopeNotifToggle,
            onHoroscopeTimeChange = onHoroscopeTimeChange,
            onNewsDigestToggle = onNewsDigestToggle,
            onNewsDigestTimeChange = onNewsDigestTimeChange,
            onCricketMatchDayToggle = onCricketMatchDayToggle,
            onCricketPreMatchToggle = onCricketPreMatchToggle,
            onCricketMatchStartToggle = onCricketMatchStartToggle,
            onCricketMatchResultToggle = onCricketMatchResultToggle,
            onTestNotification = onTestNotification,
            onBack = onBack
        )
        MoreDestination.PREMIUM -> PremiumSubScreen(
            language = language,
            onBack = onBack
        )
        MoreDestination.NONE -> {
            MoreHubContent(
                language = language,
                onNavigate = onNavigate,
                onOpenLiveTv = onOpenLiveTv,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun MoreHubContent(
    language: Language,
    onNavigate: (MoreDestination) -> Unit,
    onOpenLiveTv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU
    var searchQuery by remember { mutableStateOf("") }

    val allTiles = remember {
        listOf(
            MoreFeatureTile(
                id = "devotional",
                destination = MoreDestination.DEVOTIONAL,
                titleTe = "భక్తి గ్రంథాలయం",
                titleEn = "Devotional Library",
                keywords = "slokas mantras stotrams suprabhatam ashtottara bhajans harathi stories",
                icon = Icons.AutoMirrored.Filled.MenuBook,
                lightBg = Color(0xFFFFF4E0),
                darkBg = Color(0xFF232018),
                iconTintLight = Color(0xFF9C5D00),
                iconTintDark = Color(0xFFF5C451),
                testTag = "more_grid_devotional"
            ),
            MoreFeatureTile(
                id = "pooja",
                destination = MoreDestination.POOJA,
                titleTe = "పూజా విధానం",
                titleEn = "Pooja Vidhanam",
                keywords = "pooja puja vidhanam samagri guided nitya ganesh shiva lakshmi deepa",
                icon = Icons.Default.SelfImprovement,
                lightBg = Color(0xFFFFF1E6),
                darkBg = Color(0xFF261F18),
                iconTintLight = Color(0xFFBF5A12),
                iconTintDark = Color(0xFFF5B85C),
                testTag = "more_grid_pooja"
            ),
            MoreFeatureTile(
                id = "vrathams",
                destination = MoreDestination.VRATHAMS,
                titleTe = "వ్రతాలు & పర్వాలు",
                titleEn = "Vrathams",
                keywords = "vratham vrat ekadashi pradosham somavaram sankashti purnima amavasya",
                icon = Icons.Default.Celebration,
                lightBg = Color(0xFFEDF7F4),
                darkBg = Color(0xFF142726),
                iconTintLight = Color(0xFF0E6E61),
                iconTintDark = Color(0xFF6CE0CE),
                testTag = "more_grid_vrathams"
            ),
            MoreFeatureTile(
                id = "my_family",
                destination = MoreDestination.MY_FAMILY,
                titleTe = "నా కుటుంబం",
                titleEn = "My Family",
                keywords = "family profile birthday anniversary events local private",
                icon = Icons.Default.People,
                lightBg = Color(0xFFEAF7F1),
                darkBg = Color(0xFF132721),
                iconTintLight = Color(0xFF0E6E52),
                iconTintDark = Color(0xFF6FE0BD),
                testTag = "more_grid_my_family"
            ),
            MoreFeatureTile(
                id = "reminders",
                destination = MoreDestination.REMINDERS,
                titleTe = "రిమైండర్లు",
                titleEn = "Reminders",
                keywords = "notifications alerts festival morning rahu personal event history",
                icon = Icons.Default.NotificationsActive,
                lightBg = Color(0xFFFFF5E6),
                darkBg = Color(0xFF282014),
                iconTintLight = Color(0xFFC06A12),
                iconTintDark = Color(0xFFF5C15C),
                testTag = "more_grid_reminders"
            ),
            MoreFeatureTile(
                id = "temples",
                destination = MoreDestination.TEMPLES,
                titleTe = "ఆలయ దర్శిని",
                titleEn = "Temple Directory",
                keywords = "temples ap ts tirumala srisailam yadadri bhadrachalam nearby map gis",
                icon = Icons.Default.TempleHindu,
                lightBg = Color(0xFFFFF3E6),
                darkBg = Color(0xFF2B2014),
                iconTintLight = Color(0xFFB35D0B),
                iconTintDark = Color(0xFFF2BC72),
                testTag = "more_grid_temples"
            ),
            MoreFeatureTile(
                id = "pilgrimage_planner",
                destination = MoreDestination.PILGRIMAGE_PLANNER,
                titleTe = "తీర్థయాత్ర ప్లానర్",
                titleEn = "Pilgrimage Planner",
                keywords = "pilgrimage yatra itinerary route trip planner stops temples",
                icon = Icons.Default.Route,
                lightBg = Color(0xFFE7F4F6),
                darkBg = Color(0xFF10242A),
                iconTintLight = Color(0xFF0A6674),
                iconTintDark = Color(0xFF66DAE8),
                testTag = "more_grid_pilgrimage_planner"
            ),
            MoreFeatureTile(
                id = "radio",
                destination = MoreDestination.RADIO,
                titleTe = "తెలుగు రేడియో",
                titleEn = "Live Telugu Radio",
                keywords = "fm music devotional air akashvani songs",
                icon = Icons.Default.Radio,
                lightBg = Color(0xFFE7F6F2),
                darkBg = Color(0xFF102A2B),
                iconTintLight = Color(0xFF0F6B5D),
                iconTintDark = Color(0xFF66E2CC),
                showLivePill = true,
                testTag = "more_grid_radio"
            ),
            MoreFeatureTile(
                id = "livetv",
                destination = null,
                titleTe = "లైవ్ టీవీ",
                titleEn = "Live TV",
                keywords = "tv channels bhakthi svbc news youtube",
                icon = Icons.Default.LiveTv,
                lightBg = Color(0xFFFDF3E6),
                darkBg = Color(0xFF1A252B),
                iconTintLight = Color(0xFFC86D14),
                iconTintDark = Color(0xFFF3B552),
                testTag = "more_grid_livetv"
            ),
            MoreFeatureTile(
                id = "festivals",
                destination = MoreDestination.FESTIVALS,
                titleTe = "పండుగల క్యాలెండర్",
                titleEn = "Festival Calendar",
                keywords = "pandugalu ekadashi ugadi sankranti calendar",
                icon = Icons.Default.CalendarMonth,
                lightBg = Color(0xFFFFF5E8),
                darkBg = Color(0xFF1E2626),
                iconTintLight = Color(0xFFD96B16),
                iconTintDark = Color(0xFFF5A94C),
                testTag = "more_grid_festivals"
            ),
            MoreFeatureTile(
                id = "horoscope",
                destination = MoreDestination.HOROSCOPE,
                titleTe = "రాశి ఫలాలు",
                titleEn = "Daily Horoscope",
                keywords = "rasi phalalu zodiac mesha simha astrology",
                icon = Icons.Default.Star,
                lightBg = Color(0xFFF3ECFC),
                darkBg = Color(0xFF1D1E32),
                iconTintLight = Color(0xFF6D3FB8),
                iconTintDark = Color(0xFFC09CFF),
                testTag = "more_grid_horoscope"
            ),
            MoreFeatureTile(
                id = "birth_profiles",
                destination = MoreDestination.BIRTH_PROFILES,
                titleTe = "జన్మ వివరాలు",
                titleEn = "Birth Profiles",
                keywords = "birth details kundali janma vivaralu birthplace timezone family astrology",
                icon = Icons.Default.AutoAwesome,
                lightBg = Color(0xFFE7F3F2),
                darkBg = Color(0xFF102A2A),
                iconTintLight = Color(0xFF062F30),
                iconTintDark = Color(0xFFD6A344),
                testTag = "more_grid_birth_profiles"
            ),
            MoreFeatureTile(
                id = "janma_kundali",
                destination = MoreDestination.JANMA_KUNDALI,
                titleTe = "జన్మ జాతకం",
                titleEn = "Janma Kundali",
                keywords = "janma kundali rashi chart lagna nakshatra navagraha astrology d1",
                icon = Icons.Default.GridView,
                lightBg = Color(0xFFF6EFE0),
                darkBg = Color(0xFF1C2625),
                iconTintLight = Color(0xFF062F30),
                iconTintDark = Color(0xFFD6A344),
                testTag = "more_grid_janma_kundali"
            ),
            MoreFeatureTile(
                id = "marriage_compatibility",
                destination = MoreDestination.MARRIAGE_COMPATIBILITY,
                titleTe = "వివాహ పొంతన",
                titleEn = "Marriage Compatibility",
                keywords = "marriage compatibility vivaha pontana ashtakoota guna milan porutham kuja dosha matching",
                icon = Icons.Default.FavoriteBorder,
                lightBg = Color(0xFFF9F1E2),
                darkBg = Color(0xFF1A2827),
                iconTintLight = Color(0xFF062F30),
                iconTintDark = Color(0xFFD6A344),
                testTag = "more_grid_marriage_compatibility"
            ),
            MoreFeatureTile(
                id = "ai_pandit",
                destination = MoreDestination.AI_PANDIT,
                titleTe = "AI వేద పండితుడు",
                titleEn = "AI Vedic Pandit",
                keywords = "pandit ask dharma vedic puja vastu assistant",
                icon = Icons.Default.Psychology,
                lightBg = Color(0xFFEEEBFC),
                darkBg = Color(0xFF1A1F33),
                iconTintLight = Color(0xFF5E35B1),
                iconTintDark = Color(0xFFA58BFF),
                testTag = "more_grid_ai_pandit"
            ),
            MoreFeatureTile(
                id = "shubhalekha",
                destination = MoreDestination.SHUBHALEKHA,
                titleTe = "శుభలేఖ",
                titleEn = "Invitation Maker",
                keywords = "wedding card invitation pelli gruhapravesam",
                icon = Icons.Default.MailOutline,
                lightBg = Color(0xFFFFF2E2),
                darkBg = Color(0xFF232220),
                iconTintLight = Color(0xFFD97706),
                iconTintDark = Color(0xFFF5B841),
                testTag = "more_grid_shubhalekha"
            ),
            MoreFeatureTile(
                id = "greetings",
                destination = MoreDestination.GREETINGS,
                titleTe = "శుభాకాంక్షలు",
                titleEn = "Greetings & Cards",
                keywords = "wishes good morning birthday festival whatsapp card",
                icon = Icons.Default.CardGiftcard,
                lightBg = Color(0xFFFCECF3),
                darkBg = Color(0xFF281C28),
                iconTintLight = Color(0xFFC2185B),
                iconTintDark = Color(0xFFF48FB1),
                testTag = "more_grid_greetings"
            ),
            MoreFeatureTile(
                id = "muhurthams",
                destination = MoreDestination.MUHURTHAMS,
                titleTe = "ముహూర్తాలు",
                titleEn = "Muhurthams",
                keywords = "marriage housewarming vehicle auspicious dates",
                icon = Icons.Default.EventAvailable,
                lightBg = Color(0xFFFDF3E6),
                darkBg = Color(0xFF212420),
                iconTintLight = Color(0xFF9E5A14),
                iconTintDark = Color(0xFFE6B35C),
                testTag = "more_grid_muhurthams"
            ),
            MoreFeatureTile(
                id = "grahanam",
                destination = MoreDestination.GRAHANAM,
                titleTe = "గ్రహణాలు",
                titleEn = "Grahanam (Eclipses)",
                keywords = "surya chandra eclipse sutak timings",
                icon = Icons.Default.DarkMode,
                lightBg = Color(0xFFFFF4E3),
                darkBg = Color(0xFF1F2229),
                iconTintLight = Color(0xFFC9780F),
                iconTintDark = Color(0xFFF6B94E),
                testTag = "more_grid_grahanam"
            ),
            MoreFeatureTile(
                id = "baby_names",
                destination = MoreDestination.BABY_NAMES,
                titleTe = "తెలుగు బేబీ పేర్లు",
                titleEn = "Telugu Baby Names",
                keywords = "boy girl nakshatra pada naming",
                icon = Icons.Default.ChildCare,
                lightBg = Color(0xFFE4F6F6),
                darkBg = Color(0xFF11292C),
                iconTintLight = Color(0xFF00796B),
                iconTintDark = Color(0xFF64DFCE),
                testTag = "more_grid_baby_names"
            ),
            MoreFeatureTile(
                id = "numerology",
                destination = MoreDestination.NUMEROLOGY,
                titleTe = "సంఖ్యా శాస్త్రం",
                titleEn = "Numerology",
                keywords = "moolank bhagyank chaldean name number",
                icon = Icons.Default.AutoAwesome,
                lightBg = Color(0xFFF3ECFC),
                darkBg = Color(0xFF1F1D2E),
                iconTintLight = Color(0xFF6A1B9A),
                iconTintDark = Color(0xFFE5C158),
                testTag = "more_grid_numerology"
            ),
            MoreFeatureTile(
                id = "cricket",
                destination = MoreDestination.CRICKET,
                titleTe = "లైవ్ క్రికెట్ స్కోర్లు",
                titleEn = "Live Cricket Scores",
                keywords = "ipl india match scorecard sports",
                icon = Icons.Default.SportsCricket,
                lightBg = Color(0xFFEDF6EA),
                darkBg = Color(0xFF152924),
                iconTintLight = Color(0xFF2E7D32),
                iconTintDark = Color(0xFF7CE09B),
                testTag = "more_grid_cricket"
            ),
            MoreFeatureTile(
                id = "utilities",
                destination = MoreDestination.UTILITIES,
                titleTe = "కాలిక్యులేటర్లు",
                titleEn = "Utilities & Calculators",
                keywords = "emi gst bmi vaddi chit fund converter tools",
                icon = Icons.Default.Calculate,
                lightBg = Color(0xFFEBF6EB),
                darkBg = Color(0xFF122B24),
                iconTintLight = Color(0xFF1B7A43),
                iconTintDark = Color(0xFFF0B94D),
                testTag = "more_grid_utilities"
            ),
            MoreFeatureTile(
                id = "settings",
                destination = MoreDestination.SETTINGS,
                titleTe = "సెట్టింగ్స్",
                titleEn = "Settings",
                keywords = "language theme city notifications preferences",
                icon = Icons.Default.Settings,
                lightBg = Color(0xFFEDF3F2),
                darkBg = Color(0xFF152527),
                iconTintLight = Color(0xFF0F5E59),
                iconTintDark = Color(0xFF8CE6D5),
                testTag = "more_grid_settings"
            ),
            MoreFeatureTile(
                id = "premium",
                destination = MoreDestination.PREMIUM,
                titleTe = "ప్రీమియం",
                titleEn = "Go Premium",
                keywords = "ad free gold membership upgrade",
                icon = Icons.Default.WorkspacePremium,
                lightBg = Color(0xFFFFF3DC),
                darkBg = Color(0xFF262116),
                iconTintLight = Color(0xFFC47A0A),
                iconTintDark = Color(0xFFF5C451),
                isPremiumHighlight = true,
                testTag = "more_grid_premium"
            )
        )
    }

    val filteredTiles = remember(searchQuery, allTiles) {
        if (searchQuery.isBlank()) {
            allTiles
        } else {
            val q = searchQuery.trim().lowercase()
            allTiles.filter { tile ->
                tile.titleTe.lowercase().contains(q) ||
                    tile.titleEn.lowercase().contains(q) ||
                    tile.keywords.contains(q)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("more_screen")
    ) {
        // Header Row with golden grid icon, bilingual title, and miniature temple art
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.GridView,
                    contentDescription = null,
                    tint = muhurtham.goldAccent,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (isTelugu) "మరిన్ని సేవలు" else "More Features",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (isTelugu) "More Features" else "మరిన్ని సేవలు",
                        fontFamily = RobotoFontFamily,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            TempleSunriseHeroArt(
                isDark = muhurtham.isDark,
                modifier = Modifier
                    .size(width = 88.dp, height = 52.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        }

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 4.dp)
                .testTag("more_search_input"),
            placeholder = {
                Column {
                    Text(
                        text = if (isTelugu) "సేవలు వెతకండి..." else "Search features...",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            )
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (filteredTiles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isTelugu) "\"$searchQuery\" కోసం ఏ సేవ దొరకలేదు" else "No features match \"$searchQuery\"",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = ShubhodayaSpacing.screenHorizontal,
                    end = ShubhodayaSpacing.screenHorizontal,
                    top = 4.dp,
                    bottom = 24.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredTiles, key = { it.id }) { tile ->
                    MoreHubFeatureCard(
                        tile = tile,
                        isTelugu = isTelugu,
                        isDark = muhurtham.isDark,
                        onClick = {
                            if (tile.destination != null) {
                                onNavigate(tile.destination)
                            } else {
                                onOpenLiveTv()
                            }
                        }
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    com.example.ads.ShubhodayaAdaptiveBannerAd(
                        testTag = "more_ad_banner"
                    )
                }
            }
        }
    }
}

@Composable
private fun MoreHubFeatureCard(
    tile: MoreFeatureTile,
    isTelugu: Boolean,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val containerColor = if (isDark) tile.darkBg else tile.lightBg
    val iconTint = if (isDark) tile.iconTintDark else tile.iconTintLight

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(114.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(tile.testTag),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(
            width = if (tile.isPremiumHighlight) 1.2.dp else 0.8.dp,
            color = when {
                tile.isPremiumHighlight -> muhurtham.goldAccent.copy(alpha = 0.75f)
                isDark -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(30.dp)
                )

                if (tile.showLivePill) {
                    LiveStatusPill(isLive = true)
                }
            }

            Column {
                Text(
                    text = if (isTelugu) tile.titleTe else tile.titleEn,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isTelugu) tile.titleEn else tile.titleTe,
                    fontFamily = RobotoFontFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
