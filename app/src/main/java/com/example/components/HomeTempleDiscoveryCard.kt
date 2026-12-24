package com.example.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.TempleHindu
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.City
import com.example.data.model.Language
import com.example.data.temple.GeoDistanceEngine
import com.example.data.temple.TempleCatalog
import com.example.data.temple.TempleUserState
import com.example.location.TempleDiscoveryOrigin

/**
 * Ad-free Home dashboard card highlighting the 2 nearest AP/TS temples from the selected city,
 * favorites/visited summary, and quick shortcuts into Temple Directory & Pilgrimage Planner.
 */
@Composable
fun HomeTempleDiscoveryCard(
    language: Language,
    selectedCity: City,
    templeUserState: TempleUserState,
    onOpenDirectory: () -> Unit,
    onOpenTemple: (String) -> Unit,
    onOpenPlanner: () -> Unit,
    templeOrigin: TempleDiscoveryOrigin? = null,
    modifier: Modifier = Modifier
) {
    val isTelugu = language == Language.TELUGU
    val effectiveOrigin = templeOrigin ?: TempleDiscoveryOrigin.ManualCity(selectedCity)
    val originLat = effectiveOrigin.latitude ?: selectedCity.latitude
    val originLon = effectiveOrigin.longitude ?: selectedCity.longitude
    val nearestTwo = remember(originLat, originLon) {
        GeoDistanceEngine.rankTemples(TempleCatalog.entries, originLat, originLon)
            .take(2)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("home_temple_discovery_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenDirectory() },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.TempleHindu,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(8.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isTelugu) "ఆలయ దర్శిని (AP & TS)" else "Temple Discovery (AP & TS)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    val originLabel = effectiveOrigin.displayLabel(language)
                    Text(
                        text = if (isTelugu) {
                            "$originLabel సమీప ఆలయాలు (సరళ రేఖ) • ${templeUserState.favoriteIds.size} ఇష్టమైనవి • ${templeUserState.visitedDatesByTempleId.size} దర్శించినవి"
                        } else {
                            "Near $originLabel (straight-line) • ${templeUserState.favoriteIds.size} saved • ${templeUserState.visitedDatesByTempleId.size} visited"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            nearestTwo.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenTemple(item.temple.id) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = item.temple.name(language),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val dStr = GeoDistanceEngine.formatDistance(item.distanceKm, language)
                    Text(
                        text = if (isTelugu) "$dStr • సరళ రేఖ" else "$dStr • straight-line",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenDirectory,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_open_temples_btn")
                ) {
                    Text(if (isTelugu) "ఆలయాలు చూడండి" else "Explore Temples")
                }
                OutlinedButton(
                    onClick = onOpenPlanner,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_open_planner_btn")
                ) {
                    Icon(Icons.Default.Route, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isTelugu) "యాత్ర ప్లానర్" else "Planner")
                }
            }
        }
    }
}
