package com.example.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.TvOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.components.LiveStatusPill
import com.example.data.model.Channel
import com.example.data.model.Language
import com.example.data.repository.LiveFailureReason
import com.example.data.repository.LiveStatusRepository
import com.example.i18n.Translations
import com.example.ui.theme.LiveRed
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.muhurthamColors
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.FullscreenListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import java.net.URLEncoder

private const val PLAYER_TAG = "LiveTvPlayer"

/** Explicit classification of YouTube IFrame Player & WebView errors (android-youtube-player 13.1.0). */
internal enum class YouTubePlaybackErrorKind {
    /** YouTube errors 101 / 150: broadcaster explicitly blocked embedded playback. */
    EMBED_RESTRICTED,
    /** YouTube error 153: missing/rejected HTTP Referer or client identification (NOT broadcaster restriction). */
    CLIENT_IDENTIFICATION_ERROR,
    /** YouTube error 5: HTML5 player failure inside WebView. */
    HTML5_PLAYER_ERROR,
    /** YouTube error 100: video removed, private, ended, or otherwise unavailable. */
    VIDEO_UNAVAILABLE,
    /** YouTube error 2: invalid parameter / malformed video ID. */
    INVALID_PARAMETER,
    /** Android WebView renderer process terminated or crashed. */
    RENDERER_CRASH,
    /** Unknown or undocumented error code (including ERROR_152); never misclassified as broadcaster restriction. */
    UNKNOWN_ERROR
}

internal data class YouTubePlaybackErrorInfo(
    val kind: YouTubePlaybackErrorKind,
    val rawCode: String,
    val videoId: String?
)

/** Maps raw enum names or numeric YouTube error codes into a typed [YouTubePlaybackErrorKind]. */
internal fun classifyYouTubePlayerError(errorName: String): YouTubePlaybackErrorKind =
    when (errorName.trim().uppercase()) {
        "VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER",
        "ERROR_101",
        "ERROR_150",
        "101",
        "150" -> YouTubePlaybackErrorKind.EMBED_RESTRICTED

        "REQUEST_MISSING_HTTP_REFERER",
        "ERROR_153",
        "153" -> YouTubePlaybackErrorKind.CLIENT_IDENTIFICATION_ERROR

        "HTML_5_PLAYER",
        "ERROR_5",
        "5" -> YouTubePlaybackErrorKind.HTML5_PLAYER_ERROR

        "VIDEO_NOT_FOUND",
        "ERROR_100",
        "100" -> YouTubePlaybackErrorKind.VIDEO_UNAVAILABLE

        "INVALID_PARAMETER_IN_REQUEST",
        "ERROR_2",
        "2" -> YouTubePlaybackErrorKind.INVALID_PARAMETER

        "RENDERER_GONE" -> YouTubePlaybackErrorKind.RENDERER_CRASH

        else -> YouTubePlaybackErrorKind.UNKNOWN_ERROR
    }

/** True ONLY for confirmed broadcaster embedding restrictions (YouTube errors 101 and 150). */
internal fun isEmbedRestrictionError(errorName: String): Boolean =
    classifyYouTubePlayerError(errorName) == YouTubePlaybackErrorKind.EMBED_RESTRICTED

private val PACKAGE_ORIGIN_REGEX = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")

/**
 * Builds the compliant YouTube IFrame `origin` / Referer base URL from the app's real package ID.
 * Never spoofs third-party domains or browser identities.
 */
internal fun buildCompliantYouTubeOrigin(packageName: String): String? {
    val trimmed = packageName.trim()
    return if (PACKAGE_ORIGIN_REGEX.matches(trimmed)) "https://$trimmed" else null
}

private fun playerErrorTitleAndDescKeys(kind: YouTubePlaybackErrorKind): Pair<String, String> = when (kind) {
    YouTubePlaybackErrorKind.EMBED_RESTRICTED -> "live_restricted" to "live_restricted_desc"
    YouTubePlaybackErrorKind.CLIENT_IDENTIFICATION_ERROR -> "live_error_153_title" to "live_error_153_desc"
    YouTubePlaybackErrorKind.HTML5_PLAYER_ERROR -> "live_error_html5_title" to "live_error_html5_desc"
    YouTubePlaybackErrorKind.VIDEO_UNAVAILABLE -> "live_error_unavailable_title" to "live_error_unavailable_desc"
    YouTubePlaybackErrorKind.INVALID_PARAMETER -> "live_error_invalid_param_title" to "live_error_invalid_param_desc"
    YouTubePlaybackErrorKind.RENDERER_CRASH -> "live_error_renderer_title" to "live_error_renderer_desc"
    YouTubePlaybackErrorKind.UNKNOWN_ERROR -> "live_player_error" to "live_error_unknown_desc"
}

/** Returns true for hosts required to load and play the compliant YouTube IFrame embed. */
internal fun isAllowedYouTubeEmbedHost(host: String?): Boolean {
    if (host.isNullOrBlank()) return false
    val lower = host.lowercase()
    return lower == "youtube.com" ||
        lower.endsWith(".youtube.com") ||
        lower == "youtube-nocookie.com" ||
        lower.endsWith(".youtube-nocookie.com") ||
        lower == "googlevideo.com" ||
        lower.endsWith(".googlevideo.com") ||
        lower == "ytimg.com" ||
        lower.endsWith(".ytimg.com") ||
        lower == "gstatic.com" ||
        lower.endsWith(".gstatic.com") ||
        lower == "google.com" ||
        lower.endsWith(".google.com")
}

/** Links used when a stream can't play inside the embedded player. */
internal object YouTubeLinks {
    fun watch(videoId: String) = "https://www.youtube.com/watch?v=$videoId"

    /** The channel's live page, or a YouTube search when we don't have its channel ID. */
    fun channel(channel: Channel): String =
        if (LiveStatusRepository.CHANNEL_ID.matches(channel.youtubeChannelId)) {
            "https://www.youtube.com/channel/${channel.youtubeChannelId}/live"
        } else {
            "https://www.youtube.com/results?search_query=" + URLEncoder.encode("${channel.name} live", "UTF-8")
        }

    /** External playback fallback preferring the specific active video when valid. */
    fun fallbackFor(channel: Channel, videoId: String?): String =
        videoId?.takeIf(LiveStatusRepository.VIDEO_ID::matches)?.let(::watch) ?: channel(channel)
}

internal fun openYouTube(context: Context, url: String) {
    val parsed = runCatching { Uri.parse(url) }.getOrNull()
    val scheme = parsed?.scheme?.lowercase()
    if (parsed == null || (scheme != "https" && scheme != "http")) {
        Log.w(PLAYER_TAG, "Blocked non-HTTP external player link")
        return
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, parsed).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        Log.w(PLAYER_TAG, "No app could open YouTube link (${e.javaClass.simpleName})")
        Toast.makeText(context, url, Toast.LENGTH_LONG).show()
    }
}

@Composable
internal fun FullWidthLivePlayer(
    language: Language,
    channel: Channel,
    availability: ChannelAvailability,
    liveStatus: LiveTvUiState,
    playbackState: PlayerPlaybackState,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onPlaybackStateChanged: (PlayerPlaybackState) -> Unit,
    onRestricted: (String) -> Unit,
    onRetry: () -> Unit,
    onEnterFullscreen: (View, () -> Unit) -> Unit,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU
    val success = liveStatus as? LiveTvUiState.Success
    val errorState = liveStatus as? LiveTvUiState.Error
    val statusEntry = success?.statuses?.get(channel.youtubeChannelId)
    val validLiveVideoId = if (success != null && !success.isStale && statusEntry?.isLive == true && statusEntry.actualEndTimeMs == null) {
        statusEntry.videoId?.takeIf(LiveStatusRepository.VIDEO_ID::matches)
    } else {
        null
    }
    val liveNow = if (availability == ChannelAvailability.LIVE) statusEntry?.takeIf { it.isLive } else null
    val videoId = if (availability == ChannelAvailability.LIVE) validLiveVideoId else null
    var playerError by remember(videoId, availability) { mutableStateOf<YouTubePlaybackErrorInfo?>(null) }
    var retryNonce by remember(videoId) { mutableIntStateOf(0) }

    LaunchedEffect(availability, videoId) {
        if (availability != ChannelAvailability.LIVE || videoId == null) {
            if (playbackState == PlayerPlaybackState.PLAYING || playbackState == PlayerPlaybackState.BUFFERING) {
                onPlaybackStateChanged(PlayerPlaybackState.SELECTED)
            }
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("full_width_live_player"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0A1B1B)),
        border = BorderStroke(
            1.dp,
            if (muhurtham.isDark) MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (muhurtham.isDark) 0.dp else 3.dp)
    ) {
        Column {
            // 16:9 Player Viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color(0xFF091414)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    availability == ChannelAvailability.CHECKING -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.testTag("live_checking_state")
                        ) {
                            CircularProgressIndicator(
                                color = muhurtham.goldAccent,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = Translations.tr("live_checking", language),
                                color = Color(0xFFB2D1CC),
                                fontSize = 12.sp
                            )
                        }
                    }

                    availability == ChannelAvailability.PLAYBACK_RESTRICTED -> {
                        PlayerMessage(
                            language = language,
                            title = Translations.tr("live_restricted", language),
                            description = Translations.tr("live_restricted_desc", language),
                            watchUrl = YouTubeLinks.fallbackFor(channel, validLiveVideoId),
                            onRetry = {
                                playerError = null
                                retryNonce++
                                onRetry()
                            },
                            testTag = "live_restricted_state"
                        )
                    }

                    availability == ChannelAvailability.NOT_CONFIGURED -> {
                        PlayerMessage(
                            language = language,
                            title = Translations.tr("live_not_configured", language),
                            description = Translations.tr("live_not_configured_desc", language),
                            watchUrl = YouTubeLinks.channel(channel),
                            testTag = "live_not_configured_state"
                        )
                    }

                    availability == ChannelAvailability.NETWORK_ERROR -> {
                        val descKey = if (errorState?.reason == LiveFailureReason.TIMEOUT) {
                            "live_timeout_desc"
                        } else {
                            "live_network_error_desc"
                        }
                        PlayerMessage(
                            language = language,
                            title = Translations.tr("live_network_error", language),
                            description = Translations.tr(descKey, language),
                            watchUrl = YouTubeLinks.channel(channel),
                            onRetry = onRetry,
                            testTag = "live_network_error_state"
                        )
                    }

                    availability == ChannelAvailability.STATUS_UNAVAILABLE -> {
                        val descKey = when {
                            success?.isStale == true -> "live_stale_warning"
                            errorState?.reason == LiveFailureReason.BAD_REQUEST -> "live_bad_request_desc"
                            errorState?.reason == LiveFailureReason.AUTH_EXPIRED -> "live_auth_expired_desc"
                            errorState?.reason == LiveFailureReason.FORBIDDEN -> "live_forbidden_desc"
                            errorState?.reason == LiveFailureReason.RATE_LIMITED -> "live_rate_limited_desc"
                            else -> "live_status_unavailable"
                        }
                        PlayerMessage(
                            language = language,
                            title = Translations.tr("live_status_unavailable_title", language),
                            description = Translations.tr(descKey, language),
                            watchUrl = YouTubeLinks.channel(channel),
                            onRetry = onRetry,
                            testTag = "live_status_unavailable_state"
                        )
                    }

                    availability == ChannelAvailability.LIVE && videoId != null && playerError == null -> key(videoId, retryNonce) {
                        YouTubeLivePlayer(
                            videoId = videoId,
                            onStateChanged = { state ->
                                when (state) {
                                    PlayerConstants.PlayerState.PLAYING -> onPlaybackStateChanged(PlayerPlaybackState.PLAYING)
                                    PlayerConstants.PlayerState.BUFFERING -> onPlaybackStateChanged(PlayerPlaybackState.BUFFERING)
                                    PlayerConstants.PlayerState.ENDED -> onPlaybackStateChanged(PlayerPlaybackState.IDLE)
                                    PlayerConstants.PlayerState.PAUSED,
                                    PlayerConstants.PlayerState.VIDEO_CUED,
                                    PlayerConstants.PlayerState.UNSTARTED,
                                    PlayerConstants.PlayerState.UNKNOWN -> onPlaybackStateChanged(PlayerPlaybackState.SELECTED)
                                }
                            },
                            onPlayerError = { errorName ->
                                val kind = classifyYouTubePlayerError(errorName)
                                val info = YouTubePlaybackErrorInfo(
                                    kind = kind,
                                    rawCode = errorName,
                                    videoId = videoId
                                )
                                Log.w(
                                    PLAYER_TAG,
                                    "YouTube playback failure videoId=$videoId kind=$kind code=$errorName"
                                )
                                playerError = info
                                if (kind == YouTubePlaybackErrorKind.EMBED_RESTRICTED) {
                                    onRestricted(videoId)
                                } else {
                                    onPlaybackStateChanged(PlayerPlaybackState.ERROR)
                                }
                            },
                            onEnterFullscreen = onEnterFullscreen,
                            onExitFullscreen = onExitFullscreen,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    availability == ChannelAvailability.LIVE && videoId != null -> {
                        val currentError = playerError
                        val (titleKey, descKey) = playerErrorTitleAndDescKeys(
                            currentError?.kind ?: YouTubePlaybackErrorKind.UNKNOWN_ERROR
                        )
                        PlayerMessage(
                            language = language,
                            title = Translations.tr(titleKey, language),
                            description = Translations.tr(descKey, language),
                            watchUrl = YouTubeLinks.watch(videoId),
                            onRetry = {
                                playerError = null
                                retryNonce++
                                onRetry()
                            },
                            testTag = "live_player_error_state"
                        )
                    }

                    else -> {
                        PlayerMessage(
                            language = language,
                            title = Translations.tr("not_live_now", language),
                            description = Translations.tr("not_live_now_desc", language),
                            watchUrl = YouTubeLinks.channel(channel),
                            onRetry = onRetry,
                            testTag = "live_not_live_state"
                        )
                    }
                }

                if (availability == ChannelAvailability.LIVE && videoId != null && playerError == null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    ) {
                        LiveStatusPill(isLive = true)
                    }
                }
            }

            // Channel Title & Favorite Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0E2626))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isTelugu) channel.nameTelugu else channel.name,
                        color = Color.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = liveNow?.title ?: "${channel.name} • ${channel.category}",
                        fontFamily = RobotoFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = Color(0xFFB2D1CC),
                        fontSize = 11.5.sp
                    )
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("channel_favorite_btn_${channel.id}")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (isFavorite) "Remove favorite" else "Favorite channel",
                        tint = if (isFavorite) Color(0xFFF5B82E) else Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

/** Holds the view so onDispose can release it; deliberately not Compose state. */
private class PlayerHolder {
    var view: YouTubePlayerView? = null
    var released: Boolean = false
}

/**
 * Compliant android-youtube-player inside an AndroidView:
 * - Loads video only after `onReady`
 * - Supports native fullscreen callbacks
 * - Preserves internal YouTube/Google iframe navigation while redirecting external links safely
 * - Guards against WebView renderer crashes (API 26+) without discarding iframe callbacks
 * - Releases cleanly when leaving composition
 */
@Composable
private fun YouTubeLivePlayer(
    videoId: String,
    onStateChanged: (PlayerConstants.PlayerState) -> Unit,
    onPlayerError: (String) -> Unit,
    onEnterFullscreen: (View, () -> Unit) -> Unit,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val reportState by rememberUpdatedState(onStateChanged)
    val reportError by rememberUpdatedState(onPlayerError)
    val enterFs by rememberUpdatedState(onEnterFullscreen)
    val exitFs by rememberUpdatedState(onExitFullscreen)
    val holder = remember { PlayerHolder() }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            YouTubePlayerView(context).also { view ->
                view.layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                view.enableAutomaticInitialization = false
                lifecycleOwner.lifecycle.addObserver(view)
                holder.view = view

                view.addFullscreenListener(object : FullscreenListener {
                    override fun onEnterFullscreen(fullscreenView: View, exitFullscreen: () -> Unit) {
                        enterFs(fullscreenView, exitFullscreen)
                    }

                    override fun onExitFullscreen() {
                        exitFs()
                    }
                })

                val originUrl = buildCompliantYouTubeOrigin(context.packageName)
                val options = IFramePlayerOptions.Builder(context)
                    .controls(1)
                    .autoplay(1)
                    .rel(0)
                    .ivLoadPolicy(3)
                    .fullscreen(1)
                    .apply {
                        if (originUrl != null) {
                            origin(originUrl)
                        }
                    }
                    .build()

                Log.i(
                    PLAYER_TAG,
                    "Initializing compliant YouTube player videoId=$videoId origin=${originUrl ?: "default"}"
                )

                findWebView(view)?.settings?.apply {
                    domStorageEnabled = true
                }

                view.initialize(object : AbstractYouTubePlayerListener() {
                    override fun onReady(youTubePlayer: YouTubePlayer) {
                        if (holder.released) return
                        reportState(PlayerConstants.PlayerState.BUFFERING)
                        youTubePlayer.loadVideo(videoId, 0f)
                    }

                    override fun onStateChange(youTubePlayer: YouTubePlayer, state: PlayerConstants.PlayerState) {
                        reportState(state)
                    }

                    override fun onError(youTubePlayer: YouTubePlayer, error: PlayerConstants.PlayerError) {
                        Log.w(
                            PLAYER_TAG,
                            "IFrame player error videoId=$videoId error=${error.name} kind=${classifyYouTubePlayerError(error.name)}"
                        )
                        reportError(error.name)
                    }
                }, options)

                view.guardAgainstRendererCrash { reportError("RENDERER_GONE") }
            }
        }
    )

    DisposableEffect(lifecycleOwner) {
        onDispose {
            holder.released = true
            exitFs()
            holder.view?.let { view ->
                lifecycleOwner.lifecycle.removeObserver(view)
                findWebView(view)?.let { webView ->
                    runCatching {
                        webView.stopLoading()
                        webView.onPause()
                        webView.loadUrl("about:blank")
                    }
                }
                runCatching { view.release() }
            }
            holder.view = null
        }
    }
}

private fun ViewGroup.guardAgainstRendererCrash(onGone: () -> Unit) {
    val webView = findWebView(this) ?: return
    val delegate: WebViewClient? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        webView.webViewClient
    } else {
        null
    }
    webView.webViewClient = object : WebViewClient() {
        @RequiresApi(Build.VERSION_CODES.O)
        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            Log.e(PLAYER_TAG, "Player renderer gone (crashed=${detail.didCrash()}); showing Watch on YouTube instead")
            (view.parent as? ViewGroup)?.removeView(view)
            onGone()
            return true
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val url = request.url ?: return false
            val scheme = url.scheme?.lowercase()
            if (scheme == "about" || scheme == "data" || scheme == "blob") return false
            if (!request.isForMainFrame) return false
            if (isAllowedYouTubeEmbedHost(url.host)) {
                return delegate?.shouldOverrideUrlLoading(view, request) ?: false
            }
            openYouTube(view.context, url.toString())
            return true
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            delegate?.onPageFinished(view, url)
        }

        override fun shouldInterceptRequest(
            view: WebView?,
            request: WebResourceRequest?
        ): WebResourceResponse? = delegate?.shouldInterceptRequest(view, request)

        override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?
        ) {
            val host = request?.url?.host ?: "unknown"
            val isMainFrame = request?.isForMainFrame == true
            val code = error?.errorCode
            Log.w(PLAYER_TAG, "WebView resource error host=$host mainFrame=$isMainFrame code=$code")
            delegate?.onReceivedError(view, request, error)
        }

        override fun onReceivedHttpError(
            view: WebView?,
            request: WebResourceRequest?,
            errorResponse: WebResourceResponse?
        ) {
            val host = request?.url?.host ?: "unknown"
            val status = errorResponse?.statusCode
            Log.w(PLAYER_TAG, "WebView HTTP error host=$host mainFrame=${request?.isForMainFrame == true} status=$status")
            delegate?.onReceivedHttpError(view, request, errorResponse)
        }
    }
}

private fun findWebView(view: View): WebView? = when (view) {
    is WebView -> view
    is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { findWebView(view.getChildAt(it)) }
    else -> null
}

/** Message + "Watch on YouTube" (and optional Retry) shown in place of the player. */
@Composable
private fun PlayerMessage(
    language: Language,
    title: String,
    description: String?,
    watchUrl: String,
    testTag: String,
    onRetry: (() -> Unit)? = null
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A1B1B))
            .padding(16.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.TvOff,
            contentDescription = null,
            tint = Color(0xFFF0B94D),
            modifier = Modifier.size(30.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        description?.let {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = it,
                color = Color(0xFFB2D1CC),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                lineHeight = 15.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onRetry != null) {
                OutlinedButton(
                    onClick = onRetry,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f)),
                    modifier = Modifier.testTag("live_retry_button")
                ) {
                    Text(Translations.tr("live_retry", language), color = Color.White)
                }
            }
            Button(
                onClick = { openYouTube(context, watchUrl) },
                colors = ButtonDefaults.buttonColors(containerColor = LiveRed, contentColor = Color.White),
                modifier = Modifier.testTag("watch_on_youtube_button")
            ) {
                Text(Translations.tr("live_watch_on_youtube", language), fontWeight = FontWeight.Bold)
            }
        }
    }
}
