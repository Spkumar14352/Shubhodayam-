package com.example.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PanchangNames
import com.example.data.model.Language
import com.example.data.model.RasiData
import com.example.data.phase4c.FamilyProfile
import com.example.data.phase4c.PersonalEvent
import com.example.data.phase4c.RelationshipPreset
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.ShubhodayaSpacing
import com.example.ui.theme.muhurthamColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val birthDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

@Composable
fun FamilyProfilesScreen(
    language: Language,
    profiles: List<FamilyProfile>,
    activeProfileId: String?,
    events: List<PersonalEvent>,
    numerologyProfileCount: Int,
    onBack: () -> Unit,
    onSelectActive: (String) -> Unit,
    onSaveProfile: (FamilyProfile) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onImportFromNumerology: () -> Int,
    onSaveEvent: (PersonalEvent) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onToggleEventEnabled: (String) -> Unit,
    onClearAllLocalData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors

    var searchQuery by remember { mutableStateOf("") }
    var editingProfile by remember { mutableStateOf<FamilyProfile?>(null) }
    var showAddProfileDialog by remember { mutableStateOf(false) }
    var pendingDeleteProfile by remember { mutableStateOf<FamilyProfile?>(null) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    var importBannerMessage by remember { mutableStateOf<String?>(null) }

    var editingEvent by remember { mutableStateOf<PersonalEvent?>(null) }
    var showAddEventDialog by remember { mutableStateOf(false) }
    var pendingDeleteEvent by remember { mutableStateOf<PersonalEvent?>(null) }

    val filteredProfiles = remember(profiles, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) profiles
        else profiles.filter {
            it.displayName.lowercase().contains(q) || it.relationship.lowercase().contains(q)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("family_profiles_screen")
    ) {
        // Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("family_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = if (isTelugu) "వెనక్కి" else "Back"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isTelugu) "నా కుటుంబం & కార్యక్రమాలు" else "My Family & Events",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isTelugu) "స్థానికంగా మాత్రమే భద్రపరచబడుతుంది" else "Stored locally on device only",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { showAddProfileDialog = true },
                    modifier = Modifier.testTag("add_family_profile_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = if (isTelugu) "సభ్యుడిని జోడించండి" else "Add family member",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Privacy Notice Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = muhurtham.goldSoftBg),
                    border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = muhurtham.goldAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isTelugu) {
                                "గోప్యతా హామీ: కుటుంబ వివరాలు, పుట్టినరోజులు మరియు వ్యక్తిగత కార్యక్రమాలు మీ ఫోన్‌లోనే ఉంటాయి. క్లౌడ్ బ్యాకప్, Supabase, Gemini లేదా విశ్లేషణలకు పంపబడవు. ఆధార్, ఫోన్ నంబర్ లేదా GPS అనుమతి అడగము."
                            } else {
                                "Local-only privacy: Family profiles and personal events stay strictly on this device. Excluded from cloud backup and never sent to Supabase, Gemini, or analytics. No Aadhaar, phone numbers, contacts, or GPS requested."
                            },
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Optional non-destructive import from existing Numerology profiles
            if (numerologyProfileCount > 0) {
                item {
                    OutlinedButton(
                        onClick = {
                            val count = onImportFromNumerology()
                            importBannerMessage = if (count > 0) {
                                if (isTelugu) "$count సంఖ్యాశాస్త్ర ప్రొఫైల్(లు) దిగుమతి చేయబడ్డాయి." else "Imported $count profile(s) from Numerology."
                            } else {
                                if (isTelugu) "అన్ని సంఖ్యాశాస్త్ర ప్రొఫైళ్ళు ఇప్పటికే జోడించబడ్డాయి." else "All Numerology profiles are already imported."
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_numerology_profiles_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (isTelugu) "సంఖ్యాశాస్త్ర ప్రొఫైళ్ళను దిగుమతి ($numerologyProfileCount)" else "Import from Numerology ($numerologyProfileCount)"
                        )
                    }
                    importBannerMessage?.let { msg ->
                        Text(
                            text = msg,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            // Search bar (when >= 2 profiles)
            if (profiles.size >= 2) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        label = { Text(if (isTelugu) "సభ్యులను వెతకండి" else "Search family profiles") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("family_search_input")
                    )
                }
            }

            // Family Profiles Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isTelugu) "కుటుంబ సభ్యులు (${profiles.size})" else "Family Profiles (${profiles.size})",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Button(
                        onClick = { showAddProfileDialog = true },
                        modifier = Modifier.testTag("add_family_profile_inline_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isTelugu) "సభ్యుడు" else "Add")
                    }
                }
            }

            if (filteredProfiles.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.People, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isTelugu) {
                                    "ఇంకా కుటుంబ సభ్యుల ప్రొఫైళ్ళు లేవు. వ్యక్తిగత పుట్టినరోజులు, రాశి/నక్షత్ర గమనికలు మరియు రిమైండర్ల కోసం జోడించండి."
                                } else {
                                    "No family profiles yet. Add profiles optionally to track manual Rasi/Nakshatra selections and link birthdays or anniversaries."
                                },
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredProfiles, key = { it.id }) { profile ->
                    FamilyProfileCard(
                        language = language,
                        profile = profile,
                        isActive = profile.id == activeProfileId,
                        onSelectActive = { onSelectActive(profile.id) },
                        onEdit = { editingProfile = profile },
                        onDelete = { pendingDeleteProfile = profile }
                    )
                }
            }

            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            }

            // Personal Events Management Section
            item {
                PersonalEventsSection(
                    language = language,
                    events = events,
                    profiles = profiles,
                    onAddClick = { showAddEventDialog = true },
                    onEditClick = { editingEvent = it },
                    onDeleteClick = { pendingDeleteEvent = it },
                    onToggleEnabled = { onToggleEventEnabled(it.id) }
                )
            }

            // Delete All Local Data Safety Control
            if (profiles.isNotEmpty() || events.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { showClearAllDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_all_family_data_btn")
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isTelugu) "అన్ని స్థానిక కుటుంబ & కార్యక్రమ డేటా తొలగించండి" else "Delete All Local Family & Event Data")
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showAddProfileDialog || editingProfile != null) {
        FamilyProfileEditorDialog(
            language = language,
            existing = editingProfile,
            onDismiss = {
                showAddProfileDialog = false
                editingProfile = null
            },
            onSave = { model ->
                onSaveProfile(model)
                showAddProfileDialog = false
                editingProfile = null
            }
        )
    }

    pendingDeleteProfile?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteProfile = null },
            title = { Text(if (isTelugu) "ప్రొఫైల్ తొలగించాలా?" else "Delete Profile?") },
            text = {
                Text(
                    if (isTelugu) {
                        "${target.displayName} ప్రొఫైల్ తొలగించబడుతుంది. దీనికి అనుసంధానమైన వ్యక్తిగత కార్యక్రమాలు అలాగే ఉంటాయి (అన్-లింక్ అవుతాయి)."
                    } else {
                        "Delete ${target.displayName}? Linked personal events will remain safely unlinked."
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteProfile = null }) {
                    Text(if (isTelugu) "రద్దు" else "Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProfile(target.id)
                        pendingDeleteProfile = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (isTelugu) "తొలగించు" else "Delete")
                }
            }
        )
    }

    if (showAddEventDialog || editingEvent != null) {
        PersonalEventEditorDialog(
            language = language,
            initialDate = editingEvent?.eventDate ?: LocalDate.now(),
            existing = editingEvent,
            profiles = profiles,
            onDismiss = {
                showAddEventDialog = false
                editingEvent = null
            },
            onSave = { model ->
                onSaveEvent(model)
                showAddEventDialog = false
                editingEvent = null
            }
        )
    }

    pendingDeleteEvent?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteEvent = null },
            title = { Text(if (isTelugu) "కార్యక్రమం తొలగించాలా?" else "Delete Event?") },
            text = { Text(target.title) },
            dismissButton = {
                TextButton(onClick = { pendingDeleteEvent = null }) {
                    Text(if (isTelugu) "రద్దు" else "Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEvent(target.id)
                        pendingDeleteEvent = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (isTelugu) "తొలగించు" else "Delete")
                }
            }
        )
    }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text(if (isTelugu) "అన్ని స్థానిక డేటా తొలగించాలా?" else "Delete All Local Data?") },
            text = {
                Text(
                    if (isTelugu) {
                        "అన్ని కుటుంబ ప్రొఫైళ్ళు మరియు వ్యక్తిగత కార్యక్రమాలు శాశ్వతంగా తొలగించబడతాయి. ఈ చర్యను రద్దు చేయలేరు."
                    } else {
                        "All family profiles and personal events will be permanently erased from this device. This cannot be undone."
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) {
                    Text(if (isTelugu) "రద్దు" else "Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllLocalData()
                        showClearAllDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (isTelugu) "అన్నీ తొలగించు" else "Erase All")
                }
            }
        )
    }
}

@Composable
private fun FamilyProfileCard(
    language: Language,
    profile: FamilyProfile,
    isActive: Boolean,
    onSelectActive: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isTelugu = language == Language.TELUGU
    val rasiLabel = remember(profile.rasiId, language) {
        profile.rasiId?.let { id ->
            val r = RasiData.allRasis.firstOrNull { it.id == id }
            r?.let { if (isTelugu) "${it.symbol} ${it.nameTe}" else "${it.symbol} ${it.nameEn}" }
        }
    }
    val nakshatraLabel = remember(profile.nakshatraId, language) {
        profile.nakshatraId?.toIntOrNull()?.let { id ->
            val n = PanchangNames.nakshatras.firstOrNull { it.id == id }
            n?.let { if (isTelugu) it.nameTe else it.nameEn }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelectActive)
            .testTag("family_profile_card_${profile.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (isActive) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = profile.displayName.take(1).uppercase(),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = profile.displayName,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isActive) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = if (isTelugu) "యాక్టివ్ ప్రొఫైల్" else "Active profile",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = profile.relationship + (profile.birthDate?.let { " • ${it.format(birthDateFormatter)}" } ?: ""),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("family_profile_edit_${profile.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = if (isTelugu) "సవరించండి" else "Edit profile",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("family_profile_delete_${profile.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = if (isTelugu) "తొలగించు" else "Delete profile",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (rasiLabel != null || nakshatraLabel != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = buildString {
                        if (rasiLabel != null) append("${if (isTelugu) "రాశి" else "Rasi"}: $rasiLabel")
                        if (rasiLabel != null && nakshatraLabel != null) append(" • ")
                        if (nakshatraLabel != null) append("${if (isTelugu) "నక్షత్రం" else "Nakshatra"}: $nakshatraLabel")
                        append(if (isTelugu) " (స్వయంగా ఎంచుకున్నది)" else " (Manual)")
                    },
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (!profile.remindersEnabled) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isTelugu) "ఈ సభ్యుని రిమైండర్లు ఆఫ్‌లో ఉన్నాయి" else "Reminders muted for this profile",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FamilyProfileEditorDialog(
    language: Language,
    existing: FamilyProfile?,
    onDismiss: () -> Unit,
    onSave: (FamilyProfile) -> Unit
) {
    val context = LocalContext.current
    val isTelugu = language == Language.TELUGU

    var displayName by remember(existing) { mutableStateOf(existing?.displayName.orEmpty()) }
    var relationship by remember(existing) { mutableStateOf(existing?.relationship ?: "Self") }
    var birthDate by remember(existing) { mutableStateOf(existing?.birthDate) }
    var birthTime by remember(existing) { mutableStateOf(existing?.birthTime.orEmpty()) }
    var birthCity by remember(existing) { mutableStateOf(existing?.birthCity.orEmpty()) }
    var rasiId by remember(existing) { mutableStateOf(existing?.rasiId) }
    var nakshatraId by remember(existing) { mutableStateOf(existing?.nakshatraId) }
    var remindersEnabled by remember(existing) { mutableStateOf(existing?.remindersEnabled ?: true) }
    var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val timeInvalid = birthTime.isNotBlank() && !Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(birthTime.trim())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) {
                    if (isTelugu) "కుటుంబ సభ్యుని జోడించు" else "Add Family Member"
                } else {
                    if (isTelugu) "ప్రొఫైల్ సవరించండి" else "Edit Family Profile"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = {
                        displayName = it
                        errorText = null
                    },
                    label = { Text(if (isTelugu) "పేరు *" else "Display Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("family_name_input")
                )

                Text(
                    text = if (isTelugu) "బంధం" else "Relationship",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RelationshipPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = relationship == preset.key,
                            onClick = { relationship = preset.key },
                            label = { Text(preset.label(language), fontSize = 11.5.sp) }
                        )
                    }
                }

                // Optional Birth Date
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val d = birthDate ?: LocalDate.of(1995, 1, 1)
                            DatePickerDialog(
                                context,
                                { _, y, m, day -> birthDate = LocalDate.of(y, m + 1, day) },
                                d.year,
                                d.monthValue - 1,
                                d.dayOfMonth
                            ).show()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = birthDate?.let {
                                    (if (isTelugu) "పుట్టిన తేదీ: " else "Birth date: ") + it.format(birthDateFormatter)
                                } ?: if (isTelugu) "పుట్టిన తేదీ (ఐచ్ఛికం)" else "Birth date (optional)",
                                fontSize = 13.sp
                            )
                        }
                        if (birthDate != null) {
                            Text(
                                text = if (isTelugu) "తొలగించు" else "Clear",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.clickable { birthDate = null }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = birthTime,
                    onValueChange = { birthTime = it },
                    label = { Text(if (isTelugu) "పుట్టిన సమయం (ఐచ్ఛికం, HH:mm)" else "Birth time (optional, HH:mm)") },
                    isError = timeInvalid,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = birthCity,
                    onValueChange = { birthCity = it },
                    label = { Text(if (isTelugu) "పుట్టిన నగరం (ఐచ్ఛికం)" else "Birth place/city (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Manual Rasi Picker (honestly labeled as manual)
                Text(
                    text = if (isTelugu) "రాశి — స్వయంగా ఎంచుకోండి (ఐచ్ఛికం)" else "Rasi — Manual Selection (optional)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = rasiId == null,
                        onClick = { rasiId = null },
                        label = { Text(if (isTelugu) "వద్దు" else "None", fontSize = 11.5.sp) }
                    )
                    RasiData.allRasis.forEach { r ->
                        FilterChip(
                            selected = rasiId == r.id,
                            onClick = { rasiId = r.id },
                            label = {
                                Text(
                                    if (isTelugu) "${r.symbol} ${r.nameTe}" else "${r.symbol} ${r.nameEn}",
                                    fontSize = 11.5.sp
                                )
                            }
                        )
                    }
                }

                // Manual Nakshatra Picker (honestly labeled as manual)
                Text(
                    text = if (isTelugu) "నక్షత్రం — స్వయంగా ఎంచుకోండి (ఐచ్ఛికం)" else "Nakshatra — Manual Selection (optional)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = nakshatraId == null,
                        onClick = { nakshatraId = null },
                        label = { Text(if (isTelugu) "వద్దు" else "None", fontSize = 11.5.sp) }
                    )
                    PanchangNames.nakshatras.forEach { n ->
                        FilterChip(
                            selected = nakshatraId == n.id.toString(),
                            onClick = { nakshatraId = n.id.toString() },
                            label = { Text(if (isTelugu) n.nameTe else n.nameEn, fontSize = 11.5.sp) }
                        )
                    }
                }

                Text(
                    text = if (isTelugu) {
                        "గమనిక: రాశి మరియు నక్షత్ర ఎంపికలు మీ స్వంత నమోదు (మాన్యువల్) మాత్రమే; ఆటోమేటిక్ జన్మకుండలి గణన కాదు."
                    } else {
                        "Note: Rasi and Nakshatra are manual user entries for cultural reference — not computed astrological birth charts."
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isTelugu) "ఈ సభ్యుని రిమైండర్లు" else "Enable linked reminders",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Switch(
                        checked = remindersEnabled,
                        onCheckedChange = { remindersEnabled = it }
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(if (isTelugu) "గమనికలు (ఐచ్ఛికం)" else "Notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorText != null) {
                    Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isTelugu) "రద్దు" else "Cancel")
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = displayName.trim()
                    if (trimmed.isEmpty()) {
                        errorText = if (isTelugu) "దయచేసి పేరు నమోదు చేయండి." else "Display name is required."
                        return@Button
                    }
                    if (timeInvalid) {
                        errorText = if (isTelugu) "సమయాన్ని HH:mm ఫార్మాట్‌లో ఇవ్వండి." else "Use HH:mm format (e.g., 06:30)."
                        return@Button
                    }
                    val model = (existing ?: FamilyProfile(displayName = trimmed)).copy(
                        displayName = trimmed,
                        relationship = relationship,
                        birthDate = birthDate,
                        birthTime = birthTime.trim().ifBlank { null },
                        birthCity = birthCity.trim().ifBlank { null },
                        rasiId = rasiId,
                        nakshatraId = nakshatraId,
                        isManualRasi = true,
                        isManualNakshatra = true,
                        remindersEnabled = remindersEnabled,
                        notes = notes.trim()
                    )
                    onSave(model)
                },
                modifier = Modifier.testTag("family_save_btn")
            ) {
                Text(if (isTelugu) "సేవ్ చేయండి" else "Save")
            }
        }
    )
}
