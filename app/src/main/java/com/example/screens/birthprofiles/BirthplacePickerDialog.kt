package com.example.screens.birthprofiles

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.astrology.birthplace.BirthplaceCatalog
import com.example.astrology.birthplace.BirthplaceInputValidator
import com.example.astrology.birthplace.ManualBirthplaceValidation
import com.example.astrology.birthplace.SelectedBirthplace
import com.example.data.model.Language

@Composable
fun BirthplacePickerDialog(
    language: Language,
    initialBirthplace: SelectedBirthplace?,
    onSelect: (SelectedBirthplace) -> Unit,
    onDismiss: () -> Unit,
    startOnManualTab: Boolean = false,
) {
    val isTe = language == Language.TELUGU
    var activeTab by remember(startOnManualTab, initialBirthplace?.isManual) {
        mutableIntStateOf(if (startOnManualTab || initialBirthplace?.isManual == true) 1 else 0)
    }
    var searchQuery by remember { mutableStateOf("") }
    var stateFilter by remember { mutableStateOf<String?>(null) }

    var manualName by remember(initialBirthplace) { mutableStateOf(initialBirthplace?.name.orEmpty()) }
    var manualDistrict by remember(initialBirthplace) { mutableStateOf(initialBirthplace?.district.orEmpty()) }
    var manualState by remember(initialBirthplace) { mutableStateOf(initialBirthplace?.state.orEmpty()) }
    var manualCountry by remember(initialBirthplace) { mutableStateOf(initialBirthplace?.country?.ifBlank { "India" } ?: "India") }
    var manualLat by remember(initialBirthplace) { mutableStateOf(initialBirthplace?.latitude?.toString().orEmpty()) }
    var manualLon by remember(initialBirthplace) { mutableStateOf(initialBirthplace?.longitude?.toString().orEmpty()) }
    var manualTz by remember(initialBirthplace) { mutableStateOf(initialBirthplace?.timeZoneId?.ifBlank { "Asia/Kolkata" } ?: "Asia/Kolkata") }
    var manualError by remember { mutableStateOf<String?>(null) }

    val results = remember(searchQuery, stateFilter) {
        BirthplaceCatalog.search(query = searchQuery, stateFilter = stateFilter)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isTe) "జన్మస్థలం ఎంచుకోండి" else "Select Birthplace",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("birthplace_picker_close_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = if (isTe) "మూసివేయి" else "Close",
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 320.dp, max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TabRow(selectedTabIndex = activeTab) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        modifier = Modifier.testTag("birthplace_tab_catalog"),
                        text = { Text(if (isTe) "నగరాల జాబితా" else "Search Places", maxLines = 1) },
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        modifier = Modifier.testTag("birthplace_tab_manual"),
                        text = { Text(if (isTe) "మాన్యువల్ నమోదు" else "Manual Entry", maxLines = 1) },
                    )
                }

                if (activeTab == 0) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                if (isTe) "నగరం, జిల్లా లేదా మారుపేరు..." else "City, district, Telugu or alias...",
                                fontSize = 13.sp,
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = if (isTe) "తుడిచివేయి" else "Clear",
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("birthplace_search_input"),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val filters = listOf(
                            null to (if (isTe) "అన్నీ (${BirthplaceCatalog.entries.size})" else "All (${BirthplaceCatalog.entries.size})"),
                            "Andhra Pradesh" to (if (isTe) "ఆంధ్రప్రదేశ్" else "Andhra Pradesh"),
                            "Telangana" to (if (isTe) "తెలంగాణ" else "Telangana"),
                        )
                        filters.forEach { (value, label) ->
                            FilterChip(
                                selected = stateFilter == value,
                                onClick = { stateFilter = value },
                                label = { Text(label, fontSize = 12.sp) },
                                modifier = Modifier.testTag("birthplace_filter_${value?.lowercase()?.replace(" ", "_") ?: "all"}"),
                            )
                        }
                    }

                    // Honest coverage & city-centroid notice
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isTe) BirthplaceCatalog.COVERAGE_NOTE_TE else BirthplaceCatalog.COVERAGE_NOTE_EN,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }

                    if (results.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = if (isTe) "ఈ పేరుతో నగరం కనుగొనబడలేదు." else "No matching place in offline catalog.",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(
                                onClick = {
                                    manualName = searchQuery.trim()
                                    activeTab = 1
                                },
                                modifier = Modifier.testTag("birthplace_switch_to_manual_btn"),
                            ) {
                                Icon(Icons.Default.EditLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isTe) "మాన్యువల్‌గా నమోదు చేయండి" else "Enter manually")
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(results, key = { it.id }) { entry ->
                                val isSelected = initialBirthplace?.catalogId == entry.id
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    },
                                    border = if (isSelected) {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                    } else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .clickable { onSelect(entry.toSelectedBirthplace()) }
                                        .testTag("birthplace_item_${entry.id}"),
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = entry.displayName(language),
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(
                                                text = entry.timeZoneId,
                                                fontSize = 10.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            text = "${entry.subtitle(language)} • ${entry.precision.label(language)}",
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (isTe) {
                                "జాబితాలో లేని గ్రామం లేదా విదేశీ నగరం కోసం ఖచ్చితమైన అక్షాంశం, రేఖాంశం మరియు IANA టైమ్‌జోన్ నమోదు చేయండి."
                            } else {
                                "For unlisted villages or international places, enter coordinates and a valid IANA timezone. This never alters Panchangam city or GPS."
                            },
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = manualName,
                            onValueChange = { manualName = it; manualError = null },
                            label = { Text(if (isTe) "జన్మస్థలం పేరు *" else "Place Name *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("manual_birthplace_name"),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = manualDistrict,
                                onValueChange = { manualDistrict = it },
                                label = { Text(if (isTe) "జిల్లా" else "District") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = manualState,
                                onValueChange = { manualState = it },
                                label = { Text(if (isTe) "రాష్ట్రం" else "State") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        OutlinedTextField(
                            value = manualCountry,
                            onValueChange = { manualCountry = it },
                            label = { Text(if (isTe) "దేశం" else "Country") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = manualLat,
                                onValueChange = { manualLat = it; manualError = null },
                                label = { Text(if (isTe) "అక్షాంశం *" else "Latitude *") },
                                placeholder = { Text("15.5036") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("manual_birthplace_lat"),
                            )
                            OutlinedTextField(
                                value = manualLon,
                                onValueChange = { manualLon = it; manualError = null },
                                label = { Text(if (isTe) "రేఖాంశం *" else "Longitude *") },
                                placeholder = { Text("80.0445") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("manual_birthplace_lon"),
                            )
                        }
                        OutlinedTextField(
                            value = manualTz,
                            onValueChange = { manualTz = it; manualError = null },
                            label = { Text(if (isTe) "IANA టైమ్‌జోన్ *" else "IANA Timezone *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("manual_birthplace_tz"),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            BirthplaceCatalog.commonTimeZonePresets.forEach { tz ->
                                FilterChip(
                                    selected = manualTz.trim() == tz,
                                    onClick = { manualTz = tz; manualError = null },
                                    label = { Text(tz, fontSize = 11.sp) },
                                )
                            }
                        }
                        manualError?.let { err ->
                            Text(
                                text = err,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("manual_birthplace_error"),
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isTe) "రద్దు" else "Cancel")
            }
        },
        confirmButton = {
            if (activeTab == 1) {
                Button(
                    onClick = {
                        when (
                            val res = BirthplaceInputValidator.validateManualEntry(
                                name = manualName,
                                district = manualDistrict,
                                state = manualState,
                                country = manualCountry,
                                latitudeText = manualLat,
                                longitudeText = manualLon,
                                timeZoneId = manualTz,
                            )
                        ) {
                            is ManualBirthplaceValidation.Valid -> onSelect(res.birthplace)
                            is ManualBirthplaceValidation.Invalid -> manualError = res.message(language)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("manual_birthplace_apply_btn"),
                ) {
                    Text(if (isTe) "జన్మస్థలం ఎంచుకో" else "Use Place")
                }
            }
        },
    )
}
