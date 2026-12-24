package com.example.screens.birthprofiles

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.astrology.birthprofile.BirthChartReadinessValidator
import com.example.astrology.birthprofile.BirthProfile
import com.example.astrology.birthprofile.BirthProfilesState
import com.example.astrology.birthprofile.BirthTimeAccuracy
import com.example.astrology.birthprofile.CalculationReadiness
import com.example.astrology.birthprofile.SaveBirthProfileResult
import com.example.astrology.birthprofile.StorageError
import com.example.data.model.Language
import com.example.data.phase4c.FamilyProfile
import com.example.ui.theme.BrandAntiqueGold
import com.example.ui.theme.BrandCream
import com.example.ui.theme.BrandDeepTeal
import com.example.ui.theme.BrandSecondaryTeal
import java.time.format.DateTimeFormatter
import java.util.Locale

private val cardDateFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val cardTimeFmt = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)

@Composable
fun BirthProfilesScreen(
    language: Language,
    state: BirthProfilesState,
    familyProfiles: List<FamilyProfile>,
    onBack: () -> Unit,
    onSelectActive: (String) -> Unit,
    onSaveProfile: (BirthProfile) -> SaveBirthProfileResult,
    onDeleteProfile: (String) -> Unit,
    onClearAllProfiles: () -> Unit,
    onDismissErrorBanner: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }
    val isTe = language == Language.TELUGU
    val validator = remember { BirthChartReadinessValidator() }

    var searchQuery by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<BirthProfile?>(null) }
    var pendingDelete by remember { mutableStateOf<BirthProfile?>(null) }
    var showClearAllConfirm by remember { mutableStateOf(false) }

    val filteredProfiles = remember(state.profiles, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) state.profiles
        else state.profiles.filter {
            it.displayName.lowercase().contains(q) ||
                it.relationship.orEmpty().lowercase().contains(q) ||
                it.birthplace.name.lowercase().contains(q) ||
                it.birthplace.nameTe.orEmpty().lowercase().contains(q) ||
                it.birthplace.district.lowercase().contains(q)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("birth_profiles_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingProfile = null
                    showEditor = true
                },
                containerColor = BrandAntiqueGold,
                contentColor = BrandDeepTeal,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = {
                    Text(
                        text = if (isTe) "కొత్త ప్రొఫైల్" else "Add Profile",
                        fontWeight = FontWeight.Bold,
                    )
                },
                modifier = Modifier.testTag("add_birth_profile_fab"),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Branded Deep Teal Header
            Surface(
                color = BrandDeepTeal,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(BrandDeepTeal, BrandSecondaryTeal),
                            ),
                        )
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("birth_profiles_back_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = if (isTe) "వెనక్కి" else "Back",
                                tint = BrandCream,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isTe) "జన్మ వివరాలు" else "Birth Profiles",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandCream,
                            )
                            Text(
                                text = if (isTe) "నా జన్మ వివరాలు & కుటుంబ సభ్యులు" else "My Birth Profile & Family Members",
                                fontSize = 11.5.sp,
                                color = BrandAntiqueGold,
                            )
                        }
                        if (state.profiles.isNotEmpty()) {
                            IconButton(
                                onClick = { showClearAllConfirm = true },
                                modifier = Modifier.testTag("clear_all_birth_profiles_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteForever,
                                    contentDescription = if (isTe) "అన్నీ తొలగించు" else "Clear all birth profiles",
                                    tint = BrandCream.copy(alpha = 0.9f),
                                )
                            }
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Privacy assurance strip
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (isTe) {
                                    "జన్మ వివరాలు మీ పరికరంలో మాత్రమే ఎన్క్రిప్ట్ చేసి నిల్వ చేయబడతాయి. ఇవి AI, క్లౌడ్ లేదా బ్యాకప్‌కు పంపబడవు. జన్మస్థలం ఎంపిక పంచాంగం నగరాన్ని లేదా GPS ను మార్చదు."
                                } else {
                                    "Birth profiles stay encrypted on this device only — never backed up, synced, or sent to AI. Selecting a birthplace never changes your Panchangam city or GPS."
                                },
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                // Storage recovery / error banner
                if (state.storageError != null) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("birth_profiles_storage_error_banner"),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = when (state.storageError) {
                                        StorageError.CORRUPTED_STORAGE_CLEARED -> if (isTe) {
                                            "చదవలేని ఎన్క్రిప్టెడ్ డేటా సురక్షితంగా తొలగించబడింది."
                                        } else {
                                            "Unreadable encrypted birth profile storage was safely cleared."
                                        }
                                        StorageError.ENCRYPTION_UNAVAILABLE -> if (isTe) {
                                            "పరికర భద్రతా కీ అందుబాటులో లేదు; సాధారణ టెక్స్ట్ సేవ్ నిరోధించబడింది."
                                        } else {
                                            "Device Keystore encryption is unavailable; plaintext save was blocked."
                                        }
                                        StorageError.PERSISTENCE_FAILED -> if (isTe) {
                                            "ప్రొఫైల్ సేవ్ చేయడంలో లోపం జరిగింది."
                                        } else {
                                            "Unable to save birth profile safely."
                                        }
                                    },
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onDismissErrorBanner) {
                                    Text(if (isTe) "సరే" else "OK")
                                }
                            }
                        }
                    }
                }

                // Loading state
                if (state.isLoading) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp)
                                .testTag("birth_profiles_loading"),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (state.profiles.isEmpty()) {
                    // Empty state
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("birth_profiles_empty_state"),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                                Text(
                                    text = if (isTe) "ఇంకా జన్మ వివరాలు లేవు" else "No Birth Profiles Yet",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (isTe) {
                                        "మీరు మరియు కుటుంబ సభ్యుల జన్మ తేదీ, సమయం, జన్మస్థలం సురక్షితంగా భద్రపరచండి."
                                    } else {
                                        "Add your birth details and family members offline. Ready inputs will power future verified Janma Kundali features."
                                    },
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(4.dp))
                                Button(
                                    onClick = {
                                        editingProfile = null
                                        showEditor = true
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BrandDeepTeal,
                                        contentColor = BrandCream,
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("empty_add_birth_profile_btn"),
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isTe) "జన్మ వివరాలు జోడించు" else "Add Birth Profile")
                                }
                            }
                        }
                    }
                } else {
                    if (state.profiles.size > 1) {
                        item {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = {
                                    Text(if (isTe) "పేరు లేదా జన్మస్థలం ద్వారా వెతకండి..." else "Search by name or birthplace...")
                                },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("birth_profiles_search_input"),
                            )
                        }
                    }

                    items(filteredProfiles, key = { it.id }) { profile ->
                        val isActive = profile.id == state.activeProfileId
                        val readiness = remember(profile) { validator.evaluate(profile) }
                        BirthProfileCard(
                            profile = profile,
                            isActive = isActive,
                            readiness = readiness,
                            language = language,
                            onSelectActive = { onSelectActive(profile.id) },
                            onEdit = {
                                editingProfile = profile
                                showEditor = true
                            },
                            onDelete = { pendingDelete = profile },
                        )
                    }
                }
            }
        }
    }

    if (showEditor) {
        BirthProfileEditorDialog(
            language = language,
            existingProfile = editingProfile,
            familyProfiles = familyProfiles,
            validator = validator,
            onSave = { profile ->
                when (val result = onSaveProfile(profile)) {
                    is SaveBirthProfileResult.Saved -> {
                        showEditor = false
                        editingProfile = null
                        onShowMessage(
                            if (isTe) "జన్మ వివరాలు సురక్షితంగా సేవ్ చేయబడ్డాయి."
                            else "Birth profile saved securely on device.",
                        )
                    }
                    is SaveBirthProfileResult.Failed -> {
                        onShowMessage(
                            if (isTe) "సేవ్ చేయడం సాధ్యం కాలేదు."
                            else "Unable to save birth profile safely.",
                        )
                    }
                }
            },
            onDismiss = {
                showEditor = false
                editingProfile = null
            },
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(if (isTe) "ప్రొఫైల్ తొలగించాలా?" else "Delete Birth Profile?") },
            text = {
                Text(
                    if (isTe) "${target.displayName} యొక్క జన్మ వివరాలు ఈ పరికరం నుండి శాశ్వతంగా తొలగించబడతాయి."
                    else "Permanently delete ${target.displayName}'s birth profile from this device?",
                )
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(if (isTe) "రద్దు" else "Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProfile(target.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_birth_profile_btn"),
                ) {
                    Text(if (isTe) "తొలగించు" else "Delete")
                }
            },
        )
    }

    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(if (isTe) "అన్ని జన్మ వివరాలు తొలగించాలా?" else "Clear All Birth Profiles?") },
            text = {
                Text(
                    if (isTe) "ఈ పరికరంలోని అన్ని ఎన్క్రిప్ట్ చేయబడిన జన్మ వివరాలు శాశ్వతంగా తొలగించబడతాయి."
                    else "All encrypted birth profiles stored on this device will be permanently deleted.",
                )
            },
            dismissButton = {
                TextButton(onClick = { showClearAllConfirm = false }) {
                    Text(if (isTe) "రద్దు" else "Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllProfiles()
                        showClearAllConfirm = false
                        onShowMessage(
                            if (isTe) "అన్ని జన్మ వివరాలు తొలగించబడ్డాయి."
                            else "All birth profiles cleared.",
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_clear_all_birth_profiles_btn"),
                ) {
                    Text(if (isTe) "అన్నీ తొలగించు" else "Clear All")
                }
            },
        )
    }
}

@Composable
private fun BirthProfileCard(
    profile: BirthProfile,
    isActive: Boolean,
    readiness: CalculationReadiness,
    language: Language,
    onSelectActive: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val isTe = language == Language.TELUGU
    val isReady = readiness is CalculationReadiness.Ready
    val timeText = when (profile.birthTimeAccuracy) {
        BirthTimeAccuracy.UNKNOWN -> if (isTe) "పుట్టిన సమయం తెలియదు" else "Time unknown"
        BirthTimeAccuracy.APPROXIMATE -> {
            val t = profile.effectiveBirthTime()?.format(cardTimeFmt) ?: "—"
            val mins = profile.uncertaintyMinutes ?: 30
            "$t (±$mins min)"
        }
        BirthTimeAccuracy.EXACT -> profile.effectiveBirthTime()?.format(cardTimeFmt) ?: "—"
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) BrandAntiqueGold else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("birth_profile_card_${profile.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (isActive) BrandDeepTeal else MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        tint = if (isActive) BrandAntiqueGold else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = profile.displayName,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (isActive) {
                            Surface(
                                color = BrandAntiqueGold.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = if (isTe) "యాక్టివ్" else "ACTIVE",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandAntiqueGold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = buildString {
                            profile.relationship?.let { append("$it • ") }
                            append(profile.birthDate.format(cardDateFmt))
                            append(" • ")
                            append(timeText)
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = "${profile.birthplace.displayName(language)} (${profile.birthplace.timeZoneId}) • ${profile.birthplace.precision.label(language)}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Readiness status badge
            Surface(
                color = if (isReady) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (isReady) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (isReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${readiness.label(language)} — ${readiness.message(language)}",
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!isActive) {
                    OutlinedButton(
                        onClick = onSelectActive,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("select_active_birth_profile_${profile.id}"),
                    ) {
                        Text(if (isTe) "యాక్టివ్ చేయి" else "Set Active", fontSize = 12.sp)
                    }
                } else {
                    Spacer(Modifier.width(8.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_birth_profile_${profile.id}"),
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = if (isTe) "సవరించు" else "Edit",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_birth_profile_${profile.id}"),
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = if (isTe) "తొలగించు" else "Delete",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
