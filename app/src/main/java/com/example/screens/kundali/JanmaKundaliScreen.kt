package com.example.screens.kundali

import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.DashaUiState
import com.example.KundaliUiState
import com.example.TransitEventsUiState
import com.example.TransitUiState
import com.example.astrology.dasha.DashaYearConvention
import com.example.astrology.birthprofile.BirthProfile
import com.example.astrology.birthprofile.BirthProfilesState
import com.example.astrology.birthprofile.BirthTimeAccuracy
import com.example.astrology.kundali.AscendantCalculationResult
import com.example.astrology.kundali.BoundaryStability
import com.example.astrology.kundali.BoundaryTransition
import com.example.astrology.kundali.GrahaPosition
import com.example.astrology.kundali.HouseSystemType
import com.example.astrology.kundali.JanmaKundaliChart
import com.example.astrology.kundali.JanmaKundaliResult
import com.example.astrology.kundali.ResponsibleAstrologyNotice
import com.example.astrology.kundali.UnknownTimeBirthSummary
import com.example.data.model.Language
import com.example.ui.theme.BrandAntiqueGold
import com.example.ui.theme.BrandCream
import com.example.ui.theme.BrandDeepTeal
import com.example.ui.theme.BrandSecondaryTeal
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val utcTransitionFmt = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US).withZone(ZoneOffset.UTC)
private val kundaliDateFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val kundaliTimeFmt = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)

@Composable
fun JanmaKundaliScreen(
    language: Language,
    birthProfilesState: BirthProfilesState,
    kundaliUiState: KundaliUiState,
    onSelectProfile: (String) -> Unit,
    onManageProfiles: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    dashaUiState: DashaUiState = DashaUiState.Idle,
    dashaYearConvention: DashaYearConvention = DashaYearConvention.MEAN_JULIAN_365_25,
    transitReferenceDate: LocalDate = LocalDate.now(),
    transitUiState: TransitUiState = TransitUiState.Idle,
    transitEventsUiState: TransitEventsUiState = TransitEventsUiState.Idle,
    onSelectDashaYearConvention: (DashaYearConvention) -> Unit = {},
    onRetryDasha: () -> Unit = {},
    onSelectTransitDate: (LocalDate) -> Unit = {},
    onSearchTransitEvents: (Int) -> Unit = {},
    onCancelTransitEventSearch: () -> Unit = {},
    onOpenPremium: () -> Unit = {},
) {
    BackHandler { onBack() }
    val isTe = language == Language.TELUGU
    val entitlement by com.example.billing.EntitlementManager.entitlement.collectAsStateWithLifecycle()
    val isGoldUnlocked = com.example.billing.FeatureAccessPolicy.isGoldUnlocked(entitlement)
    var selectedTab by remember { mutableStateOf(KundaliTab.OVERVIEW) }
    var showGeneralTransitsWhenEmpty by remember { mutableStateOf(false) }
    var selectedRashiIndex by remember { mutableStateOf<Int?>(null) }
    var selectedD9RashiIndex by remember { mutableStateOf<Int?>(null) }
    var selectedHouseSystem by remember { mutableStateOf(HouseSystemType.WHOLE_SIGN) }

    val activeProfile = birthProfilesState.activeProfile ?: birthProfilesState.profiles.firstOrNull()
    val loadedResult = (kundaliUiState as? KundaliUiState.Loaded)?.result
    val fullChart = (loadedResult as? JanmaKundaliResult.FullChart)?.chart
    val unknownTimeSummary = (loadedResult as? JanmaKundaliResult.UnknownTimeSummary)?.summary
    val availableTabs = remember(fullChart, unknownTimeSummary) {
        when {
            fullChart != null -> KundaliTab.entries
            unknownTimeSummary != null -> listOf(KundaliTab.OVERVIEW, KundaliTab.DASHA, KundaliTab.TRANSITS)
            else -> emptyList()
        }
    }
    if (availableTabs.isNotEmpty() && selectedTab !in availableTabs) {
        selectedTab = availableTabs.first()
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("janma_kundali_screen"),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Deep Teal Shubhodayam Header
            Surface(color = BrandDeepTeal, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(BrandDeepTeal, BrandSecondaryTeal)))
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("kundali_back_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = if (isTe) "వెనక్కి" else "Back",
                                tint = BrandCream,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isTe) "జన్మ జాతకం" else "Janma Kundali",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandCream,
                            )
                            Text(
                                text = if (isTe) {
                                    "D1 • D9 • భావం • మహాదశ • గోచారం"
                                } else {
                                    "D1 • D9 • Bhava • Dasha • Transits"
                                },
                                fontSize = 11.5.sp,
                                color = BrandAntiqueGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = onManageProfiles,
                            modifier = Modifier.testTag("kundali_manage_profiles_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = if (isTe) "జన్మ వివరాలు మార్చు" else "Manage birth profiles",
                                tint = BrandCream,
                            )
                        }
                    }
                }
            }

            // Scrollable Navigation (Full chart: all tabs; Unknown time: Overview, Dasha, Transits)
            if (availableTabs.isNotEmpty() && !birthProfilesState.hasLockedEncryptedData && activeProfile != null) {
                val activeTabIdx = availableTabs.indexOf(selectedTab).coerceAtLeast(0)
                ScrollableTabRow(
                    selectedTabIndex = activeTabIdx,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = BrandSecondaryTeal,
                    edgePadding = 12.dp,
                    modifier = Modifier.fillMaxWidth().testTag("kundali_tab_row"),
                ) {
                    availableTabs.forEach { tab ->
                        Tab(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(tab.testTag),
                            text = {
                                Text(
                                    text = tab.label(language),
                                    fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                )
                            },
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Locked storage state takes precedence
                if (birthProfilesState.hasLockedEncryptedData) {
                    item {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            modifier = Modifier.fillMaxWidth().testTag("kundali_storage_locked_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = if (isTe) "జన్మ వివరాల స్టోరేజ్ లాక్ చేయబడింది" else "Birth Profile Storage Is Locked",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Text(
                                    text = if (isTe) {
                                        "ఎన్క్రిప్టెడ్ ప్రొఫైళ్లు భద్రంగా ఉంచబడ్డాయి. దయచేసి జన్మ వివరాల స్క్రీన్‌లో మళ్లీ ప్రయత్నించండి."
                                    } else {
                                        "Encrypted profiles are preserved on device. Open Birth Profiles to retry decryption or authorize a reset."
                                    },
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Button(
                                    onClick = onManageProfiles,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("kundali_open_locked_profiles_btn"),
                                ) {
                                    Text(if (isTe) "జన్మ వివరాలు తెరవండి" else "Open Birth Profiles")
                                }
                            }
                        }
                    }
                    return@LazyColumn
                }

                // Empty state
                if (activeProfile == null) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().testTag("kundali_no_profile_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp).fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    Icons.Default.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp),
                                )
                                Text(
                                    text = if (isTe) "జన్మ వివరాలు జోడించండి" else "Add a Birth Profile First",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                )
                                Text(
                                    text = if (isTe) {
                                        "D1 రాశి మరియు D9 నవాంశ చక్రం చూడటానికి మీ జన్మ తేదీ, సమయం మరియు జన్మస్థలం నమోదు చేయండి."
                                    } else {
                                        "Create an encrypted on-device birth profile to compute your D1 Rashi and D9 Navamsa charts offline."
                                    },
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Button(
                                    onClick = onManageProfiles,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BrandDeepTeal,
                                        contentColor = BrandCream,
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("kundali_create_profile_btn"),
                                ) {
                                    Text(if (isTe) "జన్మ వివరాలు నమోదు చేయండి" else "Manage Birth Profiles")
                                }
                                OutlinedButton(
                                    onClick = { showGeneralTransitsWhenEmpty = !showGeneralTransitsWhenEmpty },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("kundali_general_transits_toggle_btn"),
                                ) {
                                    Text(
                                        if (showGeneralTransitsWhenEmpty) {
                                            if (isTe) "గోచారం దాచు" else "Hide General Transits"
                                        } else {
                                            if (isTe) "సాధారణ గ్రహ గోచారం చూడండి" else "View General Transits"
                                        },
                                    )
                                }
                            }
                        }
                    }
                    if (showGeneralTransitsWhenEmpty) {
                        item {
                            PlanetaryTransitsTabSection(
                                transitUiState = transitUiState,
                                transitEventsUiState = transitEventsUiState,
                                referenceDate = transitReferenceDate,
                                displayTimeZoneId = "Asia/Kolkata",
                                language = language,
                                onSelectDate = onSelectTransitDate,
                                onSearchEvents = onSearchTransitEvents,
                                onCancelSearch = onCancelTransitEventSearch,
                            )
                        }
                    }
                    item { ResponsibleAstrologyCard(isTe) }
                    return@LazyColumn
                }

                // Profile switcher chips
                if (birthProfilesState.profiles.size > 1) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            birthProfilesState.profiles.forEach { profile ->
                                FilterChip(
                                    selected = profile.id == activeProfile.id,
                                    onClick = {
                                        selectedRashiIndex = null
                                        selectedD9RashiIndex = null
                                        onSelectProfile(profile.id)
                                    },
                                    label = { Text(profile.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("kundali_profile_chip_${profile.id}"),
                                )
                            }
                        }
                    }
                }

                item {
                    ProfileSummaryStrip(profile = activeProfile, language = language, onEdit = onManageProfiles)
                }

                when (kundaliUiState) {
                    KundaliUiState.Idle, is KundaliUiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp)
                                    .testTag("kundali_loading_indicator"),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    is KundaliUiState.Loaded -> {
                        when (val res = kundaliUiState.result) {
                            is JanmaKundaliResult.Blocked -> {
                                item {
                                    Card(
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                                        modifier = Modifier.fillMaxWidth().testTag("kundali_blocked_card"),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = res.readiness.label(language),
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                )
                                            }
                                            Text(
                                                text = res.readiness.message(language),
                                                fontSize = 12.5.sp,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            )
                                            OutlinedButton(
                                                onClick = onManageProfiles,
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("kundali_fix_profile_btn"),
                                            ) {
                                                Text(if (isTe) "వివరాలు సవరించండి" else "Edit Birth Profile")
                                            }
                                        }
                                    }
                                }
                            }
                            is JanmaKundaliResult.UnknownTimeSummary -> {
                                when (selectedTab) {
                                    KundaliTab.DASHA -> item {
                                        DashaTimelineTabSection(
                                            dashaUiState = dashaUiState,
                                            yearConvention = dashaYearConvention,
                                            displayTimeZoneId = activeProfile.birthplace.timeZoneId,
                                            language = language,
                                            onSelectYearConvention = onSelectDashaYearConvention,
                                            onRetry = onRetryDasha,
                                        )
                                    }
                                    KundaliTab.TRANSITS -> item {
                                        PlanetaryTransitsTabSection(
                                            transitUiState = transitUiState,
                                            transitEventsUiState = transitEventsUiState,
                                            referenceDate = transitReferenceDate,
                                            displayTimeZoneId = activeProfile.birthplace.timeZoneId,
                                            language = language,
                                            onSelectDate = onSelectTransitDate,
                                            onSearchEvents = onSearchTransitEvents,
                                            onCancelSearch = onCancelTransitEventSearch,
                                        )
                                    }
                                    else -> item { UnknownTimeSummarySection(res.summary, isTe) }
                                }
                            }
                            is JanmaKundaliResult.FullChart -> {
                                val chart = res.chart
                                when (selectedTab) {
                                    KundaliTab.OVERVIEW -> {
                                        if (chart.input.birthTimeAccuracy == BirthTimeAccuracy.APPROXIMATE) {
                                            item {
                                                ApproximateNonDefiniteBanner(
                                                    uncertaintyMinutes = chart.input.uncertaintyMinutes ?: 30,
                                                    isTe = isTe,
                                                )
                                            }
                                        } else if (!chart.uncertainty.isDefiniteD9Chart) {
                                            item { D9NonDefiniteBanner(chart = chart, isTe = isTe) }
                                        }
                                        item { KeyPlacementsSummaryCard(chart, isTe) }
                                        if (chart.uncertainty.warningsEn.isNotEmpty() || chart.uncertainty.detectedTransitions.isNotEmpty()) {
                                            item {
                                                UncertaintyWarningsCard(
                                                    warningsEn = chart.uncertainty.warningsEn,
                                                    warningsTe = chart.uncertainty.warningsTe,
                                                    transitions = chart.uncertainty.detectedTransitions,
                                                    isTe = isTe,
                                                )
                                            }
                                        }
                                        item {
                                            QuickChartActionsRow(
                                                isTe = isTe,
                                                onOpenD1 = { selectedTab = KundaliTab.D1_RASHI },
                                                onOpenD9 = { selectedTab = KundaliTab.D9_NAVAMSA },
                                                onOpenBhava = { selectedTab = KundaliTab.BHAVA },
                                                onOpenDasha = { selectedTab = KundaliTab.DASHA },
                                                onOpenTransits = { selectedTab = KundaliTab.TRANSITS },
                                            )
                                        }
                                        item { CalculationMethodCard(chart, isTe) }
                                    }
                                    KundaliTab.D1_RASHI -> {
                                        if (chart.input.birthTimeAccuracy == BirthTimeAccuracy.APPROXIMATE) {
                                            item {
                                                ApproximateNonDefiniteBanner(
                                                    uncertaintyMinutes = chart.input.uncertaintyMinutes ?: 30,
                                                    isTe = isTe,
                                                )
                                            }
                                        }
                                        item {
                                            Text(
                                                text = if (chart.input.birthTimeAccuracy == BirthTimeAccuracy.APPROXIMATE) {
                                                    if (isTe) "నమూనా దక్షిణ భారతీయ D1 రాశి చక్రం (నిర్ధారితం కాదు)" else "Nominal South Indian D1 Chart (Not Definite)"
                                                } else {
                                                    if (isTe) "దక్షిణ భారతీయ D1 రాశి చక్రం" else "South Indian D1 Rashi Chart"
                                                },
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                color = MaterialTheme.colorScheme.onBackground,
                                            )
                                        }
                                        item {
                                            SouthIndianRashiChart(
                                                chart = chart,
                                                language = language,
                                                selectedRashiIndex = selectedRashiIndex,
                                                onSelectRashi = { idx ->
                                                    selectedRashiIndex = if (selectedRashiIndex == idx) null else idx
                                                },
                                            )
                                        }
                                        item {
                                            Text(
                                                text = if (isTe) {
                                                    "ల: లగ్నం • (వ): భౌతిక గ్రహ వక్రం • *: రాహు/కేతు (సగటు చంద్ర పాతాలు, భౌతిక గ్రహాలు కావు)"
                                                } else {
                                                    "La: Lagna • (R): Physical planet retrograde • *: Rahu/Ketu (mean lunar nodes, not physical planets)"
                                                },
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        item { PlanetaryPositionsTable(chart.grahas, chart.ascendant, language) }
                                    }
                                    KundaliTab.D9_NAVAMSA -> {
                                        item {
                                            if (isGoldUnlocked) {
                                                NavamsaTabSection(
                                                    chart = chart,
                                                    language = language,
                                                    selectedD9RashiIndex = selectedD9RashiIndex,
                                                    onSelectD9Rashi = { idx ->
                                                        selectedD9RashiIndex = if (selectedD9RashiIndex == idx) null else idx
                                                    },
                                                )
                                            } else {
                                                com.example.ui.components.LockedFeatureCard(
                                                    language = language,
                                                    title = if (isTe) "వివరణాత్మక D9 నవాంశ చక్రం" else "Detailed D9 Navamsa Chart",
                                                    previewSummary = if (isTe) {
                                                        "మీ ప్రాథమిక రాశి, లగ్నం మరియు నక్షత్ర సారాంశం ఉచితం. పూర్తి D9 నవాంశ చక్రం మరియు గ్రహ బలాల విశ్లేషణ కోసం శుభోదయం గోల్డ్ చూడండి."
                                                    } else {
                                                        "Your basic Rashi, Lagna, and Nakshatra summary remain free. View Shubhodayam Gold to unlock the detailed D9 Navamsa chart and divisional placements."
                                                    },
                                                    onViewPlans = onOpenPremium,
                                                    testTag = "kundali_d9_locked_card",
                                                )
                                            }
                                        }
                                    }
                                    KundaliTab.BHAVA -> {
                                        item {
                                            if (isGoldUnlocked) {
                                                BhavaTabSection(
                                                    analysis = chart.bhavaAnalysis,
                                                    selectedSystem = selectedHouseSystem,
                                                    onSelectSystem = { selectedHouseSystem = it },
                                                    language = language,
                                                )
                                            } else {
                                                com.example.ui.components.LockedFeatureCard(
                                                    language = language,
                                                    title = if (isTe) "వివరణాత్మక భావ విశ్లేషణ" else "Detailed Bhava Analysis",
                                                    previewSummary = if (isTe) {
                                                        "పూర్తి 12 భావాల విభజన మరియు హౌస్ సిస్టమ్ పోలిక శుభోదయం గోల్డ్‌లో అందుబాటులో ఉంది."
                                                    } else {
                                                        "Full 12-house Bhava analysis and house system comparisons are part of Shubhodayam Gold."
                                                    },
                                                    onViewPlans = onOpenPremium,
                                                    testTag = "kundali_bhava_locked_card",
                                                )
                                            }
                                        }
                                    }
                                    KundaliTab.GRAHA_DETAILS -> {
                                        item {
                                            if (isGoldUnlocked) {
                                                GrahaDetailsTabSection(
                                                    details = chart.grahaDetails,
                                                    language = language,
                                                )
                                            } else {
                                                com.example.ui.components.LockedFeatureCard(
                                                    language = language,
                                                    title = if (isTe) "అధునాతన గ్రహ వివరాలు" else "Advanced Graha Interpretations",
                                                    previewSummary = if (isTe) {
                                                        "సవివరమైన గ్రహ స్థాయి, స్థితి మరియు అంశాల విశ్లేషణ కోసం శుభోదయం గోల్డ్ చూడండి."
                                                    } else {
                                                        "Detailed planetary dignities, degrees, and aspect breakdowns are available with Shubhodayam Gold."
                                                    },
                                                    onViewPlans = onOpenPremium,
                                                    testTag = "kundali_graha_locked_card",
                                                )
                                            }
                                        }
                                    }
                                    KundaliTab.DASHA -> {
                                        item {
                                            if (isGoldUnlocked) {
                                                DashaTimelineTabSection(
                                                    dashaUiState = dashaUiState,
                                                    yearConvention = dashaYearConvention,
                                                    displayTimeZoneId = activeProfile.birthplace.timeZoneId,
                                                    language = language,
                                                    onSelectYearConvention = onSelectDashaYearConvention,
                                                    onRetry = onRetryDasha,
                                                )
                                            } else {
                                                com.example.ui.components.LockedFeatureCard(
                                                    language = language,
                                                    title = if (isTe) "వింశోత్తరి మహాదశ & అంతర్దశ" else "Vimshottari Dasha Timeline",
                                                    previewSummary = if (isTe) {
                                                        "పూర్తి మహాదశ, అంతర్దశ మరియు ప్రత్యంతర్దశ కాలక్రమం శుభోదయం గోల్డ్‌లో అందుబాటులో ఉంది."
                                                    } else {
                                                        "Explore your full Mahadasha, Antardasha, and Pratyantardasha timeline with Shubhodayam Gold."
                                                    },
                                                    onViewPlans = onOpenPremium,
                                                    testTag = "kundali_dasha_locked_card",
                                                )
                                            }
                                        }
                                    }
                                    KundaliTab.TRANSITS -> {
                                        item {
                                            PlanetaryTransitsTabSection(
                                                transitUiState = transitUiState,
                                                transitEventsUiState = transitEventsUiState,
                                                referenceDate = transitReferenceDate,
                                                displayTimeZoneId = activeProfile.birthplace.timeZoneId,
                                                language = language,
                                                onSelectDate = onSelectTransitDate,
                                                onSearchEvents = onSearchTransitEvents,
                                                onCancelSearch = onCancelTransitEventSearch,
                                            )
                                        }
                                    }
                                    KundaliTab.METHODS -> {
                                        item {
                                            CalculationMethodsTabSection(
                                                chart = chart,
                                                isTe = isTe,
                                                dashaYearConvention = dashaYearConvention,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item { ResponsibleAstrologyCard(isTe) }
            }
        }
    }
}

@Composable
private fun QuickChartActionsRow(
    isTe: Boolean,
    onOpenD1: () -> Unit,
    onOpenD9: () -> Unit,
    onOpenBhava: () -> Unit,
    onOpenDasha: () -> Unit,
    onOpenTransits: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = onOpenD1,
            modifier = Modifier.heightIn(min = 48.dp).testTag("kundali_quick_open_d1"),
        ) {
            Text(if (isTe) "D1 రాశి చక్రం" else "Open D1 Chart")
        }
        OutlinedButton(
            onClick = onOpenD9,
            modifier = Modifier.heightIn(min = 48.dp).testTag("kundali_quick_open_d9"),
        ) {
            Text(if (isTe) "D9 నవాంశ చక్రం" else "Open D9 Navamsa")
        }
        OutlinedButton(
            onClick = onOpenBhava,
            modifier = Modifier.heightIn(min = 48.dp).testTag("kundali_quick_open_bhava"),
        ) {
            Text(if (isTe) "భావ చక్రం" else "Open Bhava")
        }
        OutlinedButton(
            onClick = onOpenDasha,
            modifier = Modifier.heightIn(min = 48.dp).testTag("kundali_quick_open_dasha"),
        ) {
            Text(if (isTe) "మహాదశ" else "Open Dasha")
        }
        OutlinedButton(
            onClick = onOpenTransits,
            modifier = Modifier.heightIn(min = 48.dp).testTag("kundali_quick_open_transits"),
        ) {
            Text(if (isTe) "గ్రహ గోచారం" else "Open Transits")
        }
    }
}

@Composable
private fun ProfileSummaryStrip(
    profile: BirthProfile,
    language: Language,
    onEdit: () -> Unit,
) {
    val isTe = language == Language.TELUGU
    val timeLabel = when (profile.birthTimeAccuracy) {
        BirthTimeAccuracy.UNKNOWN -> if (isTe) "సమయం తెలియదు" else "Time unknown"
        BirthTimeAccuracy.APPROXIMATE -> {
            val t = profile.effectiveBirthTime()?.format(kundaliTimeFmt) ?: "—"
            "$t (±${profile.uncertaintyMinutes ?: 30}m)"
        }
        BirthTimeAccuracy.EXACT -> profile.effectiveBirthTime()?.format(kundaliTimeFmt) ?: "—"
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("kundali_profile_strip"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = profile.displayName,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${profile.birthDate.format(kundaliDateFmt)} • $timeLabel",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${profile.birthplace.displayName(language)} • ${profile.birthplace.timeZoneId} • ${profile.birthplace.precision.label(language)}",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            OutlinedButton(
                onClick = onEdit,
                modifier = Modifier.heightIn(min = 48.dp).testTag("kundali_edit_active_profile_btn"),
            ) {
                Text(if (isTe) "మార్చు" else "Edit", fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ApproximateNonDefiniteBanner(uncertaintyMinutes: Int, isTe: Boolean) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("kundali_approximate_non_definite_banner"),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isTe) {
                        "సుమారు జన్మ సమయం (±$uncertaintyMinutes నిమి.) — నిర్ధారిత జాతకం కాదు"
                    } else {
                        "Approximate Birth Time (±$uncertaintyMinutes min) — Not a Definite Chart"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                    text = if (isTe) {
                        "ఈ చార్ట్ నమోదు చేసిన సమయానికి సంబంధించిన నమూనా మాత్రమే. D1 మరియు D9 సరిహద్దు స్థిరత్వాన్ని వేర్వేరుగా పరిశీలించండి."
                    } else {
                        "Displayed placements reflect the nominal midpoint only. Review D1 and D9 boundary stability and transition windows independently."
                    },
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@Composable
private fun KeyPlacementsSummaryCard(
    chart: JanmaKundaliChart,
    isTe: Boolean,
) {
    val lang = if (isTe) Language.TELUGU else Language.ENGLISH
    val u = chart.uncertainty
    val ascLabel = when (val asc = chart.ascendant) {
        is AscendantCalculationResult.Computed -> if (isTe) asc.rashi.nameTe else asc.rashi.nameEn
        is AscendantCalculationResult.Undefined -> if (isTe) "నిర్వచించబడదు" else "Undefined"
    }
    val d9AscLabel = chart.navamsa.navamsaLagna?.let { if (isTe) it.d9Rashi.nameTe else it.d9Rashi.nameEn }
        ?: if (isTe) "అందుబాటులో లేదు" else "Unavailable"
    val vargottamaLabel = if (chart.navamsa.vargottamaGrahas.isEmpty() && !chart.navamsa.isLagnaVargottama) {
        if (isTe) "లేవు" else "None"
    } else {
        buildList {
            if (chart.navamsa.isLagnaVargottama) add(if (isTe) "లగ్నం" else "Lagna")
            chart.navamsa.vargottamaGrahas.forEach { add(it.shortLabel(lang)) }
        }.joinToString(", ")
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = BrandDeepTeal),
        border = BorderStroke(1.dp, BrandAntiqueGold.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth().testTag("kundali_summary_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isTe) "జన్మ జాతక సారాంశం" else "Janma Kundali Summary",
                    color = BrandAntiqueGold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
                if (!u.isDefiniteChart || !u.isDefiniteD9Chart) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = BrandAntiqueGold.copy(alpha = 0.22f),
                    ) {
                        Text(
                            text = if (!u.isDefiniteChart) {
                                if (isTe) "నిర్ధారితం కాదు" else "Non-definite"
                            } else {
                                if (isTe) "D9 అనిశ్చితం" else "D9 non-definite"
                            },
                            color = BrandAntiqueGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SummaryMetric(
                    label = if (isTe) "జన్మ రాశి" else "Moon Sign (D1)",
                    value = if (isTe) chart.janmaRashi.nameTe else chart.janmaRashi.nameEn,
                    stability = u.moonRashiStability,
                    language = lang,
                    modifier = Modifier.weight(1f),
                )
                SummaryMetric(
                    label = if (isTe) "లగ్నం (D1)" else "Ascendant (D1)",
                    value = ascLabel,
                    stability = u.lagnaStability,
                    language = lang,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SummaryMetric(
                    label = if (isTe) "జన్మ నక్షత్రం" else "Birth Nakshatra",
                    value = if (isTe) chart.janmaNakshatra.nameTe else chart.janmaNakshatra.nameEn,
                    stability = u.moonNakshatraStability,
                    language = lang,
                    modifier = Modifier.weight(1f),
                )
                SummaryMetric(
                    label = if (isTe) "పాదం / అధిపతి" else "Pada / Lord",
                    value = "${chart.janmaNakshatra.pada} • ${chart.janmaNakshatraLord.shortLabel(lang)}",
                    stability = u.moonPadaStability,
                    language = lang,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SummaryMetric(
                    label = if (isTe) "నవాంశ లగ్నం (D9)" else "Navamsa Lagna (D9)",
                    value = d9AscLabel,
                    stability = u.d9LagnaStability,
                    language = lang,
                    modifier = Modifier.weight(1f),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isTe) "వర్గోత్తమం (D1=D9)" else "Vargottama (D1=D9)",
                        fontSize = 10.5.sp,
                        color = BrandCream.copy(alpha = 0.75f),
                    )
                    Text(
                        text = vargottamaLabel,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandCream,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    stability: BoundaryStability,
    language: Language,
    modifier: Modifier = Modifier,
) {
    val badgeColor = when (stability) {
        BoundaryStability.STABLE -> BrandCream.copy(alpha = 0.16f)
        BoundaryStability.CHANGES, BoundaryStability.UNAVAILABLE -> MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
        BoundaryStability.UNCERTAIN -> BrandAntiqueGold.copy(alpha = 0.35f)
    }
    Column(modifier = modifier.padding(end = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, fontSize = 10.5.sp, color = BrandCream.copy(alpha = 0.75f))
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = BrandCream,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Surface(shape = RoundedCornerShape(4.dp), color = badgeColor) {
            Text(
                text = stability.label(language),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = BrandCream,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun UnknownTimeSummarySection(summary: UnknownTimeBirthSummary, isTe: Boolean) {
    val lang = if (isTe) Language.TELUGU else Language.ENGLISH
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth().testTag("kundali_unknown_time_summary"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (isTe) "పుట్టిన సమయం తెలియదు — పరిమిత సారాంశం" else "Birth Time Unknown — Limited Day Summary",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            val msgs = if (isTe) summary.uncertainty.warningsTe else summary.uncertainty.warningsEn
            msgs.forEach { msg ->
                Text(text = "• $msg", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            HorizontalDivider()
            Text(
                text = (if (isTe) "స్థిర జన్మ రాశి: " else "Day-stable Moon Sign: ") +
                    (summary.stableMoonRashi?.let { if (isTe) it.nameTe else it.nameEn }
                        ?: if (isTe) "అందుబాటులో లేదు (ఆ రోజున మారింది)" else "Unavailable (changed during birth date)"),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = (if (isTe) "స్థిర జన్మ నక్షత్రం: " else "Day-stable Nakshatra: ") +
                    (summary.stableMoonNakshatra?.let { n ->
                        val name = if (isTe) n.nameTe else n.nameEn
                        val lord = summary.stableMoonNakshatraLord?.displayName(lang).orEmpty()
                        val pada = summary.stableMoonPada?.let { if (isTe) " (పాదం $it)" else " (Pada $it)" }.orEmpty()
                        "$name$pada • $lord"
                    } ?: if (isTe) "అందుబాటులో లేదు (ఆ రోజున మారింది)" else "Unavailable (changed during birth date)"),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = if (isTe) summary.methodNoteTe else summary.methodNoteEn,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun UncertaintyWarningsCard(
    warningsEn: List<String>,
    warningsTe: List<String>,
    transitions: List<BoundaryTransition>,
    isTe: Boolean,
) {
    val list = if (isTe) warningsTe else warningsEn
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, BrandAntiqueGold.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth().testTag("kundali_uncertainty_warnings"),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isTe) "ఖచ్చితత్వ & అనిశ్చితి గమనికలు" else "Precision & Uncertainty Warnings",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            list.forEach { w ->
                Text(text = "• $w", fontSize = 11.5.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            if (transitions.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = if (isTe) "గుర్తించిన సరిహద్దు మార్పు సమయాలు (UTC)" else "Detected Boundary Transition Windows (UTC)",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                transitions.take(12).forEach { tr ->
                    val label = if (isTe) "${tr.fromLabelTe} → ${tr.toLabelTe}" else "${tr.fromLabelEn} → ${tr.toLabelEn}"
                    val cat = when (tr.category) {
                        "LAGNA" -> if (isTe) "D1 లగ్నం" else "D1 Lagna"
                        "D9_LAGNA" -> if (isTe) "D9 లగ్నం" else "D9 Lagna"
                        "MOON_RASHI" -> if (isTe) "చంద్ర రాశి" else "Moon Rashi"
                        "D9_MOON" -> if (isTe) "D9 చంద్రుడు" else "D9 Moon"
                        "MOON_NAKSHATRA" -> if (isTe) "నక్షత్రం" else "Nakshatra"
                        "MOON_PADA" -> if (isTe) "పాదం" else "Pada"
                        else -> tr.category
                    }
                    val win = "${utcTransitionFmt.format(tr.windowStartUtc)}–${utcTransitionFmt.format(tr.windowEndUtc)} UTC"
                    Text(
                        text = "• $cat: $label ($win)",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanetaryPositionsTable(
    grahas: List<GrahaPosition>,
    ascendant: AscendantCalculationResult,
    language: Language,
) {
    val isTe = language == Language.TELUGU
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("kundali_graha_table"),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (isTe) "గ్రహ స్థితి పట్టిక (నిరయన / సాయన)" else "Planetary Positions (Sidereal & Tropical)",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
            )
            if (ascendant is AscendantCalculationResult.Computed) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BrandAntiqueGold.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isTe) "లగ్నం (Asc)" else "Lagna (Asc)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1.3f),
                    )
                    Text(
                        text = "${if (isTe) ascendant.rashi.nameTe else ascendant.rashi.nameEn} ${formatDegMinTab(ascendant.rashi.degreeInRashi)}",
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.weight(1.6f),
                    )
                    Text(
                        text = "${if (isTe) ascendant.nakshatra.nameTe else ascendant.nakshatra.nameEn} • P${ascendant.nakshatra.pada}",
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            HorizontalDivider()
            grahas.forEach { g ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("kundali_graha_row_${g.id.name.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1.3f)) {
                            Text(
                                text = g.id.displayName(language),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                            )
                            Text(
                                text = g.motionStatus.label(language),
                                fontSize = 10.sp,
                                color = if (g.isRetrogradeForChart) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        Column(modifier = Modifier.weight(1.6f)) {
                            Text(
                                text = "${if (isTe) g.rashi.nameTe else g.rashi.nameEn} ${formatDegMinTab(g.rashi.degreeInRashi)}",
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                            Text(
                                text = "Sid ${formatDegTab(g.siderealLongitudeDeg)} • Trp ${formatDegTab(g.tropicalLongitudeDeg)}",
                                fontSize = 9.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                        Column(modifier = Modifier.weight(1.5f)) {
                            Text(
                                text = "${if (isTe) g.nakshatra.nameTe else g.nakshatra.nameEn} • P${g.nakshatra.pada}",
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${if (isTe) "అధిపతి" else "Lord"}: ${g.nakshatraLord.shortLabel(language)}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (!g.id.isPhysicalPlanet) {
                        Text(
                            text = if (isTe) "గణిత చంద్ర పాతం (భౌతిక గ్రహం కాదు)" else "Mathematical lunar node (not a physical planet)",
                            fontSize = 9.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        }
    }
}

@Composable
private fun CalculationMethodCard(chart: JanmaKundaliChart, isTe: Boolean) {
    val m = chart.methodInfo
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("kundali_method_card"),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isTe) "గణన పద్ధతి" else "Calculation Method",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                )
            }
            Text(text = "• ${m.ephemerisEngine}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = "• ${m.ayanamsaName}: ${formatDegTab(m.ayanamsaDeg)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = "• ${m.navamsaRule} • ${m.conventionVersion}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = "• ${m.validationStatus}", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ResponsibleAstrologyCard(isTe: Boolean) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("kundali_responsible_disclaimer"),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = if (isTe) "బాధ్యతాయుత జ్యోతిష్య ప్రకటన" else "Responsible Astrology Notice",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (isTe) ResponsibleAstrologyNotice.NOTICE_TE else ResponsibleAstrologyNotice.NOTICE_EN,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
