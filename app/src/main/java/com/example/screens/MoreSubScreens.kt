package com.example.screens

import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsCricket
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AiPanditMessage
import com.example.R
import com.example.components.CityPickerDialog
import com.example.components.GlowingDiyaArt
import com.example.components.LiveStatusPill
import com.example.components.ShubhodayaPrimaryCtaButton
import com.example.components.TempleSunriseHeroArt
import com.example.data.festivals.FestivalCalendar
import com.example.data.model.City
import com.example.data.model.FestivalCalendarItem
import com.example.data.model.Language
import com.example.data.model.LiveCricketMatch
import com.example.data.model.Rasi
import com.example.data.model.RasiData
import com.example.data.model.ThemeMode
import com.example.i18n.Translations
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.TempleTeal
import com.example.ui.theme.TempleTealDark
import com.example.ui.theme.muhurthamColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// =========================================================================
// Shared Sub-Screen Header (Temple Teal & Gold)
// =========================================================================
@Composable
fun SubScreenHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null
) {
    val muhurtham = MaterialTheme.muhurthamColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("subscreen_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                if (leadingIcon != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = muhurtham.goldSoftBg,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = leadingIcon,
                                contentDescription = null,
                                tint = muhurtham.goldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            fontFamily = RobotoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            )
        }
    }
}

// =========================================================================
// 1. Radio Sub-Screen (Delegates to redesigned RadioScreen)
// =========================================================================
@Composable
fun RadioSubScreen(
    language: Language,
    selectedCategory: String,
    stations: List<com.example.data.model.RadioBrowserStation>,
    isLoading: Boolean,
    playerState: com.example.services.RadioPlayerState,
    onSelectCategory: (String) -> Unit,
    onSelectStation: (com.example.data.model.RadioBrowserStation) -> Unit,
    onTogglePlay: () -> Unit,
    onStop: () -> Unit = {},
    onClearError: () -> Unit = {},
    onBack: () -> Unit
) {
    RadioScreen(
        language = language,
        selectedCategory = selectedCategory,
        stations = stations,
        isLoading = isLoading,
        playerState = playerState,
        onSelectCategory = onSelectCategory,
        onSelectStation = onSelectStation,
        onTogglePlay = onTogglePlay,
        onStop = onStop,
        onClearError = onClearError,
        onBack = onBack
    )
}

// =========================================================================
// 2. Live Cricket Scores Sub-Screen (Ref Image 5 #17)
// =========================================================================
@Composable
fun CricketSubScreen(
    language: Language,
    matches: List<LiveCricketMatch>,
    isLoading: Boolean,
    minutesAgo: Long,
    infoMessage: String?,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU

    val liveMatches = remember(matches) { matches.filter { it.isLive } }
    val upcomingMatches = remember(matches) { matches.filter { it.isUpcoming } }
    val recentMatches = remember(matches) { matches.filter { it.isRecent || (!it.isLive && !it.isUpcoming) } }

    // Default to Live if live matches exist, otherwise All so scores are immediately visible
    var selectedTab by remember(matches.isNotEmpty()) {
        mutableStateOf(
            when {
                liveMatches.isNotEmpty() -> "LIVE"
                upcomingMatches.isNotEmpty() -> "UPCOMING"
                recentMatches.isNotEmpty() -> "RECENT"
                else -> "LIVE"
            }
        )
    }

    val tabMatches = when (selectedTab) {
        "LIVE" -> liveMatches
        "UPCOMING" -> upcomingMatches
        else -> recentMatches
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("cricket_subscreen")
    ) {
        SubScreenHeader(
            title = if (isTelugu) "లైవ్ క్రికెట్ స్కోర్లు" else "Live Cricket Scores",
            subtitle = if (isTelugu) "Live Cricket Scores" else "లైవ్ క్రికెట్ స్కోర్లు",
            leadingIcon = Icons.Default.SportsCricket,
            onBack = onBack
        )

        // Top Segmented Tabs: Live / Upcoming / Recent
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Triple("LIVE", if (isTelugu) "లైవ్ (${liveMatches.size})" else "Live (${liveMatches.size})", true),
                Triple("UPCOMING", if (isTelugu) "రాబోయేవి (${upcomingMatches.size})" else "Upcoming (${upcomingMatches.size})", false),
                Triple("RECENT", if (isTelugu) "ఇటీవలి (${recentMatches.size})" else "Recent (${recentMatches.size})", false)
            ).forEach { (key, label, isLiveTab) ->
                val isSelected = selectedTab == key
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { selectedTab = key },
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        isSelected && isLiveTab -> muhurtham.liveGreen
                        isSelected -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            isSelected && isLiveTab -> muhurtham.liveGreen
                            isSelected -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = when {
                            isSelected && isLiveTab -> Color.White
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Status & Refresh row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = when {
                    infoMessage != null -> if (isTelugu) "నమూనా డేటా (ఆఫ్‌లైన్)" else "Demo Data (Live scores unavailable)"
                    minutesAgo == 0L -> "${Translations.tr("last_updated_at", language)} ${if (isTelugu) "ఇప్పుడే" else "Just now"}"
                    else -> "${Translations.tr("last_updated_at", language)} $minutesAgo ${Translations.tr("cricket_updated_mins", language)}"
                },
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onRefresh() }
                    .testTag("cricket_refresh_btn")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = Translations.tr("refresh_btn", language),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (infoMessage != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("cricket_info_banner"),
                shape = RoundedCornerShape(10.dp),
                color = muhurtham.goldSoftBg,
                border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = infoMessage,
                        modifier = Modifier.weight(1f),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("cricket_retry_btn")
                    ) {
                        Text(
                            text = if (isTelugu) "మళ్లీ" else "Retry",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (matches.isEmpty() && isLoading) {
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
                        text = if (isTelugu) "క్రికెట్ స్కోర్లను లోడ్ చేస్తోంది..." else "Fetching live match scores...",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
            }
        } else if (tabMatches.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.SportsCricket,
                        contentDescription = null,
                        tint = muhurtham.goldAccent,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = Translations.tr("cricket_no_live", language),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(tabMatches, key = { it.id }) { match ->
                    CricketMatchCard(match = match)
                }
            }
        }
    }
}

@Composable
private fun CricketMatchCard(
    match: LiveCricketMatch
) {
    val muhurtham = MaterialTheme.muhurthamColors

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cricket_match_${match.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (match.isLive) muhurtham.liveGreen.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (muhurtham.isDark) 0.dp else 1.5.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = match.name.ifBlank { match.tournament },
                    fontFamily = RobotoFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                when {
                    match.isLive -> LiveStatusPill(isLive = true)
                    match.isUpcoming -> Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = muhurtham.goldSoftBg
                    ) {
                        Text(
                            text = "UPCOMING",
                            fontFamily = RobotoFontFamily,
                            color = muhurtham.goldAccent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    else -> LiveStatusPill(isLive = false, labelOverride = "RECENT")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Side-by-side scoreboard layout
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = match.getTeam1Name(),
                        fontFamily = RobotoFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = match.getTeam1ScoreFormatted().ifBlank { "--" },
                        fontFamily = RobotoFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Text(
                    text = "vs",
                    fontFamily = RobotoFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = match.getTeam2Name(),
                        fontFamily = RobotoFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = match.getTeam2ScoreFormatted().ifBlank { "--" },
                        fontFamily = RobotoFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (match.isLive) muhurtham.auspiciousGreenBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Text(
                        text = match.status.ifBlank { if (match.isUpcoming) "Upcoming Match" else "Match in progress" },
                        fontFamily = RobotoFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (match.isLive) muhurtham.auspiciousGreen else MaterialTheme.colorScheme.primary
                    )
                    if (match.venue.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = match.venue,
                            fontFamily = RobotoFontFamily,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

// =========================================================================
// 3. Daily Horoscope Sub-Screen (Ref Image 3 #9)
// =========================================================================
@Composable
fun HoroscopeSubScreen(
    language: Language,
    selectedRasi: Rasi,
    onSelectRasi: (Rasi) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU
    var activeRasi by remember { mutableStateOf(selectedRasi) }
    var savedBanner by remember { mutableStateOf(false) }

    val todayFormatted = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy", Locale.ENGLISH))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("horoscope_subscreen")
    ) {
        SubScreenHeader(
            title = if (isTelugu) "రాశి ఫలాలు" else "Daily Horoscope",
            subtitle = if (isTelugu) "Daily Horoscope (Rasi Phalalu)" else "రాశి ఫలాలు",
            leadingIcon = Icons.Default.Star,
            onBack = onBack
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 4 x 3 Rasi Selector Grid
            item {
                val rows = remember { RasiData.allRasis.chunked(4) }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { rasi ->
                                val isSel = rasi.id == activeRasi.id
                                val tileBg = when {
                                    isSel && muhurtham.isDark -> MaterialTheme.colorScheme.primary
                                    isSel -> muhurtham.goldSoftBg
                                    else -> MaterialTheme.colorScheme.surface
                                }
                                val tileBorder = when {
                                    isSel && muhurtham.isDark -> MaterialTheme.colorScheme.primary
                                    isSel -> muhurtham.goldAccent
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                                val titleColor = when {
                                    isSel && muhurtham.isDark -> MaterialTheme.colorScheme.onPrimary
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                                val subColor = when {
                                    isSel && muhurtham.isDark -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            activeRasi = rasi
                                            savedBanner = false
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    color = tileBg,
                                    border = BorderStroke(if (isSel) 1.5.dp else 1.dp, tileBorder)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(text = rasi.symbol, fontSize = 22.sp)
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = rasi.nameTe,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = titleColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = rasi.nameEn,
                                            fontFamily = RobotoFontFamily,
                                            fontSize = 9.sp,
                                            color = subColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Detailed Active Rasi Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, muhurtham.goldAccent.copy(alpha = 0.65f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (muhurtham.isDark) 0.dp else 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = muhurtham.goldSoftBg,
                                border = BorderStroke(1.5.dp, muhurtham.goldAccent),
                                modifier = Modifier.size(54.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(text = activeRasi.symbol, fontSize = 28.sp)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${activeRasi.nameTe} (${activeRasi.nameEn}) రాశి ఫలాలు",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = muhurtham.goldAccent
                                )
                                Text(
                                    text = todayFormatted,
                                    fontFamily = RobotoFontFamily,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${if (isTelugu) activeRasi.rulingPlanetTe else activeRasi.rulingPlanetEn} • ${if (isTelugu) activeRasi.elementTe else activeRasi.elementEn}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = if (isTelugu) "ఈ రోజు రాశిఫలం" else "Today's Prediction",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isTelugu) activeRasi.todayPredictionTe else activeRasi.todayPredictionEn,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = if (isTelugu) "వారఫలం" else "Weekly Overview",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isTelugu) activeRasi.weeklyPredictionTe else activeRasi.weeklyPredictionEn,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = muhurtham.goldSoftBg,
                                border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.35f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = Translations.tr("lucky_num", language),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${activeRasi.luckyNumber}",
                                        fontFamily = RobotoFontFamily,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = muhurtham.goldAccent
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = muhurtham.softMintBg,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = Translations.tr("lucky_color", language),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (isTelugu) activeRasi.luckyColorTe else activeRasi.luckyColorEn,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Share Horoscope CTA
                        ShubhodayaPrimaryCtaButton(
                            primaryLabel = "రాశి ఫలాలు పంచుకోండి",
                            secondaryLabel = "Share Horoscope",
                            leadingIcon = Icons.Default.Share,
                            onClick = {
                                val text = buildString {
                                    append("${activeRasi.symbol} ${activeRasi.nameTe} (${activeRasi.nameEn}) రాశి ఫలాలు\n")
                                    append("$todayFormatted\n\n")
                                    append(if (isTelugu) activeRasi.todayPredictionTe else activeRasi.todayPredictionEn)
                                    append("\n\n${Translations.tr("lucky_num", language)}: ${activeRasi.luckyNumber}")
                                    append(" | ${Translations.tr("lucky_color", language)}: ${if (isTelugu) activeRasi.luckyColorTe else activeRasi.luckyColorEn}")
                                    append("\n— శుభోదయం (Shubhodaya)")
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Horoscope"))
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = {
                                onSelectRasi(activeRasi)
                                savedBanner = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 46.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (savedBanner) {
                                    if (isTelugu) "మీ డిఫాల్ట్ రాశిగా సేవ్ చేయబడింది ✓" else "Saved as Your Default Rasi ✓"
                                } else {
                                    if (isTelugu) "ఈ రాశిని నా డిఫాల్ట్‌గా ఉంచు" else "Set as My Default Rasi"
                                },
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 4. AI Vedic Pandit Sub-Screen (Ref Image 3 #10)
// =========================================================================
@Composable
fun AiPanditSubScreen(
    language: Language,
    messages: List<AiPanditMessage>,
    isThinking: Boolean,
    onSendMessage: (String) -> Unit,
    onShowMessage: (String) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU
    var inputText by remember { mutableStateOf("") }
    var reportingMessage by remember { mutableStateOf<AiPanditMessage?>(null) }

    val quickPrompts = remember {
        listOf(
            Pair("ఈ రోజు పంచాంగం ఏమిటి?", "What is today's Panchangam?"),
            Pair("వివాహ ముహూర్తం ఎలా తెలుసుకోవాలి?", "How to find marriage muhurtham?"),
            Pair("కార్తీక మాసం ప్రత్యేకత ఏమిటి?", "Significance of Karthika Masam?"),
            Pair("రాహు కాలం ఎందుకు తప్పించుకోవాలి?", "Why should we avoid Rahu Kalam?")
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("ai_pandit_subscreen")
    ) {
        SubScreenHeader(
            title = if (isTelugu) "AI వేద పండితుడు" else "AI Vedic Pandit",
            subtitle = if (isTelugu) "AI Vedic Pandit" else "AI వేద పండితుడు",
            leadingIcon = Icons.Default.AutoAwesome,
            onBack = onBack
        )

        // Messages & Quick Prompts
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Intro + 2x2 Quick Prompt Cards
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isTelugu) {
                            "పంచాంగం, పండుగలు, ముహూర్తాలు, వాస్తు, ఆధ్యాత్మిక ప్రశ్నలకు తెలుగులో సమాధానం పొందండి."
                        } else {
                            Translations.tr("ai_pandit_subtitle", language)
                        },
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = muhurtham.goldSoftBg,
                        border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_pandit_disclaimer")
                    ) {
                        Text(
                            text = if (isTelugu) {
                                "గమనిక: ఇది సాంస్కృతిక & సంప్రదాయ సమాచారం మాత్రమే — వైద్య, న్యాయ లేదా ఆర్థిక సలహా కాదు."
                            } else {
                                "Note: Cultural & traditional guidance only — not medical, legal, or financial advice."
                            },
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }

                    Text(
                        text = "తక్షణ ప్రశ్నలు / Quick Prompts",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    quickPrompts.chunked(2).forEach { pairRow ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pairRow.forEach { (te, en) ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSendMessage(if (isTelugu) te else en) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = te,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            lineHeight = 16.sp
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = en,
                                            fontFamily = RobotoFontFamily,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 14.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            items(messages) { msg ->
                val isUser = msg.isUser
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
                    verticalAlignment = Alignment.Top
                ) {
                    if (!isUser) {
                        Surface(
                            modifier = Modifier.size(34.dp),
                            shape = CircleShape,
                            color = muhurtham.goldSoftBg,
                            border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.6f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = muhurtham.goldAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    Card(
                        shape = RoundedCornerShape(
                            topStart = 16.dp,
                            topEnd = 16.dp,
                            bottomStart = if (isUser) 16.dp else 4.dp,
                            bottomEnd = if (isUser) 4.dp else 16.dp
                        ),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isUser) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth(0.84f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            if (!isUser && !msg.isWelcome) {
                                Text(
                                    text = if (msg.isOfflineFallback) {
                                        if (isTelugu) "ఆఫ్‌లైన్ సమాచారం" else "Offline / Curated Guidance"
                                    } else {
                                        if (isTelugu) "AI సమాధానం" else "AI Response"
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (msg.isOfflineFallback) muhurtham.goldAccent else MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            Text(
                                text = msg.text,
                                color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                fontSize = 13.sp,
                                lineHeight = 20.sp
                            )
                            if (!isUser && !msg.isWelcome) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = { reportingMessage = msg },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("ai_pandit_report_btn_${msg.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Flag,
                                            contentDescription = if (isTelugu) "సమాధానంపై నివేదిక" else "Report response",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isTelugu) "నివేదించు" else "Report",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isThinking) {
                item {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isTelugu) "AI వేద పండితుడు సమాధానం సిద్ధం చేస్తున్నారు..." else "Vedic Pandit is preparing your answer...",
                            fontSize = 12.sp,
                            color = muhurtham.goldAccent,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Chat Input Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = if (isTelugu) "మీ ప్రశ్నను టైప్ చేయండి..." else Translations.tr("ai_pandit_placeholder", language),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_pandit_input"),
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    maxLines = 2
                )

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onSendMessage(inputText)
                            inputText = ""
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .testTag("ai_pandit_send_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    reportingMessage?.let { msg ->
        com.example.components.AiReportDialog(
            language = language,
            feature = com.example.services.AiReportFeature.PANDIT,
            responseExcerpt = msg.text,
            isOfflineFallback = msg.isOfflineFallback,
            onDismiss = { reportingMessage = null },
            onResultMessage = onShowMessage
        )
    }
}

// =========================================================================
// 5. Telugu Festival Calendar Sub-Screen (Ref Image 3 #8)
// =========================================================================
@Composable
fun FestivalsSubScreen(
    language: Language,
    selectedCity: City,
    companionState: com.example.data.repository.PoojaCompanionState = com.example.data.repository.PoojaCompanionState(),
    onToggleFestivalFavorite: (String) -> Unit = {},
    onToggleChecklistItem: (String, String) -> Unit = { _, _ -> },
    onUpdateReminders: (com.example.data.repository.Phase4BReminderPreferences) -> Unit = {},
    onOpenPooja: (String) -> Unit = {},
    onOpenDevotional: (String) -> Unit = {},
    onBack: () -> Unit
) {
    var selectedFestival by remember { mutableStateOf<FestivalCalendarItem?>(null) }
    selectedFestival?.let { fest ->
        FestivalDetailScreen(
            festival = fest,
            city = selectedCity,
            language = language,
            companionState = companionState,
            onToggleFavorite = { onToggleFestivalFavorite(fest.baseId) },
            onToggleChecklistItem = onToggleChecklistItem,
            onUpdateReminders = onUpdateReminders,
            onOpenPooja = onOpenPooja,
            onOpenDevotional = onOpenDevotional,
            onBack = { selectedFestival = null }
        )
        return
    }
    BackHandler { onBack() }

    val context = LocalContext.current
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU
    val today = remember { LocalDate.now() }
    var showVrats by remember { mutableStateOf(false) }
    var showPastFestivals by remember { mutableStateOf(false) }
    var rangeFilter by remember { mutableStateOf("ALL_14M") } // "THIS_MONTH" or "ALL_14M"

    val allFestivals = remember(selectedCity, today) {
        FestivalCalendar.forRolling14Months(context, today, selectedCity.latitude, selectedCity.longitude)
    }

    val filteredFestivals = remember(allFestivals, showVrats) {
        allFestivals.filter { showVrats || it.isMajor }
    }

    val upcomingFestivals = remember(filteredFestivals, today, rangeFilter) {
        filteredFestivals.filter { fest ->
            !fest.date.isBefore(today) && (
                rangeFilter == "ALL_14M" ||
                    (fest.date.year == today.year && fest.date.month == today.month)
                )
        }
    }

    val pastFestivals = remember(filteredFestivals, today) {
        filteredFestivals.filter { it.date.isBefore(today) }
    }

    val nextFestival = remember(allFestivals, today) {
        allFestivals.firstOrNull { it.isMajor && !it.date.isBefore(today) }
    }

    val groupedUpcoming = remember(upcomingFestivals, language) {
        upcomingFestivals.groupBy {
            if (language == Language.TELUGU) it.monthGroupTe else it.monthGroupEn
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("festivals_subscreen")
    ) {
        SubScreenHeader(
            title = if (isTelugu) "తెలుగు పండుగల క్యాలెండర్" else "Telugu Festival Calendar",
            subtitle = if (isTelugu) "Telugu Festival Calendar" else "తెలుగు పండుగల క్యాలెండర్",
            leadingIcon = Icons.Default.CalendarMonth,
            onBack = onBack
        )

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Upcoming Festival Card
            if (nextFestival != null) {
                item {
                    val daysLeft = nextFestival.getDaysLeft(today)
                    val countdownText = when {
                        daysLeft <= 0 -> Translations.tr("countdown_today", language)
                        daysLeft == 1L -> Translations.tr("countdown_tomorrow", language)
                        else -> "$daysLeft ${Translations.tr("countdown_days", language)}"
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { selectedFestival = nextFestival }
                            .testTag("next_festival_countdown_card"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                        border = BorderStroke(1.2.dp, muhurtham.goldAccent.copy(alpha = 0.5f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = if (muhurtham.isDark) {
                                            listOf(Color(0xFF1A2838), Color(0xFF103130))
                                        } else {
                                            listOf(Color(0xFFFFF7E6), Color(0xFFFDEBD0))
                                        }
                                    )
                                )
                                .padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlowingDiyaArt(modifier = Modifier.size(84.dp))
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isTelugu) "రాబోయే పండుగ" else "Next Upcoming Festival",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = muhurtham.goldAccent
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.primary
                                        ) {
                                            Text(
                                                text = countdownText,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Text(
                                        text = if (isTelugu) nextFestival.nameTe else nextFestival.nameEn,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isTelugu) nextFestival.nameEn else nextFestival.nameTe,
                                        fontFamily = RobotoFontFamily,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Spacer(modifier = Modifier.height(6.dp))

                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                                    ) {
                                        Text(
                                            text = "${nextFestival.dateString} • ${if (isTelugu) nextFestival.tithiTe else nextFestival.tithiEn}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }

                                    if (nextFestival.isVerified) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = muhurtham.auspiciousGreenBg,
                                            border = BorderStroke(1.dp, muhurtham.auspiciousGreenBorder),
                                            modifier = Modifier.testTag("festival_verified_${nextFestival.id}")
                                        ) {
                                            Text(
                                                text = "✓ ${Translations.tr("festival_verified", language)}",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = muhurtham.auspiciousGreen,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Range Filter Pills + Vrats Toggle
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple("THIS_MONTH", "ఈ నెల", "This Month"),
                            Triple("ALL_14M", "రాబోయే 14 నెలలు", "Next 14 Months")
                        ).forEach { (key, te, en) ->
                            val isSelected = rangeFilter == key
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { rangeFilter = key },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = te,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = en,
                                        fontFamily = RobotoFontFamily,
                                        fontSize = 10.sp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = Translations.tr("festival_show_vrats", language),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = showVrats,
                                onCheckedChange = { showVrats = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("festival_show_vrats")
                            )
                        }
                    }
                }
            }

            if (groupedUpcoming.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isTelugu) "ఈ నెలలో మరిన్ని ప్రధాన పండుగలు లేవు. 14 నెలల క్యాలెండర్ చూడండి." else "No remaining festivals this month. Switch to Next 14 Months.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            }

            // Month-grouped Upcoming Festivals
            groupedUpcoming.forEach { (monthLabel, festivalsInMonth) ->
                item {
                    Text(
                        text = monthLabel,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                    )
                }

                items(festivalsInMonth, key = { it.id }) { festival ->
                    FestivalCardItem(
                        festival = festival,
                        language = language,
                        isPast = false,
                        onClick = { selectedFestival = festival }
                    )
                }
            }

            // Collapsible Past Festivals
            if (pastFestivals.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showPastFestivals = !showPastFestivals }
                            .testTag("toggle_past_festivals"),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isTelugu) "గత పండుగలు (${pastFestivals.size})" else "Past Festivals (${pastFestivals.size})",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (showPastFestivals) {
                                    if (isTelugu) "దాచు ▲" else "Hide ▲"
                                } else {
                                    if (isTelugu) "చూపించు ▼" else "Show ▼"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (showPastFestivals) {
                    items(pastFestivals, key = { "past_${it.id}" }) { festival ->
                        FestivalCardItem(
                            festival = festival,
                            language = language,
                            isPast = true,
                            onClick = { selectedFestival = festival }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FestivalCardItem(
    festival: FestivalCalendarItem,
    language: Language,
    isPast: Boolean = false,
    onClick: () -> Unit = {}
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU
    val shortMonth = remember(festival.date, isTelugu) {
        if (isTelugu) {
            listOf("జన", "ఫిబ్ర", "మార్చి", "ఏప్రి", "మే", "జూన్", "జూలై", "ఆగ", "సెప్టె", "అక్టో", "నవం", "డిసెం")[festival.date.monthValue - 1]
        } else {
            festival.date.month.name.take(3)
        }
    }
    val dayNumber = String.format(Locale.US, "%02d", festival.date.dayOfMonth)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .testTag("festival_card_${festival.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isPast) MaterialTheme.colorScheme.surface.copy(alpha = 0.72f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isPast || muhurtham.isDark) 0.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Compact Date Tile Badge
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isPast) MaterialTheme.colorScheme.surfaceVariant else muhurtham.goldSoftBg,
                border = BorderStroke(1.dp, if (isPast) MaterialTheme.colorScheme.outlineVariant else muhurtham.goldAccent.copy(alpha = 0.45f)),
                modifier = Modifier.width(54.dp)
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = shortMonth,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else muhurtham.goldAccent
                    )
                    Text(
                        text = dayNumber,
                        fontFamily = RobotoFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isTelugu) festival.nameTe else festival.nameEn,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (festival.isVerified) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = muhurtham.auspiciousGreenBg,
                            modifier = Modifier.testTag("festival_verified_${festival.id}")
                        ) {
                            Text(
                                text = "✓ ${Translations.tr("festival_verified", language)}",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = muhurtham.auspiciousGreen,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "${if (isTelugu) festival.nameEn else festival.nameTe} • ${if (isTelugu) festival.tithiTe else festival.tithiEn}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )

                val note = if (isTelugu) festival.noteTe else festival.noteEn
                if (note.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = note,
                        fontSize = 11.sp,
                        color = muhurtham.goldAccent,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = if (isTelugu) festival.descriptionTe else festival.descriptionEn,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (festival.ritualsTe.isNotBlank() || festival.ritualsEn.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${if (isTelugu) "విశిష్ట పూజ" else "Rituals"}: ${if (isTelugu) festival.ritualsTe else festival.ritualsEn}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        }
    }
}

// =========================================================================
// Helper: Widget How-To Step
// =========================================================================
@Composable
private fun WidgetHowToStep(
    number: Int,
    title: String,
    description: String,
    illustration: @Composable () -> Unit
) {
    val muhurtham = MaterialTheme.muhurthamColors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(width = 54.dp, height = 80.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.5.dp, muhurtham.goldAccent.copy(alpha = 0.7f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            illustration()
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "$number. $title",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// =========================================================================
// 6. Settings Sub-Screen (Ref Image 4 #19)
// =========================================================================
@Composable
fun SettingsSubScreen(
    language: Language,
    selectedCity: City,
    selectedRasi: Rasi,
    themeMode: ThemeMode,
    notificationsEnabled: Boolean,
    morningNotifEnabled: Boolean = true,
    morningNotifTime: String = "06:30",
    rahuReminderEnabled: Boolean = true,
    festivalReminderEnabled: Boolean = true,
    onLanguageChange: (Language) -> Unit,
    onCityChange: (City) -> Unit,
    onRasiChange: (Rasi) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onNotificationsToggle: (Boolean) -> Unit,
    onMorningNotifToggle: (Boolean) -> Unit = {},
    onMorningTimeChange: (String) -> Unit = {},
    onRahuReminderToggle: (Boolean) -> Unit = {},
    onFestivalReminderToggle: (Boolean) -> Unit = {},
    onTestNotification: (String) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU
    val context = LocalContext.current

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Permission result handled gracefully by OS notification channel */ }

    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val adsState by com.example.ads.AdsManager.uiState.collectAsStateWithLifecycle()

    var showCityDialog by remember { mutableStateOf(false) }
    var showRasiDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showWidgetDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("settings_subscreen")
    ) {
        SubScreenHeader(
            title = if (isTelugu) "సెట్టింగ్స్ / Settings" else "Settings / సెట్టింగ్స్",
            leadingIcon = Icons.Default.Settings,
            onBack = onBack
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Card 1: Language, City, Rasi, and 3-Column Theme Selector
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // Language Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Translate,
                                contentDescription = null,
                                tint = muhurtham.goldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "భాష / Language",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (language == Language.TELUGU) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onLanguageChange(Language.TELUGU) }
                                    .testTag("setting_lang_te")
                            ) {
                                Text(
                                    text = "తెలుగు (Telugu)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (language == Language.TELUGU) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (language == Language.ENGLISH) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onLanguageChange(Language.ENGLISH) }
                                    .testTag("setting_lang_en")
                            ) {
                                Text(
                                    text = "English",
                                    fontFamily = RobotoFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (language == Language.ENGLISH) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // City Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showCityDialog = true }
                                .padding(vertical = 13.dp)
                                .testTag("setting_city_row"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = muhurtham.goldAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "నగరం / City",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (isTelugu) selectedCity.nameTe else selectedCity.nameEn,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Rasi Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showRasiDialog = true }
                                .padding(vertical = 13.dp)
                                .testTag("setting_rasi_row"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = selectedRasi.symbol, fontSize = 20.sp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "రాశి / Rasi (Zodiac)",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${selectedRasi.nameTe} (${selectedRasi.nameEn})",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(14.dp))

                        // 3-Column Theme Selector Tiles
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.DarkMode,
                                contentDescription = null,
                                tint = muhurtham.goldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "థీమ్ / Theme",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            data class ThemeOption(
                                val mode: ThemeMode,
                                val te: String,
                                val en: String,
                                val icon: ImageVector,
                                val tag: String
                            )
                            listOf(
                                ThemeOption(ThemeMode.LIGHT, "లైట్", "Light", Icons.Default.LightMode, "setting_theme_light"),
                                ThemeOption(ThemeMode.DARK, "డార్క్", "Dark", Icons.Default.DarkMode, "setting_theme_dark"),
                                ThemeOption(ThemeMode.SYSTEM, "సిస్టమ్", "System", Icons.Default.SettingsBrightness, "setting_theme_system")
                            ).forEach { opt ->
                                val isSelected = themeMode == opt.mode
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onThemeModeChange(opt.mode) }
                                        .testTag(opt.tag),
                                    shape = RoundedCornerShape(14.dp),
                                    color = when {
                                        isSelected && muhurtham.isDark -> MaterialTheme.colorScheme.primaryContainer
                                        isSelected -> muhurtham.goldSoftBg
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.6.dp else 1.dp,
                                        color = if (isSelected) {
                                            if (muhurtham.isDark) MaterialTheme.colorScheme.primary else muhurtham.goldAccent
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = opt.icon,
                                            contentDescription = opt.en,
                                            tint = if (isSelected) {
                                                if (muhurtham.isDark) MaterialTheme.colorScheme.primary else muhurtham.goldAccent
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = opt.te,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = opt.en,
                                            fontFamily = RobotoFontFamily,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Card 2: Notifications & Reminders
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = null,
                                    tint = muhurtham.goldAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "నోటిఫికేషన్ అలర్ట్స్ / Notifications",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Switch(
                                checked = notificationsEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled) ensureNotificationPermission()
                                    onNotificationsToggle(enabled)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("setting_notifications_switch")
                            )
                        }

                        if (notificationsEnabled) {
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(10.dp))

                            // Morning Panchangam & Horoscope Reminder (WorkManager)
                            val displayMorningTime = remember(morningNotifTime) {
                                com.example.services.DailyMorningReminderScheduler.formatDisplayTime(morningNotifTime)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isTelugu) "ఉదయం పంచాంగం & రాశి ఫలాలు" else "Daily Panchangam & Horoscope",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (morningNotifEnabled) {
                                            if (isTelugu) "ప్రతిరోజూ $displayMorningTime కి రిమైండర్ షెడ్యూల్ చేయబడింది"
                                            else "Scheduled daily at $displayMorningTime"
                                        } else {
                                            Translations.tr("setting_morning_notif_desc", language)
                                        },
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (morningNotifEnabled) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = muhurtham.goldSoftBg,
                                        border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .padding(end = 8.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { showTimePicker = true }
                                            .testTag("setting_morning_time_chip")
                                    ) {
                                        Text(
                                            text = displayMorningTime,
                                            fontFamily = RobotoFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = muhurtham.goldAccent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                                Switch(
                                    checked = morningNotifEnabled,
                                    onCheckedChange = { enabled ->
                                        if (enabled) ensureNotificationPermission()
                                        onMorningNotifToggle(enabled)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                        checkedTrackColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("setting_morning_notif_switch")
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Rahu Kalam
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = Translations.tr("setting_rahu_notif", language),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = Translations.tr("setting_rahu_notif_desc", language),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = rahuReminderEnabled,
                                    onCheckedChange = { enabled ->
                                        if (enabled) ensureNotificationPermission()
                                        onRahuReminderToggle(enabled)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                        checkedTrackColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("setting_rahu_notif_switch")
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Festival Reminder
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = Translations.tr("setting_festival_notif", language),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = Translations.tr("setting_festival_notif_desc", language),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = festivalReminderEnabled,
                                    onCheckedChange = { enabled ->
                                        if (enabled) ensureNotificationPermission()
                                        onFestivalReminderToggle(enabled)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                        checkedTrackColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("setting_festival_notif_switch")
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Test Notification Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    Pair("MORNING", if (isTelugu) "టెస్ట్ ఉదయం" else "Test Morning"),
                                    Pair("RAHU", if (isTelugu) "టెస్ట్ రాహు" else "Test Rahu"),
                                    Pair("FESTIVAL", if (isTelugu) "టెస్ట్ పండుగ" else "Test Festival")
                                ).forEach { (type, label) ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onTestNotification(type) }
                                    ) {
                                        Text(
                                            text = label,
                                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Card 3: Widget, Privacy Policy, About
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        SettingsLinkRow(
                            icon = Icons.Default.Widgets,
                            title = Translations.tr("setting_add_widget", language),
                            testTag = "setting_add_widget_btn",
                            onClick = { showWidgetDialog = true }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsLinkRow(
                            icon = Icons.Default.Security,
                            title = Translations.tr("setting_privacy", language),
                            testTag = "setting_privacy_policy_btn",
                            onClick = { showPrivacyDialog = true }
                        )
                        if (adsState.privacyOptionsRequired) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsLinkRow(
                                icon = Icons.Default.Security,
                                title = if (isTelugu) "ప్రకటనల సమ్మతి సెట్టింగ్స్" else "Ad Consent & Privacy Options",
                                testTag = "setting_ad_privacy_btn",
                                onClick = {
                                    val act = context as? Activity
                                    if (act != null) {
                                        com.example.ads.AdsManager.showPrivacyOptionsForm(act)
                                    }
                                }
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsLinkRow(
                            icon = Icons.Default.AutoAwesome,
                            title = Translations.tr("setting_about", language),
                            testTag = "setting_about_btn",
                            onClick = { showAboutDialog = true }
                        )
                    }
                }
            }

            // Card 4: Official Privacy, Legal, Support & Account Deletion
            item {
                PrivacyAndDataCard(
                    language = language,
                    onOpenDeleteAccount = { showDeleteAccountDialog = true }
                )
            }

            // Footer Version
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "శుభోదయం • Shubhodaya",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = Translations.tr("app_version", language),
                        fontFamily = RobotoFontFamily,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    // City Picker Dialog
    if (showCityDialog) {
        CityPickerDialog(
            selectedCity = selectedCity,
            language = language,
            onSelectCity = { onCityChange(it) },
            onDismiss = { showCityDialog = false }
        )
    }

    // Rasi Selection Dialog
    if (showRasiDialog) {
        AlertDialog(
            onDismissRequest = { showRasiDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(Translations.tr("onboard_step3_title", language), fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(RasiData.allRasis) { rasi ->
                        val isSelected = rasi.id == selectedRasi.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onRasiChange(rasi)
                                    showRasiDialog = false
                                }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = rasi.symbol, fontSize = 20.sp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "${rasi.nameTe} (${rasi.nameEn})",
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (isSelected) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRasiDialog = false }) {
                    Text(Translations.tr("close", language), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Add Widget Steps Dialog
    if (showWidgetDialog) {
        AlertDialog(
            onDismissRequest = { showWidgetDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = Translations.tr("setting_add_widget", language),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .testTag("add_widget_steps"),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        WidgetHowToStep(
                            number = 1,
                            title = Translations.tr("widget_step1_title", language),
                            description = Translations.tr("widget_step1_desc", language)
                        ) {
                            Icon(
                                Icons.Default.TouchApp,
                                contentDescription = null,
                                tint = muhurtham.goldAccent,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    item {
                        WidgetHowToStep(
                            number = 2,
                            title = Translations.tr("widget_step2_title", language),
                            description = Translations.tr("widget_step2_desc", language)
                        ) {
                            Icon(
                                Icons.Default.Widgets,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    item {
                        WidgetHowToStep(
                            number = 3,
                            title = Translations.tr("widget_step3_title", language),
                            description = Translations.tr("widget_step3_desc", language)
                        ) {
                            Image(
                                painter = painterResource(R.drawable.shubhodaya_icon),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showWidgetDialog = false }) {
                    Text(Translations.tr("close", language), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Privacy Policy Dialog
    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = Translations.tr("privacy_policy_title", language),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 350.dp)) {
                    item {
                        Text(
                            text = Translations.tr("privacy_policy_body", language),
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text(Translations.tr("close", language), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        OfficialLegalLinks.openHttpsUrl(context, OfficialLegalLinks.privacyPolicyUrl)
                    }
                ) {
                    Text(
                        if (isTelugu) "వెబ్‌సైట్‌లో చదవండి" else "Open Online",
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        )
    }

    if (showDeleteAccountDialog) {
        DeleteAccountAndDataDialog(
            language = language,
            onDismiss = { showDeleteAccountDialog = false },
            onDataClearedMessage = { msg ->
                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
            }
        )
    }

    // About Dialog
    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = muhurtham.goldAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = Translations.tr("about_title", language),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            text = Translations.tr("about_desc", language),
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    item {
                        Card(
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = muhurtham.goldSoftBg),
                            border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = if (isTelugu) "ముఖ్య ప్రకటన (Disclaimer):" else "Disclaimer:",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = muhurtham.goldAccent
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = Translations.tr("about_disclaimer", language),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    lineHeight = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    item {
                        Text(
                            text = Translations.tr("about_sources", language),
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            TextButton(
                                onClick = { OfficialLegalLinks.openHttpsUrl(context, OfficialLegalLinks.supportUrl) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(
                                    if (isTelugu) "సపోర్ట్: shubhodayam.prodxstore.com/support"
                                    else "Support: shubhodayam.prodxstore.com/support",
                                    fontSize = 12.sp
                                )
                            }
                            TextButton(
                                onClick = { OfficialLegalLinks.openSupportEmail(context) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(
                                    OfficialLegalLinks.supportEmail,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text(Translations.tr("close", language), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Morning Notification Time Picker Dialog
    if (showTimePicker) {
        val times = listOf("05:00", "05:30", "06:00", "06:30", "07:00", "07:30", "08:00", "08:30", "09:00")
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = Translations.tr("setting_morning_time", language),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(times) { t ->
                        val isSelected = morningNotifTime == t
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onMorningTimeChange(t)
                                    showTimePicker = false
                                }
                                .padding(vertical = 10.dp, horizontal = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = com.example.services.DailyMorningReminderScheduler.formatDisplayTime(t),
                                fontFamily = RobotoFontFamily,
                                fontSize = 15.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            if (isSelected) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                showTimePicker = false
                                val parsed = com.example.services.DailyMorningReminderScheduler.parseMorningTime(morningNotifTime)
                                TimePickerDialog(
                                    context,
                                    { _, hourOfDay, minute ->
                                        val formatted = com.example.services.DailyMorningReminderScheduler.toStorageTime(hourOfDay, minute)
                                        onMorningTimeChange(formatted)
                                    },
                                    parsed.hour,
                                    parsed.minute,
                                    false
                                ).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setting_morning_custom_time_btn")
                        ) {
                            Text(
                                text = if (isTelugu) "కస్టమ్ సమయం ఎంచుకోండి" else "Pick Custom Time",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(Translations.tr("close", language), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun SettingsLinkRow(
    icon: ImageVector,
    title: String,
    testTag: String,
    onClick: () -> Unit
) {
    val muhurtham = MaterialTheme.muhurthamColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = muhurtham.goldAccent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

// =========================================================================
// 7. Premium Sub-Screen (Ref Image 4 #20 — NO unapproved pricing/checkout)
// =========================================================================
@Composable
fun PremiumSubScreen(
    language: Language,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU
    var showComingSoonDialog by remember { mutableStateOf(false) }

    val features = remember {
        listOf(
            Pair("ప్రకటనలు లేకుండా (Ad-Free)", "వీడియో ప్లేయర్ మరియు యాప్‌లో ప్రకటన రహిత ఆధ్యాత్మిక ప్రశాంతత"),
            Pair("జాతక & గుణమేళనం (Kundali & Matching)", "సంపూర్ణ జాతక చక్రం మరియు వివాహ గుణమేళనం నివేదికలు"),
            Pair("ప్రత్యేక ముహూర్తాలు (Personalized Muhurtham)", "గృహప్రవేశం, వివాహం మరియు ఉపనయన ముహూర్తాల ప్రత్యేకాన్వేషణ"),
            Pair("ఆఫ్‌లైన్ పంచాంగం (Offline Panchangam)", "నెట్ లేకపోయినా పనిచేసే వార్షిక పంచాంగ డౌన్‌లోడ్")
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("premium_subscreen")
    ) {
        SubScreenHeader(
            title = if (isTelugu) "ప్రీమియం / Premium" else "Premium / ప్రీమియం",
            leadingIcon = Icons.Default.WorkspacePremium,
            onBack = onBack
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Temple Teal & Gold Hero Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    border = BorderStroke(1.5.dp, muhurtham.goldAccent.copy(alpha = 0.65f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(178.dp)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(TempleTealDark, TempleTeal)
                                )
                            )
                    ) {
                        TempleSunriseHeroArt(
                            isDark = true,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 24.dp)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0x66061918))
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.WorkspacePremium,
                                contentDescription = null,
                                tint = Color(0xFFF6CE6B),
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "శుభోదయం ప్రీమియం",
                                color = Color(0xFFFFE599),
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Shubhodaya Gold",
                                fontFamily = RobotoFontFamily,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = Translations.tr("premium_subtitle", language),
                                color = Color.White.copy(alpha = 0.88f),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "ప్రీమియం ప్రయోజనాలు / Premium Benefits",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            items(features) { (title, desc) ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = muhurtham.auspiciousGreen,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = title,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = desc,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 17.sp
                            )
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = { showComingSoonDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = muhurtham.goldAccent,
                        contentColor = Color(0xFF1F1400)
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WorkspacePremium,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isTelugu) "త్వరలో వస్తోంది • వివరాలు చూడండి" else "Coming Soon • Learn More",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }

    if (showComingSoonDialog) {
        AlertDialog(
            onDismissRequest = { showComingSoonDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = if (isTelugu) "శుభోదయం గోల్డ్" else "Shubhodaya Gold",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            },
            text = {
                Text(
                    text = if (isTelugu) {
                        "ప్రస్తుతం శుభోదయం యాప్‌లోని అన్ని పంచాంగం, రేడియో, లైవ్ టీవీ మరియు కాలిక్యులేటర్ సేవలు పూర్తిగా ఉచితంగా అందుబాటులో ఉన్నాయి. ప్రీమియం ప్లాన్‌లు త్వరలో అధికారికంగా ప్రారంభించబడతాయి."
                    } else {
                        "All Panchangam, Live Radio, Live TV, News, and Calculator features in Shubhodaya are currently free to enjoy. Official Shubhodaya Gold plans will launch soon."
                    },
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            confirmButton = {
                TextButton(onClick = { showComingSoonDialog = false }) {
                    Text(
                        text = Translations.tr("close", language),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }
}
