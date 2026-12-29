package com.example.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PanchangNames
import com.example.data.festivals.FestivalCalendar
import com.example.data.model.City
import com.example.data.model.FestivalCalendarItem
import com.example.data.model.Language
import com.example.data.model.PanchangData
import com.example.data.phase4c.CalendarPanchangCache
import com.example.data.phase4c.EventRecurrencePolicy
import com.example.data.phase4c.PersonalEvent
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.ShubhodayaSpacing
import com.example.ui.theme.muhurthamColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val fullDateFmt = DateTimeFormatter.ofPattern("EEEE, d MMM yyyy", Locale.ENGLISH)
private val agendaDateFmt = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)

@Composable
fun AdvancedMonthlyCalendarView(
    language: Language,
    city: City,
    selectedDate: LocalDate,
    personalEvents: List<PersonalEvent>,
    calendarCache: CalendarPanchangCache,
    onSelectDate: (LocalDate) -> Unit,
    onOpenDailyView: (LocalDate) -> Unit,
    onAddEvent: (LocalDate) -> Unit,
    onOpenFestival: (FestivalCalendarItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU
    val zoneId = remember(city.id, city.timeZoneId) { city.zoneId() }

    var currentMonth by remember(selectedDate.year, selectedDate.monthValue) {
        mutableStateOf(YearMonth.from(selectedDate))
    }
    var showMonthYearPicker by remember { mutableStateOf(false) }

    // Background cached computation with automatic coroutine cancellation on rapid month/city switch.
    var monthData by remember { mutableStateOf<Map<LocalDate, PanchangData>>(emptyMap()) }
    var monthFestivals by remember { mutableStateOf<Map<LocalDate, List<FestivalCalendarItem>>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(currentMonth, city.id, zoneId.id) {
        isLoading = true
        val (pMap, fMap) = withContext(Dispatchers.Default) {
            val p = buildMap {
                for (d in 1..currentMonth.lengthOfMonth()) {
                    val date = currentMonth.atDay(d)
                    put(date, calendarCache.getOrCompute(date, city, zoneId))
                }
            }
            val f = FestivalCalendar.forYear(context, currentMonth.year, city.latitude, city.longitude)
                .filter { it.date.monthValue == currentMonth.monthValue }
                .groupBy { it.date }
            p to f
        }
        monthData = pMap
        monthFestivals = fMap
        isLoading = false
    }

    val monthPersonalEvents = remember(personalEvents, currentMonth) {
        EventRecurrencePolicy.eventsInMonth(personalEvents, currentMonth)
    }

    val firstDayOfWeek = currentMonth.atDay(1).dayOfWeek.value // 1 (Mon)..7 (Sun)
    val offset = if (firstDayOfWeek == 7) 0 else firstDayOfWeek
    val daysInMonth = currentMonth.lengthOfMonth()
    val midMonthTeluguLabel = monthData[currentMonth.atDay(15)]?.let {
        if (isTelugu) it.maasamTe else it.maasamEn
    } ?: ""

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("panchang_monthly_calendar"),
        contentPadding = PaddingValues(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Month Navigation + Picker + Today
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { currentMonth = currentMonth.minusMonths(1) },
                        modifier = Modifier.testTag("monthly_prev_btn")
                    ) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Previous month", tint = MaterialTheme.colorScheme.primary)
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showMonthYearPicker = true }
                            .padding(vertical = 4.dp)
                            .testTag("monthly_picker_trigger")
                    ) {
                        Text(
                            text = currentMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)),
                            fontFamily = RobotoFontFamily,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (midMonthTeluguLabel.isNotBlank()) {
                            Text(
                                text = midMonthTeluguLabel,
                                fontSize = 11.5.sp,
                                color = muhurtham.goldAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            val today = LocalDate.now(zoneId)
                            currentMonth = YearMonth.from(today)
                            onSelectDate(today)
                        },
                        modifier = Modifier.testTag("monthly_today_btn")
                    ) {
                        Icon(Icons.Default.Today, contentDescription = "Today", tint = MaterialTheme.colorScheme.primary)
                    }

                    IconButton(
                        onClick = { currentMonth = currentMonth.plusMonths(1) },
                        modifier = Modifier.testTag("monthly_next_btn")
                    ) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Next month", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Weekday Headers
        item {
            val weekdays = if (isTelugu) {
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
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (idx == 0) muhurtham.inauspiciousRed else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Grid Rows
        item {
            if (isLoading && monthData.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            } else {
                val totalSlots = offset + daysInMonth
                val rowCount = (totalSlots + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (row in 0 until rowCount) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (col in 0 until 7) {
                                val slot = row * 7 + col
                                val dayNum = slot - offset + 1
                                if (dayNum !in 1..daysInMonth) {
                                    Box(modifier = Modifier.weight(1f).height(58.dp))
                                } else {
                                    val cellDate = currentMonth.atDay(dayNum)
                                    val isSelected = cellDate == selectedDate
                                    val isToday = cellDate == LocalDate.now(zoneId)
                                    val pData = monthData[cellDate]
                                    val hasFestival = monthFestivals[cellDate].orEmpty().any { it.isMajor }
                                    val hasObs = monthFestivals[cellDate].orEmpty().any { !it.isMajor }
                                    val hasPersonal = !monthPersonalEvents[cellDate].isNullOrEmpty()
                                    val tithiNum = pData?.tithiNumber ?: 0
                                    val isPurnima = tithiNum == 15
                                    val isAmavasya = tithiNum == 30

                                    Card(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(58.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onSelectDate(cellDate) }
                                            .testTag("calendar_cell_$cellDate"),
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
                                                isPurnima -> muhurtham.goldAccent.copy(alpha = 0.65f)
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
                                            Text(
                                                text = dayNum.toString(),
                                                fontFamily = RobotoFontFamily,
                                                fontSize = 12.5.sp,
                                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                                color = when {
                                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                                    isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            if (tithiNum in 1..30) {
                                                val shortTithi = if (isTelugu) {
                                                    PanchangNames.getTithi(tithiNum).nameTe
                                                        .replace("శుక్ల ", "శు.")
                                                        .replace("కృష్ణ ", "కృ.")
                                                        .replace("పూర్ణిమ (పౌర్ణమి)", "పౌర్ణమి")
                                                        .replace("అమావాస్య", "అమా.")
                                                } else {
                                                    PanchangNames.getTithi(tithiNum).nameEn.take(6)
                                                }
                                                Text(
                                                    text = shortTithi,
                                                    fontSize = 7.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (hasFestival || hasObs || hasPersonal) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    if (hasFestival) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else muhurtham.goldAccent)
                                                        )
                                                    }
                                                    if (hasObs) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.secondary)
                                                        )
                                                    }
                                                    if (hasPersonal) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else muhurtham.auspiciousGreen)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Indicator Legend
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(muhurtham.goldAccent, if (isTelugu) "పండుగ" else "Festival")
                LegendDot(MaterialTheme.colorScheme.secondary, if (isTelugu) "ఆచరణ" else "Observance")
                LegendDot(muhurtham.auspiciousGreen, if (isTelugu) "వ్యక్తిగత" else "Personal")
            }
        }

        // Selected Date Detail Panel
        item {
            val detailPanchang = monthData[selectedDate] ?: remember(selectedDate, city.id, zoneId.id) {
                calendarCache.getOrCompute(selectedDate, city, zoneId)
            }
            val dayFestivals = monthFestivals[selectedDate].orEmpty()
            val dayEvents = monthPersonalEvents[selectedDate].orEmpty()

            DateDetailPanel(
                language = language,
                city = city,
                zoneId = zoneId,
                date = selectedDate,
                panchang = detailPanchang,
                festivals = dayFestivals,
                personalEvents = dayEvents,
                onOpenDailyView = { onOpenDailyView(selectedDate) },
                onAddEvent = { onAddEvent(selectedDate) },
                onOpenFestival = onOpenFestival
            )
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showMonthYearPicker) {
        MonthYearPickerDialog(
            language = language,
            initial = currentMonth,
            onDismiss = { showMonthYearPicker = false },
            onSelect = { ym ->
                currentMonth = ym
                onSelectDate(ym.atDay(1))
                showMonthYearPicker = false
            }
        )
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = label, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun YearlyCalendarView(
    language: Language,
    city: City,
    selectedYear: Int,
    personalEvents: List<PersonalEvent>,
    onYearChange: (Int) -> Unit,
    onSelectMonth: (YearMonth) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors

    var festivalsByMonth by remember { mutableStateOf<Map<Int, List<FestivalCalendarItem>>>(emptyMap()) }
    LaunchedEffect(selectedYear, city.id) {
        festivalsByMonth = withContext(Dispatchers.Default) {
            FestivalCalendar.forYear(context, selectedYear, city.latitude, city.longitude)
                .groupBy { it.date.monthValue }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 6.dp)
            .testTag("panchang_yearly_calendar")
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { onYearChange(selectedYear - 1) },
                    modifier = Modifier.testTag("yearly_prev_btn")
                ) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Previous year", tint = MaterialTheme.colorScheme.primary)
                }
                Text(
                    text = if (isTelugu) "$selectedYear సంవత్సరం" else "$selectedYear Overview",
                    fontFamily = RobotoFontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = { onYearChange(selectedYear + 1) },
                    modifier = Modifier.testTag("yearly_next_btn")
                ) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "Next year", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(12) { idx ->
                val ym = YearMonth.of(selectedYear, idx + 1)
                val isCurrentMonth = ym == YearMonth.now()
                val festCount = festivalsByMonth[idx + 1].orEmpty().count { it.isMajor }
                val obsCount = festivalsByMonth[idx + 1].orEmpty().count { !it.isMajor }
                val personalCount = remember(personalEvents, ym) {
                    EventRecurrencePolicy.eventsInMonth(personalEvents, ym).values.sumOf { it.size }
                }

                Card(
                    modifier = Modifier
                        .height(104.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectMonth(ym) }
                        .testTag("yearly_month_card_${idx + 1}"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isCurrentMonth) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        width = if (isCurrentMonth) 1.5.dp else 1.dp,
                        color = if (isCurrentMonth) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = ym.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).uppercase(Locale.ENGLISH),
                            fontFamily = RobotoFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isTelugu) "పండుగలు: $festCount" else "Festivals: $festCount",
                                fontSize = 10.5.sp,
                                color = muhurtham.goldAccent,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Text(
                                text = if (isTelugu) "ఆచరణలు: $obsCount" else "Observances: $obsCount",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            if (personalCount > 0) {
                                Text(
                                    text = if (isTelugu) "వ్యక్తిగత: $personalCount" else "Personal: $personalCount",
                                    fontSize = 10.sp,
                                    color = muhurtham.auspiciousGreen,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class AgendaFilter(val labelTe: String, val labelEn: String) {
    ALL("అన్నీ", "All"),
    FESTIVALS("పండుగలు", "Festivals"),
    OBSERVANCES("ఆచరణలు", "Observances"),
    PERSONAL("వ్యక్తిగత", "Personal")
}

private sealed class AgendaEntry(val date: LocalDate) {
    class Festival(val item: FestivalCalendarItem) : AgendaEntry(item.date)
    class Personal(date: LocalDate, val event: PersonalEvent) : AgendaEntry(date)
}

@Composable
fun AgendaCalendarView(
    language: Language,
    city: City,
    personalEvents: List<PersonalEvent>,
    onSelectDate: (LocalDate) -> Unit,
    onAddEvent: (LocalDate) -> Unit,
    onOpenFestival: (FestivalCalendarItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors
    val today = remember { LocalDate.now() }
    var filter by remember { mutableStateOf(AgendaFilter.ALL) }

    var upcomingFests by remember { mutableStateOf<List<FestivalCalendarItem>>(emptyList()) }
    LaunchedEffect(city.id, today) {
        upcomingFests = withContext(Dispatchers.Default) {
            val end = today.plusDays(120)
            FestivalCalendar.upcoming(context, today, city.latitude, city.longitude)
                .filter { !it.date.isAfter(end) }
        }
    }

    val agendaItems = remember(upcomingFests, personalEvents, filter, today) {
        val list = mutableListOf<AgendaEntry>()
        if (filter == AgendaFilter.ALL || filter == AgendaFilter.FESTIVALS) {
            upcomingFests.filter { it.isMajor }.forEach { list.add(AgendaEntry.Festival(it)) }
        }
        if (filter == AgendaFilter.ALL || filter == AgendaFilter.OBSERVANCES) {
            upcomingFests.filter { !it.isMajor }.forEach { list.add(AgendaEntry.Festival(it)) }
        }
        if (filter == AgendaFilter.ALL || filter == AgendaFilter.PERSONAL) {
            EventRecurrencePolicy.upcomingInRange(personalEvents, today, 120)
                .forEach { (d, ev) -> list.add(AgendaEntry.Personal(d, ev)) }
        }
        list.sortedBy { it.date }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("panchang_agenda_view")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AgendaFilter.entries.forEach { f ->
                FilterChip(
                    selected = filter == f,
                    onClick = { filter = f },
                    label = { Text(if (isTelugu) f.labelTe else f.labelEn, fontSize = 12.sp) },
                    modifier = Modifier.testTag("agenda_filter_${f.name}")
                )
            }
        }

        if (agendaItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Event, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
                    Text(
                        text = if (isTelugu) "ఈ విభాగంలో రాబోయే కార్యక్రమాలు లేవు." else "No upcoming items for this filter in the next 120 days.",
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                    OutlinedButton(onClick = { onAddEvent(today) }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isTelugu) "వ్యక్తిగత కార్యక్రమం జోడించు" else "Add Personal Event")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(agendaItems) { entry ->
                    when (entry) {
                        is AgendaEntry.Festival -> {
                            val item = entry.item
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenFestival(item) },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(
                                    1.dp,
                                    if (item.isMajor) muhurtham.goldAccent.copy(alpha = 0.5f)
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isTelugu) item.nameTe else item.nameEn,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = item.date.format(agendaDateFmt) + " • " + (if (isTelugu) item.tithiTe else item.tithiEn),
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (item.isMajor) muhurtham.goldSoftBg else MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = if (item.isMajor) (if (isTelugu) "పండుగ" else "Festival") else (if (isTelugu) "ఆచరణ" else "Observance"),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (item.isMajor) muhurtham.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        is AgendaEntry.Personal -> {
                            val ev = entry.event
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectDate(entry.date) },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, muhurtham.auspiciousGreenBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ev.title,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = entry.date.format(agendaDateFmt) + " • " + ev.category.label(language),
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = muhurtham.auspiciousGreenBg
                                    ) {
                                        Text(
                                            text = if (isTelugu) "వ్యక్తిగత" else "Personal",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = muhurtham.auspiciousGreen,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
fun DateDetailPanel(
    language: Language,
    city: City,
    zoneId: ZoneId,
    date: LocalDate,
    panchang: PanchangData,
    festivals: List<FestivalCalendarItem>,
    personalEvents: List<PersonalEvent>,
    onOpenDailyView: () -> Unit,
    onAddEvent: () -> Unit,
    onOpenFestival: (FestivalCalendarItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("calendar_date_detail_panel"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = date.format(fullDateFmt),
                        fontFamily = RobotoFontFamily,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isTelugu) "${panchang.maasamTe} • ${panchang.pakshamTe}" else "${panchang.maasamEn} • ${panchang.pakshamEn}",
                        fontSize = 12.sp,
                        color = muhurtham.goldAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                OutlinedButton(
                    onClick = onAddEvent,
                    modifier = Modifier.testTag("date_detail_add_event_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isTelugu) "కార్యక్రమం" else "Add Event", fontSize = 12.sp)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${if (isTelugu) city.nameTe else city.nameEn} • ${zoneId.id}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

            DetailLine(
                if (isTelugu) "తిథి" else "Tithi",
                if (isTelugu) "${panchang.tithiTe} (${panchang.tithiEndTimeTe})" else "${panchang.tithiEn} (${panchang.tithiEndTimeEn})"
            )
            DetailLine(
                if (isTelugu) "నక్షత్రం" else "Nakshatra",
                if (isTelugu) "${panchang.nakshatramTe} (${panchang.nakshatraEndTimeTe})" else "${panchang.nakshatramEn} (${panchang.nakshatraEndTimeEn})"
            )
            DetailLine(
                if (isTelugu) "సూర్యోదయం / సూర్యాస్తమయం" else "Sunrise / Sunset",
                "${panchang.sunrise} / ${panchang.sunset}"
            )
            DetailLine(
                if (isTelugu) "రాహు / యమగండం / గుళిక" else "Rahu / Yamagandam / Gulika",
                "${panchang.rahuKalam} • ${panchang.yamagandam} • ${panchang.gulikaKalam}"
            )

            // Cross-midnight note transparency
            val crossesMidnight = panchang.tithiEndTimeEn.contains("AM", ignoreCase = true) ||
                panchang.nakshatraEndTimeEn.contains("AM", ignoreCase = true)
            if (crossesMidnight) {
                Text(
                    text = if (isTelugu) {
                        "గమనిక: కొన్ని తిథి/నక్షత్ర సమయాలు అర్ధరాత్రి దాటి (తెల్లవారుజాము వరకు) కొనసాగవచ్చు."
                    } else {
                        "Note: Early-morning AM end times may cross past midnight relative to the sunrise day."
                    },
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Honest unsupported-data disclosure for Varjyam
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isTelugu) {
                        "గమనిక: ప్రస్తుత ఖగోళ ఇంజిన్ వర్జ్యం సమయాన్ని లెక్కించదు."
                    } else {
                        "Varjyam is not calculated by the current astronomy engine."
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (festivals.isNotEmpty()) {
                Text(
                    text = if (isTelugu) "ఈ రోజు పండుగలు / ఆచరణలు" else "Festivals & Observances",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = muhurtham.goldAccent
                )
                festivals.forEach { f ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = muhurtham.goldSoftBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenFestival(f) }
                    ) {
                        Text(
                            text = if (isTelugu) "• ${f.nameTe}" else "• ${f.nameEn}",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (personalEvents.isNotEmpty()) {
                Text(
                    text = if (isTelugu) "వ్యక్తిగత కార్యక్రమాలు" else "Personal Events",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = muhurtham.auspiciousGreen
                )
                personalEvents.forEach { ev ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = muhurtham.auspiciousGreenBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "• ${ev.title} (${ev.category.label(language)})",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Button(
                onClick = onOpenDailyView,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("date_detail_open_daily_btn")
            ) {
                Text(if (isTelugu) "పూర్తి నిత్య పంచాంగం చూడండి" else "Open Full Daily Panchangam")
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun MonthYearPickerDialog(
    language: Language,
    initial: YearMonth,
    onDismiss: () -> Unit,
    onSelect: (YearMonth) -> Unit
) {
    val isTelugu = language == Language.TELUGU
    var year by remember { mutableIntStateOf(initial.year) }
    var month by remember { mutableIntStateOf(initial.monthValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isTelugu) "నెల & సంవత్సరం ఎంచుకోండి" else "Select Month & Year", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { year-- }) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Previous year")
                    }
                    Text(
                        text = year.toString(),
                        fontFamily = RobotoFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { year++ }) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Next year")
                    }
                }
                for (r in 0 until 4) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (c in 0 until 3) {
                            val m = r * 3 + c + 1
                            val label = Month.of(m).getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                            FilterChip(
                                selected = month == m,
                                onClick = { month = m },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isTelugu) "రద్దు" else "Cancel")
            }
        },
        confirmButton = {
            Button(
                onClick = { onSelect(YearMonth.of(year, month)) },
                modifier = Modifier.testTag("month_year_picker_apply_btn")
            ) {
                Text(if (isTelugu) "చూపించు" else "Go")
            }
        }
    )
}
