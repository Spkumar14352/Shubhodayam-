package com.example.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import com.example.data.model.Language
import com.example.data.phase4c.EventRecurrencePolicy
import com.example.data.phase4c.NotificationDeliveryStatus
import com.example.data.phase4c.PersonalEvent
import com.example.data.pooja.FestivalCompanionCatalog
import com.example.data.repository.Phase4BReminderPreferences
import com.example.data.repository.ReminderCenterState
import com.example.data.repository.UserPreferences
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.ShubhodayaSpacing
import com.example.ui.theme.muhurthamColors
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

private val remDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

@Composable
fun ReminderCenterScreen(
    language: Language,
    userPreferences: UserPreferences,
    phase4BReminders: Phase4BReminderPreferences,
    reminderCenter: ReminderCenterState,
    personalEvents: List<PersonalEvent>,
    onBack: () -> Unit,
    onSetGlobalNotifications: (Boolean) -> Unit,
    onSetMorningEnabled: (Boolean) -> Unit,
    onSetRahuEnabled: (Boolean) -> Unit,
    onSetFestivalEveEnabled: (Boolean) -> Unit,
    onUpdatePhase4BReminders: (Phase4BReminderPreferences) -> Unit,
    onSetPersonalEventRemindersEnabled: (Boolean) -> Unit,
    onSetShowUpcomingEventOnWidget: (Boolean) -> Unit,
    onToggleFestivalSubscription: (String) -> Unit,
    onTriggerTestNotification: (String) -> Boolean,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors
    val osAllowed = remember { NotificationManagerCompat.from(context).areNotificationsEnabled() }
    val today = remember { LocalDate.now() }
    val upcomingEvents = remember(personalEvents, today) {
        EventRecurrencePolicy.upcomingInRange(personalEvents.filter { it.reminderEnabled }, today, 60).take(8)
    }
    val timeFmt = remember { SimpleDateFormat("d MMM, HH:mm", Locale.ENGLISH) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("reminder_center_screen")
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("reminders_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = if (isTelugu) "వెనక్కి" else "Back"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isTelugu) "స్మార్ట్ రిమైండర్ కేంద్రం" else "Smart Reminder Center",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isTelugu) "పంచాంగం, పూజలు, పండుగలు & వ్యక్తిగత కార్యక్రమాలు" else "Panchangam, pooja, festivals & personal events",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. OS Permission Status + Shortcut to Android Notification Settings
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (osAllowed) muhurtham.auspiciousGreenBg else muhurtham.inauspiciousRedBg
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (osAllowed) muhurtham.auspiciousGreenBorder else muhurtham.inauspiciousRed
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (osAllowed) Icons.Default.CheckCircle else Icons.Default.NotificationsOff,
                                contentDescription = null,
                                tint = if (osAllowed) muhurtham.auspiciousGreen else muhurtham.inauspiciousRed,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (osAllowed) {
                                    if (isTelugu) "సిస్టమ్ నోటిఫికేషన్లు అనుమతించబడ్డాయి" else "System notifications allowed"
                                } else {
                                    if (isTelugu) "సిస్టమ్ నోటిఫికేషన్లు నిలిపివేయబడ్డాయి" else "System notifications blocked"
                                },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (osAllowed) muhurtham.auspiciousGreen else muhurtham.inauspiciousRed
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                } else {
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                    }
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.testTag("open_system_notification_settings_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isTelugu) "Android నోటిఫికేషన్ సెట్టింగ్స్" else "Open Notification Settings")
                        }
                    }
                }
            }

            // 2. Battery Optimization Transparency Note (zero exact-alarm permissions)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = muhurtham.goldSoftBg)
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Default.BatteryAlert,
                            contentDescription = null,
                            tint = muhurtham.goldAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isTelugu) {
                                "ఖచ్చితమైన అలారం అనుమతులు లేకుండా బ్యాటరీ-సేవ్ WorkManager ఉపయోగిస్తాము. కొన్ని ఫోన్లలో బ్యాటరీ ఆదా మోడ్ వల్ల రిమైండర్లు కొద్దిగా ఆలస్యంగా రావచ్చు."
                            } else {
                                "Uses battery-friendly WorkManager with zero exact-alarm permissions. OS battery restrictions or Doze mode may delay delivery slightly."
                            },
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // 3. Master + Core Reminders
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isTelugu) "ప్రధాన రిమైండర్లు" else "Core Reminders",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        ReminderToggleRow(
                            label = if (isTelugu) "అన్ని నోటిఫికేషన్లు (మాస్టర్)" else "Master Notifications Toggle",
                            subtitle = if (isTelugu) "యాప్ రిమైండర్లు అన్నింటినీ నియంత్రిస్తుంది" else "Controls all scheduled reminders",
                            checked = userPreferences.notificationsEnabled,
                            onCheckedChange = onSetGlobalNotifications,
                            testTag = "rem_master_switch"
                        )
                        HorizontalDivider()
                        ReminderToggleRow(
                            label = if (isTelugu) "ఉదయం పంచాంగం (${userPreferences.morningNotificationTime})" else "Daily Morning Panchangam (${userPreferences.morningNotificationTime})",
                            subtitle = if (isTelugu) "తిథి, నక్షత్రం & రాశి సారాంశం" else "Tithi, Nakshatra & Rasi summary",
                            checked = userPreferences.morningNotificationEnabled,
                            enabled = userPreferences.notificationsEnabled,
                            onCheckedChange = onSetMorningEnabled,
                            testTag = "rem_morning_switch"
                        )
                        ReminderToggleRow(
                            label = if (isTelugu) "రాహుకాలం హెచ్చరిక" else "Rahu Kalam Alert",
                            subtitle = if (isTelugu) "ప్రారంభానికి 15 నిమిషాల ముందు" else "15 minutes before start",
                            checked = userPreferences.rahuKalamReminderEnabled,
                            enabled = userPreferences.notificationsEnabled,
                            onCheckedChange = onSetRahuEnabled,
                            testTag = "rem_rahu_switch"
                        )
                        ReminderToggleRow(
                            label = if (isTelugu) "పండుగ ముందు రోజు (18:30)" else "Festival Eve Reminder (18:30)",
                            subtitle = if (isTelugu) "ముఖ్య పండుగలకు ముందు రోజు సాయంత్రం" else "Evening before major festivals",
                            checked = userPreferences.festivalReminderEnabled,
                            enabled = userPreferences.notificationsEnabled,
                            onCheckedChange = onSetFestivalEveEnabled,
                            testTag = "rem_fest_eve_switch"
                        )
                    }
                }
            }

            // 4. Phase 4B Spiritual & Phase 4C Personal Event Reminders
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isTelugu) "పూజ & వ్యక్తిగత రిమైండర్లు" else "Spiritual & Personal Reminders",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        ReminderToggleRow(
                            label = if (isTelugu) "నిత్య పూజా స్మరణ (${phase4BReminders.dailyPrayerTime})" else "Daily Prayer Reminder (${phase4BReminders.dailyPrayerTime})",
                            subtitle = null,
                            checked = phase4BReminders.dailyPrayerReminderEnabled,
                            enabled = userPreferences.notificationsEnabled,
                            onCheckedChange = {
                                onUpdatePhase4BReminders(phase4BReminders.copy(dailyPrayerReminderEnabled = it))
                            },
                            testTag = "rem_daily_prayer_switch"
                        )
                        ReminderToggleRow(
                            label = if (isTelugu) "పండుగ సన్నాహం (2 రోజుల ముందు)" else "Festival Prep (2 days ahead)",
                            subtitle = null,
                            checked = phase4BReminders.festivalPrepReminderEnabled,
                            enabled = userPreferences.notificationsEnabled,
                            onCheckedChange = {
                                onUpdatePhase4BReminders(phase4BReminders.copy(festivalPrepReminderEnabled = it))
                            },
                            testTag = "rem_fest_prep_switch"
                        )
                        ReminderToggleRow(
                            label = if (isTelugu) "పండుగ రోజు స్మరణ" else "Festival Day Reminder",
                            subtitle = null,
                            checked = phase4BReminders.festivalDayReminderEnabled,
                            enabled = userPreferences.notificationsEnabled,
                            onCheckedChange = {
                                onUpdatePhase4BReminders(phase4BReminders.copy(festivalDayReminderEnabled = it))
                            },
                            testTag = "rem_fest_day_switch"
                        )
                        ReminderToggleRow(
                            label = if (isTelugu) "ఏకాదశి / పౌర్ణమి / అమావాస్య / సంకష్టి" else "Monthly Observances",
                            subtitle = null,
                            checked = phase4BReminders.observanceReminderEnabled,
                            enabled = userPreferences.notificationsEnabled,
                            onCheckedChange = {
                                onUpdatePhase4BReminders(phase4BReminders.copy(observanceReminderEnabled = it))
                            },
                            testTag = "rem_observance_switch"
                        )
                        HorizontalDivider()
                        ReminderToggleRow(
                            label = if (isTelugu) "వ్యక్తిగత కార్యక్రమాలు (డిఫాల్ట్ ${reminderCenter.personalEventReminderTime})" else "Personal Events (default ${reminderCenter.personalEventReminderTime})",
                            subtitle = if (isTelugu) "ప్రత్యేక రిమైండర్ సమయం లేకపోతే ఈ సమయాన్ని ఉపయోగిస్తుంది" else "Used when an event has no custom reminder time",
                            checked = reminderCenter.personalEventRemindersEnabled,
                            enabled = userPreferences.notificationsEnabled,
                            onCheckedChange = onSetPersonalEventRemindersEnabled,
                            testTag = "rem_personal_events_switch"
                        )
                        ReminderToggleRow(
                            label = if (isTelugu) "విడ్జెట్‌లో తదుపరి కార్యక్రమం చూపించు" else "Show Upcoming Event on Widget",
                            subtitle = if (isTelugu) "గోప్యత కోసం డిఫాల్ట్‌గా ఆఫ్‌లో ఉంటుంది" else "Off by default for home-screen privacy",
                            checked = reminderCenter.showUpcomingEventOnWidget,
                            onCheckedChange = onSetShowUpcomingEventOnWidget,
                            leadingIcon = Icons.Default.VisibilityOff,
                            testTag = "rem_widget_privacy_switch"
                        )
                    }
                }
            }

            // 5. Test Notification Buttons
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isTelugu) "నోటిఫికేషన్ పరీక్షించండి" else "Test Reminders",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onTriggerTestNotification("MORNING") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("test_notif_morning_btn")
                            ) {
                                Text(if (isTelugu) "ఉదయం" else "Morning", maxLines = 1, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { onTriggerTestNotification("RAHU") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("test_notif_rahu_btn")
                            ) {
                                Text(if (isTelugu) "రాహుకాలం" else "Rahu", maxLines = 1, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { onTriggerTestNotification("FESTIVAL") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("test_notif_festival_btn")
                            ) {
                                Text(if (isTelugu) "పండుగ" else "Festival", maxLines = 1, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // 6. Individual Festival Subscriptions
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isTelugu) "ప్రత్యేక పండుగ రిమైండర్లు (${reminderCenter.subscribedFestivalBaseIds.size})" else "Individual Festival Subscriptions (${reminderCenter.subscribedFestivalBaseIds.size})",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isTelugu) "మీరు ఎంచుకున్న పండుగలకు మాత్రమే ప్రత్యేక స్మరణ అందుతుంది." else "Subscribe to specific festivals for dedicated alerts.",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        FestivalCompanionCatalog.entries.forEach { fest ->
                            val isSub = fest.baseId in reminderCenter.subscribedFestivalBaseIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isTelugu) fest.titleTe else fest.titleEn,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Switch(
                                    checked = isSub,
                                    onCheckedChange = { onToggleFestivalSubscription(fest.baseId) },
                                    modifier = Modifier.testTag("fest_sub_${fest.baseId}")
                                )
                            }
                        }
                    }
                }
            }

            // 7. Upcoming Personal Reminders Preview
            if (upcomingEvents.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = muhurtham.goldAccent, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isTelugu) "రాబోయే వ్యక్తిగత రిమైండర్లు" else "Upcoming Personal Reminders",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            upcomingEvents.forEach { (date, ev) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = ev.title,
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = date.format(remDateFormatter),
                                        fontFamily = RobotoFontFamily,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 8. Honest Delivery History Log
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isTelugu) "నోటిఫికేషన్ చరిత్ర (${reminderCenter.executionHistory.size})" else "Delivery History (${reminderCenter.executionHistory.size})",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (reminderCenter.executionHistory.isNotEmpty()) {
                        TextButton(onClick = onClearHistory) {
                            Text(if (isTelugu) "క్లియర్" else "Clear")
                        }
                    }
                }
            }

            if (reminderCenter.executionHistory.isEmpty()) {
                item {
                    Text(
                        text = if (isTelugu) "ఇంకా రిమైండర్ డెలివరీ చరిత్ర లేదు." else "No reminder delivery logs recorded yet.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(reminderCenter.executionHistory, key = { it.id }) { rec ->
                    val statusColor = when (rec.status) {
                        NotificationDeliveryStatus.POSTED -> muhurtham.auspiciousGreen
                        NotificationDeliveryStatus.SKIPPED_PERMISSION,
                        NotificationDeliveryStatus.ERROR -> muhurtham.inauspiciousRed
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${rec.type} • ${rec.targetDate}",
                                    fontFamily = RobotoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (rec.summary.isNotBlank()) {
                                    Text(
                                        text = rec.summary,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = rec.status.label(language),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor
                                )
                                Text(
                                    text = timeFmt.format(Date(rec.timestampMs)),
                                    fontFamily = RobotoFontFamily,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ReminderToggleRow(
    label: String,
    subtitle: String?,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
