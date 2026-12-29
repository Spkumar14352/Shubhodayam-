package com.example.screens.compatibility

import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.CompatibilityUiState
import com.example.astrology.birthprofile.BirthProfile
import com.example.astrology.birthprofile.BirthProfilesState
import com.example.astrology.compatibility.CompatibilityResult
import com.example.astrology.compatibility.CompatibilityRoleMode
import com.example.data.model.Language
import com.example.ui.theme.BrandAntiqueGold
import com.example.ui.theme.BrandCream
import com.example.ui.theme.BrandDeepTeal
import com.example.ui.theme.BrandSecondaryTeal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompatibilityScreen(
    language: Language,
    birthProfilesState: BirthProfilesState,
    compatibilityUiState: CompatibilityUiState,
    selectedPersonAId: String?,
    selectedPersonBId: String?,
    roleMode: CompatibilityRoleMode,
    includeRegional: Boolean,
    includeKuja: Boolean,
    onSelectPersonA: (String?) -> Unit,
    onSelectPersonB: (String?) -> Unit,
    onSelectRoleMode: (CompatibilityRoleMode) -> Unit,
    onToggleRegional: (Boolean) -> Unit,
    onToggleKuja: (Boolean) -> Unit,
    onSwap: () -> Unit,
    onCompare: () -> Unit,
    onClear: () -> Unit,
    onManageProfiles: () -> Unit,
    onBack: () -> Unit,
    onOpenPremium: () -> Unit = {},
) {
    BackHandler { onBack() }
    val isTe = language == Language.TELUGU
    val entitlement by com.example.billing.EntitlementManager.entitlement.collectAsStateWithLifecycle()
    val isGoldUnlocked = com.example.billing.FeatureAccessPolicy.isGoldUnlocked(entitlement)
    var consentConfirmed by remember { mutableStateOf(false) }

    val profiles = birthProfilesState.profiles
    val profileA = profiles.firstOrNull { it.id == selectedPersonAId }
    val profileB = profiles.firstOrNull { it.id == selectedPersonBId }
    val canCompare = !birthProfilesState.hasLockedEncryptedData &&
        profileA != null &&
        profileB != null &&
        profileA.id != profileB.id &&
        consentConfirmed

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isTe) "వివాహ పొంతన" else "Marriage Compatibility",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isTe) "అష్టకూట • నక్షత్ర పొంతన • ఆఫ్‌లైన్" else "Ashtakoota • Porutham • Offline",
                            fontSize = 11.sp,
                            color = BrandAntiqueGold,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("compatibility_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isTe) "వెనుకకు" else "Back",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BrandDeepTeal,
                    titleContentColor = BrandCream,
                    navigationIconContentColor = BrandCream,
                ),
            )
        },
        modifier = Modifier.testTag("compatibility_screen"),
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                PrivacyOfflineBanner(isTe = isTe)
            }

            if (birthProfilesState.hasLockedEncryptedData) {
                item {
                    LockedStorageNoticeCard(isTe = isTe, onManageProfiles = onManageProfiles)
                }
            } else if (profiles.size < 2) {
                item {
                    EmptyProfilesPromptCard(
                        profileCount = profiles.size,
                        isTe = isTe,
                        onManageProfiles = onManageProfiles,
                    )
                }
            } else {
                item {
                    PairSelectionCard(
                        profiles = profiles,
                        selectedA = profileA,
                        selectedB = profileB,
                        roleMode = roleMode,
                        includeRegional = includeRegional,
                        includeKuja = includeKuja,
                        consentConfirmed = consentConfirmed,
                        canCompare = canCompare,
                        isTe = isTe,
                        onSelectA = onSelectPersonA,
                        onSelectB = onSelectPersonB,
                        onSelectRoleMode = onSelectRoleMode,
                        onToggleRegional = onToggleRegional,
                        onToggleKuja = onToggleKuja,
                        onToggleConsent = { consentConfirmed = it },
                        onSwap = onSwap,
                        onCompare = onCompare,
                        onClear = {
                            consentConfirmed = false
                            onClear()
                        },
                        onManageProfiles = onManageProfiles,
                    )
                }
            }

            when (compatibilityUiState) {
                is CompatibilityUiState.Idle -> {
                    item {
                        NeutralResponsibleIntroCard(isTe = isTe)
                    }
                }
                is CompatibilityUiState.Loading -> {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth().testTag("compatibility_loading_card"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Row(
                                modifier = Modifier.padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = BrandAntiqueGold,
                                    strokeWidth = 2.5.dp,
                                )
                                Text(
                                    text = if (isTe) "జాతక పొంతన గణించబడుతోంది..." else "Calculating compatibility locally...",
                                    fontSize = 13.5.sp,
                                )
                            }
                        }
                    }
                }
                is CompatibilityUiState.Loaded -> {
                    when (val res = compatibilityUiState.result) {
                        is CompatibilityResult.Blocked -> {
                            item {
                                BlockedCompatibilityCard(res, isTe)
                            }
                        }
                        is CompatibilityResult.Computed -> {
                            item {
                                if (isGoldUnlocked) {
                                    CompatibilityResultsSection(
                                        data = res.data,
                                        language = language,
                                    )
                                } else {
                                    val primary = res.data.ashtakoota.primaryEvaluation
                                    val scoreLabel = if (primary.hasUncertaintyRange &&
                                        primary.minTotalScore != null && primary.maxTotalScore != null
                                    ) {
                                        "${primary.minTotalScore}–${primary.maxTotalScore} / ${primary.computedMaxPossible}"
                                    } else {
                                        "${primary.availableScoreSum} / ${primary.computedMaxPossible}"
                                    }
                                    com.example.ui.components.LockedFeatureCard(
                                        language = language,
                                        title = if (isTe) "వివరణాత్మక వివాహ పొంతన నివేదిక" else "Detailed Compatibility Report",
                                        previewSummary = if (isTe) {
                                            "ప్రాథమిక అష్టకూట స్కోరు: $scoreLabel. పూర్తి కూట విభజన మరియు దశ పొంతన నివేదిక కోసం శుభోదయం గోల్డ్ చూడండి."
                                        } else {
                                            "Basic Ashtakoota summary: $scoreLabel. View Shubhodayam Gold for the full Koota breakdown and regional Porutham report."
                                        },
                                        onViewPlans = onOpenPremium,
                                        testTag = "compatibility_detail_locked_card",
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun PrivacyOfflineBanner(isTe: Boolean) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = BrandSecondaryTeal.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, BrandSecondaryTeal.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth().testTag("compatibility_offline_banner"),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = BrandSecondaryTeal,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = if (isTe) {
                    "పూర్తిగా ఆఫ్‌లైన్ & గోప్యంగా గణించబడుతుంది. పోలిక ఫలితాలు సేవ్ చేయబడవు మరియు ఎవరితోనూ పంచుకోబడవు. AI ఉపయోగించబడదు."
                } else {
                    "Computed 100% offline on this device. Comparisons are not saved to disk, shared, or sent to AI/analytics services."
                },
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun LockedStorageNoticeCard(isTe: Boolean, onManageProfiles: () -> Unit) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth().testTag("compatibility_locked_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = BrandAntiqueGold)
                Text(
                    text = if (isTe) "ఎన్‌క్రిప్ట్ చేసిన జన్మ వివరాలు లాక్‌లో ఉన్నాయి" else "Encrypted Birth Profiles Locked",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }
            Text(
                text = if (isTe) {
                    "వివాహ పొంతన చూడాలంటే ముందుగా జన్మ వివరాల విభాగంలో ప్రొఫైల్‌లను పునరుద్ధరించండి."
                } else {
                    "Restore encrypted birth profiles in Birth Profiles before running compatibility comparisons."
                },
                fontSize = 12.5.sp,
            )
            Button(
                onClick = onManageProfiles,
                colors = ButtonDefaults.buttonColors(containerColor = BrandDeepTeal, contentColor = BrandCream),
                modifier = Modifier.heightIn(min = 48.dp).testTag("compatibility_open_profiles_button"),
            ) {
                Text(if (isTe) "జన్మ వివరాలు తెరవండి" else "Open Birth Profiles")
            }
        }
    }
}

@Composable
private fun EmptyProfilesPromptCard(profileCount: Int, isTe: Boolean, onManageProfiles: () -> Unit) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, BrandAntiqueGold.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().testTag("compatibility_empty_profiles_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.PersonAdd, contentDescription = null, tint = BrandAntiqueGold)
                Text(
                    text = if (isTe) "కనీసం రెండు జన్మ ప్రొఫైల్‌లు అవసరం" else "Two Adult Birth Profiles Needed",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                )
            }
            Text(
                text = if (isTe) {
                    "ప్రస్తుతం సేవ్ చేసిన ప్రొఫైల్‌లు: $profileCount. పోల్చడానికి ఇద్దరు పెద్దల (18+) జన్మ వివరాలను వారి అంగీకారంతో జోడించండి."
                } else {
                    "Saved profiles: $profileCount. Add at least two adult (18+) birth profiles with their consent in Birth Profiles to compare."
                },
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
            Button(
                onClick = onManageProfiles,
                colors = ButtonDefaults.buttonColors(containerColor = BrandDeepTeal, contentColor = BrandCream),
                modifier = Modifier.heightIn(min = 48.dp).testTag("compatibility_add_profiles_button"),
            ) {
                Text(if (isTe) "ప్రొఫైల్‌లు నిర్వహించండి" else "Manage Birth Profiles")
            }
        }
    }
}

@Composable
private fun PairSelectionCard(
    profiles: List<BirthProfile>,
    selectedA: BirthProfile?,
    selectedB: BirthProfile?,
    roleMode: CompatibilityRoleMode,
    includeRegional: Boolean,
    includeKuja: Boolean,
    consentConfirmed: Boolean,
    canCompare: Boolean,
    isTe: Boolean,
    onSelectA: (String?) -> Unit,
    onSelectB: (String?) -> Unit,
    onSelectRoleMode: (CompatibilityRoleMode) -> Unit,
    onToggleRegional: (Boolean) -> Unit,
    onToggleKuja: (Boolean) -> Unit,
    onToggleConsent: (Boolean) -> Unit,
    onSwap: () -> Unit,
    onCompare: () -> Unit,
    onClear: () -> Unit,
    onManageProfiles: () -> Unit,
) {
    val language = if (isTe) Language.TELUGU else Language.ENGLISH
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("compatibility_selector_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isTe) "ఇద్దరి జన్మ వివరాలు ఎంచుకోండి" else "Select Two Adult Profiles",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                )
                IconButton(
                    onClick = onSwap,
                    modifier = Modifier.testTag("compatibility_swap_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapVert,
                        contentDescription = if (isTe) "వ్యక్తి A మరియు B మార్చండి" else "Swap Person A and Person B",
                        tint = BrandSecondaryTeal,
                    )
                }
            }

            ProfileDropdownField(
                label = if (isTe) "వ్యక్తి A" else "Person A",
                selected = selectedA,
                profiles = profiles,
                isTe = isTe,
                testTag = "compatibility_person_a_picker",
                onSelect = onSelectA,
            )
            ProfileDropdownField(
                label = if (isTe) "వ్యక్తి B" else "Person B",
                selected = selectedB,
                profiles = profiles,
                isTe = isTe,
                testTag = "compatibility_person_b_picker",
                onSelect = onSelectB,
            )

            if (selectedA != null && selectedB != null && selectedA.id == selectedB.id) {
                Text(
                    text = if (isTe) "దయచేసి రెండు వేర్వేరు ప్రొఫైల్‌లను ఎంచుకోండి." else "Please select two different profiles.",
                    fontSize = 12.sp,
                    color = BrandAntiqueGold,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            HorizontalDivider()

            Text(
                text = if (isTe) "దిశాత్మక క్రమం (తటస్థ డిఫాల్ట్)" else "Ordering Mode (Neutral Default)",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CompatibilityRoleMode.entries.forEach { mode ->
                    FilterChip(
                        selected = roleMode == mode,
                        onClick = { onSelectRoleMode(mode) },
                        label = {
                            Text(
                                text = mode.label(language),
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("compatibility_role_${mode.name.lowercase()}"),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isTe) "దక్షిణ భారత దశ పొంతన చూపు" else "Include Dasa Porutham (separate)",
                    fontSize = 12.5.sp,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = includeRegional,
                    onCheckedChange = onToggleRegional,
                    modifier = Modifier.testTag("compatibility_toggle_regional"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isTe) "కుజ దోషం సమాచారం చూపు" else "Include Kuja Dosha info (optional)",
                    fontSize = 12.5.sp,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = includeKuja,
                    onCheckedChange = onToggleKuja,
                    modifier = Modifier.testTag("compatibility_toggle_kuja"),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { onToggleConsent(!consentConfirmed) }
                    .semantics {
                        contentDescription = if (isTe) {
                            "ఇద్దరూ 18+ పెద్దలు మరియు వారి అంగీకారంతో జన్మ వివరాలు ఉపయోగించబడుతున్నాయి"
                        } else {
                            "Confirm both individuals are adults aged 18 or older and consent to this comparison"
                        }
                    }
                    .testTag("compatibility_consent_row"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = consentConfirmed,
                    onCheckedChange = onToggleConsent,
                    modifier = Modifier.testTag("compatibility_consent_checkbox"),
                )
                Text(
                    text = if (isTe) {
                        "ఇద్దరూ పెద్దలు (18+) మరియు వారి అంగీకారంతోనే జన్మ వివరాలు ఉపయోగించబడుతున్నాయని నిర్ధారిస్తున్నాను."
                    } else {
                        "I confirm both individuals are adults (18+) and I have consent to use their birth details for this offline comparison."
                    },
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onCompare,
                    enabled = canCompare,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandDeepTeal,
                        contentColor = BrandCream,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("compatibility_compare_button"),
                ) {
                    Text(if (isTe) "పొంతన చూడండి" else "Compare", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onClear,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("compatibility_clear_button"),
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isTe) "తొలగించు" else "Clear")
                }
            }

            OutlinedButton(
                onClick = onManageProfiles,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("compatibility_manage_profiles_button"),
            ) {
                Text(if (isTe) "కొత్త ప్రొఫైల్ జోడించు / సవరించు" else "Add / Edit Birth Profiles")
            }
        }
    }
}

@Composable
private fun ProfileDropdownField(
    label: String,
    selected: BirthProfile?,
    profiles: List<BirthProfile>,
    isTe: Boolean,
    testTag: String,
    onSelect: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable { expanded = true }
                .testTag(testTag),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = label, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = selected?.let { "${it.displayName} (${it.birthDate})" }
                            ?: if (isTe) "ప్రొఫైల్ ఎంచుకోండి" else "Select profile",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.fillMaxWidth(0.85f),
        ) {
            profiles.forEach { profile ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(profile.displayName, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${profile.birthDate} • ${profile.birthplace.name}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(profile.id)
                    },
                )
            }
        }
    }
}

@Composable
private fun BlockedCompatibilityCard(blocked: CompatibilityResult.Blocked, isTe: Boolean) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, BrandAntiqueGold.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth().testTag("compatibility_blocked_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (isTe) "పోలిక నిలిపివేయబడింది" else "Comparison Unavailable",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
            )
            Text(
                text = if (isTe) blocked.messageTe else blocked.messageEn,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
        }
    }
}

@Composable
private fun NeutralResponsibleIntroCard(isTe: Boolean) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("compatibility_responsible_intro_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (isTe) "సంప్రదాయ సాంస్కృతిక సమాచారం" else "Traditional Cultural Reference",
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
            )
            Text(
                text = if (isTe) {
                    "వివాహ పొంతన ఒక సంప్రదాయ పద్ధతి మాత్రమే — శాస్త్రీయ అనుకూలత కొలమానం కాదు. పరస్పర గౌరవం, అంగీకారం, విలువలు మరియు సంభాషణ ఏ బంధానికైనా ప్రధానం."
                } else {
                    "Astrological marriage matching is a cultural tradition, not a scientifically validated measure of compatibility. Mutual respect, consent, shared values, and open communication matter most."
                },
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
