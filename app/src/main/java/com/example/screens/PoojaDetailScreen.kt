package com.example.screens

import android.app.Activity
import android.content.Intent
import android.view.WindowManager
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.devotional.DevotionalCatalog
import com.example.data.model.Language
import com.example.data.pooja.PoojaCatalog
import com.example.data.pooja.PoojaEntry
import com.example.data.pooja.SamagriItem
import com.example.data.repository.PoojaCompanionState
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.ShubhodayaSpacing
import com.example.ui.theme.muhurthamColors

private enum class PoojaDetailMode { OVERVIEW, CHECKLIST, GUIDED }

/**
 * Ad-free Pooja Detail, interactive Samagri Checklist, and Guided Pooja Mode screen.
 */
@Composable
fun PoojaDetailScreen(
    entry: PoojaEntry,
    language: Language,
    companionState: PoojaCompanionState,
    startInGuidedMode: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleSamagri: (String) -> Unit,
    onSetAllSamagri: (List<String>, Boolean) -> Unit,
    onAddCustomSamagri: (String) -> Boolean,
    onRemoveCustomSamagri: (String) -> Unit,
    onResetChecklist: () -> Unit,
    onUpdateSession: (Int, Set<Int>, Boolean) -> Unit,
    onClearSession: () -> Unit,
    onTextSizeChange: (Float) -> Unit,
    onReadingModeChange: (Boolean) -> Unit,
    onOpenDevotionalEntry: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var mode by remember(entry.id, startInGuidedMode) {
        mutableStateOf(if (startInGuidedMode) PoojaDetailMode.GUIDED else PoojaDetailMode.OVERVIEW)
    }

    BackHandler {
        if (mode != PoojaDetailMode.OVERVIEW && !startInGuidedMode) mode = PoojaDetailMode.OVERVIEW
        else onBack()
    }

    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors
    val isFavorite = entry.id in companionState.favoritePoojaIds
    val allMaterials = remember(entry.materials, companionState.customSamagriByKey[entry.id]) {
        entry.materials + companionState.customFor(entry.id)
    }
    val checkedIds = companionState.checkedFor(entry.id)

    val existingSession = companionState.activeSession?.takeIf { it.poojaId == entry.id }
    var keepScreenAwake by remember(entry.id) { mutableStateOf(existingSession?.keepScreenAwake ?: false) }

    // Apply FLAG_KEEP_SCREEN_ON only while actively in Guided Mode with user opt-in.
    val view = LocalView.current
    DisposableEffect(mode, keepScreenAwake) {
        val window = (view.context as? Activity)?.window
        val shouldKeep = mode == PoojaDetailMode.GUIDED && keepScreenAwake
        if (shouldKeep) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val bg = if (companionState.readingMode && mode == PoojaDetailMode.GUIDED) {
        if (muhurtham.isDark) MaterialTheme.colorScheme.surface else muhurtham.goldSoftBg
    } else MaterialTheme.colorScheme.background

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .testTag("pooja_detail_screen")
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("pooja_detail_back_btn")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isTelugu) "వెనుకకు" else "Back", tint = MaterialTheme.colorScheme.primary)
            }
            Text(
                text = entry.title(language),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onToggleFavorite, modifier = Modifier.testTag("pooja_detail_fav_btn")) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = if (isTelugu) "ఇష్టమైనవాటిలో సేవ్ చేయండి" else "Toggle favorite",
                    tint = if (isFavorite) muhurtham.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Mode switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = mode == PoojaDetailMode.OVERVIEW,
                onClick = { mode = PoojaDetailMode.OVERVIEW },
                label = { Text(if (isTelugu) "వివరాలు" else "Overview", fontSize = 12.sp) },
                modifier = Modifier.testTag("pooja_mode_overview")
            )
            FilterChip(
                selected = mode == PoojaDetailMode.CHECKLIST,
                onClick = { mode = PoojaDetailMode.CHECKLIST },
                label = { Text(if (isTelugu) "సామగ్రి (${checkedIds.size}/${allMaterials.size})" else "Samagri (${checkedIds.size}/${allMaterials.size})", fontSize = 12.sp) },
                modifier = Modifier.testTag("pooja_mode_checklist")
            )
            FilterChip(
                selected = mode == PoojaDetailMode.GUIDED,
                onClick = {
                    val startIdx = existingSession?.currentStepIndex ?: 0
                    val completed = existingSession?.completedStepNumbers ?: emptySet()
                    onUpdateSession(startIdx, completed, keepScreenAwake)
                    mode = PoojaDetailMode.GUIDED
                },
                label = { Text(if (isTelugu) "మార్గదర్శిని" else "Guided", fontSize = 12.sp) },
                modifier = Modifier.testTag("pooja_mode_guided")
            )
        }

        when (mode) {
            PoojaDetailMode.OVERVIEW -> PoojaOverviewContent(
                entry = entry,
                language = language,
                hasIncompleteSession = existingSession != null,
                onStartGuided = {
                    onUpdateSession(existingSession?.currentStepIndex ?: 0, existingSession?.completedStepNumbers ?: emptySet(), keepScreenAwake)
                    mode = PoojaDetailMode.GUIDED
                },
                onOpenChecklist = { mode = PoojaDetailMode.CHECKLIST },
                onOpenDevotionalEntry = onOpenDevotionalEntry
            )
            PoojaDetailMode.CHECKLIST -> SamagriChecklistContent(
                title = entry.title(language),
                materials = allMaterials,
                checkedIds = checkedIds,
                language = language,
                onToggleItem = onToggleSamagri,
                onSetAll = onSetAllSamagri,
                onAddCustom = onAddCustomSamagri,
                onRemoveCustom = onRemoveCustomSamagri,
                onReset = onResetChecklist
            )
            PoojaDetailMode.GUIDED -> GuidedPoojaContent(
                entry = entry,
                language = language,
                initialStepIndex = existingSession?.currentStepIndex ?: 0,
                initialCompleted = existingSession?.completedStepNumbers ?: emptySet(),
                textSizeSp = companionState.readerTextSizeSp,
                readingMode = companionState.readingMode,
                keepScreenAwake = keepScreenAwake,
                onTextSizeChange = onTextSizeChange,
                onReadingModeChange = onReadingModeChange,
                onKeepScreenAwakeChange = { awake, idx, completed ->
                    keepScreenAwake = awake
                    onUpdateSession(idx, completed, awake)
                },
                onProgressChange = { idx, completed ->
                    onUpdateSession(idx, completed, keepScreenAwake)
                },
                onFinish = {
                    onClearSession()
                    mode = PoojaDetailMode.OVERVIEW
                },
                onOpenDevotionalEntry = onOpenDevotionalEntry
            )
        }
    }
}

@Composable
private fun PoojaOverviewContent(
    entry: PoojaEntry,
    language: Language,
    hasIncompleteSession: Boolean,
    onStartGuided: () -> Unit,
    onOpenChecklist: () -> Unit,
    onOpenDevotionalEntry: (String) -> Unit
) {
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors

    LazyColumn(
        contentPadding = PaddingValues(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${entry.category.label(language)} • ${entry.durationLabel(language)}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = muhurtham.goldAccent
                    )
                    Text(entry.significance(language), fontSize = 14.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onStartGuided, modifier = Modifier.weight(1f).testTag("pooja_start_guided_btn")) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                if (hasIncompleteSession) {
                                    if (isTelugu) "కొనసాగించు" else "Resume Guided"
                                } else {
                                    if (isTelugu) "ప్రారంభించు" else "Start Guided"
                                }
                            )
                        }
                        OutlinedButton(onClick = onOpenChecklist, modifier = Modifier.weight(1f).testTag("pooja_open_checklist_btn")) {
                            Text(if (isTelugu) "సామగ్రి జాబితా" else "Samagri List")
                        }
                    }
                }
            }
        }

        item {
            InfoSectionCard(
                title = if (isTelugu) "సన్నాహ సూచనలు" else "Preparation",
                body = entry.preparationInstructions(language)
            )
        }

        item {
            InfoSectionCard(
                title = if (isTelugu) "ప్రాంతీయ & కుటుంబ సంప్రదాయాలు" else "Regional & Family Variations",
                body = entry.regionalVariations(language)
            )
        }

        item {
            InfoSectionCard(
                title = if (isTelugu) "ముగింపు ప్రార్థన" else "Closing Prayer",
                body = entry.closingPrayer(language)
            )
        }

        if (entry.linkedDevotionalIds.isNotEmpty()) {
            item {
                Text(
                    text = if (isTelugu) "సంబంధిత శ్లోకాలు" else "Linked Devotional Texts",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(entry.linkedDevotionalIds, key = { it }) { devId ->
                val dev = DevotionalCatalog.getById(devId) ?: return@items
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenDevotionalEntry(dev.id) }
                        .testTag("pooja_linked_dev_${dev.id}"),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dev.title(language), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(dev.category.label(language), fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(if (isTelugu) "చదవండి" else "Read", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Source: ${entry.sourceAttribution}",
                        fontFamily = RobotoFontFamily,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Rev ${entry.contentRevision} • ${entry.guideCompleteness.label(language)} • ${entry.verificationStatus.label(language)}",
                        fontFamily = RobotoFontFamily,
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
internal fun SamagriChecklistContent(
    title: String,
    materials: List<SamagriItem>,
    checkedIds: Set<String>,
    language: Language,
    onToggleItem: (String) -> Unit,
    onSetAll: (List<String>, Boolean) -> Unit,
    onAddCustom: (String) -> Boolean,
    onRemoveCustom: (String) -> Unit,
    onReset: () -> Unit
) {
    val context = LocalContext.current
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors
    var search by remember { mutableStateOf("") }
    var newCustomText by remember { mutableStateOf("") }
    var duplicateNotice by remember { mutableStateOf(false) }

    val filtered = remember(materials, search) {
        val norm = DevotionalCatalog.normalizeForSearch(search)
        if (norm.isEmpty()) materials else materials.filter {
            DevotionalCatalog.normalizeForSearch(it.nameTe).contains(norm) ||
                DevotionalCatalog.normalizeForSearch(it.nameEn).contains(norm)
        }
    }
    val completedCount = materials.count { it.id in checkedIds }
    val remainingCount = (materials.size - completedCount).coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = ShubhodayaSpacing.screenHorizontal)) {
        // Progress + share/reset bar
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isTelugu) "పూర్తి: $completedCount • మిగిలినవి: $remainingCount" else "Ready: $completedCount • Remaining: $remainingCount",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row {
                        IconButton(onClick = onReset, modifier = Modifier.testTag("samagri_reset_btn")) {
                            Icon(Icons.Default.Refresh, contentDescription = if (isTelugu) "రీసెట్" else "Reset checklist")
                        }
                        IconButton(
                            onClick = {
                                val text = PoojaCatalog.formatShareableChecklist(title, materials, checkedIds, isTelugu)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                runCatching { context.startActivity(Intent.createChooser(intent, title)) }
                            },
                            modifier = Modifier.testTag("samagri_share_btn")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = if (isTelugu) "జాబితా షేర్ చేయండి" else "Share checklist", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                val progress = if (materials.isNotEmpty()) completedCount.toFloat() / materials.size else 0f
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onSetAll(materials.map { it.id }, true) }, modifier = Modifier.testTag("samagri_mark_all_btn")) {
                        Text(if (isTelugu) "అన్నీ గుర్తించు" else "Mark All", fontSize = 12.sp)
                    }
                    TextButton(onClick = { onSetAll(materials.map { it.id }, false) }, modifier = Modifier.testTag("samagri_clear_all_btn")) {
                        Text(if (isTelugu) "అన్నీ తొలగించు" else "Clear All", fontSize = 12.sp)
                    }
                }
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            singleLine = true,
            placeholder = { Text(if (isTelugu) "సామగ్రి వెతకండి..." else "Search materials...", fontSize = 12.5.sp) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("samagri_search_input")
        )

        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newCustomText,
                onValueChange = {
                    newCustomText = it
                    duplicateNotice = false
                },
                singleLine = true,
                placeholder = { Text(if (isTelugu) "కొత్త సామగ్రి జోడించండి..." else "Add custom item...", fontSize = 12.5.sp) },
                modifier = Modifier.weight(1f).testTag("samagri_custom_input")
            )
            Spacer(modifier = Modifier.width(6.dp))
            IconButton(
                onClick = {
                    val added = onAddCustom(newCustomText)
                    if (added) {
                        newCustomText = ""
                        duplicateNotice = false
                    } else if (newCustomText.isNotBlank()) {
                        duplicateNotice = true
                    }
                },
                modifier = Modifier.testTag("samagri_add_custom_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = if (isTelugu) "జోడించు" else "Add custom material", tint = MaterialTheme.colorScheme.primary)
            }
        }
        if (duplicateNotice) {
            Text(
                text = if (isTelugu) "ఈ సామగ్రి ఇప్పటికే జాబితాలో ఉంది." else "This item is already in the checklist.",
                fontSize = 11.sp,
                color = muhurtham.inauspiciousRed
            )
        }

        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(filtered, key = { it.id }) { item ->
                val isChecked = item.id in checkedIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleItem(item.id) }
                        .padding(vertical = 4.dp)
                        .testTag("samagri_item_${item.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = isChecked, onCheckedChange = { onToggleItem(item.id) })
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.bilingualLabel(),
                            fontSize = 13.5.sp,
                            textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (isChecked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                item.isCustom -> if (isTelugu) "మీరు జోడించినది" else "Custom"
                                item.isRequired -> if (isTelugu) "అవసరమైనది" else "Required"
                                else -> if (isTelugu) "ఐచ్ఛికం" else "Optional"
                            },
                            fontSize = 10.5.sp,
                            color = if (item.isRequired) muhurtham.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (item.isCustom) {
                        IconButton(onClick = { onRemoveCustom(item.id) }, modifier = Modifier.testTag("samagri_remove_${item.id}")) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = if (isTelugu) "తొలగించు" else "Remove custom item")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuidedPoojaContent(
    entry: PoojaEntry,
    language: Language,
    initialStepIndex: Int,
    initialCompleted: Set<Int>,
    textSizeSp: Float,
    readingMode: Boolean,
    keepScreenAwake: Boolean,
    onTextSizeChange: (Float) -> Unit,
    onReadingModeChange: (Boolean) -> Unit,
    onKeepScreenAwakeChange: (Boolean, Int, Set<Int>) -> Unit,
    onProgressChange: (Int, Set<Int>) -> Unit,
    onFinish: () -> Unit,
    onOpenDevotionalEntry: (String) -> Unit
) {
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors
    var currentIndex by remember(entry.id) { mutableIntStateOf(initialStepIndex.coerceIn(0, (entry.steps.size - 1).coerceAtLeast(0))) }
    var completed by remember(entry.id) { mutableStateOf(initialCompleted) }
    val step = entry.steps[currentIndex]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Progress + controls
        LinearProgressIndicator(
            progress = { (currentIndex + 1).toFloat() / entry.steps.size.coerceAtLeast(1) },
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (isTelugu) "దశ ${currentIndex + 1} / ${entry.steps.size}" else "Step ${currentIndex + 1} of ${entry.steps.size}",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (isTelugu) "స్క్రీన్ ఆన్" else "Keep Awake", fontSize = 11.sp)
                Switch(
                    checked = keepScreenAwake,
                    onCheckedChange = { onKeepScreenAwakeChange(it, currentIndex, completed) },
                    modifier = Modifier.testTag("guided_keep_awake_switch")
                )
                IconButton(onClick = { onReadingModeChange(!readingMode) }, modifier = Modifier.testTag("guided_reading_mode_btn")) {
                    Icon(
                        if (readingMode) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (isTelugu) "రీడింగ్ మోడ్" else "Reading mode"
                    )
                }
            }
        }

        // Font size slider
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("A-", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Slider(
                value = textSizeSp,
                onValueChange = onTextSizeChange,
                valueRange = PoojaCompanionState.MIN_TEXT_SIZE_SP..PoojaCompanionState.MAX_TEXT_SIZE_SP,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
            )
            Text("A+", fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }

        // Step Card
        Card(
            modifier = Modifier.fillMaxWidth().weight(1f),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(18.dp)
        ) {
            LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Text(
                        text = step.title(language),
                        fontSize = (textSizeSp + 2f).coerceAtMost(30f).sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                item {
                    Text(
                        text = step.instruction(language),
                        fontSize = textSizeSp.sp,
                        lineHeight = (textSizeSp * 1.6f).sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                step.linkedDevotionalId?.let { devId ->
                    DevotionalCatalog.getById(devId)?.let { dev ->
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = muhurtham.goldSoftBg,
                                border = BorderStroke(0.8.dp, muhurtham.goldAccent.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenDevotionalEntry(dev.id) }
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(dev.title(language), fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = muhurtham.goldAccent)
                                    Text(
                                        dev.originalText,
                                        fontSize = (textSizeSp - 2f).coerceAtLeast(13f).sp,
                                        lineHeight = ((textSizeSp - 2f).coerceAtLeast(13f) * 1.5f).sp
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable {
                            val updated = if (step.stepNumber in completed) completed - step.stepNumber else completed + step.stepNumber
                            completed = updated
                            onProgressChange(currentIndex, updated)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (step.stepNumber in completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (step.stepNumber in completed) {
                                if (isTelugu) "ఈ దశ పూర్తయింది" else "Marked complete"
                            } else {
                                if (isTelugu) "పూర్తయినట్లు గుర్తించు" else "Mark step complete"
                            },
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // Bottom Prev / Next / Finish Controls
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val prev = (currentIndex - 1).coerceAtLeast(0)
                    currentIndex = prev
                    onProgressChange(prev, completed)
                },
                enabled = currentIndex > 0,
                modifier = Modifier.weight(1f).testTag("guided_prev_btn")
            ) {
                Text(if (isTelugu) "మునుపటి" else "Previous")
            }
            if (currentIndex < entry.steps.lastIndex) {
                Button(
                    onClick = {
                        val updatedDone = completed + step.stepNumber
                        val next = currentIndex + 1
                        completed = updatedDone
                        currentIndex = next
                        onProgressChange(next, updatedDone)
                    },
                    modifier = Modifier.weight(1f).testTag("guided_next_btn")
                ) {
                    Text(if (isTelugu) "తదుపరి" else "Next")
                }
            } else {
                Button(
                    onClick = onFinish,
                    modifier = Modifier.weight(1f).testTag("guided_finish_btn")
                ) {
                    Text(if (isTelugu) "ముగించు" else "Finish")
                }
            }
        }
    }
}

@Composable
private fun InfoSectionCard(title: String, body: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(body, fontSize = 13.5.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
