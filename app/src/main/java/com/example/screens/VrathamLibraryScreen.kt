package com.example.screens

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
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.devotional.DevotionalCatalog
import com.example.data.model.Language
import com.example.data.pooja.VrathamCatalog
import com.example.data.pooja.VrathamEntry
import com.example.data.repository.Phase4BReminderPreferences
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.ShubhodayaSpacing
import com.example.ui.theme.muhurthamColors

/**
 * Offline informational library of traditional Telugu Vrathams & cultural observances.
 * Presents traditions as cultural/spiritual info with explicit non-medical wellness disclaimers.
 */
@Composable
fun VrathamLibraryScreen(
    language: Language,
    reminders: Phase4BReminderPreferences,
    onUpdateReminders: (Phase4BReminderPreferences) -> Unit,
    onOpenPooja: (String) -> Unit,
    onOpenDevotional: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors
    var expandedId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("vratham_library_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("vratham_back_btn")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isTelugu) "వెనుకకు" else "Back", tint = MaterialTheme.colorScheme.primary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isTelugu) "వ్రతాలు & సాంస్కృతిక ఆచరణలు" else "Vrathams & Observances",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (isTelugu) "సాంస్కృతిక & ఆధ్యాత్మిక సమాచారం మాత్రమే" else "Cultural & spiritual info (not medical advice)",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Opt-in cultural observance reminder
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = muhurtham.goldAccent)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isTelugu) "ఏకాదశి, పౌర్ణమి రిమైండర్" else "Observance Reminders (Opt-in)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isTelugu) "ఏకాదశి, పౌర్ణమి, అమావాస్య, సంకష్టహర చతుర్థి" else "Ekadashi, Purnima, Amavasya, Sankashti",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = reminders.observanceReminderEnabled,
                            onCheckedChange = { onUpdateReminders(reminders.copy(observanceReminderEnabled = it)) },
                            modifier = Modifier.testTag("vratham_reminder_switch")
                        )
                    }
                }
            }

            // Explicit cultural/health disclaimer banner
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = muhurtham.goldSoftBg,
                    border = BorderStroke(0.8.dp, muhurtham.goldAccent.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = if (isTelugu) VrathamEntry.DEFAULT_WELLNESS_NOTE_TE else VrathamEntry.DEFAULT_WELLNESS_NOTE_EN,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            items(VrathamCatalog.entries, key = { it.id }) { item ->
                val isExpanded = expandedId == item.id
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandedId = if (isExpanded) null else item.id }
                        .testTag("vratham_card_${item.id}"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title(language), fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text(item.deityLabel(language), fontSize = 11.5.sp, color = muhurtham.goldAccent, fontWeight = FontWeight.Medium)
                            }
                            Text(if (isExpanded) "▲" else "▼", color = MaterialTheme.colorScheme.primary)
                        }
                        Text(item.purpose(language), fontSize = 13.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurface)

                        if (isExpanded) {
                            Text(
                                text = if (isTelugu) "సాంస్కృతిక ప్రాముఖ్యత" else "Cultural Significance",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(item.culturalSignificance(language), fontSize = 12.5.sp, lineHeight = 18.sp)

                            Text(
                                text = if (isTelugu) "సాధారణ ఆచరణ" else "Typical Observance",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(item.observanceInfo(language), fontSize = 12.5.sp, lineHeight = 18.sp)

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item.linkedPoojaId?.let { poojaId ->
                                    Button(onClick = { onOpenPooja(poojaId) }) {
                                        Text(if (isTelugu) "పూజా విధానం" else "Open Pooja", fontSize = 12.sp)
                                    }
                                }
                                item.linkedDevotionalIds.firstOrNull()?.let { devId ->
                                    DevotionalCatalog.getById(devId)?.let { dev ->
                                        Button(onClick = { onOpenDevotional(dev.id) }) {
                                            Text(if (isTelugu) "శ్లోకం చదవండి" else "Read Prayer", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                            Text(
                                text = "Source: ${item.sourceAttribution}",
                                fontFamily = RobotoFontFamily,
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
