package com.example.screens

import android.view.View
import android.view.ViewGroup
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.TvOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.components.LiveStatusPill
import com.example.data.model.Channel
import com.example.data.model.ChannelsData
import com.example.data.model.Language
import com.example.data.repository.LiveFailureReason
import com.example.i18n.Translations
import com.example.ui.theme.LiveRed
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.ShubhodayaRadius
import com.example.ui.theme.ShubhodayaSpacing
import com.example.ui.theme.muhurthamColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveTvScreen(
    language: Language,
    selectedChannel: Channel,
    selectedCategory: String,
    favoriteChannelIds: Set<String>,
    onSelectCategory: (String) -> Unit,
    onSelectChannel: (Channel) -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier,
    liveTvViewModel: LiveTvViewModel = viewModel()
) {
    val enabledChannels = remember { ChannelsData.enabledChannels }
    val effectiveSelectedChannel = remember(selectedChannel, enabledChannels) {
        if (selectedChannel.enabled && selectedChannel.isVerified && selectedChannel.youtubeChannelId.isNotBlank()) {
            selectedChannel
        } else {
            enabledChannels.firstOrNull() ?: selectedChannel
        }
    }

    val liveStatus by liveTvViewModel.state.collectAsStateWithLifecycle()
    val restrictedVideoIds by liveTvViewModel.restrictedVideoIds.collectAsStateWithLifecycle()
    val isRefreshing by liveTvViewModel.isRefreshing.collectAsStateWithLifecycle()
    val activeTab by liveTvViewModel.activeTab.collectAsStateWithLifecycle()
    val searchQuery by liveTvViewModel.searchQuery.collectAsStateWithLifecycle()

    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU

    var playerState by remember(effectiveSelectedChannel.id) { mutableStateOf(PlayerPlaybackState.SELECTED) }
    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var exitFullscreenCallback by remember { mutableStateOf<(() -> Unit)?>(null) }

    BackHandler(enabled = fullscreenView != null) {
        exitFullscreenCallback?.invoke()
        fullscreenView = null
        exitFullscreenCallback = null
    }

    LaunchedEffect(effectiveSelectedChannel.id) {
        liveTvViewModel.onChannelShown(effectiveSelectedChannel)
    }

    val selectedAvailability = remember(effectiveSelectedChannel, liveStatus, restrictedVideoIds) {
        LiveTvViewModel.resolveAvailability(
            channel = effectiveSelectedChannel,
            uiState = liveStatus,
            restrictedVideoIds = restrictedVideoIds
        )
    }

    val liveCount = remember(enabledChannels, liveStatus, restrictedVideoIds) {
        LiveTvViewModel.liveCount(
            channels = enabledChannels,
            uiState = liveStatus,
            restrictedVideoIds = restrictedVideoIds
        )
    }

    val displayedChannels = remember(
        enabledChannels,
        activeTab,
        selectedCategory,
        searchQuery,
        favoriteChannelIds,
        liveStatus,
        restrictedVideoIds
    ) {
        LiveTvViewModel.filterChannels(
            channels = enabledChannels,
            tab = activeTab,
            category = selectedCategory,
            query = searchQuery,
            favoriteChannelIds = favoriteChannelIds,
            uiState = liveStatus,
            restrictedVideoIds = restrictedVideoIds
        )
    }

    val categoryChips = remember {
        listOf(
            Triple("ALL", "అన్నీ", "All"),
            Triple("Devotional", "భక్తి", "Devotional"),
            Triple("Telugu News", "తెలుగు వార్తలు", "Telugu News"),
            Triple("National News", "జాతీయ వార్తలు", "National"),
            Triple("Entertainment", "వినోదం", "Entertainment")
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { liveTvViewModel.refresh(effectiveSelectedChannel) },
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .testTag("livetv_pull_to_refresh")
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("livetv_screen"),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Header with Live Count + Refresh
                item {
                    LiveTvHeaderRow(
                        language = language,
                        liveCount = liveCount,
                        liveStatus = liveStatus,
                        onRefresh = { liveTvViewModel.refresh(effectiveSelectedChannel) }
                    )
                }

                // 2. Last verified / stale warning strip
                item {
                    VerificationStatusStrip(
                        language = language,
                        liveStatus = liveStatus,
                        onRetry = { liveTvViewModel.refresh(effectiveSelectedChannel) },
                        modifier = Modifier.padding(horizontal = ShubhodayaSpacing.screenHorizontal)
                    )
                }

                // 3. Compliant 16:9 YouTube Player Card
                item {
                    FullWidthLivePlayer(
                        language = language,
                        channel = effectiveSelectedChannel,
                        availability = selectedAvailability,
                        liveStatus = liveStatus,
                        playbackState = playerState,
                        isFavorite = favoriteChannelIds.contains(effectiveSelectedChannel.id),
                        onToggleFavorite = { onToggleFavorite(effectiveSelectedChannel.id) },
                        onPlaybackStateChanged = { next -> playerState = next },
                        onRestricted = { restrictedVideoId ->
                            playerState = PlayerPlaybackState.RESTRICTED
                            liveTvViewModel.markPlaybackRestricted(effectiveSelectedChannel.id, restrictedVideoId)
                        },
                        onRetry = {
                            playerState = PlayerPlaybackState.SELECTED
                            liveTvViewModel.clearPlaybackRestricted(effectiveSelectedChannel.id)
                            liveTvViewModel.onChannelShown(effectiveSelectedChannel, force = true)
                        },
                        onEnterFullscreen = { view, exitCallback ->
                            fullscreenView = view
                            exitFullscreenCallback = exitCallback
                        },
                        onExitFullscreen = {
                            fullscreenView = null
                            exitFullscreenCallback = null
                        },
                        modifier = Modifier.padding(horizontal = ShubhodayaSpacing.screenHorizontal)
                    )
                }

                // 4. Three Tabs: Live Now (default), All Channels, Favorites
                item {
                    val tabs = remember(language) {
                        listOf(
                            LiveTvTab.LIVE_NOW to Translations.tr("live_tab_live_now", language),
                            LiveTvTab.ALL_CHANNELS to Translations.tr("live_tab_all_channels", language),
                            LiveTvTab.FAVORITES to Translations.tr("live_tab_favorites", language)
                        )
                    }
                    TabRow(
                        selectedTabIndex = tabs.indexOfFirst { it.first == activeTab }.coerceAtLeast(0),
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ShubhodayaSpacing.screenHorizontal)
                            .clip(RoundedCornerShape(12.dp))
                            .testTag("livetv_tab_row")
                    ) {
                        tabs.forEach { (tab, label) ->
                            val selected = activeTab == tab
                            Tab(
                                selected = selected,
                                onClick = { liveTvViewModel.setActiveTab(tab) },
                                modifier = Modifier.testTag("livetv_tab_${tab.name.lowercase()}"),
                                text = {
                                    Text(
                                        text = if (tab == LiveTvTab.LIVE_NOW && liveCount > 0) {
                                            "$label ($liveCount)"
                                        } else {
                                            label
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.5.sp
                                    )
                                }
                            )
                        }
                    }
                }

                // 5. Search Bar
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { liveTvViewModel.setSearchQuery(it) },
                        placeholder = {
                            Text(
                                text = Translations.tr("live_search_hint", language),
                                fontSize = 13.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { liveTvViewModel.setSearchQuery("") },
                                    modifier = Modifier.testTag("livetv_clear_search_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = Translations.tr("live_clear_search", language)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ShubhodayaSpacing.screenHorizontal)
                            .testTag("livetv_search_input")
                    )
                }

                // 6. Bilingual Category Chips
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = ShubhodayaSpacing.screenHorizontal),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(categoryChips) { (key, labelTe, labelEn) ->
                            val isSelected = selectedCategory == key
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectCategory(key) }
                                    .testTag("tv_category_chip_$key"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = if (isTelugu) labelTe else labelEn,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isTelugu) labelEn else labelTe,
                                        fontFamily = RobotoFontFamily,
                                        fontSize = 9.5.sp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // 7. Channel List or Meaningful Empty State
                if (displayedChannels.isEmpty()) {
                    item {
                        EmptyChannelState(
                            language = language,
                            tab = activeTab,
                            hasSearchQuery = searchQuery.isNotBlank(),
                            liveStatus = liveStatus,
                            onClearSearch = { liveTvViewModel.setSearchQuery("") },
                            onBrowseAll = { liveTvViewModel.setActiveTab(LiveTvTab.ALL_CHANNELS) },
                            onRetry = { liveTvViewModel.refresh(effectiveSelectedChannel) },
                            modifier = Modifier.padding(horizontal = ShubhodayaSpacing.screenHorizontal)
                        )
                    }
                } else {
                    items(displayedChannels, key = { it.id }) { ch ->
                        val isSelected = ch.id == effectiveSelectedChannel.id
                        ChannelListRowCard(
                            channel = ch,
                            availability = LiveTvViewModel.resolveAvailability(
                                channel = ch,
                                uiState = liveStatus,
                                restrictedVideoIds = restrictedVideoIds
                            ),
                            language = language,
                            isSelected = isSelected,
                            playbackState = if (isSelected) playerState else PlayerPlaybackState.IDLE,
                            isFavorite = favoriteChannelIds.contains(ch.id),
                            onSelect = { onSelectChannel(ch) },
                            onToggleFavorite = { onToggleFavorite(ch.id) },
                            modifier = Modifier.padding(horizontal = ShubhodayaSpacing.screenHorizontal)
                        )
                    }
                }
            }
        }

        // Fullscreen Player Overlay
        fullscreenView?.let { fsView ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("livetv_fullscreen_overlay")
            ) {
                AndroidView(
                    factory = {
                        (fsView.parent as? ViewGroup)?.removeView(fsView)
                        fsView
                    },
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(
                    onClick = {
                        exitFullscreenCallback?.invoke()
                        fullscreenView = null
                        exitFullscreenCallback = null
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .testTag("livetv_exit_fullscreen_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.FullscreenExit,
                        contentDescription = Translations.tr("live_exit_fullscreen", language),
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveTvHeaderRow(
    language: Language,
    liveCount: Int,
    liveStatus: LiveTvUiState,
    onRefresh: () -> Unit
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU
    val isVerifiedFresh = liveStatus is LiveTvUiState.Success && !liveStatus.isStale

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = Icons.Default.LiveTv,
                contentDescription = null,
                tint = muhurtham.goldAccent,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isTelugu) "లైవ్ టీవీ / Live TV" else "Live TV",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isVerifiedFresh) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (liveCount > 0) LiveRed.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        0.8.dp,
                        if (liveCount > 0) LiveRed.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier.testTag("livetv_live_count_badge")
                ) {
                    Text(
                        text = Translations.tr("live_count_label", language).format(liveCount),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (liveCount > 0) LiveRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("livetv_refresh_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = Translations.tr("live_refresh", language),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun VerificationStatusStrip(
    language: Language,
    liveStatus: LiveTvUiState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = when (liveStatus) {
        is LiveTvUiState.Loading -> Translations.tr("live_checking", language)
        is LiveTvUiState.Success -> {
            if (liveStatus.isStale) {
                Translations.tr("live_stale_warning", language)
            } else if (liveStatus.fetchedAtMs > 0L) {
                Translations.tr("live_last_verified", language)
                    .format(formatRelativeAge(liveStatus.fetchedAtMs, language))
            } else {
                Translations.tr("live_status_unavailable_title", language)
            }
        }
        is LiveTvUiState.Error -> when (liveStatus.reason) {
            LiveFailureReason.NOT_CONFIGURED -> Translations.tr("live_not_configured_desc", language)
            LiveFailureReason.TIMEOUT -> Translations.tr("live_timeout_desc", language)
            LiveFailureReason.NETWORK_ERROR -> Translations.tr("live_network_error_desc", language)
            LiveFailureReason.BAD_REQUEST -> Translations.tr("live_bad_request_desc", language)
            LiveFailureReason.RATE_LIMITED -> Translations.tr("live_rate_limited_desc", language)
            LiveFailureReason.AUTH_EXPIRED -> Translations.tr("live_auth_expired_desc", language)
            LiveFailureReason.FORBIDDEN -> Translations.tr("live_forbidden_desc", language)
            LiveFailureReason.SERVER_ERROR,
            LiveFailureReason.INVALID_RESPONSE -> Translations.tr("live_status_unavailable", language)
        }
    }
    val isWarning = liveStatus is LiveTvUiState.Error || (liveStatus is LiveTvUiState.Success && liveStatus.isStale)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("livetv_verification_strip"),
        shape = RoundedCornerShape(10.dp),
        color = if (isWarning) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isWarning) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                fontSize = 11.5.sp,
                color = if (isWarning) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (isWarning) {
                Text(
                    text = Translations.tr("live_retry", language),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("livetv_strip_retry_btn")
                )
            }
        }
    }
}

private fun formatRelativeAge(fetchedAtMs: Long, language: Language): String {
    val diffSec = ((System.currentTimeMillis() - fetchedAtMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> Translations.tr("live_just_now", language)
        diffSec < 3600L -> Translations.tr("live_minutes_ago", language).format(diffSec / 60L)
        else -> Translations.tr("live_hours_ago", language).format(diffSec / 3600L)
    }
}

@Composable
private fun EmptyChannelState(
    language: Language,
    tab: LiveTvTab,
    hasSearchQuery: Boolean,
    liveStatus: LiveTvUiState,
    onClearSearch: () -> Unit,
    onBrowseAll: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val title: String
    val description: String
    when {
        hasSearchQuery -> {
            title = Translations.tr("live_no_search_results", language)
            description = ""
        }
        tab == LiveTvTab.FAVORITES -> {
            title = Translations.tr("live_tab_favorites", language)
            description = Translations.tr("no_favorites_yet", language)
        }
        tab == LiveTvTab.LIVE_NOW && liveStatus is LiveTvUiState.Loading -> {
            title = Translations.tr("live_checking", language)
            description = ""
        }
        tab == LiveTvTab.LIVE_NOW && (liveStatus is LiveTvUiState.Error || (liveStatus is LiveTvUiState.Success && liveStatus.isStale)) -> {
            title = Translations.tr("live_status_unavailable_title", language)
            description = Translations.tr("live_status_unavailable", language)
        }
        else -> {
            title = Translations.tr("live_empty_now_title", language)
            description = Translations.tr("live_empty_now_desc", language)
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("livetv_empty_state"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.TvOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            if (description.isNotEmpty()) {
                Text(
                    text = description,
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasSearchQuery) {
                    OutlinedButton(
                        onClick = onClearSearch,
                        modifier = Modifier.testTag("livetv_empty_clear_search_btn")
                    ) {
                        Text(Translations.tr("live_clear_search", language))
                    }
                } else {
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("livetv_empty_retry_btn")
                    ) {
                        Text(Translations.tr("live_retry", language))
                    }
                    if (tab != LiveTvTab.ALL_CHANNELS) {
                        Button(
                            onClick = onBrowseAll,
                            modifier = Modifier.testTag("livetv_empty_browse_all_btn")
                        ) {
                            Text(Translations.tr("live_browse_all", language))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelListRowCard(
    channel: Channel,
    availability: ChannelAvailability,
    language: Language,
    isSelected: Boolean,
    playbackState: PlayerPlaybackState,
    isFavorite: Boolean,
    onSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU

    val badgeGradient = when (channel.category) {
        "Devotional" -> listOf(Color(0xFFB54D14), Color(0xFFD98719))
        "Telugu News" -> listOf(Color(0xFF1D4ED8), Color(0xFF2563EB))
        "National News" -> listOf(Color(0xFF0F766E), Color(0xFF14B8A6))
        else -> listOf(Color(0xFF7C3AED), Color(0xFFA855F7))
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (availability == ChannelAvailability.OFFLINE) OFFLINE_ALPHA else 1f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onSelect)
            .testTag("channel_card_${channel.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (muhurtham.isDark) 0.45f else 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isSelected) 1.4.dp else 0.8.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (muhurtham.isDark) 0.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(badgeGradient)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = channel.getInitials(),
                    fontFamily = RobotoFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isTelugu) channel.nameTelugu else channel.name,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isSelected) {
                        val badgeLabel = when (playbackState) {
                            PlayerPlaybackState.PLAYING -> Translations.tr("live_playing", language)
                            PlayerPlaybackState.BUFFERING -> Translations.tr("live_buffering", language)
                            else -> Translations.tr("live_selected", language)
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("channel_selection_badge_${channel.id}")
                        ) {
                            Text(
                                text = badgeLabel,
                                fontFamily = RobotoFontFamily,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                            )
                        }
                    }
                }
                Text(
                    text = if (isTelugu) channel.name else "${channel.nameTelugu} • ${channel.category}",
                    fontFamily = RobotoFontFamily,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            AvailabilityTag(availability = availability, language = language)

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("channel_row_favorite_btn_${channel.id}")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                    tint = if (isFavorite) muhurtham.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

private const val OFFLINE_ALPHA = 0.72f

@Composable
private fun AvailabilityTag(
    availability: ChannelAvailability,
    language: Language
) {
    val muhurtham = MaterialTheme.muhurthamColors
    when (availability) {
        ChannelAvailability.LIVE -> LiveStatusPill(isLive = true)
        ChannelAvailability.OFFLINE -> LiveStatusPill(
            isLive = false,
            labelOverride = if (language == Language.TELUGU) "ఆఫ్‌లైన్" else "OFFLINE"
        )
        ChannelAvailability.CHECKING -> StatusPillBadge(
            label = if (language == Language.TELUGU) "తనిఖీ" else "CHECKING",
            backgroundColor = muhurtham.goldAccent.copy(alpha = 0.85f),
            testTag = "availability_checking"
        )
        ChannelAvailability.STATUS_UNAVAILABLE -> StatusPillBadge(
            label = if (language == Language.TELUGU) "అందుబాటులో లేదు" else "UNAVAILABLE",
            backgroundColor = Color(0xFF5C6B73),
            testTag = "availability_unavailable"
        )
        ChannelAvailability.NOT_CONFIGURED -> StatusPillBadge(
            label = if (language == Language.TELUGU) "సెట్ కాలేదు" else "NOT SET UP",
            backgroundColor = Color(0xFF6B5B95),
            testTag = "availability_not_configured"
        )
        ChannelAvailability.PLAYBACK_RESTRICTED -> StatusPillBadge(
            label = if (language == Language.TELUGU) "పరిమితం" else "RESTRICTED",
            backgroundColor = Color(0xFFB45309),
            testTag = "availability_restricted"
        )
        ChannelAvailability.NETWORK_ERROR -> StatusPillBadge(
            label = if (language == Language.TELUGU) "నెట్‌వర్క్" else "NO NET",
            backgroundColor = Color(0xFF9F1239),
            testTag = "availability_network_error"
        )
    }
}

@Composable
private fun StatusPillBadge(
    label: String,
    backgroundColor: Color,
    testTag: String
) {
    Surface(
        modifier = Modifier.testTag(testTag),
        shape = RoundedCornerShape(ShubhodayaRadius.pill),
        color = backgroundColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.85f))
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                color = Color.White,
                fontFamily = RobotoFontFamily,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp,
                maxLines = 1
            )
        }
    }
}
