package com.example.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewDay
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.components.DiyaGlyphIcon
import com.example.components.LotusGlyphIcon
import com.example.components.SacredKalashArt
import com.example.components.ShubhodayaPrimaryCtaButton
import com.example.data.PanchangNames
import com.example.data.model.City
import com.example.data.model.Language
import com.example.data.model.PanchangData
import com.example.data.model.PanchangProvider
import com.example.i18n.Translations
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.ShubhodayaRadius
import com.example.ui.theme.ShubhodayaSpacing
import com.example.ui.theme.muhurthamColors
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

import androidx.compose.runtime.saveable.rememberSaveable
import com.example.data.model.FestivalCalendarItem
import com.example.data.phase4c.CalendarPanchangCache
import com.example.data.phase4c.PersonalEvent

@Composable
fun PanchangScreen(
    language: Language,
    selectedCity: City,
    panchangData: PanchangData,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    onSharePanchang: (LocalDate) -> Unit = {},
    onCityClick: () -> Unit = {},
    personalEvents: List<PersonalEvent> = emptyList(),
    calendarCache: CalendarPanchangCache = remember { CalendarPanchangCache() },
    onAddEvent: (LocalDate) -> Unit = {},
    onOpenFestival: (FestivalCalendarItem) -> Unit = {},
    initialViewMode: Int = 0,
    modifier: Modifier = Modifier
) {
    // 0 = Daily, 1 = Monthly, 2 = Yearly, 3 = Agenda (rotation-safe)
    var viewMode by rememberSaveable(initialViewMode) { mutableIntStateOf(initialViewMode) }
    var selectedYear by rememberSaveable { mutableIntStateOf(selectedDate.year) }
    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .pointerInput(selectedDate, viewMode) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        dragAccumulator += dragAmount
                    },
                    onDragEnd = {
                        if (viewMode == 0) {
                            if (dragAccumulator < -60) {
                                onSelectDate(selectedDate.plusDays(1))
                            } else if (dragAccumulator > 60) {
                                onSelectDate(selectedDate.minusDays(1))
                            }
                        }
                        dragAccumulator = 0f
                    }
                )
            }
            .testTag("panchang_screen")
    ) {
        // Header + 4-Mode Switcher
        PanchangHeaderBanner(
            language = language,
            viewMode = viewMode,
            onSelectMode = {
                if (it == 2) selectedYear = selectedDate.year
                viewMode = it
            }
        )

        when (viewMode) {
            0 -> DailyPanchangView(
                language = language,
                city = selectedCity,
                panchang = panchangData,
                selectedDate = selectedDate,
                onSelectDate = onSelectDate,
                onShareDate = onSharePanchang,
                onCityClick = onCityClick
            )
            1 -> AdvancedMonthlyCalendarView(
                language = language,
                city = selectedCity,
                selectedDate = selectedDate,
                personalEvents = personalEvents,
                calendarCache = calendarCache,
                onSelectDate = onSelectDate,
                onOpenDailyView = { newDate ->
                    onSelectDate(newDate)
                    viewMode = 0
                },
                onAddEvent = onAddEvent,
                onOpenFestival = onOpenFestival
            )
            2 -> YearlyCalendarView(
                language = language,
                city = selectedCity,
                selectedYear = selectedYear,
                personalEvents = personalEvents,
                onYearChange = { selectedYear = it },
                onSelectMonth = { ym ->
                    onSelectDate(ym.atDay(1))
                    viewMode = 1
                }
            )
            else -> AgendaCalendarView(
                language = language,
                city = selectedCity,
                personalEvents = personalEvents,
                onSelectDate = { newDate ->
                    onSelectDate(newDate)
                    viewMode = 1
                },
                onAddEvent = onAddEvent,
                onOpenFestival = onOpenFestival
            )
        }
    }
}

@Composable
private fun PanchangHeaderBanner(
    language: Language,
    viewMode: Int,
    onSelectMode: (Int) -> Unit
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = muhurtham.goldSoftBg,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = muhurtham.goldAccent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (isTelugu) "పంచాంగం & క్యాలెండర్" else "Panchangam & Calendar",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (isTelugu) "Panchangam & Calendar" else "పంచాంగం & క్యాలెండర్",
                        fontFamily = RobotoFontFamily,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SacredKalashArt(
                modifier = Modifier.size(width = 56.dp, height = 48.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 4-Segment Daily / Monthly / Yearly / Agenda Pill Toggle
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                ModeSegmentButton(
                    selected = viewMode == 0,
                    icon = Icons.Default.ViewDay,
                    label = if (isTelugu) "దైనందిన" else "Daily",
                    onClick = { onSelectMode(0) },
                    modifier = Modifier.weight(1f).testTag("panchang_tab_daily")
                )
                ModeSegmentButton(
                    selected = viewMode == 1,
                    icon = Icons.Default.CalendarMonth,
                    label = if (isTelugu) "మాసం" else "Monthly",
                    onClick = { onSelectMode(1) },
                    modifier = Modifier.weight(1f).testTag("panchang_tab_monthly")
                )
                ModeSegmentButton(
                    selected = viewMode == 2,
                    icon = Icons.Default.CalendarMonth,
                    label = if (isTelugu) "వార్షికం" else "Yearly",
                    onClick = { onSelectMode(2) },
                    modifier = Modifier.weight(1f).testTag("panchang_tab_yearly")
                )
                ModeSegmentButton(
                    selected = viewMode == 3,
                    icon = Icons.Default.ViewDay,
                    label = if (isTelugu) "ఎజెండా" else "Agenda",
                    onClick = { onSelectMode(3) },
                    modifier = Modifier.weight(1f).testTag("panchang_tab_agenda")
                )
            }
        }
    }
}

@Composable
private fun ModeSegmentButton(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(11.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DailyPanchangView(
    language: Language,
    city: City,
    panchang: PanchangData,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    onShareDate: (LocalDate) -> Unit = {},
    onCityClick: () -> Unit = {}
) {
    val isToday = selectedDate == LocalDate.now()
    val isTomorrow = selectedDate == LocalDate.now().plusDays(1)
    val isTelugu = language == Language.TELUGU

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("panchang_daily_scroll"),
        contentPadding = PaddingValues(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Date Navigation Bar
        item {
            DateNavigationCard(
                language = language,
                selectedDate = selectedDate,
                vaaramTe = panchang.vaaramTe,
                vaaramEn = panchang.vaaramEn,
                onPrev = { onSelectDate(selectedDate.minusDays(1)) },
                onNext = { onSelectDate(selectedDate.plusDays(1)) },
                onToday = { onSelectDate(LocalDate.now()) },
                onTomorrow = { onSelectDate(LocalDate.now().plusDays(1)) },
                onShareDate = { onShareDate(selectedDate) },
                isToday = isToday,
                isTomorrow = isTomorrow
            )
        }

        // 2. City Selector Pill Bar
        item {
            CitySelectorBar(
                language = language,
                city = city,
                onClick = onCityClick
            )
        }

        // 3. Active Rahu Kalam Warning Banner (if active right now)
        if (panchang.isInsideRahuKalam) {
            item {
                ActiveRahuKalamBanner(language = language, rahuKalam = panchang.rahuKalam)
            }
        }

        // 4. Unified Panchang Details Card (Telugu Masam + Tithi, Nakshatra, Yoga, Karana, Paksham)
        item {
            PanchangCoreDetailsCard(
                language = language,
                panchang = panchang
            )
        }

        // 5. 4-Column Sun & Moon Timings Card
        item {
            SunAndMoonCard(
                language = language,
                panchang = panchang
            )
        }

        // 6. Side-by-Side Auspicious (Green) & Inauspicious (Red) Cards
        item {
            MuhurthamTimingsComparisonRow(
                language = language,
                panchang = panchang
            )
        }

        // 7. Bottom Primary Share CTA Button
        item {
            ShubhodayaPrimaryCtaButton(
                primaryLabel = if (isTelugu) "నేటి పంచాంగం షేర్ చేయండి" else "Share Today's Panchangam",
                secondaryLabel = if (isTelugu) "Share Today's Panchangam" else "నేటి పంచాంగం షేర్ చేయండి",
                leadingIcon = Icons.Default.Share,
                onClick = { onShareDate(selectedDate) },
                modifier = Modifier
                    .padding(top = 2.dp, bottom = 12.dp)
                    .testTag("panchang_screen_share_whatsapp_btn")
            )
        }
    }
}

@Composable
private fun DateNavigationCard(
    language: Language,
    selectedDate: LocalDate,
    vaaramTe: String,
    vaaramEn: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onTomorrow: () -> Unit,
    onShareDate: () -> Unit = {},
    isToday: Boolean,
    isTomorrow: Boolean
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU
    val formattedDateEn = remember(selectedDate) {
        selectedDate.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH))
    }
    val formattedDateTe = remember(selectedDate, vaaramTe) {
        "$vaaramTe, ${formatTeluguDate(selectedDate)}"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("panchang_date_nav_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Prev Button
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onPrev)
                    .testTag("date_nav_prev_btn"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronLeft,
                        contentDescription = "Previous Day",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (isTelugu) "నిన్న" else "Prev",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isTelugu) "Prev" else "నిన్న",
                            fontFamily = RobotoFontFamily,
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Center Date Pill
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onToday),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.2.dp,
                    if (isToday) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = muhurtham.goldAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isTelugu) formattedDateTe else formattedDateEn,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isTelugu) formattedDateEn else formattedDateTe,
                            fontFamily = RobotoFontFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onShareDate,
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("date_small_share_icon_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share Panchang",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Next Button
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onNext)
                    .testTag("date_nav_next_btn"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (isTelugu) "రేపు" else "Next",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isTelugu) "Next" else "రేపు",
                            fontFamily = RobotoFontFamily,
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Next Day",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Quick Today / Tomorrow Chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(ShubhodayaRadius.pill),
                color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(ShubhodayaRadius.pill))
                    .clickable(onClick = onToday)
                    .testTag("date_nav_today_btn")
            ) {
                Text(
                    text = Translations.tr("today", language),
                    color = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(ShubhodayaRadius.pill),
                color = if (isTomorrow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (isTomorrow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(ShubhodayaRadius.pill))
                    .clickable(onClick = onTomorrow)
                    .testTag("date_nav_tomorrow_btn")
            ) {
                Text(
                    text = Translations.tr("tomorrow", language),
                    color = if (isTomorrow) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun CitySelectorBar(
    language: Language,
    city: City,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("panchang_city_selector"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = "City",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (language == Language.TELUGU) {
                        "నగరం / City: ${city.nameTe} (${city.nameEn})"
                    } else {
                        "City / నగరం: ${city.nameEn} (${city.nameTe})"
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = "Select City",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun PanchangCoreDetailsCard(
    language: Language,
    panchang: PanchangData
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("panchang_samvatsaram_card"),
        shape = RoundedCornerShape(ShubhodayaRadius.xl),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (muhurtham.isDark) MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            else muhurtham.goldAccent.copy(alpha = 0.28f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (muhurtham.isDark) 0.dp else 1.5.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top Masam & Samvatsaram Banner Strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (muhurtham.isDark) MaterialTheme.colorScheme.surfaceVariant else muhurtham.goldSoftBg)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SacredKalashArt(modifier = Modifier.size(34.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(0.36f)) {
                            Text(
                                text = if (isTelugu) "తెలుగు మాసం" else "Telugu Masam",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isTelugu) "Telugu Masam" else "తెలుగు మాసం",
                                fontFamily = RobotoFontFamily,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        VerticalDivider(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(horizontal = 8.dp),
                            thickness = 0.8.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        )
                        Column(modifier = Modifier.weight(0.64f)) {
                            Text(
                                text = if (isTelugu) "${panchang.maasamTe} (${panchang.pakshamTe})" else "${panchang.maasamEn} (${panchang.pakshamEn})",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (isTelugu) "${panchang.maasamEn} (${panchang.pakshamEn})" else "${panchang.maasamTe} (${panchang.pakshamTe})",
                                fontFamily = RobotoFontFamily,
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = if (isTelugu) {
                            "${panchang.samvatsaramTe} • ${panchang.ayanamTe} • ${panchang.rutuvuTe}"
                        } else {
                            "${panchang.samvatsaramEn} • ${panchang.ayanamEn} • ${panchang.rutuvuEn}"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = muhurtham.goldAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                // Tithi
                PanchangStructuredRow(
                    icon = { DiyaGlyphIcon(tint = muhurtham.goldAccent, modifier = Modifier.size(20.dp)) },
                    labelPrimary = if (isTelugu) "తిథి" else "Tithi",
                    labelSecondary = if (isTelugu) "Tithi" else "తిథి",
                    valuePrimary = if (isTelugu) "${panchang.tithiTe} (${panchang.tithiEndTimeTe})" else "${panchang.tithiEn} (${panchang.tithiEndTimeEn})",
                    valueSecondary = if (isTelugu) "${panchang.tithiEn} (${panchang.tithiEndTimeEn})" else "${panchang.tithiTe} (${panchang.tithiEndTimeTe})",
                    modifier = Modifier.testTag("card_tithi")
                )

                HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                // Nakshatra
                PanchangStructuredRow(
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.StarOutline,
                            contentDescription = null,
                            tint = muhurtham.goldAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    labelPrimary = if (isTelugu) "నక్షత్రం" else "Nakshatra",
                    labelSecondary = if (isTelugu) "Nakshatra" else "నక్షత్రం",
                    valuePrimary = if (isTelugu) "${panchang.nakshatramTe} (${panchang.nakshatraEndTimeTe})" else "${panchang.nakshatramEn} (${panchang.nakshatraEndTimeEn})",
                    valueSecondary = if (isTelugu) "${panchang.nakshatramEn} (${panchang.nakshatraEndTimeEn})" else "${panchang.nakshatramTe} (${panchang.nakshatraEndTimeTe})",
                    modifier = Modifier.testTag("card_nakshatram")
                )

                HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                // Yoga
                PanchangStructuredRow(
                    icon = { LotusGlyphIcon(tint = muhurtham.goldAccent, modifier = Modifier.size(20.dp)) },
                    labelPrimary = if (isTelugu) "యోగం" else "Yoga",
                    labelSecondary = if (isTelugu) "Yoga" else "యోగం",
                    valuePrimary = if (isTelugu) panchang.yogamTe else panchang.yogamEn,
                    valueSecondary = if (isTelugu) "${panchang.yogamEn} (#${panchang.yogaNumber})" else "${panchang.yogamTe} (#${panchang.yogaNumber})",
                    modifier = Modifier.testTag("card_yogam")
                )

                HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                // Karana
                PanchangStructuredRow(
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = muhurtham.goldAccent,
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    labelPrimary = if (isTelugu) "కరణం" else "Karana",
                    labelSecondary = if (isTelugu) "Karana" else "కరణం",
                    valuePrimary = if (isTelugu) panchang.karanaTe else panchang.karanaEn,
                    valueSecondary = if (isTelugu) "${panchang.karanaEn} (${panchang.karanaIndex + 1})" else "${panchang.karanaTe} (${panchang.karanaIndex + 1})",
                    modifier = Modifier.testTag("card_karanam")
                )

                HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                // Paksham
                PanchangStructuredRow(
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.DarkMode,
                            contentDescription = null,
                            tint = muhurtham.goldAccent,
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    labelPrimary = if (isTelugu) "పక్షం" else "Paksham",
                    labelSecondary = if (isTelugu) "Paksham" else "పక్షం",
                    valuePrimary = if (isTelugu) panchang.pakshamTe else panchang.pakshamEn,
                    valueSecondary = if (isTelugu) panchang.pakshamEn else panchang.pakshamTe
                )
            }
        }
    }
}

@Composable
private fun PanchangStructuredRow(
    icon: @Composable () -> Unit,
    labelPrimary: String,
    labelSecondary: String,
    valuePrimary: String,
    valueSecondary: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            icon()
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(0.32f)) {
            Text(
                text = labelPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = labelSecondary,
                fontFamily = RobotoFontFamily,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(0.68f)) {
            Text(
                text = valuePrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = valueSecondary,
                fontFamily = RobotoFontFamily,
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SunAndMoonCard(
    language: Language,
    panchang: PanchangData
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("panchang_sun_moon_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = if (muhurtham.isDark) 0.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            SunMoonColumn(
                icon = Icons.Default.WbSunny,
                labelTe = "సూర్యోదయం",
                labelEn = "Sunrise",
                time = panchang.sunrise,
                tint = muhurtham.goldAccent,
                isTelugu = isTelugu,
                modifier = Modifier.weight(1f)
            )
            SunMoonColumn(
                icon = Icons.Default.WbTwilight,
                labelTe = "సూర్యాస్తమయం",
                labelEn = "Sunset",
                time = panchang.sunset,
                tint = Color(0xFFD97706),
                isTelugu = isTelugu,
                modifier = Modifier.weight(1f)
            )
            SunMoonColumn(
                icon = Icons.Default.NightsStay,
                labelTe = "చంద్రోదయం",
                labelEn = "Moonrise",
                time = panchang.moonrise,
                tint = if (muhurtham.isDark) Color(0xFF93C5FD) else Color(0xFF3B82F6),
                isTelugu = isTelugu,
                modifier = Modifier.weight(1f)
            )
            SunMoonColumn(
                icon = Icons.Outlined.DarkMode,
                labelTe = "చంద్రాస్తమయం",
                labelEn = "Moonset",
                time = panchang.moonset,
                tint = if (muhurtham.isDark) Color(0xFFA5B4FC) else Color(0xFF64748B),
                isTelugu = isTelugu,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SunMoonColumn(
    icon: ImageVector,
    labelTe: String,
    labelEn: String,
    time: String,
    tint: Color,
    isTelugu: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = if (isTelugu) labelTe else labelEn,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = if (isTelugu) labelEn else labelTe,
            fontFamily = RobotoFontFamily,
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = time,
            fontFamily = RobotoFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ActiveRahuKalamBanner(
    language: Language,
    rahuKalam: String
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rahu_kalam_active_banner"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = muhurtham.inauspiciousRedBg),
        border = BorderStroke(1.2.dp, muhurtham.inauspiciousRed)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(muhurtham.inauspiciousRed),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = if (isTelugu) "ప్రస్తుతం రాహుకాలం నడుస్తోంది!" else "Currently Inside Rahu Kalam!",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = muhurtham.inauspiciousRed
                )
                Text(
                    text = if (isTelugu) {
                        "$rahuKalam • ముఖ్యమైన కార్యాలు, ప్రయాణాలు నివారించండి"
                    } else {
                        "$rahuKalam • Avoid initiating new auspicious ventures"
                    },
                    fontSize = 11.sp,
                    color = muhurtham.inauspiciousRed.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
private fun MuhurthamTimingsComparisonRow(
    language: Language,
    panchang: PanchangData
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU
    val brahmaMuhurtham = remember(panchang.sunrise) { computeBrahmaMuhurtham(panchang.sunrise) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .testTag("panchang_muhurtham_timings_card"),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Left: Auspicious Timings (Green)
        Card(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = muhurtham.auspiciousGreenBg),
            border = BorderStroke(1.dp, muhurtham.auspiciousGreenBorder)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = muhurtham.auspiciousGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = if (isTelugu) "శుభ ముహూర్తాలు" else "Auspicious",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = muhurtham.auspiciousGreen
                        )
                        Text(
                            text = if (isTelugu) "Auspicious Timings" else "శుభ ముహూర్తాలు",
                            fontFamily = RobotoFontFamily,
                            fontSize = 9.5.sp,
                            color = muhurtham.auspiciousGreen.copy(alpha = 0.85f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                TimingEntryBlock(
                    titlePrimary = if (isTelugu) "అభిజిత్ ముహూర్తం" else "Abhijit Muhurtham",
                    titleSecondary = if (isTelugu) "Abhijit Muhurtham" else "అభిజిత్ ముహూర్తం",
                    time = panchang.abhijitMuhurtham,
                    accentColor = muhurtham.auspiciousGreen,
                    isAuspicious = true
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    thickness = 0.6.dp,
                    color = muhurtham.auspiciousGreenBorder
                )

                TimingEntryBlock(
                    titlePrimary = if (isTelugu) "అమృత కాలం" else "Amrit Kalam",
                    titleSecondary = if (isTelugu) "Amrit Kalam" else "అమృత కాలం",
                    time = if (isTelugu) panchang.amritKalamTe else panchang.amritKalamEn,
                    accentColor = muhurtham.auspiciousGreen,
                    isAuspicious = true
                )

                if (brahmaMuhurtham != null) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        thickness = 0.6.dp,
                        color = muhurtham.auspiciousGreenBorder
                    )
                    TimingEntryBlock(
                        titlePrimary = if (isTelugu) "బ్రహ్మ ముహూర్తం" else "Brahma Muhurtham",
                        titleSecondary = if (isTelugu) "Brahma Muhurtham" else "బ్రహ్మ ముహూర్తం",
                        time = brahmaMuhurtham,
                        accentColor = muhurtham.auspiciousGreen,
                        isAuspicious = true
                    )
                }
            }
        }

        // Right: Inauspicious Timings (Red)
        Card(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = muhurtham.inauspiciousRedBg),
            border = BorderStroke(1.dp, muhurtham.inauspiciousRedBorder)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = muhurtham.inauspiciousRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = if (isTelugu) "అశుభ కాలాలు" else "Inauspicious",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = muhurtham.inauspiciousRed
                        )
                        Text(
                            text = if (isTelugu) "Inauspicious Timings" else "అశుభ కాలాలు",
                            fontFamily = RobotoFontFamily,
                            fontSize = 9.5.sp,
                            color = muhurtham.inauspiciousRed.copy(alpha = 0.85f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                TimingEntryBlock(
                    titlePrimary = if (isTelugu) "రాహు కాలం" else "Rahu Kalam",
                    titleSecondary = if (isTelugu) "Rahu Kalam" else "రాహు కాలం",
                    time = panchang.rahuKalam,
                    accentColor = muhurtham.inauspiciousRed,
                    isAuspicious = false
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    thickness = 0.6.dp,
                    color = muhurtham.inauspiciousRedBorder
                )

                TimingEntryBlock(
                    titlePrimary = if (isTelugu) "యమగండం" else "Yamagandam",
                    titleSecondary = if (isTelugu) "Yamagandam" else "యమగండం",
                    time = panchang.yamagandam,
                    accentColor = muhurtham.inauspiciousRed,
                    isAuspicious = false
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    thickness = 0.6.dp,
                    color = muhurtham.inauspiciousRedBorder
                )

                TimingEntryBlock(
                    titlePrimary = if (isTelugu) "గుళిక కాలం" else "Gulika Kalam",
                    titleSecondary = if (isTelugu) "Gulika Kalam" else "గుళిక కాలం",
                    time = panchang.gulikaKalam,
                    accentColor = muhurtham.inauspiciousRed,
                    isAuspicious = false
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    thickness = 0.6.dp,
                    color = muhurtham.inauspiciousRedBorder
                )

                TimingEntryBlock(
                    titlePrimary = if (isTelugu) "దుర్ముహూర్తం" else "Durmuhurtham",
                    titleSecondary = if (isTelugu) "Durmuhurtham" else "దుర్ముహూర్తం",
                    time = panchang.durmuhurtham,
                    accentColor = muhurtham.inauspiciousRed,
                    isAuspicious = false
                )
            }
        }
    }
}

@Composable
private fun TimingEntryBlock(
    titlePrimary: String,
    titleSecondary: String,
    time: String,
    accentColor: Color,
    isAuspicious: Boolean
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = titlePrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = titleSecondary,
            fontFamily = RobotoFontFamily,
            fontSize = 9.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 12.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = time,
            fontFamily = RobotoFontFamily,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (isAuspicious) MaterialTheme.colorScheme.onSurface else accentColor,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

/** Derives traditional Brahma Muhurtham (96 to 48 minutes before sunrise) safely from sunrise text. */
private fun computeBrahmaMuhurtham(sunriseStr: String): String? {
    return try {
        val cleaned = sunriseStr.trim().uppercase(Locale.ENGLISH)
        val parser = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
        val sunrise = LocalTime.parse(cleaned, parser)
        val start = sunrise.minusMinutes(96)
        val end = sunrise.minusMinutes(48)
        val outFmt = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)
        "${start.format(outFmt)} – ${end.format(outFmt)}"
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun MonthlyPanchangCalendar(
    language: Language,
    city: City,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit
) {
    val muhurtham = MaterialTheme.muhurthamColors
    var currentMonth by remember { mutableStateOf(YearMonth.from(selectedDate)) }
    val daysInMonth = currentMonth.lengthOfMonth()
    val firstDayOfWeek = currentMonth.atDay(1).dayOfWeek.value // 1 (Mon) - 7 (Sun)
    val offset = if (firstDayOfWeek == 7) 0 else firstDayOfWeek

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 8.dp)
            .testTag("panchang_monthly_calendar")
    ) {
        // Month Navigation Pill
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { currentMonth = currentMonth.minusMonths(1) }) {
                    Icon(
                        imageVector = Icons.Default.ChevronLeft,
                        contentDescription = "Previous Month",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                Text(
                    text = currentMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)),
                    fontFamily = RobotoFontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                IconButton(onClick = { currentMonth = currentMonth.plusMonths(1) }) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Next Month",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Weekday header (Sun - Sat)
        val weekdays = if (language == Language.TELUGU) {
            listOf("ఆది", "సోమ", "మంగళ", "బుధ", "గురు", "శుక్ర", "శని")
        } else {
            listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            weekdays.forEachIndexed { idx, wd ->
                Text(
                    text = wd,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (idx == 0) muhurtham.inauspiciousRed else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(7),
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(offset) {
                Box(modifier = Modifier.size(44.dp))
            }

            items(daysInMonth) { index ->
                val day = index + 1
                val cellDate = currentMonth.atDay(day)
                val isSelected = cellDate == selectedDate
                val cityZone = remember(city.id, city.timeZoneId) { city.zoneId() }
                val isToday = cellDate == LocalDate.now(cityZone)

                val pData = remember(cellDate, city, cityZone.id) {
                    PanchangProvider.getPanchangForDate(cellDate, city, cityZone)
                }
                val tithiNum = pData.tithiNumber
                val isPurnima = tithiNum == 15
                val isAmavasya = tithiNum == 30

                Card(
                    modifier = Modifier
                        .height(58.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectDate(cellDate) },
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = when {
                            isSelected -> MaterialTheme.colorScheme.primary
                            isToday -> MaterialTheme.colorScheme.primaryContainer
                            isPurnima -> muhurtham.goldSoftBg
                            isAmavasya -> MaterialTheme.colorScheme.surfaceVariant
                            else -> MaterialTheme.colorScheme.surface
                        }
                    ),
                    border = BorderStroke(
                        width = if (isSelected || isToday) 1.5.dp else 0.6.dp,
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.primary
                            isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            isPurnima -> muhurtham.goldAccent.copy(alpha = 0.6f)
                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = day.toString(),
                                fontFamily = RobotoFontFamily,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                    isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                            if (isPurnima) {
                                Text(text = " 🌕", fontSize = 8.sp)
                            } else if (isAmavasya) {
                                Text(text = " 🌑", fontSize = 8.sp)
                            }
                        }

                        val tithiShortName = PanchangNames.getTithi(tithiNum).nameTe
                            .replace("శుక్ల ", "శు.")
                            .replace("కృష్ణ ", "కృ.")
                            .replace("పూర్ణిమ (పౌర్ణమి)", "పౌర్ణమి")

                        Text(
                            text = if (language == Language.TELUGU) tithiShortName else PanchangNames.getTithi(tithiNum).nameEn.take(6),
                            fontSize = 8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = when {
                                isSelected -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                isToday -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}
