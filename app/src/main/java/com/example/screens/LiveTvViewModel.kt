package com.example.screens

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Channel
import com.example.data.repository.ChannelCheckState
import com.example.data.repository.LiveFailureReason
import com.example.data.repository.LiveSource
import com.example.data.repository.LiveStatus
import com.example.data.repository.LiveStatusRepository
import com.example.data.repository.LiveStatusResult
import com.example.data.repository.LiveStatusSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Top-level Live TV tabs. LIVE_NOW is the default tab and shows ONLY verified active broadcasts. */
enum class LiveTvTab {
    LIVE_NOW,
    ALL_CHANNELS,
    FAVORITES
}

/** Explicit availability badge state for each TV channel row and player banner. */
enum class ChannelAvailability {
    CHECKING,
    LIVE,
    OFFLINE,
    STATUS_UNAVAILABLE,
    NOT_CONFIGURED,
    PLAYBACK_RESTRICTED,
    NETWORK_ERROR
}

/** Explicit embedded player lifecycle state; PLAYING is set ONLY after playback-start callback. */
enum class PlayerPlaybackState {
    IDLE,
    SELECTED,
    BUFFERING,
    PLAYING,
    RESTRICTED,
    ERROR
}

sealed interface LiveTvUiState {
    data object Loading : LiveTvUiState

    /**
     * [statuses] holds ONLY channels returned in a successful provider check.
     * Channels omitted from [statuses] are treated as STATUS_UNAVAILABLE (never assumed offline).
     * When [isStale] is true, channels are NOT promoted to LIVE.
     */
    data class Success(
        val statuses: Map<String, LiveStatus>,
        val liveCheckAvailable: Boolean,
        val checking: Set<String> = emptySet(),
        val fetchedAtMs: Long = 0L,
        val isStale: Boolean = false,
        val upstreamErrorReason: String? = null
    ) : LiveTvUiState

    /** The live check failed or is not configured; never misreported as confirmed offline. */
    data class Error(
        val reason: LiveFailureReason = LiveFailureReason.SERVER_ERROR,
        val httpCode: Int? = null,
        val errorReason: String? = null
    ) : LiveTvUiState
}

class LiveTvViewModel(
    private val repository: LiveStatusSource = LiveStatusRepository(),
    private val now: () -> Long = System::currentTimeMillis
) : ViewModel() {
    private val _state = MutableStateFlow<LiveTvUiState>(
        if (repository.source == LiveSource.NONE) {
            LiveTvUiState.Error(LiveFailureReason.NOT_CONFIGURED)
        } else {
            LiveTvUiState.Loading
        }
    )
    val state: StateFlow<LiveTvUiState> = _state.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _activeTab = MutableStateFlow(LiveTvTab.LIVE_NOW)
    val activeTab: StateFlow<LiveTvTab> = _activeTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val known = mutableMapOf<String, LiveStatus>()
    private val checkedAt = mutableMapOf<String, Long>()
    private var serverCheckedAt = 0L
    private var serverLoading = false

    /**
     * Tracks ONLY active video IDs confirmed blocked from embedded playback (YouTube 101/150).
     * Never permanently locks a whole channel if a new embeddable broadcast goes live.
     */
    private val _restrictedVideoIds = MutableStateFlow<Set<String>>(emptySet())
    val restrictedVideoIds: StateFlow<Set<String>> = _restrictedVideoIds.asStateFlow()

    fun setActiveTab(tab: LiveTvTab) {
        _activeTab.value = tab
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    /** Called whenever a channel is shown in the player; checks it if its status is missing or stale. */
    fun onChannelShown(channel: Channel, force: Boolean = false) {
        when (repository.source) {
            LiveSource.NONE -> {
                _state.value = LiveTvUiState.Error(LiveFailureReason.NOT_CONFIGURED)
            }
            LiveSource.SERVER -> {
                val cur = _state.value
                val fresh = cur is LiveTvUiState.Success && !cur.isStale && (now() - serverCheckedAt) <= MAX_AGE_MS
                if (force || !fresh) loadAll(showFullLoading = !force || cur !is LiveTvUiState.Success)
            }
            LiveSource.YOUTUBE_API -> check(channel.youtubeChannelId, force)
        }
    }

    /** Pull-to-refresh entry point that keeps existing content visible while refreshing. */
    fun refresh(currentChannel: Channel) {
        when (repository.source) {
            LiveSource.NONE -> {
                _isRefreshing.value = false
                _state.value = LiveTvUiState.Error(LiveFailureReason.NOT_CONFIGURED)
            }
            LiveSource.SERVER -> loadAll(showFullLoading = false)
            LiveSource.YOUTUBE_API -> check(currentChannel.youtubeChannelId, force = true, fromRefresh = true)
        }
    }

    fun markPlaybackRestricted(channelId: String, videoId: String? = activeVideoIdFor(channelId)) {
        val validVideoId = videoId?.takeIf(LiveStatusRepository.VIDEO_ID::matches) ?: return
        _restrictedVideoIds.update { it + validVideoId }
    }

    fun clearPlaybackRestricted(channelId: String, videoId: String? = null) {
        val targetVideoId = videoId ?: activeVideoIdFor(channelId)
        if (targetVideoId != null) {
            _restrictedVideoIds.update { it - targetVideoId }
        }
    }

    private fun activeVideoIdFor(channelId: String): String? {
        val current = _state.value as? LiveTvUiState.Success ?: return null
        val ytChannelId = com.example.data.model.ChannelsData.allChannels
            .firstOrNull { it.id == channelId }
            ?.youtubeChannelId
            ?: channelId
        return current.statuses[ytChannelId]
            ?.takeIf { it.isLive && it.actualEndTimeMs == null }
            ?.videoId
            ?.takeIf(LiveStatusRepository.VIDEO_ID::matches)
    }

    private fun pruneStaleRestrictions(statuses: Map<String, LiveStatus>) {
        val activeLiveVideoIds = statuses.values
            .asSequence()
            .filter { it.isLive && it.state == ChannelCheckState.LIVE && it.actualEndTimeMs == null }
            .mapNotNull { it.videoId?.takeIf(LiveStatusRepository.VIDEO_ID::matches) }
            .toSet()
        _restrictedVideoIds.update { current -> current.intersect(activeLiveVideoIds) }
    }

    fun resolveAvailability(channel: Channel): ChannelAvailability =
        resolveAvailability(
            channel = channel,
            uiState = _state.value,
            restrictedVideoIds = _restrictedVideoIds.value
        )

    private fun loadAll(showFullLoading: Boolean) {
        if (serverLoading) return
        serverLoading = true
        if (showFullLoading) {
            _state.value = LiveTvUiState.Loading
        } else {
            _isRefreshing.value = true
        }
        viewModelScope.launch {
            val result = safely { repository.fetchAllResult() }
            serverLoading = false
            _isRefreshing.value = false
            _state.value = when (result) {
                is LiveStatusResult.Success -> {
                    serverCheckedAt = result.fetchedAtMs
                    val ageMs = (now() - result.fetchedAtMs).coerceAtLeast(0L)
                    val isStale = result.isStale || ageMs > MAX_STALE_LIVE_MS
                    if (!isStale) {
                        pruneStaleRestrictions(result.statuses)
                    }
                    LiveTvUiState.Success(
                        statuses = result.statuses,
                        liveCheckAvailable = true,
                        fetchedAtMs = result.fetchedAtMs,
                        isStale = isStale,
                        upstreamErrorReason = result.upstreamErrorReason
                    )
                }
                is LiveStatusResult.Failure -> {
                    LiveTvUiState.Error(
                        reason = result.reason,
                        httpCode = result.httpCode,
                        errorReason = result.errorReason
                    )
                }
                null -> LiveTvUiState.Error(LiveFailureReason.SERVER_ERROR)
            }
        }
    }

    private fun check(channelId: String, force: Boolean, fromRefresh: Boolean = false) {
        val current = _state.value as? LiveTvUiState.Success
            ?: LiveTvUiState.Success(known.toMap(), liveCheckAvailable = true)
        if (!LiveStatusRepository.CHANNEL_ID.matches(channelId)) {
            _isRefreshing.value = false
            _state.value = current
            return
        }
        if (channelId in current.checking) return
        val fresh = channelId in known && now() - (checkedAt[channelId] ?: 0L) <= MAX_AGE_MS
        if (fresh && !force) {
            _isRefreshing.value = false
            _state.value = current
            return
        }

        if (fromRefresh) _isRefreshing.value = true
        _state.value = current.copy(checking = current.checking + channelId)
        viewModelScope.launch {
            val result = safely { repository.fetchChannelResult(channelId) }
            _isRefreshing.value = false
            when (result) {
                is LiveStatusResult.Success -> {
                    val status = result.statuses[channelId]
                    if (status != null) {
                        known[channelId] = status
                        checkedAt[channelId] = now()
                    }
                    if (!result.isStale) {
                        pruneStaleRestrictions(known)
                    }
                    _state.update { st ->
                        val checking = (st as? LiveTvUiState.Success)?.checking.orEmpty() - channelId
                        LiveTvUiState.Success(
                            statuses = known.toMap(),
                            liveCheckAvailable = true,
                            checking = checking,
                            fetchedAtMs = result.fetchedAtMs,
                            isStale = result.isStale,
                            upstreamErrorReason = result.upstreamErrorReason
                        )
                    }
                }
                is LiveStatusResult.Failure -> {
                    _state.value = LiveTvUiState.Error(
                        reason = result.reason,
                        httpCode = result.httpCode,
                        errorReason = result.errorReason
                    )
                }
                null -> {
                    _state.value = LiveTvUiState.Error(LiveFailureReason.SERVER_ERROR)
                }
            }
        }
    }

    /** The repository already catches its own errors; this is a last line of defence so the screen never crashes. */
    private suspend fun <T> safely(block: suspend () -> T?): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        runCatching { Log.e(TAG, "Live status check failed (${e.javaClass.simpleName})") }
        null
    }

    companion object {
        private const val TAG = "LiveTvViewModel"
        const val MAX_AGE_MS = 5 * 60 * 1000L
        const val MAX_STALE_LIVE_MS = LiveStatusRepository.MAX_FRESH_CACHE_MS

        /**
         * Single source of truth determining a channel's availability badge.
         * Never displays LIVE solely from a YouTube channel ID, stale cache, or failed request.
         * Never treats an omitted channel, stale cache, or failed request as confirmed OFFLINE.
         */
        fun resolveAvailability(
            channel: Channel,
            uiState: LiveTvUiState,
            restrictedChannelIds: Set<String> = emptySet(),
            restrictedVideoIds: Set<String> = emptySet()
        ): ChannelAvailability {
            if (!channel.enabled || !channel.isVerified ||
                channel.youtubeChannelId.isBlank() ||
                !LiveStatusRepository.CHANNEL_ID.matches(channel.youtubeChannelId)
            ) {
                return ChannelAvailability.NOT_CONFIGURED
            }
            if (channel.id in restrictedChannelIds) {
                return ChannelAvailability.PLAYBACK_RESTRICTED
            }
            return when (uiState) {
                is LiveTvUiState.Loading -> ChannelAvailability.CHECKING
                is LiveTvUiState.Error -> when (uiState.reason) {
                    LiveFailureReason.NOT_CONFIGURED -> ChannelAvailability.NOT_CONFIGURED
                    LiveFailureReason.TIMEOUT,
                    LiveFailureReason.NETWORK_ERROR -> ChannelAvailability.NETWORK_ERROR
                    LiveFailureReason.BAD_REQUEST,
                    LiveFailureReason.AUTH_EXPIRED,
                    LiveFailureReason.FORBIDDEN,
                    LiveFailureReason.RATE_LIMITED,
                    LiveFailureReason.SERVER_ERROR,
                    LiveFailureReason.INVALID_RESPONSE -> ChannelAvailability.STATUS_UNAVAILABLE
                }
                is LiveTvUiState.Success -> {
                    if (!uiState.liveCheckAvailable) return ChannelAvailability.NOT_CONFIGURED
                    if (channel.youtubeChannelId in uiState.checking) return ChannelAvailability.CHECKING
                    val entry = uiState.statuses[channel.youtubeChannelId]
                        ?: return ChannelAvailability.STATUS_UNAVAILABLE
                    if (uiState.isStale) return ChannelAvailability.STATUS_UNAVAILABLE
                    if (entry.state == ChannelCheckState.LIVE && !entry.embeddable) {
                        return ChannelAvailability.PLAYBACK_RESTRICTED
                    }
                    when (entry.state) {
                        ChannelCheckState.UNAVAILABLE -> ChannelAvailability.STATUS_UNAVAILABLE
                        ChannelCheckState.LIVE -> {
                            val validVideo = entry.videoId?.takeIf(LiveStatusRepository.VIDEO_ID::matches)
                            val active = entry.isLive &&
                                validVideo != null &&
                                entry.actualEndTimeMs == null &&
                                (entry.privacyStatus == null || entry.privacyStatus == "public") &&
                                (entry.liveBroadcastContent == null || entry.liveBroadcastContent == "live")
                            when {
                                !active -> ChannelAvailability.STATUS_UNAVAILABLE
                                validVideo in restrictedVideoIds -> ChannelAvailability.PLAYBACK_RESTRICTED
                                else -> ChannelAvailability.LIVE
                            }
                        }
                        ChannelCheckState.OFFLINE -> ChannelAvailability.OFFLINE
                    }
                }
            }
        }

        /** Counts verified currently-live enabled channels (0 when loading, error, or stale). */
        fun liveCount(
            channels: List<Channel>,
            uiState: LiveTvUiState,
            restrictedChannelIds: Set<String> = emptySet(),
            restrictedVideoIds: Set<String> = emptySet()
        ): Int = channels.count { ch ->
            ch.enabled && ch.isVerified &&
                resolveAvailability(ch, uiState, restrictedChannelIds, restrictedVideoIds) == ChannelAvailability.LIVE
        }

        /**
         * Filters channels for the active tab, category chip, and search query.
         * - LIVE_NOW: strictly verified LIVE channels (includes embed-restricted live? NO, only LIVE playable in-app;
         *   actually shows LIVE channels with valid active broadcasts — never offline/unavailable/unconfigured/stale).
         * - ALL_CHANNELS: all enabled verified channels sorted Live -> Restricted -> Checking -> Offline -> Unavailable.
         * - FAVORITES: enabled verified favorite channels.
         */
        fun filterChannels(
            channels: List<Channel>,
            tab: LiveTvTab,
            category: String,
            query: String,
            favoriteChannelIds: Set<String>,
            uiState: LiveTvUiState,
            restrictedChannelIds: Set<String> = emptySet(),
            restrictedVideoIds: Set<String> = emptySet()
        ): List<Channel> {
            val enabledOnly = channels.filter {
                it.enabled && it.isVerified && LiveStatusRepository.CHANNEL_ID.matches(it.youtubeChannelId)
            }
            val normalizedQuery = query.trim().lowercase()

            val byTab = when (tab) {
                LiveTvTab.LIVE_NOW -> enabledOnly.filter { ch ->
                    val status = resolveAvailability(ch, uiState, restrictedChannelIds, restrictedVideoIds)
                    status == ChannelAvailability.LIVE ||
                        (status == ChannelAvailability.PLAYBACK_RESTRICTED && isBackendLive(ch, uiState))
                }
                LiveTvTab.ALL_CHANNELS -> enabledOnly.sortedBy { ch ->
                    when (resolveAvailability(ch, uiState, restrictedChannelIds, restrictedVideoIds)) {
                        ChannelAvailability.LIVE -> 0
                        ChannelAvailability.PLAYBACK_RESTRICTED -> if (isBackendLive(ch, uiState)) 1 else 4
                        ChannelAvailability.CHECKING -> 2
                        ChannelAvailability.OFFLINE -> 3
                        ChannelAvailability.STATUS_UNAVAILABLE -> 4
                        ChannelAvailability.NETWORK_ERROR -> 5
                        ChannelAvailability.NOT_CONFIGURED -> 6
                    }
                }
                LiveTvTab.FAVORITES -> enabledOnly.filter { it.id in favoriteChannelIds }
            }

            val byCategory = when (category) {
                "ALL", "FAVORITES" -> byTab
                else -> byTab.filter { it.category.equals(category, ignoreCase = true) }
            }

            return if (normalizedQuery.isEmpty()) {
                byCategory
            } else {
                byCategory.filter { ch ->
                    ch.name.lowercase().contains(normalizedQuery) ||
                        ch.nameTelugu.lowercase().contains(normalizedQuery) ||
                        ch.category.lowercase().contains(normalizedQuery)
                }
            }
        }

        private fun isBackendLive(channel: Channel, uiState: LiveTvUiState): Boolean {
            if (uiState !is LiveTvUiState.Success || uiState.isStale) return false
            val entry = uiState.statuses[channel.youtubeChannelId] ?: return false
            return entry.isLive &&
                entry.state == ChannelCheckState.LIVE &&
                entry.actualEndTimeMs == null &&
                entry.videoId?.let(LiveStatusRepository.VIDEO_ID::matches) == true
        }
    }
}
