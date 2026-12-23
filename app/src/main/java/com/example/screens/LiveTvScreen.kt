package com.example.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.components.LiveStatusPill
import com.example.data.model.Channel
import com.example.data.model.ChannelsData
import com.example.data.model.Language
import com.example.data.repository.LiveFailureReason
import com.example.data.repository.LiveStatusRepository
import com.example.i18n.Translations
import com.example.ui.theme.LiveRed
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.ShubhodayaRadius
import com.example.ui.theme.ShubhodayaSpacing
import com.example.ui.theme.muhurthamColors
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import java.net.URLEncoder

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
    val allChannels = ChannelsData.allChannels
    val liveStatus by liveTvViewModel.state.collectAsStateWithLifecycle()
    val restrictedIds by liveTvViewModel.restrictedChannelIds.collectAsStateWithLifecycle()
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU

    var playerState by remember(selectedChannel.id) { mutableStateOf(PlayerPlaybackState.SELECTED) }

    LaunchedEffect(selectedChannel.id) { liveTvViewModel.onChannelShown(selectedChannel) }

    val selectedAvailability = remember(selectedChannel, liveStatus, restrictedIds) {
        LiveTvViewModel.resolveAvailability(selectedChannel, liveStatus, restrictedIds)
    }

    val displayedChannels = remember(selectedCategory, favoriteChannelIds, allChannels) {
        when (selectedCategory) {
            "FAVORITES" -> allChannels.filter { favoriteChannelIds.contains(it.id) }
            "ALL" -> {
                val favs = allChannels.filter { favoriteChannelIds.contains(it.id) }
                val nonFavs = allChannels.filter { !favoriteChannelIds.contains(it.id) }
                favs + nonFavs
            }
            "Devotional" -> allChannels.filter { it.category == "Devotional" }
            "Telugu News" -> allChannels.filter { it.category == "Telugu News" }
            "National News" -> allChannels.filter { it.category == "National News" }
            "Entertainment" -> allChannels.filter { it.category == "Entertainment" }
            else -> allChannels
        }
    }

    val categoryChips = remember {
        listOf(
            Triple("ALL", "అన్నీ", "All"),
            Triple("FAVORITES", "ఇష్టమైనవి", "Favorites"),
            Triple("Devotional", "భక్తి", "Devotional"),
            Triple("Telugu News", "తెలుగు వార్తలు", "Telugu News"),
            Triple("National News", "జాతీయ వార్తలు", "National"),
            Triple("Entertainment", "వినోదం", "Entertainment")
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("livetv_screen"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Live TV Header Row + Subtle Ad-Free Badge
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LiveTv,
                        contentDescription = null,
                        tint = muhurtham.goldAccent,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isTelugu) "లైవ్ టీవీ / Live TV" else "Live TV / లైవ్ టీవీ",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = muhurtham.goldSoftBg,
                    border = BorderStroke(0.8.dp, muhurtham.goldAccent.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = muhurtham.goldAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isTelugu) "సురక్షితం" else "Ad-Free",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = muhurtham.goldAccent
                        )
                    }
                }
            }
        }

        // 2. Rounded 16:9 Crash-Proof YouTube Player Card
        item {
            FullWidthLivePlayer(
                language = language,
                channel = selectedChannel,
                availability = selectedAvailability,
                liveStatus = liveStatus,
                playbackState = playerState,
                isFavorite = favoriteChannelIds.contains(selectedChannel.id),
                onToggleFavorite = { onToggleFavorite(selectedChannel.id) },
                onPlaybackStateChanged = { next -> playerState = next },
                onRestricted = {
                    playerState = PlayerPlaybackState.RESTRICTED
                    liveTvViewModel.markPlaybackRestricted(selectedChannel.id)
                },
                onRetry = {
                    playerState = PlayerPlaybackState.SELECTED
                    liveTvViewModel.clearPlaybackRestricted(selectedChannel.id)
                    liveTvViewModel.onChannelShown(selectedChannel, force = true)
                },
                modifier = Modifier.padding(horizontal = ShubhodayaSpacing.screenHorizontal)
            )
        }

        // 3. Stacked Bilingual Category Chips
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
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectCategory(key) }
                            .testTag("tv_category_chip_$key"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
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

        // 4. Clean Full-Width Channel List Cards
        if (displayedChannels.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (selectedCategory == "FAVORITES") Translations.tr("no_favorites_yet", language)
                        else if (isTelugu) "ఈ వర్గంలో ఛానెళ్లు లేవు." else "No channels available in this category.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.5.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            items(displayedChannels, key = { it.id }) { ch ->
                val isSelected = ch.id == selectedChannel.id
                ChannelListRowCard(
                    channel = ch,
                    availability = LiveTvViewModel.resolveAvailability(ch, liveStatus, restrictedIds),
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

@Composable
private fun FullWidthLivePlayer(
    language: Language,
    channel: Channel,
    availability: ChannelAvailability,
    liveStatus: LiveTvUiState,
    playbackState: PlayerPlaybackState,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onPlaybackStateChanged: (PlayerPlaybackState) -> Unit,
    onRestricted: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU
    val success = liveStatus as? LiveTvUiState.Success
    val errorState = liveStatus as? LiveTvUiState.Error
    val liveNow = if (availability == ChannelAvailability.LIVE) {
        success?.statuses?.get(channel.youtubeChannelId)?.takeIf { it.isLive }
    } else {
        null
    }
    val videoId = liveNow?.videoId?.takeIf(LiveStatusRepository.VIDEO_ID::matches)
    var playerError by remember(videoId, availability) { mutableStateOf<String?>(null) }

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
                            watchUrl = videoId?.let(YouTubeLinks::watch) ?: YouTubeLinks.channel(channel),
                            onRetry = onRetry,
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
                        PlayerMessage(
                            language = language,
                            title = Translations.tr("live_network_error", language),
                            description = Translations.tr("live_network_error_desc", language),
                            watchUrl = YouTubeLinks.channel(channel),
                            onRetry = onRetry,
                            testTag = "live_network_error_state"
                        )
                    }

                    availability == ChannelAvailability.STATUS_UNAVAILABLE -> {
                        val descKey = when (errorState?.reason) {
                            LiveFailureReason.AUTH_EXPIRED -> "live_auth_expired_desc"
                            LiveFailureReason.FORBIDDEN -> "live_forbidden_desc"
                            LiveFailureReason.RATE_LIMITED -> "live_rate_limited_desc"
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

                    availability == ChannelAvailability.LIVE && videoId != null && playerError == null -> key(videoId) {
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
                                if (isEmbedRestrictionError(errorName)) {
                                    playerError = errorName
                                    onRestricted()
                                } else {
                                    playerError = errorName
                                    onPlaybackStateChanged(PlayerPlaybackState.ERROR)
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    availability == ChannelAvailability.LIVE && videoId != null -> {
                        PlayerMessage(
                            language = language,
                            title = Translations.tr("live_player_error", language),
                            description = null,
                            watchUrl = YouTubeLinks.watch(videoId),
                            onRetry = {
                                playerError = null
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
                    .padding(horizontal = 14.dp, vertical = 10.dp),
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
                        contentDescription = "Favorite Channel",
                        tint = if (isFavorite) Color(0xFFF5B82E) else Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(24.dp)
                    )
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
            // Branded Channel Badge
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
                onClick = onToggleFavorite
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) muhurtham.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

private const val OFFLINE_ALPHA = 0.72f

internal fun isEmbedRestrictionError(errorName: String): Boolean = when (errorName) {
    "VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER",
    "HTML_5_PLAYER",
    "RENDERER_GONE",
    "ERROR_101",
    "ERROR_150",
    "ERROR_152",
    "ERROR_153" -> true
    else -> false
}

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

/** Links used when a stream can't play in the app. */
internal object YouTubeLinks {
    fun watch(videoId: String) = "https://www.youtube.com/watch?v=$videoId"

    /** The channel's live page, or a YouTube search when we don't have its channel ID. */
    fun channel(channel: Channel): String =
        if (LiveStatusRepository.CHANNEL_ID.matches(channel.youtubeChannelId)) {
            "https://www.youtube.com/channel/${channel.youtubeChannelId}/live"
        } else {
            "https://www.youtube.com/results?search_query=" + URLEncoder.encode("${channel.name} live", "UTF-8")
        }
}

private fun openYouTube(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        Log.w(PLAYER_TAG, "No app could open YouTube link (${e.javaClass.simpleName})")
        Toast.makeText(context, url, Toast.LENGTH_LONG).show()
    }
}

private const val PLAYER_TAG = "LiveTvPlayer"

/** Holds the view so onDispose can release it; deliberately not Compose state. */
private class PlayerHolder {
    var view: YouTubePlayerView? = null
}

/**
 * android-youtube-player inside an AndroidView. The video loads only after onReady, the view follows the
 * screen's lifecycle, and it is released when it leaves composition. Any player error, including the
 * embedding-disabled codes 101/150/152/153, is reported so the screen can offer "Watch on YouTube".
 */
@Composable
private fun YouTubeLivePlayer(
    videoId: String,
    onStateChanged: (PlayerConstants.PlayerState) -> Unit,
    onPlayerError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val reportState by rememberUpdatedState(onStateChanged)
    val reportError by rememberUpdatedState(onPlayerError)
    val holder = remember { PlayerHolder() }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            YouTubePlayerView(context).also { view ->
                view.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                view.enableAutomaticInitialization = false
                lifecycleOwner.lifecycle.addObserver(view)
                holder.view = view

                val options = IFramePlayerOptions.Builder(context)
                    .controls(1)
                    .autoplay(1)
                    .rel(0)
                    .ivLoadPolicy(3)
                    .fullscreen(0)
                    .build()
                view.initialize(object : AbstractYouTubePlayerListener() {
                    override fun onReady(youTubePlayer: YouTubePlayer) {
                        reportState(PlayerConstants.PlayerState.BUFFERING)
                        youTubePlayer.loadVideo(videoId, 0f)
                    }

                    override fun onStateChange(youTubePlayer: YouTubePlayer, state: PlayerConstants.PlayerState) {
                        reportState(state)
                    }

                    override fun onError(youTubePlayer: YouTubePlayer, error: PlayerConstants.PlayerError) {
                        Log.w(PLAYER_TAG, "Player error for video stream: $error")
                        reportError(error.name)
                    }
                }, options)
                view.guardAgainstRendererCrash { reportError("RENDERER_GONE") }
            }
        }
    )

    DisposableEffect(lifecycleOwner) {
        onDispose {
            holder.view?.let { view ->
                lifecycleOwner.lifecycle.removeObserver(view)
                view.release()
            }
            holder.view = null
        }
    }
}

private fun ViewGroup.guardAgainstRendererCrash(onGone: () -> Unit) {
    val webView = findWebView(this) ?: return
    webView.webViewClient = object : WebViewClient() {
        @RequiresApi(Build.VERSION_CODES.O)
        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            Log.e(PLAYER_TAG, "Player renderer gone (crashed=${detail.didCrash()}); showing Watch on YouTube instead")
            (view.parent as? ViewGroup)?.removeView(view)
            onGone()
            return true
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            if (!request.isForMainFrame) return false
            openYouTube(view.context, request.url.toString())
            return true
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
