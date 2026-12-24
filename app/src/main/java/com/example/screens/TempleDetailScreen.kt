package com.example.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TempleHindu
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.devotional.DevotionalCatalog
import com.example.data.model.City
import com.example.data.model.Language
import com.example.data.pooja.PoojaCatalog
import com.example.data.temple.GeoDistanceEngine
import com.example.data.temple.PilgrimagePlan
import com.example.data.temple.TempleCatalog
import com.example.data.temple.TempleEntry
import com.example.data.temple.TempleUserState
import com.example.location.TempleDiscoveryOrigin
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TempleDetailScreen(
    temple: TempleEntry,
    language: Language,
    referenceCity: City,
    userState: TempleUserState,
    plans: List<PilgrimagePlan>,
    onBack: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleVisited: (String) -> Unit,
    onSaveNote: (String, String) -> Unit,
    onAddToPlan: (String, String) -> Unit,
    onCreatePlanWithTemple: (String, String) -> Unit,
    onSelectNearbyTemple: (String) -> Unit,
    onOpenDevotionalEntry: (String) -> Unit = {},
    onOpenPoojaEntry: (String) -> Unit = {},
    onShowMessage: (String) -> Unit,
    templeOrigin: TempleDiscoveryOrigin? = null,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val isTelugu = language == Language.TELUGU
    val isFav = userState.isFavorite(temple.id)
    val visitedDate = userState.visitedDatesByTempleId[temple.id]
    val isVisited = visitedDate != null
    val savedNote = userState.notesByTempleId[temple.id].orEmpty()

    var noteDraft by remember(temple.id, savedNote) { mutableStateOf(savedNote) }
    var showPlanPicker by remember { mutableStateOf(false) }
    var showDirectionsCaution by remember { mutableStateOf(false) }
    var newPlanTitle by remember { mutableStateOf("") }

    val effectiveOrigin = templeOrigin ?: TempleDiscoveryOrigin.ManualCity(referenceCity)
    val originLat = effectiveOrigin.latitude
    val originLon = effectiveOrigin.longitude
    val distanceKm = remember(temple.id, originLat, originLon) {
        if (originLat != null && originLon != null) {
            GeoDistanceEngine.haversineKm(originLat, originLon, temple.latitude, temple.longitude)
        } else null
    }
    val bearing = remember(temple.id, originLat, originLon) {
        if (originLat != null && originLon != null) {
            GeoDistanceEngine.bearingDegrees(originLat, originLon, temple.latitude, temple.longitude)
        } else null
    }
    val nearby = remember(temple.id) { TempleCatalog.nearbyTemples(temple, limit = 5) }
    val linkedDevotionals = remember(temple.id) {
        temple.linkedDevotionalIds.mapNotNull { DevotionalCatalog.getById(it) }
    }
    val linkedPooja = remember(temple.id) {
        temple.linkedPoojaId?.let { PoojaCatalog.getById(it) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("temple_detail_screen")
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("temple_detail_back_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isTelugu) "వెనుకకు" else "Back")
            }
            Text(
                text = temple.name(language),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { onToggleFavorite(temple.id) },
                modifier = Modifier.testTag("temple_detail_favorite_btn")
            ) {
                Icon(
                    imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (isFav) "Remove favorite" else "Add favorite",
                    tint = if (isFav) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = {
                    val shareBody = TempleCatalog.formatShareText(temple, language, distanceKm)
                    TempleIntentsHelper.shareText(context, shareBody, temple.name(language), language, onShowMessage)
                },
                modifier = Modifier.testTag("temple_detail_share_btn")
            ) {
                Icon(Icons.Default.Share, contentDescription = if (isTelugu) "షేర్ చేయండి" else "Share")
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                                    )
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.TempleHindu,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = temple.deity.label(language),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                )
                            }
                            Text(
                                text = temple.name(language),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Text(
                                text = temple.locationLine(language),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f)
                            )
                            if (distanceKm != null) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)
                                ) {
                                    val distText = GeoDistanceEngine.formatDistance(distanceKm, language)
                                    val dirText = bearing?.let { GeoDistanceEngine.cardinalDirection(it, language) } ?: "—"
                                    val originLabel = effectiveOrigin.displayLabel(language)
                                    val sourceText = effectiveOrigin.sourceLabel(language)
                                    Text(
                                        text = if (isTelugu) {
                                            "$originLabel నుండి $distText ($dirText) • $sourceText • సరళ రేఖ"
                                        } else {
                                            "$distText ($dirText) from $originLabel • $sourceText • Straight-line"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Categories
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    temple.categories.forEach { cat ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = cat.label(language),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Action Buttons (Map, Directions, Visited, Add to Plan)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (temple.needsLocationCaution()) {
                                    showDirectionsCaution = true
                                } else {
                                    TempleIntentsHelper.openDirections(context, temple, language, onShowMessage)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("temple_directions_btn")
                        ) {
                            Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isTelugu) "మార్గం" else "Directions")
                        }
                        OutlinedButton(
                            onClick = { TempleIntentsHelper.openMapPin(context, temple, language, onShowMessage) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("temple_open_map_btn")
                        ) {
                            Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isTelugu) "మ్యాప్‌లో చూడండి" else "Open Map")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onToggleVisited(temple.id) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("temple_mark_visited_btn")
                        ) {
                            Icon(
                                imageVector = if (isVisited) Icons.Default.CheckCircle else Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = if (isVisited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (isVisited) {
                                    if (isTelugu) "దర్శించబడింది ($visitedDate)" else "Visited ($visitedDate)"
                                } else {
                                    if (isTelugu) "దర్శించాను" else "Mark Visited"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { showPlanPicker = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("temple_add_to_plan_btn")
                        ) {
                            Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isTelugu) "యాత్రలో చేర్చండి" else "Add to Plan")
                        }
                    }
                }
            }

            // Significance & Major Festivals
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isTelugu) "క్షేత్ర విశిష్టత" else "Sacred Significance",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = temple.significance(language),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = if (isTelugu) "ప్రధాన పండుగలు" else "Major Festivals",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            temple.festivals(language).forEach { fest ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = fest,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = if (isTelugu) "సందర్శన మార్గదర్శకం" else "Visiting Guidance",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = temple.visitingGuidance(language),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Official Source Reference & Verification Transparency
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.Verified,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = temple.verificationStatus.label(language),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = temple.officialSourceName + (temple.sourceVerifiedDateIso?.let { " • Source checked $it" } ?: " • Live verification pending"),
                            style = MaterialTheme.typography.bodySmall
                        )
                        val coords = if (temple.hasValidCoordinates()) {
                            String.format(Locale.US, "%.4f°N, %.4f°E", temple.latitude, temple.longitude)
                        } else {
                            if (isTelugu) "అందుబాటులో లేదు" else "Unavailable"
                        }
                        val accuracyText = temple.coordinateAccuracy.label(language)
                        val uncertaintySuffix = temple.uncertaintyMeters?.let { " (±${it}m est.)" }.orEmpty()
                        Text(
                            text = "WGS-84: $coords • $accuracyText$uncertaintySuffix",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${temple.locationVerificationStatus.label(language)} — ${temple.coordinateSource}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (temple.needsLocationCaution()) {
                            Text(
                                text = if (isTelugu) {
                                    "గమనిక: ఇది సుమారు ప్రాంత/క్షేత్ర స్థానం. ప్రయాణానికి ముందు మ్యాప్ పిన్‌ను ధృవీకరించుకోండి."
                                } else {
                                    "Pin accuracy note: Approximate town/shrine reference. Confirm exact entrance pin in your maps app before traveling."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                TempleIntentsHelper.openOfficialSource(context, temple.officialSourceUrl, language, onShowMessage)
                            },
                            modifier = Modifier.testTag("temple_official_source_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isTelugu) "అధికారిక వెబ్‌సైట్ తెరవండి" else "Open Official Portal")
                        }
                        Text(
                            text = if (isTelugu) {
                                "గమనిక: దర్శన సమయాలు, టికెట్లు మరియు సేవలు ఎప్పటికప్పుడు మారవచ్చు. అధికారిక పోర్టల్‌లో నిర్ధారించుకోండి."
                            } else {
                                "Note: Darshan timings, sevas, and ticket policies change periodically. Verify on the official portal before traveling."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Linked Devotional Prayers & Pooja Guide
            if (linkedDevotionals.isNotEmpty() || linkedPooja != null) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isTelugu) "సంబంధిత శ్లోకాలు & పూజా విధానం" else "Related Prayers & Pooja Guide",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (linkedDevotionals.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    linkedDevotionals.forEach { dev ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            modifier = Modifier
                                                .clickable { onOpenDevotionalEntry(dev.id) }
                                                .testTag("temple_linked_devotional_${dev.id}")
                                        ) {
                                            Text(
                                                text = if (isTelugu) dev.titleTe else dev.titleEn,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            if (linkedPooja != null) {
                                OutlinedButton(
                                    onClick = { onOpenPoojaEntry(linkedPooja.id) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("temple_linked_pooja_${linkedPooja.id}")
                                ) {
                                    Text(
                                        if (isTelugu) "పూజా విధానం: ${linkedPooja.titleTe}"
                                        else "Open Pooja Guide: ${linkedPooja.titleEn}"
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Personal Visit Note (Local-Only)
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isTelugu) "వ్యక్తిగత గమనిక (మీ ఫోన్‌లోనే సేవ్ అవుతుంది)" else "Personal Visit Note (Local Only)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = noteDraft,
                            onValueChange = { noteDraft = it.take(500) },
                            placeholder = {
                                Text(
                                    if (isTelugu) "మీ దర్శన అనుభవాలు లేదా సలహాలు రాసుకోండి..."
                                    else "Write personal memories, parking tips, or prasadam notes..."
                                )
                            },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("temple_note_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = {
                                    onSaveNote(temple.id, noteDraft)
                                    onShowMessage(if (isTelugu) "గమనిక సేవ్ చేయబడింది" else "Note saved locally")
                                },
                                modifier = Modifier.testTag("temple_save_note_btn")
                            ) {
                                Text(if (isTelugu) "సేవ్ చేయండి" else "Save Note")
                            }
                        }
                    }
                }
            }

            // Nearby Temples (Haversine from this temple)
            item {
                Text(
                    text = if (isTelugu) "సమీప పుణ్యక్షేత్రాలు" else "Nearby Temples",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(nearby, key = { it.temple.id }) { item ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .width(210.dp)
                                .clickable { onSelectNearbyTemple(item.temple.id) }
                                .testTag("nearby_temple_${item.temple.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = item.temple.name(language),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.temple.district(language),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    val nearbyDist = GeoDistanceEngine.formatDistance(item.distanceKm, language)
                                    Text(
                                        text = if (isTelugu) "$nearbyDist • సరళ రేఖ" else "$nearbyDist • straight-line",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPlanPicker) {
        AlertDialog(
            onDismissRequest = { showPlanPicker = false },
            title = { Text(if (isTelugu) "యాత్ర ప్లాన్‌లో చేర్చండి" else "Add to Pilgrimage Plan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (plans.isNotEmpty()) {
                        plans.forEach { plan ->
                            val alreadyIn = plan.stops.any { it.templeId == temple.id }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (alreadyIn) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !alreadyIn) {
                                        onAddToPlan(plan.id, temple.id)
                                        showPlanPicker = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(plan.title, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = if (alreadyIn) {
                                                if (isTelugu) "ఇప్పటికే చేర్చబడింది" else "Already in plan"
                                            } else {
                                                "${plan.stops.size} stops"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (alreadyIn) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                    OutlinedTextField(
                        value = newPlanTitle,
                        onValueChange = { newPlanTitle = it.take(60) },
                        label = { Text(if (isTelugu) "లేదా కొత్త యాత్ర పేరు" else "Or new plan name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("new_plan_title_dialog_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = newPlanTitle.trim().isNotEmpty(),
                    onClick = {
                        onCreatePlanWithTemple(newPlanTitle.trim(), temple.id)
                        newPlanTitle = ""
                        showPlanPicker = false
                    },
                    modifier = Modifier.testTag("create_plan_from_temple_btn")
                ) {
                    Text(if (isTelugu) "కొత్త ప్లాన్ సృష్టించండి" else "Create & Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPlanPicker = false }) {
                    Text(if (isTelugu) "మూసివేయి" else "Close")
                }
            }
        )
    }

    if (showDirectionsCaution) {
        AlertDialog(
            onDismissRequest = { showDirectionsCaution = false },
            title = {
                Text(
                    if (isTelugu) "సుమారు స్థాన గమనిక" else "Approximate Location Notice",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    if (isTelugu) {
                        "ఈ ఆలయ కోఆర్డినేట్లు సుమారు ప్రాంత/పట్టణ సూచన మాత్రమే (ప్రవేశ ద్వారం పిన్ క్షేత్ర స్థాయిలో నిర్ధారించబడలేదు). ప్రయాణానికి ముందు మీ మ్యాప్స్ యాప్‌లో ఖచ్చితమైన ఆలయ ప్రవేశ ద్వారాన్ని సరిచూసుకోండి."
                    } else {
                        "These coordinates are an approximate locality reference (entrance pin is not field-verified). Please confirm the exact temple entrance pin inside your maps app before traveling."
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showDirectionsCaution = false }) {
                    Text(if (isTelugu) "రద్దు" else "Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDirectionsCaution = false
                        TempleIntentsHelper.openDirections(context, temple, language, onShowMessage)
                    },
                    modifier = Modifier.testTag("temple_directions_confirm_btn")
                ) {
                    Text(if (isTelugu) "మ్యాప్స్ తెరవండి" else "Continue to Maps")
                }
            }
        )
    }
}
