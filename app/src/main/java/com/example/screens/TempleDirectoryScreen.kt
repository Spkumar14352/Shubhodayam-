package com.example.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TempleHindu
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.components.LocationErrorRecoveryBanner
import com.example.components.SmartLocationSelectorDialog
import com.example.components.openAppSettings
import com.example.components.openLocationSettings
import com.example.components.rememberForegroundLocationRequester
import com.example.data.model.City
import com.example.data.model.Language
import com.example.data.temple.GeoDistanceEngine
import com.example.data.temple.PilgrimagePlan
import com.example.data.temple.TempleCatalog
import com.example.data.temple.TempleCategory
import com.example.data.temple.TempleDeity
import com.example.data.temple.TempleRadiusFilter
import com.example.data.temple.TempleSortMode
import com.example.data.temple.TempleState
import com.example.data.temple.TempleUserState
import com.example.location.LocationAccuracyLevel
import com.example.location.LocationFailureReason
import com.example.location.LocationRequestMode
import com.example.location.TempleDiscoveryOrigin

private enum class TempleDirectoryTab {
    NEARBY,
    ALL,
    FAVORITES
}

@Composable
fun TempleDirectoryScreen(
    language: Language,
    selectedCity: City,
    userState: TempleUserState,
    plans: List<PilgrimagePlan>,
    selectedTempleId: String?,
    onSelectTemple: (String?) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleVisited: (String) -> Unit,
    onSaveNote: (String, String) -> Unit,
    onAddToPlan: (String, String) -> Unit,
    onCreatePlanWithTemple: (String, String) -> Unit,
    onClearHistory: () -> Unit = {},
    onOpenDevotionalEntry: (String) -> Unit = {},
    onOpenPoojaEntry: (String) -> Unit = {},
    onOpenPlanner: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    templeOrigin: TempleDiscoveryOrigin? = null,
    isFetchingLocation: Boolean = false,
    locationError: LocationFailureReason? = null,
    recentLocationIds: List<String> = emptyList(),
    hasLocationOverride: Boolean = false,
    onRequestCurrentLocation: (LocationRequestMode) -> Unit = {},
    onRefreshLocation: () -> Unit = {},
    onCancelLocationFetch: () -> Unit = {},
    onPermissionDenied: (Boolean) -> Unit = {},
    onSelectManualCity: (City) -> Unit = {},
    onClearLocationPreference: () -> Unit = {},
    onApplyCityToPanchangam: (City) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val effectiveOrigin = templeOrigin ?: TempleDiscoveryOrigin.ManualCity(selectedCity)
    val selectedTemple = remember(selectedTempleId) { selectedTempleId?.let { TempleCatalog.getById(it) } }

    if (selectedTemple != null) {
        val detailRefCity = (effectiveOrigin as? TempleDiscoveryOrigin.ManualCity)?.city ?: selectedCity
        TempleDetailScreen(
            temple = selectedTemple,
            language = language,
            referenceCity = detailRefCity,
            userState = userState,
            plans = plans,
            onBack = { onSelectTemple(null) },
            onToggleFavorite = onToggleFavorite,
            onToggleVisited = onToggleVisited,
            onSaveNote = onSaveNote,
            onAddToPlan = onAddToPlan,
            onCreatePlanWithTemple = onCreatePlanWithTemple,
            onSelectNearbyTemple = { onSelectTemple(it) },
            onOpenDevotionalEntry = onOpenDevotionalEntry,
            onOpenPoojaEntry = onOpenPoojaEntry,
            onShowMessage = onShowMessage,
            templeOrigin = effectiveOrigin,
            modifier = modifier
        )
        return
    }

    BackHandler { onBack() }

    val context = LocalContext.current
    val isTelugu = language == Language.TELUGU

    var activeTab by remember { mutableStateOf(TempleDirectoryTab.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var stateFilter by remember { mutableStateOf<TempleState?>(null) }
    var districtFilter by remember { mutableStateOf<String?>(null) }
    var deityFilter by remember { mutableStateOf<TempleDeity?>(null) }
    var categoryFilter by remember { mutableStateOf<TempleCategory?>(null) }
    var visitedOnly by remember { mutableStateOf(false) }
    var radiusFilter by remember { mutableStateOf(TempleRadiusFilter.ALL) }
    var sortMode by remember { mutableStateOf(TempleSortMode.NEAREST) }
    var showLocationSelector by remember { mutableStateOf(false) }

    val locationRequester = rememberForegroundLocationRequester(
        language = language,
        onRequestLocation = onRequestCurrentLocation,
        onPermissionDenied = onPermissionDenied,
        onChooseManually = { showLocationSelector = true }
    )

    val effectiveSort = if (activeTab == TempleDirectoryTab.NEARBY) TempleSortMode.NEAREST else sortMode
    val effectiveFavoritesOnly = activeTab == TempleDirectoryTab.FAVORITES
    val effectiveRadius = if (activeTab == TempleDirectoryTab.NEARBY && radiusFilter == TempleRadiusFilter.ALL) {
        TempleRadiusFilter.ALL
    } else {
        radiusFilter
    }

    val originLat = effectiveOrigin.latitude ?: selectedCity.latitude
    val originLon = effectiveOrigin.longitude ?: selectedCity.longitude
    val availableDistricts = remember(stateFilter) { TempleCatalog.districts(stateFilter) }
    val recentTemples = remember(userState.recentlyViewedIds) {
        userState.recentlyViewedIds.mapNotNull { TempleCatalog.getById(it) }.take(8)
    }

    val results = remember(
        searchQuery, stateFilter, districtFilter, deityFilter, categoryFilter,
        effectiveFavoritesOnly, visitedOnly, effectiveRadius, effectiveSort,
        userState.favoriteIds, userState.visitedDatesByTempleId, originLat, originLon
    ) {
        TempleCatalog.filterAndSort(
            query = searchQuery,
            stateFilter = stateFilter,
            districtFilter = districtFilter,
            deityFilter = deityFilter,
            categoryFilter = categoryFilter,
            favoritesOnly = effectiveFavoritesOnly,
            visitedOnly = visitedOnly,
            radiusFilter = effectiveRadius,
            sortMode = effectiveSort,
            favoriteIds = userState.favoriteIds,
            visitedIds = userState.visitedDatesByTempleId.keys,
            originLat = originLat,
            originLon = originLon
        )
    }

    val nextLargerRadius: TempleRadiusFilter? = remember(effectiveRadius) {
        when (effectiveRadius) {
            TempleRadiusFilter.KM_5 -> TempleRadiusFilter.KM_25
            TempleRadiusFilter.KM_10 -> TempleRadiusFilter.KM_50
            TempleRadiusFilter.KM_25 -> TempleRadiusFilter.KM_100
            TempleRadiusFilter.KM_50 -> TempleRadiusFilter.KM_150
            TempleRadiusFilter.KM_100 -> TempleRadiusFilter.KM_300
            TempleRadiusFilter.KM_150 -> TempleRadiusFilter.KM_300
            TempleRadiusFilter.KM_300 -> TempleRadiusFilter.ALL
            TempleRadiusFilter.ALL -> null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("temple_directory_screen")
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("temple_directory_back_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isTelugu) "వెనుకకు" else "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isTelugu) "ఆలయ దర్శిని (AP & TS)" else "Temple Directory (AP & TS)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isTelugu) "${TempleCatalog.entries.size} ప్రసిద్ధ క్షేత్రాలు • ఆఫ్‌లైన్" else "${TempleCatalog.entries.size} verified-source shrines • Offline",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onOpenPlanner,
                modifier = Modifier.testTag("open_pilgrimage_planner_btn")
            ) {
                Icon(
                    Icons.Default.Route,
                    contentDescription = if (isTelugu) "తీర్థయాత్ర ప్లానర్" else "Pilgrimage Planner",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Primary 3 Tabs: Nearby Temples | All Temples (default) | Favorites
        TabRow(selectedTabIndex = activeTab.ordinal) {
            Tab(
                selected = activeTab == TempleDirectoryTab.NEARBY,
                onClick = {
                    activeTab = TempleDirectoryTab.NEARBY
                    if (radiusFilter == TempleRadiusFilter.ALL) radiusFilter = TempleRadiusFilter.KM_150
                },
                text = { Text(if (isTelugu) "సమీప ఆలయాలు" else "Nearby", maxLines = 1) },
                modifier = Modifier.testTag("temple_tab_nearby")
            )
            Tab(
                selected = activeTab == TempleDirectoryTab.ALL,
                onClick = {
                    activeTab = TempleDirectoryTab.ALL
                    radiusFilter = TempleRadiusFilter.ALL
                },
                text = { Text(if (isTelugu) "అన్ని ఆలయాలు" else "All Temples", maxLines = 1) },
                modifier = Modifier.testTag("temple_tab_all")
            )
            Tab(
                selected = activeTab == TempleDirectoryTab.FAVORITES,
                onClick = { activeTab = TempleDirectoryTab.FAVORITES },
                text = {
                    Text(
                        if (isTelugu) "ఇష్టమైనవి (${userState.favoriteIds.size})" else "Favorites (${userState.favoriteIds.size})",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier.testTag("temple_tab_favorites")
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Active Location Origin Banner
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (effectiveOrigin is TempleDiscoveryOrigin.DeviceLocation) {
                                    Icons.Default.MyLocation
                                } else {
                                    Icons.Default.LocationCity
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isTelugu) {
                                        "దూరం: ${effectiveOrigin.displayLabel(language)}"
                                    } else {
                                        "From: ${effectiveOrigin.displayLabel(language)}"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitle = when (effectiveOrigin) {
                                    is TempleDiscoveryOrigin.DeviceLocation -> {
                                        val acc = GeoDistanceEngine.formatDistanceAccuracy(
                                            accuracyMeters = effectiveOrigin.fix.accuracyMeters,
                                            isApproximate = effectiveOrigin.fix.accuracyLevel == LocationAccuracyLevel.APPROXIMATE,
                                            language = language
                                        )
                                        val fresh = GeoDistanceEngine.formatFreshnessLabel(
                                            timestampMs = effectiveOrigin.fix.timestampMs,
                                            nowMs = System.currentTimeMillis(),
                                            language = language
                                        )
                                        "${effectiveOrigin.sourceLabel(language)} • $acc • $fresh"
                                    }
                                    is TempleDiscoveryOrigin.ManualCity -> {
                                        if (isTelugu) "మాన్యువల్ నగరం • సరళ రేఖ (Haversine) దూరాలు"
                                        else "Manual City • Straight-line Haversine distances"
                                    }
                                    is TempleDiscoveryOrigin.LocationUnavailable -> {
                                        if (isTelugu) "స్థానం అందుబాటులో లేదు • నగరాన్ని ఎంచుకోండి"
                                        else "Location unavailable • Choose a city"
                                    }
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isFetchingLocation) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    if (isFetchingLocation) {
                                        onCancelLocationFetch()
                                    } else if (effectiveOrigin is TempleDiscoveryOrigin.DeviceLocation) {
                                        onRefreshLocation()
                                    } else {
                                        locationRequester.requestWithRationale(LocationRequestMode.APPROXIMATE)
                                    }
                                },
                                modifier = Modifier.testTag("temple_use_gps_btn")
                            ) {
                                Icon(
                                    imageVector = if (effectiveOrigin is TempleDiscoveryOrigin.DeviceLocation) {
                                        Icons.Default.Refresh
                                    } else {
                                        Icons.Default.MyLocation
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = when {
                                        isFetchingLocation -> if (isTelugu) "రద్దు" else "Cancel"
                                        effectiveOrigin is TempleDiscoveryOrigin.DeviceLocation ->
                                            if (isTelugu) "రిఫ్రెష్ GPS" else "Refresh GPS"
                                        else -> if (isTelugu) "ప్రస్తుత స్థానం" else "Use GPS"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TextButton(
                                onClick = { showLocationSelector = true },
                                modifier = Modifier.testTag("temple_reference_city_btn")
                            ) {
                                Text(
                                    text = if (isTelugu) "నగరం మార్చు" else "Change City",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (activeTab == TempleDirectoryTab.NEARBY) {
                            Text(
                                text = if (isTelugu) {
                                    "సమీప శోధన ${TempleCatalog.entries.size} ధృవీకరించబడిన ఆఫ్‌లైన్ ఆలయాల జాబితాలో సరళ రేఖ (Haversine) దూరాన్ని లెక్కిస్తుంది."
                                } else {
                                    "Nearby searches the ${TempleCatalog.entries.size}-temple verified offline catalogue using straight-line (Haversine) distance."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Location error recovery banner (permission denied, GPS off, timeout, etc.)
            if (locationError != null && locationError != LocationFailureReason.CANCELLED) {
                item {
                    LocationErrorRecoveryBanner(
                        language = language,
                        error = locationError,
                        onOpenSettings = { openAppSettings(context) },
                        onOpenLocationSettings = { openLocationSettings(context) },
                        onChooseManually = { showLocationSelector = true },
                        onRetry = { locationRequester.requestWithRationale(LocationRequestMode.APPROXIMATE) }
                    )
                }
            }

            // Search Input
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(if (isTelugu) "ఆలయం, జిల్లా, మారుపేరు లేదా దేవుడు..." else "Search temple, district, alias, or deity...")
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = if (isTelugu) "క్లియర్" else "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("temple_search_input")
                )
            }

            // Primary Filter Chips (State, Visited, Sort)
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = stateFilter == null && !visitedOnly,
                            onClick = {
                                stateFilter = null
                                visitedOnly = false
                            },
                            label = { Text(if (isTelugu) "అన్నీ" else "All") },
                            modifier = Modifier.testTag("temple_filter_all")
                        )
                    }
                    item {
                        FilterChip(
                            selected = stateFilter == TempleState.ANDHRA_PRADESH,
                            onClick = {
                                stateFilter = if (stateFilter == TempleState.ANDHRA_PRADESH) null else TempleState.ANDHRA_PRADESH
                                districtFilter = null
                            },
                            label = { Text(if (isTelugu) "ఆంధ్రప్రదేశ్" else "Andhra Pradesh") },
                            modifier = Modifier.testTag("temple_filter_ap")
                        )
                    }
                    item {
                        FilterChip(
                            selected = stateFilter == TempleState.TELANGANA,
                            onClick = {
                                stateFilter = if (stateFilter == TempleState.TELANGANA) null else TempleState.TELANGANA
                                districtFilter = null
                            },
                            label = { Text(if (isTelugu) "తెలంగాణ" else "Telangana") },
                            modifier = Modifier.testTag("temple_filter_ts")
                        )
                    }
                    item {
                        FilterChip(
                            selected = visitedOnly,
                            onClick = { visitedOnly = !visitedOnly },
                            label = { Text(if (isTelugu) "దర్శించినవి (${userState.visitedDatesByTempleId.size})" else "Visited (${userState.visitedDatesByTempleId.size})") },
                            modifier = Modifier.testTag("temple_filter_visited")
                        )
                    }
                    if (activeTab != TempleDirectoryTab.NEARBY) {
                        item {
                            FilterChip(
                                selected = sortMode == TempleSortMode.NAME,
                                onClick = { sortMode = if (sortMode == TempleSortMode.NEAREST) TempleSortMode.NAME else TempleSortMode.NEAREST },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(sortMode.label(language)) },
                                modifier = Modifier.testTag("temple_sort_toggle")
                            )
                        }
                    }
                }
            }

            // Distance Radius Chips (5, 10, 25, 50, 100, 150, 300, All) + Secondary Filters
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TempleRadiusFilter.entries) { rf ->
                        FilterChip(
                            selected = radiusFilter == rf,
                            onClick = { radiusFilter = rf },
                            label = { Text(rf.label(language)) },
                            modifier = Modifier.testTag("temple_radius_${rf.name.lowercase()}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = deityFilter == null,
                            onClick = { deityFilter = null },
                            label = { Text(if (isTelugu) "అన్ని దేవతలు" else "All Deities") }
                        )
                    }
                    items(TempleDeity.entries) { deity ->
                        FilterChip(
                            selected = deityFilter == deity,
                            onClick = { deityFilter = if (deityFilter == deity) null else deity },
                            label = { Text(deity.label(language)) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = categoryFilter == null,
                            onClick = { categoryFilter = null },
                            label = { Text(if (isTelugu) "అన్ని వర్గాలు" else "All Categories") },
                            modifier = Modifier.testTag("temple_category_all")
                        )
                    }
                    items(TempleCategory.entries) { cat ->
                        FilterChip(
                            selected = categoryFilter == cat,
                            onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                            label = { Text(cat.label(language)) },
                            modifier = Modifier.testTag("temple_category_${cat.name.lowercase()}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = districtFilter == null,
                            onClick = { districtFilter = null },
                            label = { Text(if (isTelugu) "అన్ని జిల్లాలు" else "All Districts") },
                            modifier = Modifier.testTag("temple_district_all")
                        )
                    }
                    items(availableDistricts) { dist ->
                        FilterChip(
                            selected = districtFilter == dist,
                            onClick = { districtFilter = if (districtFilter == dist) null else dist },
                            label = { Text(dist) }
                        )
                    }
                }
            }

            // Recently Viewed History
            if (recentTemples.isNotEmpty() && searchQuery.isBlank() && activeTab == TempleDirectoryTab.ALL) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isTelugu) "ఇటీవల చూసిన ఆలయాలు" else "Recently Viewed",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = onClearHistory,
                                modifier = Modifier.testTag("temple_clear_history_btn")
                            ) {
                                Text(if (isTelugu) "చరిత్ర తొలగించు" else "Clear History")
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(recentTemples, key = { "recent_${it.id}" }) { rt ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .clickable { onSelectTemple(rt.id) }
                                        .testTag("recent_temple_${rt.id}")
                                ) {
                                    Text(
                                        text = rt.name(language),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Results Count & Planner Quick Link
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isTelugu) "${results.size} ఆలయాలు లభ్యం" else "${results.size} temples found",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = onOpenPlanner,
                        modifier = Modifier.testTag("temple_planner_link_btn")
                    ) {
                        Icon(Icons.Default.Route, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isTelugu) "యాత్ర ప్లానర్ (${plans.size})" else "Planner (${plans.size})")
                    }
                }
            }

            if (results.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.TempleHindu, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = if (radiusFilter != TempleRadiusFilter.ALL) {
                                    if (isTelugu) "${radiusFilter.label(language)} పరిధిలో ఆలయాలు లేవు"
                                    else "No catalog temples within ${radiusFilter.label(language)}"
                                } else {
                                    if (isTelugu) "సరిపోలే ఆలయాలు లేవు" else "No matching temples found"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (nextLargerRadius != null) {
                                Button(
                                    onClick = { radiusFilter = nextLargerRadius },
                                    modifier = Modifier.testTag("temple_increase_radius_btn")
                                ) {
                                    Text(
                                        if (isTelugu) "పరిధి పెంచండి (${nextLargerRadius.label(language)})"
                                        else "Increase Radius (${nextLargerRadius.label(language)})"
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    searchQuery = ""
                                    stateFilter = null
                                    districtFilter = null
                                    deityFilter = null
                                    categoryFilter = null
                                    visitedOnly = false
                                    radiusFilter = TempleRadiusFilter.ALL
                                },
                                modifier = Modifier.testTag("temple_clear_filters_btn")
                            ) {
                                Text(if (isTelugu) "ఫిల్టర్లు తొలగించండి" else "Clear Filters")
                            }
                        }
                    }
                }
            } else {
                items(results, key = { it.temple.id }) { item ->
                    val t = item.temple
                    val isFav = userState.isFavorite(t.id)
                    val isVisited = userState.isVisited(t.id)
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectTemple(t.id) }
                            .testTag("temple_card_${t.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.TempleHindu,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = t.name(language),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = t.locationLine(language),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleFavorite(t.id) },
                                    modifier = Modifier.testTag("temple_fav_${t.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = if (isFav) "Remove favorite" else "Add favorite",
                                        tint = if (isFav) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    val dStr = GeoDistanceEngine.formatDistance(item.distanceKm, language)
                                    val dirStr = GeoDistanceEngine.cardinalDirection(item.bearingDegrees, language)
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = if (isTelugu) "$dStr ($dirStr) • సరళ రేఖ" else "$dStr ($dirStr) • straight-line",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (isVisited) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(if (isTelugu) "దర్శించబడింది" else "Visited", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                IconButton(
                                    onClick = { TempleIntentsHelper.openDirections(context, t, language, onShowMessage) },
                                    modifier = Modifier.testTag("temple_dir_${t.id}")
                                ) {
                                    Icon(
                                        Icons.Default.Directions,
                                        contentDescription = if (isTelugu) "మార్గం తెరవండి" else "Get directions",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLocationSelector) {
        SmartLocationSelectorDialog(
            language = language,
            activeOrigin = effectiveOrigin,
            panchangCity = selectedCity,
            recentLocationIds = recentLocationIds,
            isFetchingLocation = isFetchingLocation,
            hasLocationOverride = hasLocationOverride,
            onRequestCurrentLocation = { mode -> locationRequester.requestWithRationale(mode) },
            onRefreshLocation = onRefreshLocation,
            onCancelLocationFetch = onCancelLocationFetch,
            onSelectManualCity = onSelectManualCity,
            onClearLocationPreference = onClearLocationPreference,
            onApplyCityToPanchangam = onApplyCityToPanchangam,
            onDismiss = { showLocationSelector = false }
        )
    }
}
