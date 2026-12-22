package com.example.services

import android.content.Context
import com.example.data.devotional.DevotionalEntry
import com.example.data.model.RadioBrowserStation
import kotlinx.coroutines.flow.StateFlow

enum class AudioPlaybackMode {
    RADIO,
    DEVOTIONAL
}

/**
 * Authorized devotional audio track item played via the shared Media3 [RadioPlaybackService].
 * Only HTTPS tracks marked [isAuthorized] = true with licensing/source metadata are accepted.
 */
data class AudioTrackItem(
    val id: String,
    val titleTe: String,
    val titleEn: String,
    val subtitleTe: String = "",
    val subtitleEn: String = "",
    val streamUrl: String,
    val performerOrSource: String = "",
    val license: String = "",
    val sourceUrl: String? = null,
    val isSeekable: Boolean = true,
    val isAuthorized: Boolean = false
) {
    /**
     * Strict runtime validation ensuring playback only occurs for authorized HTTPS recordings.
     */
    fun isValidPlayable(): Boolean =
        id.isNotBlank() &&
            isAuthorized &&
            streamUrl.trim().startsWith("https://", ignoreCase = true)

    /**
     * Detailed metadata audit used in tests and reader attribution.
     */
    fun validateMetadata(): List<String> {
        val errors = mutableListOf<String>()
        if (id.isBlank()) errors.add("Blank track id")
        if (titleTe.isBlank() && titleEn.isBlank()) errors.add("Missing track title")
        val trimmedUrl = streamUrl.trim()
        if (!trimmedUrl.startsWith("https://", ignoreCase = true)) {
            errors.add("Audio URL must use HTTPS")
        }
        if (!isAuthorized) {
            errors.add("Audio recording is not authorized")
        }
        if (license.isBlank()) {
            errors.add("Missing audio license metadata")
        }
        if (performerOrSource.isBlank()) {
            errors.add("Missing performer or source metadata")
        }
        val trimmedSource = sourceUrl?.trim()
        if (!trimmedSource.isNullOrEmpty() && !trimmedSource.startsWith("https://", ignoreCase = true)) {
            errors.add("Source URL must use HTTPS")
        }
        return errors
    }

    companion object {
        /**
         * Builds an ordered queue strictly from entries that carry verified, authorized HTTPS audio.
         * Never fabricates placeholder streams; returns an empty list when none are licensed.
         */
        fun buildAuthorizedQueue(entries: List<DevotionalEntry>): List<AudioTrackItem> =
            entries.mapNotNull { entry ->
                val meta = entry.audioMeta ?: return@mapNotNull null
                val url = meta.audioUrl?.trim() ?: return@mapNotNull null
                if (!meta.hasPlayableAuthorizedStream()) return@mapNotNull null
                AudioTrackItem(
                    id = entry.id,
                    titleTe = entry.titleTe,
                    titleEn = entry.titleEn,
                    subtitleTe = entry.deity.nameTe,
                    subtitleEn = entry.deity.nameEn,
                    streamUrl = url,
                    performerOrSource = meta.performerOrSource.orEmpty(),
                    license = meta.license,
                    sourceUrl = meta.sourceUrl,
                    isSeekable = meta.isSeekable,
                    isAuthorized = meta.isAuthorized
                ).takeIf { it.isValidPlayable() }
            }
    }
}

data class RadioPlayerState(
    val currentStation: RadioBrowserStation? = null,
    val currentTrack: AudioTrackItem? = null,
    val audioMode: AudioPlaybackMode = AudioPlaybackMode.RADIO,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val hasEnded: Boolean = false,
    val errorMessage: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isSeekable: Boolean = false,
    val sleepTimerDurationMinutes: Int? = null,
    val sleepTimerEndMs: Long? = null,
    val queue: List<AudioTrackItem> = emptyList(),
    val queueIndex: Int = -1
) {
    val hasActiveMedia: Boolean
        get() = currentStation != null || currentTrack != null

    val hasNextTrack: Boolean
        get() = audioMode == AudioPlaybackMode.DEVOTIONAL && queueIndex in 0 until (queue.size - 1)

    val hasPreviousTrack: Boolean
        get() = audioMode == AudioPlaybackMode.DEVOTIONAL && queueIndex > 0

    fun sleepTimerRemainingMs(nowMs: Long = System.currentTimeMillis()): Long? {
        val end = sleepTimerEndMs ?: return null
        return (end - nowMs).coerceAtLeast(0L)
    }

    /** Pure helper to clear sleep timer cleanly when switching modes or stopping. */
    fun withoutSleepTimer(): RadioPlayerState = copy(
        sleepTimerDurationMinutes = null,
        sleepTimerEndMs = null
    )
}

class RadioPlayerManager(context: Context) {
    private val appContext = context.applicationContext

    val playerState: StateFlow<RadioPlayerState> = RadioPlaybackService.servicePlayerState

    fun playStation(station: RadioBrowserStation) {
        RadioPlaybackService.play(appContext, station)
    }

    fun playDevotionalTrack(track: AudioTrackItem, queue: List<AudioTrackItem> = listOf(track)) {
        RadioPlaybackService.playTrack(appContext, track, queue)
    }

    fun seekTo(positionMs: Long) {
        RadioPlaybackService.seekTo(appContext, positionMs)
    }

    fun nextTrack() {
        RadioPlaybackService.nextTrack(appContext)
    }

    fun previousTrack() {
        RadioPlaybackService.previousTrack(appContext)
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        RadioPlaybackService.setSleepTimer(appContext, minutes)
    }

    fun resume() {
        RadioPlaybackService.resume(appContext)
    }

    fun pause() {
        RadioPlaybackService.pause(appContext)
    }

    fun togglePlay() {
        RadioPlaybackService.togglePlay(appContext)
    }

    fun stop() {
        RadioPlaybackService.stop(appContext)
    }

    fun clearError() {
        RadioPlaybackService.clearError()
    }
}
