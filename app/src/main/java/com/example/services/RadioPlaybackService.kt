package com.example.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.R
import com.example.data.model.RadioBrowserStation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

import android.os.Handler
import android.os.Looper

class RadioPlaybackService : MediaSessionService() {

    private var exoPlayer: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var sleepTimerRunnable: Runnable? = null
    private val positionUpdateRunnable = object : Runnable {
        override fun run() {
            val player = exoPlayer
            val state = _servicePlayerState.value
            if (player != null && state.audioMode == AudioPlaybackMode.DEVOTIONAL && state.currentTrack != null) {
                val dur = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
                _servicePlayerState.value = state.copy(
                    positionMs = player.currentPosition.coerceAtLeast(0L),
                    durationMs = dur,
                    isSeekable = player.isCurrentMediaItemSeekable && state.currentTrack.isSeekable
                )
                if (player.isPlaying) {
                    mainHandler.postDelayed(this, 1000L)
                }
            }
        }
    }

    companion object {
        private const val TAG = "RadioPlaybackService"
        const val CHANNEL_ID = "radio_playback_channel"
        const val NOTIFICATION_ID = 2001

        const val ACTION_PLAY_STATION = "com.example.services.ACTION_PLAY_STATION"
        const val ACTION_TOGGLE_PLAY = "com.example.services.ACTION_TOGGLE_PLAY"
        const val ACTION_PAUSE = "com.example.services.ACTION_PAUSE"
        const val ACTION_RESUME = "com.example.services.ACTION_RESUME"
        const val ACTION_STOP = "com.example.services.ACTION_STOP"
        const val ACTION_PLAY_TRACK = "com.example.services.ACTION_PLAY_TRACK"
        const val ACTION_SEEK_TO = "com.example.services.ACTION_SEEK_TO"
        const val ACTION_NEXT_TRACK = "com.example.services.ACTION_NEXT_TRACK"
        const val ACTION_PREVIOUS_TRACK = "com.example.services.ACTION_PREVIOUS_TRACK"
        const val ACTION_SET_SLEEP_TIMER = "com.example.services.ACTION_SET_SLEEP_TIMER"

        const val EXTRA_STATION_UUID = "extra_station_uuid"
        const val EXTRA_STATION_NAME = "extra_station_name"
        const val EXTRA_STREAM_URL = "extra_stream_url"
        const val EXTRA_TELUGU_NAME = "extra_telugu_name"
        const val EXTRA_TAGS = "extra_tags"
        const val EXTRA_BITRATE = "extra_bitrate"
        const val EXTRA_CATEGORY = "extra_category"
        const val EXTRA_FREQUENCY = "extra_frequency"

        const val EXTRA_TRACK_ID = "extra_track_id"
        const val EXTRA_TRACK_TITLE_TE = "extra_track_title_te"
        const val EXTRA_TRACK_TITLE_EN = "extra_track_title_en"
        const val EXTRA_TRACK_SUBTITLE_TE = "extra_track_subtitle_te"
        const val EXTRA_TRACK_SUBTITLE_EN = "extra_track_subtitle_en"
        const val EXTRA_TRACK_URL = "extra_track_url"
        const val EXTRA_TRACK_SEEKABLE = "extra_track_seekable"
        const val EXTRA_TRACK_AUTHORIZED = "extra_track_authorized"
        const val EXTRA_SEEK_POSITION_MS = "extra_seek_position_ms"
        const val EXTRA_SLEEP_TIMER_MINUTES = "extra_sleep_timer_minutes"

        private val _servicePlayerState = MutableStateFlow(RadioPlayerState())
        val servicePlayerState: StateFlow<RadioPlayerState> = _servicePlayerState.asStateFlow()

        private var pendingQueue: List<AudioTrackItem> = emptyList()

        var activeInstance: RadioPlaybackService? = null
            private set

        fun play(context: Context, station: RadioBrowserStation) {
            val instance = activeInstance
            if (instance != null) {
                instance.playStationInternal(station)
            } else {
                val intent = Intent(context, RadioPlaybackService::class.java).apply {
                    action = ACTION_PLAY_STATION
                    putExtra(EXTRA_STATION_UUID, station.stationuuid)
                    putExtra(EXTRA_STATION_NAME, station.name)
                    putExtra(EXTRA_STREAM_URL, station.getStreamUrl())
                    putExtra(EXTRA_TELUGU_NAME, station.teluguName)
                    putExtra(EXTRA_TAGS, station.tags)
                    putExtra(EXTRA_BITRATE, station.bitrate)
                    putExtra(EXTRA_CATEGORY, station.category)
                    putExtra(EXTRA_FREQUENCY, station.frequencyOrCity)
                }
                startServiceCompat(context, intent)
            }
        }

        fun playTrack(context: Context, track: AudioTrackItem, queue: List<AudioTrackItem> = listOf(track)) {
            if (!track.isValidPlayable()) {
                // Preserve existing playback state cleanly when rejecting invalid/unauthorized input.
                _servicePlayerState.value = _servicePlayerState.value.copy(
                    errorMessage = "Authorized HTTPS audio recording required"
                )
                return
            }
            val safeQueue = queue.filter { it.isValidPlayable() }.ifEmpty { listOf(track) }
            pendingQueue = safeQueue
            val instance = activeInstance
            if (instance != null) {
                instance.playTrackInternal(track, safeQueue)
            } else {
                val intent = Intent(context, RadioPlaybackService::class.java).apply {
                    action = ACTION_PLAY_TRACK
                    putExtra(EXTRA_TRACK_ID, track.id)
                    putExtra(EXTRA_TRACK_TITLE_TE, track.titleTe)
                    putExtra(EXTRA_TRACK_TITLE_EN, track.titleEn)
                    putExtra(EXTRA_TRACK_SUBTITLE_TE, track.subtitleTe)
                    putExtra(EXTRA_TRACK_SUBTITLE_EN, track.subtitleEn)
                    putExtra(EXTRA_TRACK_URL, track.streamUrl)
                    putExtra(EXTRA_TRACK_SEEKABLE, track.isSeekable)
                    putExtra(EXTRA_TRACK_AUTHORIZED, track.isAuthorized)
                }
                startServiceCompat(context, intent)
            }
        }

        fun seekTo(context: Context, positionMs: Long) {
            val clamped = positionMs.coerceAtLeast(0L)
            val instance = activeInstance
            if (instance != null) {
                instance.seekInternal(clamped)
            } else {
                startServiceCompat(
                    context,
                    Intent(context, RadioPlaybackService::class.java).apply {
                        action = ACTION_SEEK_TO
                        putExtra(EXTRA_SEEK_POSITION_MS, clamped)
                    }
                )
            }
        }

        fun nextTrack(context: Context) {
            val instance = activeInstance
            if (instance != null) {
                instance.skipRelativeInternal(+1)
            } else {
                startServiceCompat(
                    context,
                    Intent(context, RadioPlaybackService::class.java).apply {
                        action = ACTION_NEXT_TRACK
                    }
                )
            }
        }

        fun previousTrack(context: Context) {
            val instance = activeInstance
            if (instance != null) {
                instance.skipRelativeInternal(-1)
            } else {
                startServiceCompat(
                    context,
                    Intent(context, RadioPlaybackService::class.java).apply {
                        action = ACTION_PREVIOUS_TRACK
                    }
                )
            }
        }

        fun setSleepTimer(context: Context, minutes: Int?) {
            val instance = activeInstance
            if (instance != null) {
                instance.setSleepTimerInternal(minutes)
            } else if (minutes != null && minutes > 0) {
                startServiceCompat(
                    context,
                    Intent(context, RadioPlaybackService::class.java).apply {
                        action = ACTION_SET_SLEEP_TIMER
                        putExtra(EXTRA_SLEEP_TIMER_MINUTES, minutes)
                    }
                )
            } else {
                _servicePlayerState.value = _servicePlayerState.value.withoutSleepTimer()
            }
        }

        fun togglePlay(context: Context) {
            val instance = activeInstance
            if (instance != null) {
                instance.togglePlayInternal()
            } else {
                val intent = Intent(context, RadioPlaybackService::class.java).apply {
                    action = ACTION_TOGGLE_PLAY
                }
                startServiceCompat(context, intent)
            }
        }

        fun pause(context: Context) {
            val instance = activeInstance
            if (instance != null) {
                instance.pauseInternal()
            } else {
                val intent = Intent(context, RadioPlaybackService::class.java).apply {
                    action = ACTION_PAUSE
                }
                startServiceCompat(context, intent)
            }
        }

        fun resume(context: Context) {
            val instance = activeInstance
            if (instance != null) {
                instance.resumeInternal()
            } else {
                val intent = Intent(context, RadioPlaybackService::class.java).apply {
                    action = ACTION_RESUME
                }
                startServiceCompat(context, intent)
            }
        }

        fun stop(context: Context) {
            val instance = activeInstance
            if (instance != null) {
                instance.stopInternal()
                instance.stopForeground(STOP_FOREGROUND_REMOVE)
                instance.stopSelf()
            } else {
                val intent = Intent(context, RadioPlaybackService::class.java).apply {
                    action = ACTION_STOP
                }
                context.startService(intent)
            }
        }

        fun clearError() {
            _servicePlayerState.value = _servicePlayerState.value.copy(errorMessage = null)
        }

        private fun startServiceCompat(context: Context, intent: Intent) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error starting foreground service, falling back to startService", e)
                try {
                    context.startService(intent)
                } catch (e2: Exception) {
                    Log.e(TAG, "Cannot start service", e2)
                }
            }
        }
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        createNotificationChannel()

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("ShubhodayaApp/1.0 (Android; Mobile)")
            .setAllowCrossProtocolRedirects(false)
            .setConnectTimeoutMs(8000)
            .setReadTimeoutMs(10000)

        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(DefaultDataSource.Factory(this, httpDataSourceFactory))

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setMediaSourceFactory(mediaSourceFactory)
            .apply {
                try {
                    setWakeMode(C.WAKE_MODE_LOCAL)
                } catch (e: Exception) {
                    Log.w(TAG, "Could not set wake mode: ${e.message}")
                }
            }
            .build()

        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        _servicePlayerState.value = _servicePlayerState.value.copy(
                            isLoading = true,
                            errorMessage = null
                        )
                        updateForegroundNotification()
                    }
                    Player.STATE_READY -> {
                        val dur = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
                        _servicePlayerState.value = _servicePlayerState.value.copy(
                            isLoading = false,
                            hasEnded = false,
                            isPlaying = player.isPlaying,
                            durationMs = dur,
                            positionMs = player.currentPosition.coerceAtLeast(0L),
                            isSeekable = player.isCurrentMediaItemSeekable && (_servicePlayerState.value.currentTrack?.isSeekable == true),
                            errorMessage = null
                        )
                        schedulePositionUpdatesIfNeeded()
                        updateForegroundNotification()
                    }
                    Player.STATE_ENDED -> {
                        val state = _servicePlayerState.value
                        if (state.audioMode == AudioPlaybackMode.DEVOTIONAL && state.hasNextTrack) {
                            skipRelativeInternal(+1)
                        } else {
                            _servicePlayerState.value = state.copy(
                                isLoading = false,
                                isPlaying = false,
                                hasEnded = true,
                                positionMs = state.durationMs
                            )
                            mainHandler.removeCallbacks(positionUpdateRunnable)
                            updateForegroundNotification()
                        }
                    }
                    Player.STATE_IDLE -> {
                        mainHandler.removeCallbacks(positionUpdateRunnable)
                    }
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _servicePlayerState.value = _servicePlayerState.value.copy(
                    isPlaying = isPlaying,
                    isLoading = false
                )
                schedulePositionUpdatesIfNeeded()
                updateForegroundNotification()
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e(TAG, "Playback error: ${error.errorCodeName} (code=${error.errorCode}) - ${error.message}", error)
                mainHandler.removeCallbacks(positionUpdateRunnable)
                _servicePlayerState.value = _servicePlayerState.value.copy(
                    isPlaying = false,
                    isLoading = false,
                    errorMessage = if (_servicePlayerState.value.audioMode == AudioPlaybackMode.DEVOTIONAL) {
                        "Audio unavailable; reading mode remains ready"
                    } else {
                        "Station unavailable, try another"
                    }
                )
                updateForegroundNotification()
            }
        })

        exoPlayer = player

        val activityIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            activityIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(pendingIntent)
            .build()

        // Immediate initial notification to satisfy foreground service contract
        val initialNotification = buildNotification(_servicePlayerState.value.currentStation, isPlaying = false, isLoading = false)
        startForegroundCompat(initialNotification)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_PLAY_STATION -> {
                val uuid = intent.getStringExtra(EXTRA_STATION_UUID) ?: ""
                val name = intent.getStringExtra(EXTRA_STATION_NAME) ?: "Telugu Radio"
                val streamUrl = intent.getStringExtra(EXTRA_STREAM_URL) ?: ""
                val teluguName = intent.getStringExtra(EXTRA_TELUGU_NAME) ?: ""
                val tags = intent.getStringExtra(EXTRA_TAGS) ?: ""
                val bitrate = intent.getIntExtra(EXTRA_BITRATE, 128)
                val category = intent.getStringExtra(EXTRA_CATEGORY) ?: "POPULAR"
                val frequency = intent.getStringExtra(EXTRA_FREQUENCY) ?: ""

                val station = RadioBrowserStation(
                    stationuuid = uuid,
                    name = name,
                    url = streamUrl,
                    urlResolved = streamUrl,
                    tags = tags,
                    language = "telugu",
                    bitrate = bitrate,
                    teluguName = teluguName,
                    category = category,
                    frequencyOrCity = frequency
                )
                playStationInternal(station)
            }
            ACTION_PLAY_TRACK -> {
                val track = AudioTrackItem(
                    id = intent.getStringExtra(EXTRA_TRACK_ID).orEmpty(),
                    titleTe = intent.getStringExtra(EXTRA_TRACK_TITLE_TE).orEmpty(),
                    titleEn = intent.getStringExtra(EXTRA_TRACK_TITLE_EN).orEmpty(),
                    subtitleTe = intent.getStringExtra(EXTRA_TRACK_SUBTITLE_TE).orEmpty(),
                    subtitleEn = intent.getStringExtra(EXTRA_TRACK_SUBTITLE_EN).orEmpty(),
                    streamUrl = intent.getStringExtra(EXTRA_TRACK_URL).orEmpty(),
                    isSeekable = intent.getBooleanExtra(EXTRA_TRACK_SEEKABLE, true),
                    isAuthorized = intent.getBooleanExtra(EXTRA_TRACK_AUTHORIZED, false)
                )
                playTrackInternal(track, pendingQueue.ifEmpty { listOf(track) })
            }
            ACTION_SEEK_TO -> seekInternal(intent.getLongExtra(EXTRA_SEEK_POSITION_MS, 0L))
            ACTION_NEXT_TRACK -> skipRelativeInternal(+1)
            ACTION_PREVIOUS_TRACK -> skipRelativeInternal(-1)
            ACTION_SET_SLEEP_TIMER -> {
                val mins = intent.getIntExtra(EXTRA_SLEEP_TIMER_MINUTES, 0)
                setSleepTimerInternal(mins.takeIf { it > 0 })
            }
            ACTION_TOGGLE_PLAY -> togglePlayInternal()
            ACTION_PAUSE -> pauseInternal()
            ACTION_RESUME -> resumeInternal()
            ACTION_STOP -> {
                stopInternal()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    fun playStationInternal(station: RadioBrowserStation) {
        val player = exoPlayer ?: return

        // If same station is already playing, toggle to pause
        if (_servicePlayerState.value.currentStation?.stationuuid == station.stationuuid && player.isPlaying) {
            pauseInternal()
            return
        }

        val streamUrl = station.getStreamUrl().trim()
        if (!streamUrl.startsWith("https://", ignoreCase = true)) {
            Log.w(TAG, "Rejected non-HTTPS or empty stream for ${station.name}")
            // Preserve current consistent playback state instead of replacing it with an invalid station.
            _servicePlayerState.value = _servicePlayerState.value.copy(
                errorMessage = "Station unavailable (secure stream required)"
            )
            updateForegroundNotification()
            return
        }

        // Switching to Radio always cancels any active devotional sleep timer and position polling.
        clearSleepTimerCallbacks()
        mainHandler.removeCallbacks(positionUpdateRunnable)
        pendingQueue = emptyList()

        _servicePlayerState.value = RadioPlayerState(
            currentStation = station,
            audioMode = AudioPlaybackMode.RADIO,
            isPlaying = false,
            isLoading = true,
            hasEnded = false,
            errorMessage = null
        )
        updateForegroundNotification()

        try {
            val mediaMetadata = MediaMetadata.Builder()
                .setTitle(station.name)
                .setArtist(if (station.teluguName.isNotBlank()) station.teluguName else "Telugu Live Radio")
                .setDisplayTitle(station.name)
                .build()

            val mediaItem = MediaItem.Builder()
                .setUri(streamUrl)
                .setMediaMetadata(mediaMetadata)
                .build()

            player.setMediaItem(mediaItem)
            player.prepare()
            player.play()
        } catch (e: Exception) {
            Log.e(TAG, "Error loading media item for ${station.name}", e)
            _servicePlayerState.value = _servicePlayerState.value.copy(
                isPlaying = false,
                isLoading = false,
                errorMessage = "Station unavailable, try another"
            )
            updateForegroundNotification()
        }
    }

    fun playTrackInternal(track: AudioTrackItem, queue: List<AudioTrackItem>) {
        val player = exoPlayer ?: return
        if (!track.isValidPlayable()) {
            // Preserve previous playback state when an invalid/unauthorized track is rejected.
            _servicePlayerState.value = _servicePlayerState.value.copy(
                errorMessage = "Authorized HTTPS audio recording required"
            )
            updateForegroundNotification()
            return
        }
        val previous = _servicePlayerState.value
        if (previous.audioMode == AudioPlaybackMode.DEVOTIONAL &&
            previous.currentTrack?.id == track.id && player.isPlaying
        ) {
            pauseInternal()
            return
        }
        // Switching from Radio to Devotional clears any lingering timer callbacks.
        if (previous.audioMode != AudioPlaybackMode.DEVOTIONAL) {
            clearSleepTimerCallbacks()
        }

        val validQueue = queue.filter { it.isValidPlayable() }.ifEmpty { listOf(track) }
        val index = validQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        _servicePlayerState.value = previous.copy(
            currentStation = null,
            currentTrack = track,
            audioMode = AudioPlaybackMode.DEVOTIONAL,
            isPlaying = false,
            isLoading = true,
            hasEnded = false,
            errorMessage = null,
            positionMs = 0L,
            durationMs = 0L,
            isSeekable = track.isSeekable,
            sleepTimerDurationMinutes = if (previous.audioMode == AudioPlaybackMode.DEVOTIONAL) previous.sleepTimerDurationMinutes else null,
            sleepTimerEndMs = if (previous.audioMode == AudioPlaybackMode.DEVOTIONAL) previous.sleepTimerEndMs else null,
            queue = validQueue,
            queueIndex = index
        )
        updateForegroundNotification()

        try {
            val mediaMetadata = MediaMetadata.Builder()
                .setTitle(track.titleEn.ifBlank { track.titleTe })
                .setArtist(track.subtitleEn.ifBlank { track.subtitleTe.ifBlank { "Shubhodaya Devotional" } })
                .setDisplayTitle(track.titleTe.ifBlank { track.titleEn })
                .build()

            val mediaItem = MediaItem.Builder()
                .setUri(track.streamUrl.trim())
                .setMediaId(track.id)
                .setMediaMetadata(mediaMetadata)
                .build()

            player.setMediaItem(mediaItem)
            player.prepare()
            player.play()
            schedulePositionUpdatesIfNeeded()
        } catch (e: Exception) {
            Log.e(TAG, "Error loading devotional track ${track.id}", e)
            _servicePlayerState.value = _servicePlayerState.value.copy(
                isPlaying = false,
                isLoading = false,
                errorMessage = "Audio unavailable; reading mode remains ready"
            )
            updateForegroundNotification()
        }
    }

    private fun seekInternal(positionMs: Long) {
        val player = exoPlayer ?: return
        if (_servicePlayerState.value.audioMode == AudioPlaybackMode.DEVOTIONAL && player.isCurrentMediaItemSeekable) {
            player.seekTo(positionMs)
            _servicePlayerState.value = _servicePlayerState.value.copy(positionMs = positionMs)
        }
    }

    private fun skipRelativeInternal(delta: Int) {
        val state = _servicePlayerState.value
        val nextIndex = state.queueIndex + delta
        if (state.audioMode == AudioPlaybackMode.DEVOTIONAL && nextIndex in state.queue.indices) {
            playTrackInternal(state.queue[nextIndex], state.queue)
        }
    }

    private fun clearSleepTimerCallbacks() {
        sleepTimerRunnable?.let { mainHandler.removeCallbacks(it) }
        sleepTimerRunnable = null
    }

    private fun setSleepTimerInternal(minutes: Int?) {
        clearSleepTimerCallbacks()
        if (minutes == null || minutes <= 0) {
            _servicePlayerState.value = _servicePlayerState.value.withoutSleepTimer()
            return
        }
        val clampedMinutes = minutes.coerceIn(1, 240)
        val delayMs = clampedMinutes.toLong() * 60_000L
        val endMs = System.currentTimeMillis() + delayMs
        val runnable = Runnable {
            pauseInternal()
            _servicePlayerState.value = _servicePlayerState.value.withoutSleepTimer()
            sleepTimerRunnable = null
        }
        sleepTimerRunnable = runnable
        _servicePlayerState.value = _servicePlayerState.value.copy(
            sleepTimerDurationMinutes = clampedMinutes,
            sleepTimerEndMs = endMs
        )
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun schedulePositionUpdatesIfNeeded() {
        mainHandler.removeCallbacks(positionUpdateRunnable)
        val player = exoPlayer
        val state = _servicePlayerState.value
        if (player != null && player.isPlaying && state.audioMode == AudioPlaybackMode.DEVOTIONAL) {
            mainHandler.post(positionUpdateRunnable)
        }
    }

    fun togglePlayInternal() {
        val player = exoPlayer ?: return
        if (player.isPlaying) {
            pauseInternal()
        } else {
            resumeInternal()
        }
    }

    fun pauseInternal() {
        exoPlayer?.pause()
        mainHandler.removeCallbacks(positionUpdateRunnable)
        _servicePlayerState.value = _servicePlayerState.value.copy(isPlaying = false, isLoading = false)
        updateForegroundNotification()
    }

    fun resumeInternal() {
        val player = exoPlayer
        if (player != null && player.playbackState != Player.STATE_IDLE && player.mediaItemCount > 0) {
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
            }
            player.play()
            _servicePlayerState.value = _servicePlayerState.value.copy(
                isPlaying = true,
                isLoading = false,
                hasEnded = false
            )
            schedulePositionUpdatesIfNeeded()
            updateForegroundNotification()
        } else {
            val state = _servicePlayerState.value
            if (state.audioMode == AudioPlaybackMode.DEVOTIONAL && state.currentTrack != null) {
                playTrackInternal(state.currentTrack, state.queue.ifEmpty { listOf(state.currentTrack) })
            } else {
                state.currentStation?.let { playStationInternal(it) }
            }
        }
    }

    fun stopInternal() {
        mainHandler.removeCallbacks(positionUpdateRunnable)
        clearSleepTimerCallbacks()
        pendingQueue = emptyList()
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        _servicePlayerState.value = RadioPlayerState()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Telugu Radio Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Controls and status for background radio streaming"
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun updateForegroundNotification() {
        val currentState = _servicePlayerState.value
        val notification = buildNotification(
            station = currentState.currentStation,
            isPlaying = currentState.isPlaying,
            isLoading = currentState.isLoading
        )
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(
        station: RadioBrowserStation?,
        isPlaying: Boolean,
        isLoading: Boolean
    ): Notification {
        val currentState = _servicePlayerState.value
        val track = currentState.currentTrack
        val title = when {
            currentState.audioMode == AudioPlaybackMode.DEVOTIONAL && track != null ->
                track.titleEn.ifBlank { track.titleTe }
            station != null -> station.name
            else -> "Telugu Radio / తెలుగు రేడియో"
        }
        val subtitle = when {
            isLoading -> "Buffering / కనెక్ట్ అవుతోంది..."
            currentState.audioMode == AudioPlaybackMode.DEVOTIONAL && track != null ->
                track.titleTe.ifBlank { track.subtitleEn.ifBlank { "Devotional Audio" } }
            station?.teluguName?.isNotBlank() == true -> station.teluguName
            station?.frequencyOrCity?.isNotBlank() == true -> station.frequencyOrCity
            else -> "Live Radio Streaming"
        }

        val activityIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            activityIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val toggleIntent = Intent(this, RadioPlaybackService::class.java).apply {
            action = ACTION_TOGGLE_PLAY
        }
        val togglePendingIntent = PendingIntent.getService(
            this,
            1,
            toggleIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, RadioPlaybackService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            2,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val playPauseIcon = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val playPauseTitle = if (isPlaying) "Pause" else "Play"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(contentPendingIntent)
            .setOngoing(isPlaying || isLoading)
            .addAction(playPauseIcon, playPauseTitle, togglePendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPendingIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = exoPlayer
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(positionUpdateRunnable)
        clearSleepTimerCallbacks()
        pendingQueue = emptyList()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        exoPlayer = null
        activeInstance = null
        _servicePlayerState.value = RadioPlayerState()
        super.onDestroy()
    }
}
