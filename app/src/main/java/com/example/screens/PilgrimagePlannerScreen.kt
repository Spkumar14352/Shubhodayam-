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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Checkbox
import com.example.data.model.City
import com.example.data.model.Language
import com.example.data.repository.PilgrimagePlannerRepository
import com.example.data.temple.GeoDistanceEngine
import com.example.data.temple.PilgrimagePlannerState
import com.example.data.temple.TempleCatalog
import com.example.location.TempleDiscoveryOrigin

@Composable
fun PilgrimagePlannerScreen(
    language: Language,
    selectedCity: City,
    plannerState: PilgrimagePlannerState,
    onCreatePlan: (String, String?, String) -> Unit,
    onDeletePlan: (String) -> Unit,
    onSelectPlan: (String) -> Unit,
    onAddStop: (String, String) -> Unit,
    onRemoveStop: (String, String) -> Unit,
    onMoveStopUp: (String, String) -> Unit,
    onMoveStopDown: (String, String) -> Unit,
    onToggleStopVisited: (String, String) -> Unit,
    onOptimizeOrder: (String, Double, Double) -> Unit,
    onOpenTempleDetail: (String) -> Unit,
    onAddPlanReminder: (String) -> Unit = {},
    onFormatShareText: (com.example.data.temple.PilgrimagePlan, Boolean) -> String = { _, _ -> "" },
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    templeOrigin: TempleDiscoveryOrigin? = null,
    onOpenLocationSelector: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val isTelugu = language == Language.TELUGU
    val activePlan = plannerState.activePlan
    val lookup = remember { TempleCatalog.entries.associateBy { it.id } }

    var showCreateDialog by remember { mutableStateOf(false) }
    var showAddStopDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var shareIncludeNotes by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newDate by remember { mutableStateOf("") }
    var newNotes by remember { mutableStateOf("") }

    val effectiveOrigin = templeOrigin ?: TempleDiscoveryOrigin.ManualCity(selectedCity)
    val originLat = effectiveOrigin.latitude ?: selectedCity.latitude
    val originLon = effectiveOrigin.longitude ?: selectedCity.longitude
    val originLabel = effectiveOrigin.displayLabel(language)

    val totalKm = remember(activePlan, originLat, originLon) {
        if (activePlan == null) 0.0
        else GeoDistanceEngine.totalStraightLineKm(activePlan.stops, lookup, originLat, originLon)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("pilgrimage_planner_screen")
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("pilgrimage_planner_back_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isTelugu) "వెనుకకు" else "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isTelugu) "తీర్థయాత్ర ప్లానర్" else "Pilgrimage Planner",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isTelugu) "స్థానికంగా సేవ్ చేయబడిన యాత్ర ప్రణాళికలు" else "Offline local-only temple itineraries",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier.testTag("planner_new_plan_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = if (isTelugu) "కొత్త యాత్ర" else "New Plan")
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (plannerState.plans.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(plannerState.plans, key = { it.id }) { plan ->
                            FilterChip(
                                selected = plan.id == activePlan?.id,
                                onClick = { onSelectPlan(plan.id) },
                                label = { Text("${plan.title} (${plan.stops.size})") }
                            )
                        }
                    }
                }
            }

            if (activePlan == null) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Default.Route,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = if (isTelugu) "ఇంకా యాత్ర ప్లాన్ లేదు" else "No pilgrimage plan yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isTelugu) {
                                    "ఆంధ్రప్రదేశ్, తెలంగాణ ఆలయాలను జోడించి మీ కుటుంబ యాత్రను సులభంగా నిర్వహించుకోండి."
                                } else {
                                    "Combine AP & Telangana shrines, track visited stops, and estimate straight-line distances from your city."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { showCreateDialog = true },
                                modifier = Modifier.testTag("planner_create_first_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isTelugu) "కొత్త యాత్ర ప్రారంభించండి" else "Create First Plan")
                            }
                        }
                    }
                }
            } else {
                // Active Plan Summary Card
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activePlan.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (!activePlan.targetDateIso.isNullOrBlank()) {
                                        Text(
                                            text = if (isTelugu) "తేదీ: ${activePlan.targetDateIso}" else "Target: ${activePlan.targetDateIso}",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        shareIncludeNotes = false
                                        showShareDialog = true
                                    },
                                    modifier = Modifier.testTag("planner_share_btn")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = if (isTelugu) "షేర్ చేయండి" else "Share itinerary")
                                }
                                IconButton(
                                    onClick = { showDeleteConfirm = true },
                                    modifier = Modifier.testTag("planner_delete_btn")
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = if (isTelugu) "ప్లాన్ తొలగించండి" else "Delete plan",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }

                            val progress = if (activePlan.stops.isEmpty()) 0f else activePlan.visitedCount.toFloat() / activePlan.stops.size.toFloat()
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth()
                            )
                            val totalStr = GeoDistanceEngine.formatDistance(totalKm, language)
                            Text(
                                text = if (isTelugu) {
                                    "${activePlan.visitedCount}/${activePlan.stops.size} దర్శించినవి • $originLabel నుండి $totalStr (సరళ రేఖ)"
                                } else {
                                    "${activePlan.visitedCount}/${activePlan.stops.size} visited • $totalStr straight-line from $originLabel"
                                },
                                style = MaterialTheme.typography.labelMedium
                            )
                            if (onOpenLocationSelector != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = effectiveOrigin.sourceLabel(language),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )
                                    TextButton(
                                        onClick = onOpenLocationSelector,
                                        modifier = Modifier.testTag("planner_change_origin_btn")
                                    ) {
                                        Text(if (isTelugu) "స్థానం మార్చు" else "Change Origin")
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { showAddStopDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("planner_add_stop_btn")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isTelugu) "ఆలయం చేర్చు" else "Add Temple")
                                }
                                OutlinedButton(
                                    enabled = activePlan.stops.size >= 2,
                                    onClick = {
                                        onOptimizeOrder(activePlan.id, originLat, originLon)
                                        onShowMessage(
                                            if (isTelugu) "సరళ రేఖ దూరం ప్రకారం క్రమం సర్దుబాటు చేయబడింది"
                                            else "Stops ordered by straight-line nearest distance"
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("planner_optimize_btn")
                                ) {
                                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isTelugu) "క్రమం సర్దు" else "Optimize")
                                }
                            }
                            if (activePlan.parsedTargetDate() != null) {
                                OutlinedButton(
                                    onClick = { onAddPlanReminder(activePlan.id) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("planner_add_reminder_btn")
                                ) {
                                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isTelugu) "యాత్ర రిమైండర్ జోడించు" else "Add Visit Reminder to Calendar")
                                }
                            }
                            Text(
                                text = if (isTelugu) {
                                    "గమనిక: ఇది గ్రీడీ సరళ రేఖ (Haversine) క్రమ సూచన మాత్రమే; రోడ్డు మార్గ దూరాలు మరియు ట్రాఫిక్ వేరుగా ఉంటాయి."
                                } else {
                                    "Note: Greedy straight-line (Haversine) ordering heuristic only — not an optimal road route."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                            )
                        }
                    }
                }

                if (activePlan.stops.isEmpty()) {
                    item {
                        Text(
                            text = if (isTelugu) "ఈ యాత్రలో ఇంకా ఆలయాలు లేవు. 'ఆలయం చేర్చు' నొక్కండి." else "No stops yet. Tap 'Add Temple' to start building your route.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    itemsIndexed(activePlan.stops, key = { _, stop -> stop.templeId }) { idx, stop ->
                        val temple = lookup[stop.templeId] ?: return@itemsIndexed
                        val prevLat = if (idx == 0) originLat else (lookup[activePlan.stops[idx - 1].templeId]?.latitude ?: originLat)
                        val prevLon = if (idx == 0) originLon else (lookup[activePlan.stops[idx - 1].templeId]?.longitude ?: originLon)
                        val legKm = GeoDistanceEngine.haversineKm(prevLat, prevLon, temple.latitude, temple.longitude) ?: 0.0

                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenTempleDetail(temple.id) }
                                .testTag("planner_stop_${temple.id}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = temple.name(language),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val legLabel = GeoDistanceEngine.formatDistance(legKm, language)
                                        Text(
                                            text = if (isTelugu) {
                                                "${temple.district(language)} • +$legLabel (సరళ రేఖ)"
                                            } else {
                                                "${temple.district(language)} • +$legLabel straight-line"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { onToggleStopVisited(activePlan.id, temple.id) },
                                        modifier = Modifier.testTag("planner_toggle_visited_${temple.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (stop.isVisited) Icons.Default.CheckCircle else Icons.Outlined.CheckCircle,
                                            contentDescription = if (stop.isVisited) "Visited" else "Mark visited",
                                            tint = if (stop.isVisited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        enabled = idx > 0,
                                        onClick = { onMoveStopUp(activePlan.id, temple.id) }
                                    ) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move up")
                                    }
                                    IconButton(
                                        enabled = idx < activePlan.stops.lastIndex,
                                        onClick = { onMoveStopDown(activePlan.id, temple.id) }
                                    ) {
                                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move down")
                                    }
                                    IconButton(
                                        onClick = { TempleIntentsHelper.openDirections(context, temple, language, onShowMessage) }
                                    ) {
                                        Icon(Icons.Default.Directions, contentDescription = "Directions", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(
                                        onClick = { onRemoveStop(activePlan.id, temple.id) }
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove stop", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(if (isTelugu) "కొత్త తీర్థయాత్ర ప్లాన్" else "New Pilgrimage Plan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it.take(60) },
                        label = { Text(if (isTelugu) "యాత్ర పేరు" else "Plan Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("planner_title_input")
                    )
                    val trimmedDate = newDate.trim()
                    val isDateInvalid = trimmedDate.isNotEmpty() && PilgrimagePlannerRepository.validateOptionalDateIso(trimmedDate) == null
                    OutlinedTextField(
                        value = newDate,
                        onValueChange = { newDate = it.take(20) },
                        label = { Text(if (isTelugu) "లక్ష్య తేదీ (ఐచ్ఛికం, YYYY-MM-DD)" else "Target Date (optional, YYYY-MM-DD)") },
                        isError = isDateInvalid,
                        supportingText = if (isDateInvalid) {
                            { Text(if (isTelugu) "సరైన తేదీని YYYY-MM-DD ఆకృతిలో ఇవ్వండి" else "Enter a valid calendar date (YYYY-MM-DD)") }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("planner_date_input")
                    )
                    OutlinedTextField(
                        value = newNotes,
                        onValueChange = { newNotes = it.take(200) },
                        label = { Text(if (isTelugu) "వ్యక్తిగత గమనికలు (డిఫాల్ట్‌గా షేర్ చేయబడవు)" else "Private notes (excluded from share by default)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                val trimmedDate = newDate.trim()
                val isDateValidOrBlank = trimmedDate.isEmpty() || PilgrimagePlannerRepository.validateOptionalDateIso(trimmedDate) != null
                Button(
                    enabled = newTitle.trim().isNotEmpty() && isDateValidOrBlank,
                    onClick = {
                        onCreatePlan(newTitle.trim(), trimmedDate.ifBlank { null }, newNotes.trim())
                        newTitle = ""
                        newDate = ""
                        newNotes = ""
                        showCreateDialog = false
                    },
                    modifier = Modifier.testTag("planner_confirm_create_btn")
                ) {
                    Text(if (isTelugu) "సృష్టించు" else "Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text(if (isTelugu) "రద్దు" else "Cancel")
                }
            }
        )
    }

    if (showShareDialog && activePlan != null) {
        AlertDialog(
            onDismissRequest = { showShareDialog = false },
            title = { Text(if (isTelugu) "యాత్ర ప్లాన్ షేర్ చేయండి" else "Share Itinerary") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isTelugu) {
                            "గోప్యత కోసం మీ వ్యక్తిగత గమనికలు డిఫాల్ట్‌గా షేర్ చేయబడవు."
                        } else {
                            "For privacy, your personal notes are excluded by default."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { shareIncludeNotes = !shareIncludeNotes }
                    ) {
                        Checkbox(
                            checked = shareIncludeNotes,
                            onCheckedChange = { shareIncludeNotes = it }
                        )
                        Text(
                            text = if (isTelugu) "వ్యక్తిగత గమనికలను చేర్చండి" else "Include private notes",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val shareBody = onFormatShareText(activePlan, shareIncludeNotes)
                        showShareDialog = false
                        TempleIntentsHelper.shareText(context, shareBody, activePlan.title, language, onShowMessage)
                    },
                    modifier = Modifier.testTag("planner_confirm_share_btn")
                ) {
                    Text(if (isTelugu) "షేర్ చేయి" else "Share")
                }
            },
            dismissButton = {
                TextButton(onClick = { showShareDialog = false }) {
                    Text(if (isTelugu) "రద్దు" else "Cancel")
                }
            }
        )
    }

    if (showAddStopDialog && activePlan != null) {
        val rankedTemples = remember(originLat, originLon, activePlan.stops) {
            val existing = activePlan.stops.map { it.templeId }.toSet()
            GeoDistanceEngine.rankTemples(
                TempleCatalog.entries.filterNot { it.id in existing },
                originLat,
                originLon
            )
        }
        AlertDialog(
            onDismissRequest = { showAddStopDialog = false },
            title = { Text(if (isTelugu) "ఆలయాన్ని ఎంచుకోండి" else "Add Temple Stop") },
            text = {
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items(rankedTemples, key = { it.temple.id }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAddStop(activePlan.id, item.temple.id)
                                    showAddStopDialog = false
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.temple.name(language), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val stopDist = GeoDistanceEngine.formatDistance(item.distanceKm, language)
                                Text(
                                    text = if (isTelugu) {
                                        "${item.temple.locationLine(language)} • $stopDist (సరళ రేఖ)"
                                    } else {
                                        "${item.temple.locationLine(language)} • $stopDist straight-line"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddStopDialog = false }) {
                    Text(if (isTelugu) "మూసివేయి" else "Close")
                }
            }
        )
    }

    if (showDeleteConfirm && activePlan != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(if (isTelugu) "యాత్ర ప్లాన్ తొలగించాలా?" else "Delete this plan?") },
            text = { Text(activePlan.title) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePlan(activePlan.id)
                        showDeleteConfirm = false
                    }
                ) {
                    Text(if (isTelugu) "తొలగించు" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(if (isTelugu) "రద్దు" else "Cancel")
                }
            }
        )
    }
}
