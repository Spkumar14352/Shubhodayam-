package com.example.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.devotional.DevotionalCatalog
import com.example.data.model.City
import com.example.data.model.FestivalCalendarItem
import com.example.data.model.Language
import com.example.data.pooja.FestivalCompanionCatalog
import com.example.data.pooja.PoojaCatalog
import com.example.data.repository.Phase4BReminderPreferences
import com.example.data.repository.PoojaCompanionState
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.ShubhodayaSpacing
import com.example.ui.theme.muhurthamColors

/**
 * Enriched Festival Companion Detail screen displaying dates strictly calculated
 * by the existing [com.example.data.festivals.FestivalCalendar] engine for the selected city.
 */
@Composable
fun FestivalDetailScreen(
    festival: FestivalCalendarItem,
    city: City,
    language: Language,
    companionState: PoojaCompanionState,
    onToggleFavorite: () -> Unit,
    onToggleChecklistItem: (String, String) -> Unit,
    onUpdateReminders: (Phase4BReminderPreferences) -> Unit,
    onOpenPooja: (String) -> Unit,
    onOpenDevotional: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors
    val meta = FestivalCompanionCatalog.getForBaseId(festival.baseId)
    val checklistKey = "fest_${festival.baseId}"
    val checkedIds = companionState.checkedFor(checklistKey)
    val isFavorite = festival.baseId in companionState.favoriteFestivalIds

    val shareText = buildString {
        appendLine(if (isTelugu) festival.nameTe else festival.nameEn)
        appendLine("${festival.dateString} • ${if (isTelugu) festival.tithiTe else festival.tithiEn} (${if (isTelugu) city.nameTe else city.nameEn})")
        appendLine()
        appendLine(if (isTelugu) festival.descriptionTe else festival.descriptionEn)
        if (meta != null) {
            appendLine()
            appendLine(if (isTelugu) meta.regionalVariationsTe else meta.regionalVariationsEn)
        }
        appendLine()
        append("- Shubhodayam")
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("festival_detail_screen")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("festival_detail_back_btn")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isTelugu) "వెనుకకు" else "Back", tint = MaterialTheme.colorScheme.primary)
            }
            Text(
                text = if (isTelugu) festival.nameTe else festival.nameEn,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onToggleFavorite, modifier = Modifier.testTag("festival_detail_fav_btn")) {
                Icon(
                    if (isFavorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = if (isTelugu) "ఇష్టమైన పండుగ" else "Favorite festival",
                    tint = if (isFavorite) muhurtham.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    runCatching { context.startActivity(Intent.createChooser(intent, null)) }
                },
                modifier = Modifier.testTag("festival_detail_share_btn")
            ) {
                Icon(Icons.Default.Share, contentDescription = if (isTelugu) "షేర్ చేయండి" else "Share festival", tint = MaterialTheme.colorScheme.primary)
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Calculated Date & Panchangam Summary
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${festival.dateString} • ${if (isTelugu) city.nameTe else city.nameEn}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = muhurtham.goldAccent
                        )
                        Text(
                            text = if (isTelugu) festival.tithiTe else festival.tithiEn,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (isTelugu) festival.descriptionTe else festival.descriptionEn,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp
                        )
                        if (festival.isVerified) {
                            Surface(shape = RoundedCornerShape(6.dp), color = muhurtham.auspiciousGreenBg) {
                                Text(
                                    text = if (isTelugu) "✓ ధృవీకరించబడిన తేదీ" else "✓ Verified override date",
                                    fontSize = 10.5.sp,
                                    color = muhurtham.auspiciousGreen,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Regional Variations
            if (meta != null) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = muhurtham.softMintBg)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (isTelugu) "ప్రాంతీయ & ఆచరణ భేదాలు" else "Regional Observance Variations",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (isTelugu) meta.regionalVariationsTe else meta.regionalVariationsEn,
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }
            }

            // Opt-in Festival Reminders
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (isTelugu) "2 రోజుల ముందు సన్నాహ రిమైండర్" else "Preparation Reminder (2 days before)",
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = companionState.reminders.festivalPrepReminderEnabled,
                                onCheckedChange = { onUpdateReminders(companionState.reminders.copy(festivalPrepReminderEnabled = it)) },
                                modifier = Modifier.testTag("fest_prep_reminder_switch")
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (isTelugu) "పండుగ రోజు రిమైండర్" else "Festival-day Reminder",
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = companionState.reminders.festivalDayReminderEnabled,
                                onCheckedChange = { onUpdateReminders(companionState.reminders.copy(festivalDayReminderEnabled = it)) },
                                modifier = Modifier.testTag("fest_day_reminder_switch")
                            )
                        }
                    }
                }
            }

            // Preparation Checklist
            if (meta != null && meta.preparationChecklist.isNotEmpty()) {
                item {
                    Text(
                        text = if (isTelugu) "సన్నాహక సామగ్రి జాబితా" else "Preparation Checklist",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(meta.preparationChecklist, key = { it.id }) { item ->
                    val checked = item.id in checkedIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleChecklistItem(checklistKey, item.id) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = checked, onCheckedChange = { onToggleChecklistItem(checklistKey, item.id) })
                        Text(
                            text = item.bilingualLabel(),
                            fontSize = 13.5.sp,
                            textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                        )
                    }
                }
            }

            // Linked Pooja & Devotional Content
            if (meta?.linkedPoojaId != null) {
                PoojaCatalog.getById(meta.linkedPoojaId)?.let { pooja ->
                    item {
                        Button(
                            onClick = { onOpenPooja(pooja.id) },
                            modifier = Modifier.fillMaxWidth().testTag("festival_open_pooja_btn")
                        ) {
                            Text(if (isTelugu) "${pooja.titleTe} విధానం చూడండి" else "Open ${pooja.titleEn} Guide")
                        }
                    }
                }
            }

            if (meta != null && meta.linkedDevotionalIds.isNotEmpty()) {
                item {
                    Text(
                        text = if (isTelugu) "సంబంధిత శ్లోకాలు" else "Related Prayers",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(meta.linkedDevotionalIds, key = { it }) { dId ->
                    val dev = DevotionalCatalog.getById(dId) ?: return@items
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenDevotional(dev.id) },
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(dev.title(language), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isTelugu) "చదవండి" else "Read", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Source: ${meta?.sourceReference ?: "data/festivalRules.ts (calculated via FestivalCalendar)"}",
                    fontFamily = RobotoFontFamily,
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
