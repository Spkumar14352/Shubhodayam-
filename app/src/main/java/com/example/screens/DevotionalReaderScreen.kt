package com.example.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.devotional.DevotionalCatalog
import com.example.data.devotional.DevotionalEntry
import com.example.data.model.Language
import com.example.data.repository.DevotionalUserState
import com.example.services.AudioPlaybackMode
import com.example.services.AudioTrackItem
import com.example.services.RadioPlayerState
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.ShubhodayaSpacing
import com.example.ui.theme.muhurthamColors

/**
 * Accessible, distraction-free devotional content reader supporting adjustable text size,
 * reading mode, dark mode, source attribution, authorized Media3 audio controls,
 * favorites, sharing, and related texts. Intentionally contains zero ads.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DevotionalReaderScreen(
    entry: DevotionalEntry,
    language: Language,
    isFavorite: Boolean,
    textSizeSp: Float,
    readingMode: Boolean,
    playerState: RadioPlayerState,
    onToggleFavorite: () -> Unit,
    onTextSizeChange: (Float) -> Unit,
    onReadingModeChange: (Boolean) -> Unit,
    onSelectRelated: (String) -> Unit,
    onPlayAudio: (AudioTrackItem, List<AudioTrackItem>) -> Unit,
    onTogglePlay: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onNextTrack: () -> Unit,
    onPreviousTrack: () -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors
    val related = remember(entry.id) { DevotionalCatalog.relatedEntries(entry) }

    val shareText = remember(entry.id, language) {
        buildString {
            appendLine(entry.title(language))
            appendLine()
            appendLine(entry.originalText)
            if (entry.transliteration.isNotBlank()) {
                appendLine()
                appendLine(entry.transliteration)
            }
            appendLine()
            appendLine(entry.meaning(language))
            appendLine()
            appendLine("Source: ${entry.sourceAttribution}")
            append("- Shubhodaya")
        }
    }

    val backgroundColor = if (readingMode) {
        if (muhurtham.isDark) MaterialTheme.colorScheme.surface else muhurtham.goldSoftBg
    } else {
        MaterialTheme.colorScheme.background
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
            .testTag("devotional_reader_screen")
    ) {
        // Top Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("devotional_reader_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = if (isTelugu) "వెనుకకు" else "Back",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = entry.category.label(language),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(
                onClick = { onReadingModeChange(!readingMode) },
                modifier = Modifier.testTag("devotional_reading_mode_btn")
            ) {
                Icon(
                    imageVector = if (readingMode) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (isTelugu) "రీడింగ్ మోడ్" else "Toggle reading mode",
                    tint = if (readingMode) muhurtham.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("devotional_reader_fav_btn")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = if (isTelugu) "ఇష్టమైనవాటిలో సేవ్ చేయండి" else "Toggle favorite",
                    tint = if (isFavorite) muhurtham.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    runCatching { context.startActivity(Intent.createChooser(sendIntent, null)) }
                },
                modifier = Modifier.testTag("devotional_reader_share_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = if (isTelugu) "షేర్ చేయండి" else "Share",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Accessible Text Size Strip
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = if (readingMode) 0.72f else 1f),
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 4.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.TextFields,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                TextButton(
                    onClick = { onTextSizeChange(textSizeSp - 2f) },
                    enabled = textSizeSp > DevotionalUserState.MIN_TEXT_SIZE_SP,
                    modifier = Modifier.testTag("devotional_text_smaller_btn")
                ) {
                    Text("A-", fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = textSizeSp,
                    onValueChange = onTextSizeChange,
                    valueRange = DevotionalUserState.MIN_TEXT_SIZE_SP..DevotionalUserState.MAX_TEXT_SIZE_SP,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("devotional_text_size_slider")
                )
                TextButton(
                    onClick = { onTextSizeChange(textSizeSp + 2f) },
                    enabled = textSizeSp < DevotionalUserState.MAX_TEXT_SIZE_SP,
                    modifier = Modifier.testTag("devotional_text_larger_btn")
                ) {
                    Text("A+", fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "${textSizeSp.toInt()}sp",
                    fontFamily = RobotoFontFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 6.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                horizontal = ShubhodayaSpacing.screenHorizontal,
                vertical = 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Bilingual Title & Deity Meta
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = entry.deity.label(language),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (readingMode) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = muhurtham.goldSoftBg,
                                border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = if (isTelugu) "రీడింగ్ మోడ్" else "Reading Mode",
                                    fontSize = 11.sp,
                                    color = muhurtham.goldAccent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = entry.titleTe,
                        fontSize = (textSizeSp + 3f).coerceAtMost(30f).sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        lineHeight = ((textSizeSp + 10f).coerceAtMost(38f)).sp
                    )
                    Text(
                        text = entry.titleEn,
                        fontFamily = RobotoFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Primary Original Verse / Text Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = entry.originalText,
                            fontSize = textSizeSp.sp,
                            lineHeight = (textSizeSp * 1.65f).sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (entry.transliteration.isNotBlank() && !readingMode) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Text(
                                text = entry.transliteration,
                                fontFamily = RobotoFontFamily,
                                fontSize = (textSizeSp - 2.5f).coerceAtLeast(13f).sp,
                                lineHeight = ((textSizeSp - 2.5f).coerceAtLeast(13f) * 1.55f).sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Meaning Section
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isTelugu) "భావం / అర్థం" else "Meaning",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = entry.meaning(language),
                            fontSize = (textSizeSp - 1.5f).coerceAtLeast(14f).sp,
                            lineHeight = ((textSizeSp - 1.5f).coerceAtLeast(14f) * 1.55f).sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Audio Section (shows real Media3 player ONLY when authorized HTTPS audio exists)
            if (!readingMode) {
                item {
                    DevotionalAudioCard(
                        entry = entry,
                        language = language,
                        playerState = playerState,
                        onPlayAudio = onPlayAudio,
                        onTogglePlay = onTogglePlay,
                        onSeekTo = onSeekTo,
                        onNextTrack = onNextTrack,
                        onPreviousTrack = onPreviousTrack,
                        onSetSleepTimer = onSetSleepTimer
                    )
                }

                // Traditional Context
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = muhurtham.softMintBg)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isTelugu) "సాంప్రదాయ నేపథ్యం" else "Traditional Context",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = entry.context(language),
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Source & Licensing Attribution
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = if (isTelugu) "మూలం: ${entry.sourceAttribution}" else "Source: ${entry.sourceAttribution}",
                                fontFamily = RobotoFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val textType = DevotionalCatalog.textTypeFor(entry)
                            val verStatus = DevotionalCatalog.verificationStatusFor(entry)
                            val verifiedSuffix = entry.verifiedDate?.let { " • $it" }.orEmpty()
                            Text(
                                text = "${textType.label(language)} • ${entry.license} • ${verStatus.label(language)}$verifiedSuffix",
                                fontFamily = RobotoFontFamily,
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Related Devotional Texts
                if (related.isNotEmpty()) {
                    item {
                        Text(
                            text = if (isTelugu) "సంబంధిత శ్లోకాలు" else "Related Texts",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(related, key = { it.id }) { rel ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectRelated(rel.id) }
                                .testTag("devotional_related_${rel.id}"),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rel.title(language),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${rel.category.label(language)} • ${rel.deity.label(language)}",
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DevotionalAudioCard(
    entry: DevotionalEntry,
    language: Language,
    playerState: RadioPlayerState,
    onPlayAudio: (AudioTrackItem, List<AudioTrackItem>) -> Unit,
    onTogglePlay: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onNextTrack: () -> Unit,
    onPreviousTrack: () -> Unit,
    onSetSleepTimer: (Int?) -> Unit
) {
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors
    val audioMeta = entry.audioMeta
    val hasAuthorizedAudio = audioMeta?.hasPlayableAuthorizedStream() == true

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("devotional_audio_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isTelugu) "భక్తి ఆడియో" else "Devotional Audio",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (!hasAuthorizedAudio || audioMeta?.audioUrl == null) {
                Text(
                    text = if (isTelugu) {
                        "ఈ శ్లోకానికి అధికారిక లైసెన్స్ ఆడియో ఇంకా జోడించబడలేదు. మీరు పూర్తి పాఠాన్ని ఆఫ్‌లైన్‌లో ప్రశాంతంగా చదవగలరు."
                    } else {
                        "No authorized audio recording is bundled for this entry yet. Offline text reading remains fully available."
                    },
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
            } else {
                val authorizedQueue = remember(entry.id) {
                    AudioTrackItem.buildAuthorizedQueue(DevotionalCatalog.entries)
                }
                val track = authorizedQueue.firstOrNull { it.id == entry.id } ?: AudioTrackItem(
                    id = entry.id,
                    titleTe = entry.titleTe,
                    titleEn = entry.titleEn,
                    subtitleTe = entry.deity.nameTe,
                    subtitleEn = entry.deity.nameEn,
                    streamUrl = audioMeta.audioUrl.trim(),
                    performerOrSource = audioMeta.performerOrSource.orEmpty(),
                    license = audioMeta.license,
                    sourceUrl = audioMeta.sourceUrl,
                    isSeekable = audioMeta.isSeekable,
                    isAuthorized = true
                )
                val isCurrentTrack = playerState.audioMode == AudioPlaybackMode.DEVOTIONAL &&
                    playerState.currentTrack?.id == entry.id
                val remainingMs = if (isCurrentTrack) playerState.sleepTimerRemainingMs() else null

                if (audioMeta.performerOrSource?.isNotBlank() == true) {
                    Text(
                        text = "${audioMeta.performerOrSource} • ${audioMeta.license}",
                        fontFamily = RobotoFontFamily,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPreviousTrack,
                        enabled = isCurrentTrack && playerState.hasPreviousTrack,
                        modifier = Modifier.testTag("devotional_audio_prev_btn")
                    ) {
                        Icon(
                            Icons.Default.SkipPrevious,
                            contentDescription = if (isTelugu) "మునుపటి ట్రాక్" else "Previous track"
                        )
                    }
                    IconButton(
                        onClick = {
                            if (isCurrentTrack) onTogglePlay()
                            else onPlayAudio(track, authorizedQueue.ifEmpty { listOf(track) })
                        },
                        modifier = Modifier.testTag("devotional_audio_play_btn")
                    ) {
                        Icon(
                            imageVector = if (isCurrentTrack && playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = when {
                                isCurrentTrack && playerState.isPlaying -> if (isTelugu) "పాజ్ చేయండి" else "Pause devotional audio"
                                isCurrentTrack && playerState.hasEnded -> if (isTelugu) "మళ్లీ ప్లే చేయండి" else "Replay devotional audio"
                                else -> if (isTelugu) "ప్లే చేయండి" else "Play devotional audio"
                            },
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    IconButton(
                        onClick = onNextTrack,
                        enabled = isCurrentTrack && playerState.hasNextTrack,
                        modifier = Modifier.testTag("devotional_audio_next_btn")
                    ) {
                        Icon(
                            Icons.Default.SkipNext,
                            contentDescription = if (isTelugu) "తదుపరి ట్రాక్" else "Next track"
                        )
                    }
                }

                if (isCurrentTrack && playerState.isLoading) {
                    Text(
                        text = if (isTelugu) "బఫరింగ్ అవుతోంది..." else "Buffering audio...",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (isCurrentTrack && playerState.isSeekable && playerState.durationMs > 0L) {
                    Slider(
                        value = playerState.positionMs.toFloat().coerceIn(0f, playerState.durationMs.toFloat()),
                        onValueChange = { onSeekTo(it.toLong()) },
                        valueRange = 0f..playerState.durationMs.toFloat(),
                        modifier = Modifier.testTag("devotional_audio_seek_slider")
                    )
                }

                if (remainingMs != null && remainingMs > 0L) {
                    val mins = (remainingMs / 60_000L)
                    val secs = ((remainingMs % 60_000L) / 1_000L)
                    Text(
                        text = if (isTelugu) {
                            "స్లీప్ టైమర్: ${mins}ని ${secs}సె మిగిలి ఉన్నాయి"
                        } else {
                            String.format(java.util.Locale.US, "Sleep timer: %02d:%02d remaining", mins, secs)
                        },
                        fontSize = 11.sp,
                        color = muhurtham.goldAccent,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.testTag("devotional_sleep_remaining")
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bedtime,
                        contentDescription = if (isTelugu) "స్లీప్ టైమర్" else "Sleep timer",
                        tint = muhurtham.goldAccent,
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .size(16.dp)
                    )
                    listOf(
                        null to (if (isTelugu) "ఆఫ్" else "Off"),
                        10 to (if (isTelugu) "10 ని" else "10m"),
                        15 to (if (isTelugu) "15 ని" else "15m"),
                        30 to (if (isTelugu) "30 ని" else "30m"),
                        60 to (if (isTelugu) "60 ని" else "60m")
                    ).forEach { (mins, label) ->
                        val isSelected = if (mins == null) {
                            playerState.sleepTimerEndMs == null
                        } else {
                            playerState.sleepTimerDurationMinutes == mins && playerState.sleepTimerEndMs != null
                        }
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSetSleepTimer(mins) },
                            label = { Text(label, fontSize = 11.sp) },
                            modifier = Modifier.testTag("devotional_sleep_${mins ?: "off"}")
                        )
                    }
                }
            }
        }
    }
}
