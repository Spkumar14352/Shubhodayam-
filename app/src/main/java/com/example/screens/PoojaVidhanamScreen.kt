package com.example.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Language
import com.example.data.pooja.PoojaCatalog
import com.example.data.pooja.PoojaCategory
import com.example.data.pooja.PoojaEntry
import com.example.data.pooja.PoojaGuideCompleteness
import com.example.data.repository.Phase4BReminderPreferences
import com.example.data.repository.PoojaCompanionState
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.ShubhodayaSpacing
import com.example.ui.theme.muhurthamColors

private enum class PoojaListTab { ALL, FAVORITES, RECENT }

@Composable
fun PoojaVidhanamScreen(
    language: Language,
    companionState: PoojaCompanionState,
    selectedPoojaId: String?,
    startInGuidedMode: Boolean,
    onSelectPooja: (String, Boolean) -> Unit,
    onClosePooja: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleSamagri: (String, String) -> Unit,
    onSetAllSamagri: (String, List<String>, Boolean) -> Unit,
    onAddCustomSamagri: (String, String, List<com.example.data.pooja.SamagriItem>) -> Boolean,
    onRemoveCustomSamagri: (String, String) -> Unit,
    onResetChecklist: (String) -> Unit,
    onUpdateSession: (String, Int, Set<Int>, Boolean) -> Unit,
    onClearSession: () -> Unit,
    onTextSizeChange: (Float) -> Unit,
    onReadingModeChange: (Boolean) -> Unit,
    onUpdateReminders: (Phase4BReminderPreferences) -> Unit,
    onOpenDevotionalEntry: (String) -> Unit,
    onOpenVrathams: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedEntry = remember(selectedPoojaId) {
        selectedPoojaId?.let { PoojaCatalog.getById(it) }
    }
    if (selectedEntry != null) {
        PoojaDetailScreen(
            entry = selectedEntry,
            language = language,
            companionState = companionState,
            startInGuidedMode = startInGuidedMode,
            onToggleFavorite = { onToggleFavorite(selectedEntry.id) },
            onToggleSamagri = { itemId -> onToggleSamagri(selectedEntry.id, itemId) },
            onSetAllSamagri = { ids, checked -> onSetAllSamagri(selectedEntry.id, ids, checked) },
            onAddCustomSamagri = { name -> onAddCustomSamagri(selectedEntry.id, name, selectedEntry.materials) },
            onRemoveCustomSamagri = { itemId -> onRemoveCustomSamagri(selectedEntry.id, itemId) },
            onResetChecklist = { onResetChecklist(selectedEntry.id) },
            onUpdateSession = { idx, completed, awake -> onUpdateSession(selectedEntry.id, idx, completed, awake) },
            onClearSession = onClearSession,
            onTextSizeChange = onTextSizeChange,
            onReadingModeChange = onReadingModeChange,
            onOpenDevotionalEntry = onOpenDevotionalEntry,
            onBack = onClosePooja,
            modifier = modifier
        )
        return
    }

    BackHandler { onBack() }

    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(PoojaListTab.ALL) }
    var selectedCategory by remember { mutableStateOf<PoojaCategory?>(null) }

    val filtered = remember(query, tab, selectedCategory, companionState.favoritePoojaIds, companionState.recentPoojaIds) {
        PoojaCatalog.search(
            query = query,
            category = selectedCategory,
            favoritesOnly = tab == PoojaListTab.FAVORITES,
            favoriteIds = companionState.favoritePoojaIds,
            recentIds = if (tab == PoojaListTab.RECENT) companionState.recentPoojaIds else null
        )
    }

    val activeSessionEntry = remember(companionState.activeSession?.poojaId) {
        companionState.activeSession?.poojaId?.let { PoojaCatalog.getById(it) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("pooja_vidhanam_screen")
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("pooja_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = if (isTelugu) "వెనుకకు" else "Back",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isTelugu) "పూజా విధానం" else "Pooja Vidhanam",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (isTelugu) "సరళ గృహ పూజా మార్గదర్శిని & సామగ్రి" else "Offline guides, checklists & guided mode",
                    fontFamily = if (isTelugu) null else RobotoFontFamily,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Search
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            placeholder = {
                Text(
                    if (isTelugu) "పూజలు వెతకండి..." else "Search poojas...",
                    fontSize = 13.sp
                )
            },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Close, contentDescription = if (isTelugu) "తొలగించు" else "Clear search")
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 4.dp)
                .testTag("pooja_search_input")
        )

        // Tabs
        LazyRow(
            contentPadding = PaddingValues(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = tab == PoojaListTab.ALL,
                    onClick = { tab = PoojaListTab.ALL },
                    label = { Text(if (isTelugu) "అన్నీ (${PoojaCatalog.entries.size})" else "All (${PoojaCatalog.entries.size})", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("pooja_tab_all")
                )
            }
            item {
                FilterChip(
                    selected = tab == PoojaListTab.FAVORITES,
                    onClick = { tab = PoojaListTab.FAVORITES },
                    label = { Text(if (isTelugu) "ఇష్టమైనవి (${companionState.favoritePoojaIds.size})" else "Favorites (${companionState.favoritePoojaIds.size})", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("pooja_tab_favorites")
                )
            }
            item {
                FilterChip(
                    selected = tab == PoojaListTab.RECENT,
                    onClick = { tab = PoojaListTab.RECENT },
                    label = { Text(if (isTelugu) "ఇటీవలివి" else "Recent", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("pooja_tab_recent")
                )
            }
        }

        // Category chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text(if (isTelugu) "అన్ని వర్గాలు" else "All Categories", fontSize = 11.5.sp) }
                )
            }
            items(PoojaCategory.entries, key = { it.id }) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                    label = { Text(cat.label(language), fontSize = 11.5.sp) },
                    modifier = Modifier.testTag("pooja_cat_${cat.id}")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Resume Incomplete Session Banner
            if (activeSessionEntry != null && companionState.activeSession != null) {
                val sess = companionState.activeSession
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectPooja(activeSessionEntry.id, true) }
                            .testTag("pooja_resume_session_card"),
                        colors = CardDefaults.cardColors(containerColor = muhurtham.goldSoftBg),
                        border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = muhurtham.goldAccent,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isTelugu) "పూజను కొనసాగించండి" else "Continue Incomplete Pooja",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = muhurtham.goldAccent
                                )
                                Text(
                                    text = "${activeSessionEntry.title(language)} • ${if (isTelugu) "దశ" else "Step"} ${sess.currentStepIndex + 1}/${activeSessionEntry.steps.size}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = muhurtham.goldAccent
                            )
                        }
                    }
                }
            }

            // Vrathams shortcut + Opt-in Daily Prayer Reminder
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenVrathams() }
                        .testTag("pooja_open_vrathams_card"),
                    colors = CardDefaults.cardColors(containerColor = muhurtham.softMintBg),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.SelfImprovement,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isTelugu) "వ్రతాలు & సాంస్కృతిక ఆచరణలు" else "Vrathams & Cultural Observances",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isTelugu) "ఏకాదశి, ప్రదోషం, పౌర్ణమి, కార్తీక మాస సమాచారం" else "Ekadashi, Pradosham, Purnima, Karthika & more",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = muhurtham.goldAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isTelugu) "నిత్య ప్రార్థన రిమైండర్ (ఐచ్ఛికం)" else "Daily Prayer Reminder (Opt-in)",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isTelugu) "ఉదయం ${companionState.reminders.dailyPrayerTime} గంటలకు" else "Gentle daily reminder at ${companionState.reminders.dailyPrayerTime}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = companionState.reminders.dailyPrayerReminderEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateReminders(companionState.reminders.copy(dailyPrayerReminderEnabled = enabled))
                            },
                            modifier = Modifier.testTag("pooja_daily_reminder_switch")
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isTelugu) "పూజలు కనుగొనబడలేదు." else "No matching pooja guides found.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { entry ->
                    PoojaListCard(
                        entry = entry,
                        language = language,
                        isFavorite = entry.id in companionState.favoritePoojaIds,
                        onOpen = { onSelectPooja(entry.id, false) },
                        onToggleFavorite = { onToggleFavorite(entry.id) }
                    )
                }
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun PoojaListCard(
    entry: PoojaEntry,
    language: Language,
    isFavorite: Boolean,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .testTag("pooja_card_${entry.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = entry.title(language),
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${entry.category.label(language)} • ${entry.durationLabel(language)}",
                    fontSize = 11.5.sp,
                    color = muhurtham.goldAccent,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = entry.significance(language),
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )
                if (entry.guideCompleteness == PoojaGuideCompleteness.INTRODUCTORY_GUIDE) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = muhurtham.goldSoftBg
                    ) {
                        Text(
                            text = entry.guideCompleteness.label(language),
                            fontSize = 10.sp,
                            color = muhurtham.goldAccent,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("pooja_fav_${entry.id}")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = if (isFavorite) {
                        if (isTelugu) "ఇష్టమైన వాటి నుండి తీసివేయి" else "Remove favorite"
                    } else {
                        if (isTelugu) "ఇష్టమైన వాటిలో చేర్చు" else "Save favorite"
                    },
                    tint = if (isFavorite) muhurtham.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
