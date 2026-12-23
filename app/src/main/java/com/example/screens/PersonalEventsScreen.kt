package com.example.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Language
import com.example.data.phase4c.EventCategory
import com.example.data.phase4c.EventRecurrencePolicy
import com.example.data.phase4c.FamilyProfile
import com.example.data.phase4c.PersonalEvent
import com.example.data.phase4c.RecurrenceType
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.muhurthamColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val eventDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

@Composable
fun PersonalEventRowCard(
    event: PersonalEvent,
    language: Language,
    linkedProfileName: String?,
    nextDate: LocalDate?,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleEnabled: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("personal_event_card_${event.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (event.enabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = muhurtham.goldSoftBg,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Event,
                            contentDescription = null,
                            tint = muhurtham.goldAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = event.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(event.category.label(language))
                            append(" • ")
                            append(event.recurrenceType.label(language))
                            if (!linkedProfileName.isNullOrBlank()) append(" • $linkedProfileName")
                        },
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = event.enabled,
                    onCheckedChange = { onToggleEnabled() },
                    modifier = Modifier.testTag("personal_event_toggle_${event.id}")
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val dateLabel = nextDate?.format(eventDateFormatter) ?: event.eventDate.format(eventDateFormatter)
                    Text(
                        text = if (isTelugu) "తేదీ: $dateLabel" else "Date: $dateLabel",
                        fontFamily = RobotoFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (event.reminderEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                            contentDescription = null,
                            tint = if (event.reminderEnabled) muhurtham.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        val remText = if (!event.reminderEnabled) {
                            if (isTelugu) "రిమైండర్ ఆఫ్" else "Reminder off"
                        } else if (event.advanceOffsetDays == 0) {
                            if (isTelugu) "అదే రోజు గుర్తు చేస్తుంది" else "Same-day reminder"
                        } else {
                            if (isTelugu) "${event.advanceOffsetDays} రోజుల ముందు" else "${event.advanceOffsetDays} day(s) before"
                        }
                        val remTimeSuffix = event.reminderTime?.let { " @ $it" } ?: " (08:00 default)"
                        val eventTimeSuffix = event.eventTime?.let { if (isTelugu) " • కార్యక్రమం: $it" else " • Event: $it" }.orEmpty()
                        Text(
                            text = (if (event.reminderEnabled) remText + remTimeSuffix else remText) + eventTimeSuffix,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("personal_event_edit_${event.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = if (isTelugu) "సవరించండి" else "Edit event",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("personal_event_delete_${event.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = if (isTelugu) "తొలగించండి" else "Delete event",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PersonalEventsSection(
    language: Language,
    events: List<PersonalEvent>,
    profiles: List<FamilyProfile>,
    onAddClick: () -> Unit,
    onEditClick: (PersonalEvent) -> Unit,
    onDeleteClick: (PersonalEvent) -> Unit,
    onToggleEnabled: (PersonalEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val isTelugu = language == Language.TELUGU
    val profilesById = remember(profiles) { profiles.associateBy { it.id } }
    val today = remember { LocalDate.now() }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isTelugu) "వ్యక్తిగత కార్యక్రమాలు (${events.size})" else "Personal Events (${events.size})",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            OutlinedButton(
                onClick = onAddClick,
                modifier = Modifier.testTag("add_personal_event_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isTelugu) "జోడించు" else "Add Event")
            }
        }

        if (events.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            ) {
                Text(
                    text = if (isTelugu) {
                        "ఇంకా వ్యక్తిగత కార్యక్రమాలు లేవు. పుట్టినరోజులు, వివాహ వార్షికోత్సవాలు లేదా వ్యక్తిగత పూజలను ఇక్కడ జోడించండి."
                    } else {
                        "No personal events yet. Add birthdays, anniversaries, family occasions, or personal pooja reminders."
                    },
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            val sorted = remember(events, today) {
                events.sortedWith(
                    compareBy<PersonalEvent> { !it.enabled }
                        .thenBy { EventRecurrencePolicy.nextOccurrence(it, today) ?: LocalDate.MAX }
                        .thenBy { it.title }
                )
            }
            sorted.forEach { event ->
                PersonalEventRowCard(
                    event = event,
                    language = language,
                    linkedProfileName = event.linkedProfileId?.let { profilesById[it]?.displayName },
                    nextDate = EventRecurrencePolicy.nextOccurrence(event, today),
                    onEdit = { onEditClick(event) },
                    onDelete = { onDeleteClick(event) },
                    onToggleEnabled = { onToggleEnabled(event) }
                )
            }
        }
    }
}

@Composable
fun PersonalEventEditorDialog(
    language: Language,
    initialDate: LocalDate,
    existing: PersonalEvent?,
    profiles: List<FamilyProfile>,
    onDismiss: () -> Unit,
    onSave: (PersonalEvent) -> Unit
) {
    val context = LocalContext.current
    val isTelugu = language == Language.TELUGU

    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var category by remember(existing) { mutableStateOf(existing?.category ?: EventCategory.FAMILY_OCCASION) }
    var linkedProfileId by remember(existing) { mutableStateOf(existing?.linkedProfileId) }
    var eventDate by remember(existing, initialDate) { mutableStateOf(existing?.eventDate ?: initialDate) }
    var eventTime by remember(existing) { mutableStateOf(existing?.eventTime.orEmpty()) }
    var reminderTime by remember(existing) { mutableStateOf(existing?.reminderTime.orEmpty()) }
    var recurrence by remember(existing) { mutableStateOf(existing?.recurrenceType ?: RecurrenceType.ONE_TIME) }
    var reminderEnabled by remember(existing) { mutableStateOf(existing?.reminderEnabled ?: true) }
    var advanceOffsetDays by remember(existing) { mutableIntStateOf(existing?.advanceOffsetDays ?: 0) }
    var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val timeError = eventTime.isNotBlank() && !PersonalEvent.REMINDER_TIME_REGEX.matches(eventTime.trim())
    val reminderTimeError = reminderTime.isNotBlank() && !PersonalEvent.REMINDER_TIME_REGEX.matches(reminderTime.trim())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) {
                    if (isTelugu) "కొత్త కార్యక్రమం" else "Add Personal Event"
                } else {
                    if (isTelugu) "కార్యక్రమం సవరించండి" else "Edit Personal Event"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorText = null
                    },
                    label = { Text(if (isTelugu) "శీర్షిక *" else "Title *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_title_input")
                )

                Text(
                    text = if (isTelugu) "వర్గం" else "Category",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EventCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label(language), fontSize = 12.sp) }
                        )
                    }
                }

                // Date Picker Row
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            DatePickerDialog(
                                context,
                                { _, y, m, d -> eventDate = LocalDate.of(y, m + 1, d) },
                                eventDate.year,
                                eventDate.monthValue - 1,
                                eventDate.dayOfMonth
                            ).show()
                        }
                        .testTag("event_date_picker_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = (if (isTelugu) "తేదీ: " else "Date: ") + eventDate.format(eventDateFormatter),
                            fontFamily = RobotoFontFamily,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                OutlinedTextField(
                    value = eventTime,
                    onValueChange = { eventTime = it },
                    label = {
                        Text(
                            if (isTelugu) "కార్యక్రమ సమయం (ఐచ్ఛికం, HH:mm)"
                            else "Event time (optional display, HH:mm)"
                        )
                    },
                    isError = timeError,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_time_input")
                )

                Text(
                    text = if (isTelugu) "పునరావృతం" else "Recurrence",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RecurrenceType.entries.forEach { r ->
                        FilterChip(
                            selected = recurrence == r,
                            onClick = { recurrence = r },
                            label = { Text(r.label(language), fontSize = 12.sp) }
                        )
                    }
                }
                if (recurrence != RecurrenceType.ONE_TIME) {
                    Text(
                        text = if (isTelugu) {
                            "లీపు సంవత్సరం ఫిబ్రవరి 29 వార్షిక సంఘటనలు సాధారణ సంవత్సరాల్లో ఫిబ్రవరి 28న, 29–31 తేదీ నెలవారీ సంఘటనలు చిన్న నెలల్లో చివరి రోజున చూపబడతాయి. అసలు తేదీ మారదు."
                        } else {
                            "Annual Feb 29 dates appear on Feb 28 in non-leap years; monthly days 29–31 clamp to the month's last day. Original date is preserved."
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (profiles.isNotEmpty()) {
                    Text(
                        text = if (isTelugu) "కుటుంబ సభ్యుడు (ఐచ్ఛికం)" else "Link Family Profile (optional)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = linkedProfileId == null,
                            onClick = { linkedProfileId = null },
                            label = { Text(if (isTelugu) "ఏదీ కాదు" else "None", fontSize = 12.sp) }
                        )
                        profiles.forEach { p ->
                            FilterChip(
                                selected = linkedProfileId == p.id,
                                onClick = { linkedProfileId = p.id },
                                label = { Text(p.displayName, fontSize = 12.sp, maxLines = 1) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isTelugu) "రిమైండర్ ఆన్" else "Enable Reminder",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Switch(
                        checked = reminderEnabled,
                        onCheckedChange = { reminderEnabled = it }
                    )
                }

                if (reminderEnabled) {
                    Text(
                        text = if (isTelugu) "ఎప్పుడు గుర్తు చేయాలి?" else "Remind Advance Offset",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0, 1, 2, 3, 7).forEach { days ->
                            FilterChip(
                                selected = advanceOffsetDays == days,
                                onClick = { advanceOffsetDays = days },
                                label = {
                                    Text(
                                        when (days) {
                                            0 -> if (isTelugu) "అదే రోజు" else "Same day"
                                            1 -> if (isTelugu) "1 రోజు ముందు" else "1 day before"
                                            else -> if (isTelugu) "$days రోజులు ముందు" else "$days days before"
                                        },
                                        fontSize = 11.5.sp
                                    )
                                }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = reminderTime,
                        onValueChange = {
                            reminderTime = it
                            errorText = null
                        },
                        label = {
                            Text(
                                if (isTelugu) "రిమైండర్ సమయం (ఐచ్ఛికం, HH:mm)"
                                else "Reminder time (optional, HH:mm)"
                            )
                        },
                        supportingText = {
                            Text(
                                if (isTelugu) "ఖాళీగా ఉంచితే గ్లోబల్ రిమైండర్ సమయం (డిఫాల్ట్ 08:00) ఉపయోగించబడుతుంది."
                                else "Leave blank to use your global Reminder Center time (default 08:00).",
                                fontSize = 10.5.sp
                            )
                        },
                        isError = reminderTimeError,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("event_reminder_time_input")
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(if (isTelugu) "గమనికలు (ఐచ్ఛికం)" else "Notes (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = if (isTelugu) {
                        "ఈ సమాచారం పూర్తిగా మీ ఫోన్‌లోనే సురక్షితంగా ఉంటుంది; క్లౌడ్ లేదా AIకి పంపబడదు."
                    } else {
                        "Stored locally on this device only. Never uploaded to cloud, analytics, or AI."
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            RoundedCornerShape(8.dp)
                        )
                        .padding(8.dp)
                )

                if (errorText != null) {
                    Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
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
                onClick = {
                    val trimmed = title.trim()
                    if (trimmed.isEmpty()) {
                        errorText = if (isTelugu) "దయచేసి శీర్షిక నమోదు చేయండి." else "Please enter an event title."
                        return@Button
                    }
                    if (timeError || reminderTimeError) {
                        errorText = if (isTelugu) "సమయాన్ని HH:mm (ఉదా. 08:30) ఫార్మాట్‌లో ఇవ్వండి." else "Use HH:mm format (e.g., 08:30)."
                        return@Button
                    }
                    val model = (existing ?: PersonalEvent(title = trimmed, eventDate = eventDate)).copy(
                        title = trimmed,
                        category = category,
                        linkedProfileId = linkedProfileId,
                        eventDate = eventDate,
                        eventTime = eventTime.trim().ifBlank { null },
                        reminderTime = reminderTime.trim().ifBlank { null },
                        recurrenceType = recurrence,
                        reminderEnabled = reminderEnabled,
                        advanceOffsetDays = advanceOffsetDays,
                        notes = notes.trim()
                    )
                    onSave(model)
                },
                modifier = Modifier.testTag("event_save_btn")
            ) {
                Text(if (isTelugu) "సేవ్ చేయండి" else "Save")
            }
        }
    )
}
