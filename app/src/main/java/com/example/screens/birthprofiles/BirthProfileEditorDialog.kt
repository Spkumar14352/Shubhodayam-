package com.example.screens.birthprofiles

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.astrology.birthplace.SelectedBirthplace
import com.example.astrology.birthprofile.BirthChartReadinessValidator
import com.example.astrology.birthprofile.BirthProfile
import com.example.astrology.birthprofile.BirthTimeAccuracy
import com.example.astrology.birthprofile.CalculationReadiness
import com.example.data.model.Language
import com.example.data.phase4c.FamilyProfile
import com.example.data.phase4c.RelationshipPreset
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

private val editorDateFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val editorTimeFmt = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)

@Composable
fun BirthProfileEditorDialog(
    language: Language,
    existingProfile: BirthProfile?,
    familyProfiles: List<FamilyProfile>,
    validator: BirthChartReadinessValidator = remember { BirthChartReadinessValidator() },
    isSaving: Boolean = false,
    onSave: (BirthProfile) -> Unit,
    onDismiss: () -> Unit,
) {
    val isTe = language == Language.TELUGU
    val context = LocalContext.current

    var displayName by remember { mutableStateOf(existingProfile?.displayName.orEmpty()) }
    var relationship by remember { mutableStateOf(existingProfile?.relationship.orEmpty()) }
    var linkedFamilyId by remember { mutableStateOf(existingProfile?.linkedFamilyProfileId) }
    var birthDate by remember { mutableStateOf(existingProfile?.birthDate) }
    var birthTime by remember { mutableStateOf(existingProfile?.effectiveBirthTime()) }
    var accuracy by remember { mutableStateOf(existingProfile?.birthTimeAccuracy ?: BirthTimeAccuracy.EXACT) }
    var uncertaintyMinutes by remember {
        mutableStateOf(existingProfile?.uncertaintyMinutes ?: BirthChartReadinessValidator.DEFAULT_APPROX_UNCERTAINTY_MIN)
    }
    var selectedBirthplace by remember { mutableStateOf(existingProfile?.birthplace) }
    var explicitOffsetSeconds by remember { mutableStateOf(existingProfile?.explicitUtcOffsetSeconds) }
    var showBirthplacePicker by remember { mutableStateOf(false) }
    var startPickerOnManualTab by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    val draftReadiness: CalculationReadiness? = remember(
        birthDate,
        birthTime,
        accuracy,
        uncertaintyMinutes,
        selectedBirthplace,
        explicitOffsetSeconds,
    ) {
        val date = birthDate ?: return@remember null
        val place = selectedBirthplace ?: return@remember null
        validator.evaluate(
            BirthProfile(
                id = existingProfile?.id ?: "draft",
                displayName = displayName.ifBlank { "draft" },
                relationship = relationship.ifBlank { null },
                linkedFamilyProfileId = linkedFamilyId,
                birthDate = date,
                birthTime = if (accuracy == BirthTimeAccuracy.UNKNOWN) null else birthTime,
                birthTimeAccuracy = accuracy,
                uncertaintyMinutes = if (accuracy == BirthTimeAccuracy.APPROXIMATE) uncertaintyMinutes else null,
                birthplace = place,
                explicitUtcOffsetSeconds = if (accuracy == BirthTimeAccuracy.UNKNOWN) null else explicitOffsetSeconds,
            ),
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = when {
                    existingProfile != null && isTe -> "జన్మ వివరాలు సవరించు"
                    existingProfile != null -> "Edit Birth Details"
                    isTe -> "కొత్త జన్మ వివరాలు"
                    else -> "New Birth Profile"
                },
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it; formError = null },
                    label = { Text(if (isTe) "పేరు *" else "Display Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("birth_profile_name_input"),
                )

                Text(
                    text = if (isTe) "బంధం (ఐచ్ఛికం)" else "Relationship (Optional)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    RelationshipPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = relationship == preset.key,
                            onClick = { relationship = if (relationship == preset.key) "" else preset.key },
                            label = { Text(preset.label(language), fontSize = 11.5.sp) },
                        )
                    }
                }

                // Optional non-destructive link to existing Family Profile
                if (familyProfiles.isNotEmpty()) {
                    Text(
                        text = if (isTe) "కుటుంబ సభ్యునితో అనుసంధానం (ఐచ్ఛికం)" else "Link Family Member (Optional)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = linkedFamilyId == null,
                            onClick = { linkedFamilyId = null },
                            label = { Text(if (isTe) "లేదు" else "None", fontSize = 11.5.sp) },
                        )
                        familyProfiles.forEach { fp ->
                            FilterChip(
                                selected = linkedFamilyId == fp.id,
                                onClick = {
                                    linkedFamilyId = fp.id
                                    if (displayName.isBlank()) displayName = fp.displayName
                                    if (relationship.isBlank()) relationship = fp.relationship
                                    if (birthDate == null && fp.birthDate != null) birthDate = fp.birthDate
                                },
                                label = { Text(fp.displayName, fontSize = 11.5.sp) },
                            )
                        }
                    }
                }

                HorizontalDivider()

                // Date of Birth picker
                Text(
                    text = if (isTe) "పుట్టిన తేదీ *" else "Date of Birth *",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = {
                        val initial = birthDate ?: LocalDate.of(1995, 1, 1)
                        val dlg = DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                birthDate = LocalDate.of(y, m + 1, d)
                                explicitOffsetSeconds = null
                                formError = null
                            },
                            initial.year,
                            initial.monthValue - 1,
                            initial.dayOfMonth,
                        )
                        dlg.datePicker.maxDate = System.currentTimeMillis()
                        dlg.show()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("birth_profile_date_btn"),
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = birthDate?.format(editorDateFmt)
                            ?: if (isTe) "పుట్టిన తేదీని ఎంచుకోండి" else "Choose Date of Birth",
                    )
                }

                // Birth Time Accuracy Selector
                Text(
                    text = if (isTe) "పుట్టిన సమయం ఖచ్చితత్వం *" else "Birth Time Accuracy *",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BirthTimeAccuracy.entries.forEach { mode ->
                        val selected = accuracy == mode
                        Surface(
                            onClick = {
                                accuracy = mode
                                if (mode == BirthTimeAccuracy.UNKNOWN) {
                                    birthTime = null
                                    explicitOffsetSeconds = null
                                }
                                formError = null
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("accuracy_mode_${mode.name.lowercase()}"),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(
                                    text = mode.label(language),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = mode.warning(language),
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Time Picker — hidden when UNKNOWN so no time is ever fabricated
                if (accuracy != BirthTimeAccuracy.UNKNOWN) {
                    Text(
                        text = if (isTe) "పుట్టిన సమయం *" else "Birth Time *",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = {
                            val init = birthTime ?: LocalTime.of(8, 0)
                            TimePickerDialog(
                                context,
                                { _, h, m ->
                                    birthTime = LocalTime.of(h, m)
                                    explicitOffsetSeconds = null
                                    formError = null
                                },
                                init.hour,
                                init.minute,
                                false,
                            ).show()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("birth_profile_time_btn"),
                    ) {
                        Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = birthTime?.format(editorTimeFmt)
                                ?: if (isTe) "పుట్టిన సమయం ఎంచుకోండి" else "Choose Local Birth Time",
                        )
                    }

                    if (accuracy == BirthTimeAccuracy.APPROXIMATE) {
                        Text(
                            text = if (isTe) "సమయ అనిశ్చితి పరిధి" else "Estimated Uncertainty Window",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            BirthProfile.UNCERTAINTY_PRESET_MINUTES.forEach { mins ->
                                FilterChip(
                                    selected = uncertaintyMinutes == mins,
                                    onClick = { uncertaintyMinutes = mins },
                                    label = { Text("±$mins min", fontSize = 11.5.sp) },
                                )
                            }
                        }
                    }
                }

                // Birthplace Selector
                Text(
                    text = if (isTe) "జన్మస్థలం *" else "Birthplace *",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = { showBirthplacePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("birth_profile_place_btn"),
                ) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = selectedBirthplace?.let {
                            "${it.displayName(language)} (${it.timeZoneId})"
                        } ?: if (isTe) "జన్మస్థలం ఎంచుకోండి" else "Choose Birthplace",
                    )
                }

                selectedBirthplace?.let { bp ->
                    val radiusNote = bp.effectiveUncertaintyRadiusKm()?.let { r ->
                        if (isTe) " • ~${r.toInt()} కి.మీ. కేంద్ర పరిధి" else " • ~${r.toInt()} km centroid radius"
                    }.orEmpty()
                    Text(
                        text = "${bp.coordinatesLabel()} • ${bp.precision.label(language)}$radiusNote",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (bp.precision.isApproximateCentroid) {
                        TextButton(
                            onClick = {
                                startPickerOnManualTab = true
                                showBirthplacePicker = true
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("birth_profile_refine_coords_btn"),
                        ) {
                            Text(
                                text = if (isTe) {
                                    "ఖచ్చితమైన అక్షాంశాలు నమోదు చేయండి (GPS అవసరం లేదు)"
                                } else {
                                    "Refine coordinates manually (no GPS)"
                                },
                                fontSize = 11.5.sp,
                            )
                        }
                    }
                }

                // Live readiness preview + explicit ambiguous DST resolution
                draftReadiness?.let { readiness ->
                    val isOk = readiness is CalculationReadiness.Ready
                    val isError = readiness is CalculationReadiness.InvalidBirthplace ||
                        readiness is CalculationReadiness.UnsupportedCalculationDate ||
                        readiness is CalculationReadiness.UnresolvedTimeZone
                    Surface(
                        color = when {
                            isOk -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            isError -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                            else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("birth_profile_readiness_preview"),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isOk) Icons.Default.CheckCircle else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = when {
                                        isOk -> MaterialTheme.colorScheme.primary
                                        isError -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.onSecondaryContainer
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = readiness.label(language),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                )
                            }
                            Text(
                                text = readiness.message(language),
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                            )
                            if (readiness is CalculationReadiness.UnresolvedTimeZone && readiness.isAmbiguous) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOfNotNull(readiness.earlierOffset, readiness.laterOffset).forEach { off: ZoneOffset ->
                                        FilterChip(
                                            selected = explicitOffsetSeconds == off.totalSeconds,
                                            onClick = { explicitOffsetSeconds = off.totalSeconds },
                                            label = { Text("UTC$off", fontSize = 11.5.sp) },
                                            modifier = Modifier.testTag("dst_offset_${off.totalSeconds}"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                formError?.let { err ->
                    Text(
                        text = err,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("birth_profile_form_error"),
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text(if (isTe) "రద్దు" else "Cancel")
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = {
                    val cleanName = displayName.trim()
                    val date = birthDate
                    val place = selectedBirthplace
                    when {
                        cleanName.isEmpty() -> {
                            formError = if (isTe) "దయచేసి పేరును నమోదు చేయండి." else "Please enter a display name."
                        }
                        date == null -> {
                            formError = if (isTe) "దయచేసి పుట్టిన తేదీని ఎంచుకోండి." else "Please select a date of birth."
                        }
                        date.isAfter(LocalDate.now()) -> {
                            formError = if (isTe) "పుట్టిన తేదీ భవిష్యత్తులో ఉండకూడదు." else "Date of birth cannot be in the future."
                        }
                        accuracy != BirthTimeAccuracy.UNKNOWN && birthTime == null -> {
                            formError = if (isTe) "దయచేసి పుట్టిన సమయం ఎంచుకోండి లేదా 'సమయం తెలియదు' అని ఎంచుకోండి."
                            else "Select local birth time, or choose Unknown birth time."
                        }
                        place == null -> {
                            formError = if (isTe) "దయచేసి జన్మస్థలం ఎంచుకోండి." else "Please choose a birthplace."
                        }
                        else -> {
                            onSave(
                                BirthProfile(
                                    id = existingProfile?.id ?: UUID.randomUUID().toString(),
                                    displayName = cleanName,
                                    relationship = relationship.trim().takeIf { it.isNotEmpty() },
                                    linkedFamilyProfileId = linkedFamilyId,
                                    birthDate = date,
                                    birthTime = if (accuracy == BirthTimeAccuracy.UNKNOWN) null else birthTime,
                                    birthTimeAccuracy = accuracy,
                                    uncertaintyMinutes = if (accuracy == BirthTimeAccuracy.APPROXIMATE) uncertaintyMinutes else null,
                                    birthplace = place,
                                    explicitUtcOffsetSeconds = if (accuracy == BirthTimeAccuracy.UNKNOWN) null else explicitOffsetSeconds,
                                    createdAtMs = existingProfile?.createdAtMs ?: System.currentTimeMillis(),
                                    updatedAtMs = System.currentTimeMillis(),
                                ),
                            )
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("birth_profile_save_btn"),
            ) {
                Text(
                    when {
                        isSaving && isTe -> "సేవ్ అవుతోంది..."
                        isSaving -> "Saving..."
                        isTe -> "సేవ్ చేయండి"
                        else -> "Save Profile"
                    },
                )
            }
        },
    )

    if (showBirthplacePicker) {
        BirthplacePickerDialog(
            language = language,
            initialBirthplace = selectedBirthplace,
            startOnManualTab = startPickerOnManualTab,
            onSelect = { bp ->
                selectedBirthplace = bp
                explicitOffsetSeconds = null
                formError = null
                showBirthplacePicker = false
                startPickerOnManualTab = false
            },
            onDismiss = {
                showBirthplacePicker = false
                startPickerOnManualTab = false
            },
        )
    }
}
