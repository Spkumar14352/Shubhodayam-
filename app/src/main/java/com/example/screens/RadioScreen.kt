package com.example.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.components.LiveStatusPill
import com.example.data.model.Language
import com.example.data.model.RadioBrowserStation
import com.example.i18n.Translations
import com.example.services.RadioPlayerState
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.ShubhodayaRadius
import com.example.ui.theme.ShubhodayaSpacing
import com.example.ui.theme.muhurthamColors

@Composable
fun RadioScreen(
    language: Language,
    selectedCategory: String, // "ALL", "POPULAR", "DEVOTIONAL", "MELODIES", "NEWS", "NATIONAL"
    stations: List<RadioBrowserStation>,
    isLoading: Boolean,
    playerState: RadioPlayerState,
    onSelectCategory: (String) -> Unit,
    onSelectStation: (RadioBrowserStation) -> Unit,
    onTogglePlay: () -> Unit,
    onStop: () -> Unit = {},
    onClearError: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU
    var searchQuery by remember { mutableStateOf("") }
    var favoriteIds by remember { mutableStateOf(setOf<String>()) }

    val categories = remember {
        listOf(
            Triple("ALL", "అన్నీ", "All"),
            Triple("POPULAR", "ప్రసిద్ధం", "Popular"),
            Triple("DEVOTIONAL", "భక్తి", "Devotional"),
            Triple("MELODIES", "పాటలు", "Melodies"),
            Triple("NEWS", "వార్తలు", "News"),
            Triple("NATIONAL", "జాతీయం", "National")
        )
    }

    val filteredStations = remember(stations, searchQuery) {
        if (searchQuery.isBlank()) {
            stations
        } else {
            val q = searchQuery.trim().lowercase()
            stations.filter { st ->
                st.name.lowercase().contains(q) ||
                    st.teluguName.lowercase().contains(q) ||
                    st.frequencyOrCity.lowercase().contains(q) ||
                    st.tags.lowercase().contains(q)
            }
        }
    }

    val currentStation = playerState.currentStation
    val heroStation = currentStation ?: filteredStations.firstOrNull()

    fun shareStation(station: RadioBrowserStation) {
        val label = if (station.teluguName.isNotBlank()) "${station.teluguName} (${station.name})" else station.name
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "Listening to $label Live on Shubhodaya Telugu Radio!")
        }
        runCatching { context.startActivity(Intent.createChooser(sendIntent, null)) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("radio_screen")
    ) {
        // 1. Header with Back, Radio Emblem, Bilingual Title & Headphones Art
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("radio_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            Icon(
                imageVector = Icons.Default.Radio,
                contentDescription = null,
                tint = muhurtham.goldAccent,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isTelugu) "తెలుగు రేడియో" else "Live Telugu Radio",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isTelugu) "Live Telugu Radio" else "తెలుగు రేడియో",
                    fontFamily = RobotoFontFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HeadphonesWaveArt(
                isDark = muhurtham.isDark,
                modifier = Modifier.size(width = 62.dp, height = 42.dp)
            )
        }

        // 2. Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 4.dp)
                .testTag("radio_search_input"),
            placeholder = {
                Text(
                    text = if (isTelugu) "రేడియో ఛానెల్, నగరం లేదా వర్గం వెతకండి..." else "Search channel, city or category...",
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            )
        )

        // 3. Stacked Bilingual Category Chips
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 8.dp),
            contentPadding = PaddingValues(horizontal = ShubhodayaSpacing.screenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories) { (catKey, labelTe, labelEn) ->
                val isSelected = selectedCategory.equals(catKey, ignoreCase = true)
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectCategory(catKey) }
                        .testTag("radio_category_$catKey"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isTelugu) labelTe else labelEn,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isTelugu) labelEn else labelTe,
                            fontFamily = RobotoFontFamily,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 9.5.sp
                        )
                    }
                }
            }
        }

        val playbackError = playerState.errorMessage
        if (!playbackError.isNullOrBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 4.dp)
                    .testTag("radio_error_banner"),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = playbackError,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (currentStation != null) {
                        TextButton(
                            onClick = {
                                onClearError()
                                onSelectStation(currentStation)
                            },
                            modifier = Modifier.testTag("radio_retry_btn")
                        ) {
                            Text(
                                text = if (isTelugu) "మళ్లీ" else "Retry",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(onClick = onClearError) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss error",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 4. Content List including Hero Now-Playing Card + Station Rows
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = Translations.tr("radio_connecting", language),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
            }
        } else if (filteredStations.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Radio,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (searchQuery.isNotBlank()) {
                            if (isTelugu) "\"$searchQuery\" సరిపోలే రేడియో ఛానెల్ లేదు" else "No radio stations match \"$searchQuery\""
                        } else {
                            Translations.tr("radio_error_unavailable", language)
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = ShubhodayaSpacing.screenHorizontal,
                    end = ShubhodayaSpacing.screenHorizontal,
                    top = 2.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Hero Active / Featured Player Card
                if (heroStation != null) {
                    item(key = "hero_player") {
                        val isActiveHero = currentStation?.stationuuid == heroStation.stationuuid
                        val heroPlaying = isActiveHero && playerState.isPlaying
                        val heroLoading = isActiveHero && playerState.isLoading
                        val isFav = favoriteIds.contains(heroStation.stationuuid)

                        RadioHeroPlayerCard(
                            station = heroStation,
                            isActive = isActiveHero,
                            isPlaying = heroPlaying,
                            isLoading = heroLoading,
                            isFavorite = isFav,
                            language = language,
                            onToggleFavorite = {
                                favoriteIds = if (isFav) favoriteIds - heroStation.stationuuid else favoriteIds + heroStation.stationuuid
                            },
                            onPrevious = {
                                val idx = filteredStations.indexOfFirst { it.stationuuid == heroStation.stationuuid }
                                if (idx > 0) {
                                    onSelectStation(filteredStations[idx - 1])
                                } else if (filteredStations.isNotEmpty()) {
                                    onSelectStation(filteredStations.last())
                                }
                            },
                            onTogglePlay = {
                                if (isActiveHero) onTogglePlay() else onSelectStation(heroStation)
                            },
                            onStop = onStop,
                            onShare = { shareStation(heroStation) }
                        )
                    }
                }

                // Channels count header
                item(key = "channels_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (isTelugu) "రేడియో ఛానెళ్లు (${filteredStations.size})" else "Radio Channels (${filteredStations.size})",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = if (isTelugu) "Radio Channels (${filteredStations.size})" else "రేడియో ఛానెళ్లు (${filteredStations.size})",
                                fontFamily = RobotoFontFamily,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LiveStatusPill(isLive = true)
                    }
                }

                // Station rows
                itemsIndexed(filteredStations, key = { _, st -> st.stationuuid }) { idx, station ->
                    val isCurrent = currentStation?.stationuuid == station.stationuuid
                    val isFav = favoriteIds.contains(station.stationuuid)
                    RadioStationRowCard(
                        station = station,
                        colorSeed = idx,
                        isCurrent = isCurrent,
                        isPlaying = isCurrent && playerState.isPlaying,
                        isLoading = isCurrent && playerState.isLoading,
                        isFavorite = isFav,
                        language = language,
                        onClick = {
                            if (isCurrent) onTogglePlay() else onSelectStation(station)
                        },
                        onTogglePlay = {
                            if (isCurrent) onTogglePlay() else onSelectStation(station)
                        },
                        onToggleFavorite = {
                            favoriteIds = if (isFav) favoriteIds - station.stationuuid else favoriteIds + station.stationuuid
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun RadioHeroPlayerCard(
    station: RadioBrowserStation,
    isActive: Boolean,
    isPlaying: Boolean,
    isLoading: Boolean,
    isFavorite: Boolean,
    language: Language,
    onToggleFavorite: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onStop: () -> Unit,
    onShare: () -> Unit
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU

    val bgGradient = if (muhurtham.isDark) {
        Brush.verticalGradient(listOf(Color(0xFF0E3936), Color(0xFF0A2424)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFD5F1EA), Color(0xFFEBF9F5)))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("radio_hero_player_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(
            1.dp,
            if (muhurtham.isDark) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (muhurtham.isDark) 0.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgGradient)
                .padding(16.dp)
        ) {
            // Top station identity row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Circular Emblem
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF1D4ED8), Color(0xFF0F5E59))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = station.getInitials(),
                        fontFamily = RobotoFontFamily,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isTelugu && station.teluguName.isNotBlank()) station.teluguName else station.name,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isTelugu && station.teluguName.isNotBlank()) station.name else station.frequencyOrCity.ifBlank { "Live FM" },
                        fontFamily = RobotoFontFamily,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiveStatusPill(
                            isLive = isPlaying || isLoading || !isActive,
                            labelOverride = when {
                                isLoading -> "LOADING"
                                isPlaying -> "LIVE"
                                isActive -> "PAUSED"
                                else -> "LIVE"
                            }
                        )
                        Surface(
                            shape = RoundedCornerShape(ShubhodayaRadius.pill),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "${station.bitrate.takeIf { it > 0 } ?: 128} kbps",
                                fontFamily = RobotoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Multi-bar Audio Waveform Visualizer
            RadioWideWaveform(
                isPlaying = isPlaying,
                barColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Playback Controls Row: Heart, Prev, Big Play/Pause, Stop, Share
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favorite Station",
                        tint = if (isFavorite) Color(0xFFE53935) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(onClick = onPrevious) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Previous Station",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(26.dp)
                    )
                }

                // Large Play/Pause Circle Button
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlay)
                        .testTag("radio_hero_play_pause_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onStop,
                    modifier = Modifier.testTag("radio_hero_stop_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = "Stop",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }

                IconButton(onClick = onShare) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share Station",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RadioStationRowCard(
    station: RadioBrowserStation,
    colorSeed: Int,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isLoading: Boolean,
    isFavorite: Boolean,
    language: Language,
    onClick: () -> Unit,
    onTogglePlay: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU
    val badgeColors = listOf(
        Color(0xFF1D4ED8),
        Color(0xFFD97706),
        Color(0xFF0F766E),
        Color(0xFFB45309),
        Color(0xFF7C3AED),
        Color(0xFFBE123C)
    )
    val badgeColor = badgeColors[colorSeed % badgeColors.size]

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("radio_station_${station.stationuuid}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrent) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (muhurtham.isDark) 0.45f else 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isCurrent) 1.3.dp else 0.8.dp,
            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (muhurtham.isDark) 0.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Circular Station Badge
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = station.getInitials(),
                    fontFamily = RobotoFontFamily,
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isTelugu && station.teluguName.isNotBlank()) station.teluguName else station.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isTelugu && station.teluguName.isNotBlank()) {
                        station.name
                    } else {
                        station.frequencyOrCity.ifBlank { station.tags.take(26).ifBlank { "Telugu Live FM" } }
                    },
                    fontFamily = RobotoFontFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            LiveStatusPill(isLive = true)

            Spacer(modifier = Modifier.width(6.dp))

            // Play / Pause Circle
            Surface(
                shape = CircleShape,
                color = if (isCurrent && isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onTogglePlay)
                    .testTag("radio_station_play_${station.stationuuid}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (isCurrent && isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isCurrent && isPlaying) "Pause" else "Play",
                            tint = if (isCurrent && isPlaying) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleFavorite
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) Color(0xFFE53935) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun RadioWideWaveform(
    isPlaying: Boolean,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "wide_radio_wave")
    val phase1 by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "p1"
    )
    val phase2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(340), RepeatMode.Reverse),
        label = "p2"
    )
    val phase3 by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
        label = "p3"
    )

    val baseProfile = remember {
        listOf(
            0.22f, 0.35f, 0.50f, 0.30f, 0.68f, 0.85f, 0.55f, 0.95f, 0.62f,
            1.0f, 0.72f, 0.88f, 0.52f, 0.78f, 0.42f, 0.60f, 0.34f, 0.24f
        )
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        baseProfile.forEachIndexed { idx, base ->
            val factor = if (!isPlaying) {
                0.35f + base * 0.35f
            } else {
                val p = when (idx % 3) {
                    0 -> phase1
                    1 -> phase2
                    else -> phase3
                }
                (base * (0.45f + 0.55f * p)).coerceIn(0.18f, 1f)
            }
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height((32f * factor).dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(barColor.copy(alpha = if (isPlaying) 0.9f else 0.45f))
            )
        }
    }
}

@Composable
private fun HeadphonesWaveArt(
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val accent = if (isDark) Color(0xFFB692FF) else Color(0xFF7B4BD8)
        val accentSoft = if (isDark) Color(0xFF66E2CC) else Color(0xFF0F5E59)

        // Headphone arc
        drawArc(
            color = accent,
            startAngle = 190f,
            sweepAngle = 160f,
            useCenter = false,
            topLeft = Offset(w * 0.20f, h * 0.14f),
            size = Size(w * 0.60f, h * 0.74f),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
        // Ear cups
        drawLine(
            color = accent,
            start = Offset(w * 0.20f, h * 0.52f),
            end = Offset(w * 0.20f, h * 0.80f),
            strokeWidth = 5.5.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = accent,
            start = Offset(w * 0.80f, h * 0.52f),
            end = Offset(w * 0.80f, h * 0.80f),
            strokeWidth = 5.5.dp.toPx(),
            cap = StrokeCap.Round
        )
        // Mini soundwave bars inside
        listOf(-0.12f to 0.36f, 0f to 0.54f, 0.12f to 0.36f).forEach { (xOff, barH) ->
            drawLine(
                color = accentSoft,
                start = Offset(cx + w * xOff, h * (0.64f - barH / 2f)),
                end = Offset(cx + w * xOff, h * (0.64f + barH / 2f)),
                strokeWidth = 2.4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
