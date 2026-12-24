package com.example.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.City
import com.example.data.model.CityData
import com.example.data.model.Language
import com.example.location.LocationRequestMode
import com.example.location.TempleDiscoveryOrigin

/**
 * Reusable ad-free Smart Location Selector for Temple Discovery & Pilgrimage Planner.
 * Separates device GPS origin (in-memory only) from the persisted Panchangam city.
 */
@Composable
fun SmartLocationSelectorDialog(
    language: Language,
    activeOrigin: TempleDiscoveryOrigin,
    panchangCity: City,
    recentLocationIds: List<String>,
    isFetchingLocation: Boolean,
    hasLocationOverride: Boolean,
    onRequestCurrentLocation: (LocationRequestMode) -> Unit,
    onRefreshLocation: () -> Unit,
    onCancelLocationFetch: () -> Unit,
    onSelectManualCity: (City) -> Unit,
    onClearLocationPreference: () -> Unit,
    onApplyCityToPanchangam: (City) -> Unit,
    onDismiss: () -> Unit
) {
    val isTelugu = language == Language.TELUGU
    var query by remember { mutableStateOf("") }
    var requestMode by remember { mutableStateOf(LocationRequestMode.APPROXIMATE) }

    val recentCities = remember(recentLocationIds) {
        recentLocationIds.mapNotNull { CityData.getById(it) }.take(5)
    }
    val filteredCities = remember(query) { CityData.search(query) }
    val activeManualCity = (activeOrigin as? TempleDiscoveryOrigin.ManualCity)?.city
    val differsFromPanchang = activeManualCity != null && activeManualCity.id != panchangCity.id

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = if (isTelugu) "ప్రారంభ స్థానాన్ని ఎంచుకోండి" else "Choose Starting Location",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isTelugu) {
                        "ఇది ఆలయ దూరాలకు మాత్రమే • పంచాంగం నగరం వేరుగా ఉంటుంది"
                    } else {
                        "For temple distances only • Panchangam city stays separate"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Accuracy mode toggle (Approximate default for privacy minimization)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = requestMode == LocationRequestMode.APPROXIMATE,
                        onClick = { requestMode = LocationRequestMode.APPROXIMATE },
                        label = { Text(if (isTelugu) "సుమారు (గోప్యత)" else "Approximate") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("location_mode_approx_chip")
                    )
                    FilterChip(
                        selected = requestMode == LocationRequestMode.PRECISE,
                        onClick = { requestMode = LocationRequestMode.PRECISE },
                        label = { Text(if (isTelugu) "ఖచ్చితమైన GPS" else "Precise GPS") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("location_mode_precise_chip")
                    )
                }

                // Primary GPS action row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            if (isFetchingLocation) {
                                onCancelLocationFetch()
                            } else {
                                onRequestCurrentLocation(requestMode)
                                onDismiss()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("use_current_location_btn")
                    ) {
                        if (isFetchingLocation) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isTelugu) "రద్దు చేయండి" else "Cancel GPS")
                        } else {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isTelugu) "ప్రస్తుత స్థానం వాడండి" else "Use Current Location",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (activeOrigin is TempleDiscoveryOrigin.DeviceLocation && !isFetchingLocation) {
                        OutlinedButton(
                            onClick = {
                                onRefreshLocation()
                                onDismiss()
                            },
                            modifier = Modifier.testTag("refresh_location_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = if (isTelugu) "స్థానాన్ని రిఫ్రెష్ చేయండి" else "Refresh location",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Optional explicit action to also sync manual temple city to Panchangam
                if (differsFromPanchang && activeManualCity != null) {
                    OutlinedButton(
                        onClick = {
                            onApplyCityToPanchangam(activeManualCity)
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("apply_city_to_panchang_btn")
                    ) {
                        Text(
                            text = if (isTelugu) {
                                "పంచాంగానికి కూడా ${activeManualCity.nameTe} వాడండి"
                            } else {
                                "Use ${activeManualCity.nameEn} for Panchangam too"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Search cities / towns / districts (28 verified offline localities)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(
                            if (isTelugu) "నగరం, పట్టణం లేదా జిల్లా వెతకండి..."
                            else "Search city, town, or district..."
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Close, contentDescription = if (isTelugu) "క్లియర్" else "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("location_city_search_input")
                )

                // Recent locations chips
                if (recentCities.isNotEmpty() && query.isBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isTelugu) "ఇటీవల ఎంచుకున్నవి" else "Recent Locations",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(recentCities, key = { "recent_loc_${it.id}" }) { city ->
                                val selected = activeManualCity?.id == city.id
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        onSelectManualCity(city)
                                        onDismiss()
                                    },
                                    label = { Text(if (isTelugu) city.nameTe else city.nameEn) },
                                    modifier = Modifier.testTag("recent_city_chip_${city.id}")
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Verified manual city catalogue
                if (filteredCities.isEmpty()) {
                    Text(
                        text = if (isTelugu) {
                            "సరిపోలే నగరం కనుగొనబడలేదు. 'ప్రస్తుత స్థానం' ఉపయోగించండి లేదా మరొక పేరుతో వెతకండి."
                        } else {
                            "No matching locality in offline list. Try another name or use Current Location."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 230.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filteredCities, key = { it.id }) { city ->
                            val isActive = activeManualCity?.id == city.id
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                },
                                border = if (isActive) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                } else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectManualCity(city)
                                        onDismiss()
                                    }
                                    .testTag("manual_city_option_${city.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isTelugu) "${city.nameTe} (${city.nameEn})" else "${city.nameEn} (${city.nameTe})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (isTelugu) "${city.districtTe} • ${city.stateTe}" else "${city.districtEn} • ${city.stateEn}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isActive) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = if (isTelugu) "ఎంచుకోబడింది" else "Selected",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isTelugu) {
                        "గోప్యత: మీ GPS స్థానం ఫోన్ మెమరీలో మాత్రమే ఉంటుంది; ఎక్కడా సేవ్ లేదా షేర్ చేయబడదు."
                    } else {
                        "Privacy: GPS coordinates stay in memory only and are never saved or sent to servers."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        dismissButton = {
            if (activeOrigin is TempleDiscoveryOrigin.DeviceLocation || hasLocationOverride) {
                TextButton(
                    onClick = {
                        onClearLocationPreference()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("clear_location_pref_btn")
                ) {
                    Text(if (isTelugu) "రీసెట్" else "Reset")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("location_selector_close_btn")
            ) {
                Text(if (isTelugu) "మూసివేయి" else "Close")
            }
        }
    )
}
