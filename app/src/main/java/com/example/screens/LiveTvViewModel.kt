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
        val isStale: Boolean = false
    ) : LiveTvUiState

    /** The live check failed or is not configured; never misreported as confirmed offline. */
    data class Error(
        val reason: LiveFailureReason = LiveFailureReason.SERVER_ERROR,
        val httpCode: Int? = null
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

    private val known = mutableMapOf<String, LiveStatus>()
    private val checkedAt = mutableMapOf<String, Long>()
    private var serverCheckedAt = 0L
    private var serverLoading = false

    /** Tracks channels whose embedded playback was blocked (e.g. YouTube 101/150/152/153). */
    private val _restrictedChannelIds = MutableStateFlow<Set<String>>(emptySet())
    val restrictedChannelIds: StateFlow<Set<String>> = _restrictedChannelIds.asStateFlow()

    /** Called whenever a channel is shown in the player; checks it if its status is missing or stale. */
    fun onChannelShown(channel: Channel, force: Boolean = false) {
        when (repository.source) {
            LiveSource.NONE -> {
                _state.value = LiveTvUiState.Error(LiveFailureReason.NOT_CONFIGURED)
            }
            LiveSource.SERVER -> {
                val cur = _state.value
                val fresh = cur is LiveTvUiState.Success && !cur.isStale && (now() - serverCheckedAt) <= MAX_AGE_MS
                if (force || !fresh) loadAll()
            }
            LiveSource.YOUTUBE_API -> check(channel.youtubeChannelId, force)
        }
    }

    fun markPlaybackRestricted(channelId: String) {
        _restrictedChannelIds.update { it + channelId }
    }

    fun clearPlaybackRestricted(channelId: String) {
        _restrictedChannelIds.update { it - channelId }
    }

    fun resolveAvailability(channel: Channel): ChannelAvailability =
        resolveAvailability(channel, _state.value, _restrictedChannelIds.value)

    private fun loadAll() {
        if (serverLoading) return
        serverLoading = true
        _state.value = LiveTvUiState.Loading
        viewModelScope.launch {
            val result = safely { repository.fetchAllResult() }
            serverLoading = false
            _state.value = when (result) {
                is LiveStatusResult.Success -> {
                    serverCheckedAt = result.fetchedAtMs
                    val ageMs = (now() - result.fetchedAtMs).coerceAtLeast(0L)
                    val isStale = result.isStale || ageMs > MAX_STALE_LIVE_MS
                    // Do NOT synthesize offline entries for channels omitted by the server.
                    LiveTvUiState.Success(
                        statuses = result.statuses,
                        liveCheckAvailable = true,
                        fetchedAtMs = result.fetchedAtMs,
                        isStale = isStale
                    )
                }
                is LiveStatusResult.Failure -> {
                    LiveTvUiState.Error(reason = result.reason, httpCode = result.httpCode)
                }
                null -> LiveTvUiState.Error(LiveFailureReason.SERVER_ERROR)
            }
        }
    }

    private fun check(channelId: String, force: Boolean) {
        val current = _state.value as? LiveTvUiState.Success
            ?: LiveTvUiState.Success(known.toMap(), liveCheckAvailable = true)
        if (!LiveStatusRepository.CHANNEL_ID.matches(channelId)) {
            _state.value = current
            return
        }
        if (channelId in current.checking) return
        val fresh = channelId in known && now() - (checkedAt[channelId] ?: 0L) <= MAX_AGE_MS
        if (fresh && !force) {
            _state.value = current
            return
        }

        _state.value = current.copy(checking = current.checking + channelId)
        viewModelScope.launch {
            val result = safely { repository.fetchChannelResult(channelId) }
            when (result) {
                is LiveStatusResult.Success -> {
                    val status = result.statuses[channelId]
                    if (status != null) {
                        known[channelId] = status
                        checkedAt[channelId] = now()
                    }
                    _state.update { st ->
                        val checking = (st as? LiveTvUiState.Success)?.checking.orEmpty() - channelId
                        LiveTvUiState.Success(
                            statuses = known.toMap(),
                            liveCheckAvailable = true,
                            checking = checking,
                            fetchedAtMs = result.fetchedAtMs,
                            isStale = result.isStale
                        )
                    }
                }
                is LiveStatusResult.Failure -> {
                    _state.value = LiveTvUiState.Error(reason = result.reason, httpCode = result.httpCode)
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
            restrictedChannelIds: Set<String> = emptySet()
        ): ChannelAvailability {
            if (channel.id in restrictedChannelIds) {
                return ChannelAvailability.PLAYBACK_RESTRICTED
            }
            if (channel.youtubeChannelId.isBlank() || !LiveStatusRepository.CHANNEL_ID.matches(channel.youtubeChannelId)) {
                return ChannelAvailability.NOT_CONFIGURED
            }
            return when (uiState) {
                is LiveTvUiState.Loading -> ChannelAvailability.CHECKING
                is LiveTvUiState.Error -> when (uiState.reason) {
                    LiveFailureReason.NOT_CONFIGURED -> ChannelAvailability.NOT_CONFIGURED
                    LiveFailureReason.NETWORK_ERROR -> ChannelAvailability.NETWORK_ERROR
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
                    when (entry.state) {
                        ChannelCheckState.UNAVAILABLE -> ChannelAvailability.STATUS_UNAVAILABLE
                        ChannelCheckState.LIVE -> {
                            val validVideo = entry.videoId?.takeIf(LiveStatusRepository.VIDEO_ID::matches)
                            if (entry.isLive && validVideo != null) {
                                ChannelAvailability.LIVE
                            } else {
                                ChannelAvailability.STATUS_UNAVAILABLE
                            }
                        }
                        ChannelCheckState.OFFLINE -> ChannelAvailability.OFFLINE
                    }
                }
            }
        }
    }
}
