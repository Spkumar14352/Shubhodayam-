package com.example.services

import android.content.Context
import com.example.data.model.RadioBrowserStation
import kotlinx.coroutines.flow.StateFlow

enum class AudioPlaybackMode {
    RADIO,
    DEVOTIONAL
}

/**
 * Authorized devotional audio track item played via the shared Media3 [RadioPlaybackService].
 * Only HTTPS tracks marked [isAuthorized] = true are accepted for playback.
 */
data class AudioTrackItem(
    val id: String,
    val titleTe: String,
    val titleEn: String,
    val subtitleTe: String = "",
    val subtitleEn: String = "",
    val streamUrl: String,
    val isSeekable: Boolean = true,
    val isAuthorized: Boolean = false
) {
    fun isValidPlayable(): Boolean =
        isAuthorized && streamUrl.trim().startsWith("https://", ignoreCase = true)
}

data class RadioPlayerState(
    val currentStation: RadioBrowserStation? = null,
    val currentTrack: AudioTrackItem? = null,
    val audioMode: AudioPlaybackMode = AudioPlaybackMode.RADIO,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isSeekable: Boolean = false,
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
