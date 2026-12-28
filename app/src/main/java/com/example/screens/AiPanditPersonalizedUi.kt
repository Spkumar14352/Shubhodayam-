package com.example.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.astrology.birthprofile.BirthProfile
import com.example.data.model.Language
import com.example.services.PanditMode
import com.example.services.PanditQuestionCategory
import com.example.ui.theme.BrandAntiqueGold
import com.example.ui.theme.BrandCream
import com.example.ui.theme.BrandDeepTeal
import com.example.ui.theme.BrandSecondaryTeal
import com.example.ui.theme.muhurthamColors

@Composable
internal fun PanditModeSelectorBar(
    currentMode: PanditMode,
    language: Language,
    onSelectMode: (PanditMode) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("ai_pandit_mode_selector"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PanditMode.entries.forEach { mode ->
            FilterChip(
                selected = currentMode == mode,
                onClick = { onSelectMode(mode) },
                label = { Text(mode.shortLabel(language), fontSize = 12.sp, maxLines = 1) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("ai_pandit_mode_${mode.wireValue.lowercase()}"),
            )
        }
    }
}

@Composable
internal fun PanditPersonalizedHeaderCard(
    language: Language,
    profiles: List<BirthProfile>,
    selectedProfileId: String?,
    summaryLine: String?,
    consentGranted: Boolean,
    onChangeProfile: () -> Unit,
    onManageProfiles: () -> Unit,
    onReviewConsent: () -> Unit,
    onRevokeConsent: () -> Unit,
) {
    val isTe = language == Language.TELUGU
    val selectedProfile = profiles.firstOrNull { it.id == selectedProfileId }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = BrandDeepTeal),
        border = BorderStroke(1.dp, BrandAntiqueGold.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("ai_pandit_personalized_card"),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = BrandAntiqueGold,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = selectedProfile?.displayName
                            ?: if (isTe) "జన్మ ప్రొఫైల్ ఎంచుకోబడలేదు" else "No Birth Profile Selected",
                        color = BrandCream,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (profiles.isNotEmpty()) {
                    TextButton(
                        onClick = onChangeProfile,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("ai_pandit_change_profile_btn"),
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = BrandAntiqueGold, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isTe) "మార్చండి" else "Switch", color = BrandAntiqueGold, fontSize = 11.5.sp)
                    }
                }
            }

            if (profiles.isEmpty()) {
                Text(
                    text = if (isTe) {
                        "వ్యక్తిగత జ్యోతిష్య మార్గదర్శనం కోసం ముందుగా ఒక జన్మ ప్రొఫైల్ జోడించండి."
                    } else {
                        "Add a birth profile first to view your horoscope summary and enable opt-in personalized guidance."
                    },
                    color = BrandCream.copy(alpha = 0.85f),
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                )
                OutlinedButton(
                    onClick = onManageProfiles,
                    border = BorderStroke(1.dp, BrandAntiqueGold),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ai_pandit_manage_profiles_btn"),
                ) {
                    Text(if (isTe) "జన్మ ప్రొఫైల్స్" else "Open Birth Profiles", color = BrandAntiqueGold, fontSize = 12.sp)
                }
            } else {
                Text(
                    text = summaryLine
                        ?: if (isTe) "జాతక సారాంశం గణిస్తోంది..." else "Calculating local horoscope summary...",
                    color = BrandCream.copy(alpha = 0.9f),
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.testTag("ai_pandit_horoscope_summary_line"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = BrandAntiqueGold,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = if (consentGranted) {
                                if (isTe) "ఆన్‌లైన్ AI సమ్మతి ఉంది (పేరు/GPS పంపబడవు)" else "Opt-in active (zero PII sent)"
                            } else {
                                if (isTe) "ఆఫ్‌లైన్ మోడ్ మాత్రమే (సమ్మతి లేదు)" else "Offline summary only (no AI sharing)"
                            },
                            color = BrandCream.copy(alpha = 0.8f),
                            fontSize = 10.5.sp,
                        )
                    }
                    TextButton(
                        onClick = if (consentGranted) onRevokeConsent else onReviewConsent,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(if (consentGranted) "ai_pandit_revoke_consent_btn" else "ai_pandit_grant_consent_btn"),
                    ) {
                        Text(
                            text = if (consentGranted) {
                                if (isTe) "రద్దు చేయండి" else "Revoke"
                            } else {
                                if (isTe) "సమ్మతి ఇవ్వండి" else "Enable AI"
                            },
                            color = BrandAntiqueGold,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PanditCategoryChipsSection(
    selectedCategory: PanditQuestionCategory?,
    language: Language,
    isThinking: Boolean,
    onSelectCategoryAndAsk: (PanditQuestionCategory, String) -> Unit,
) {
    val isTe = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = if (isTe) "వ్యక్తిగత ప్రశ్నల విభాగాలు (12)" else "Personalized Question Categories (12)",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("ai_pandit_categories_row"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PanditQuestionCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    enabled = !isThinking,
                    onClick = { onSelectCategoryAndAsk(cat, cat.promptFor(language)) },
                    label = { Text(cat.label(language), fontSize = 11.5.sp, maxLines = 1) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ai_pandit_cat_${cat.wireValue.lowercase()}"),
                )
            }
        }
        selectedCategory?.let { cat ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = muhurtham.goldSoftBg,
                border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isTe) "రోమన్ తెలుగు సూచన:" else "Roman Telugu prompt:",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandSecondaryTeal,
                    )
                    Text(
                        text = cat.promptRomanTe,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.clickable(enabled = !isThinking) {
                            onSelectCategoryAndAsk(cat, cat.promptRomanTe)
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun PanditConsentPreviewDialog(
    language: Language,
    previewLines: List<String>,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    val isTe = language == Language.TELUGU
    AlertDialog(
        onDismissRequest = onDecline,
        icon = {
            Icon(Icons.Default.PrivacyTip, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        title = {
            Text(
                text = if (isTe) "వ్యక్తిగత AI సమ్మతి & గోప్యతా సమీక్ష" else "Personalized AI Consent & Data Preview",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (isTe) {
                        "మీ సమ్మతితో మాత్రమే క్రింది గణించిన జ్యోతిష్య అంశాలు మూడవ పక్ష AI సేవ (Google Gemini, మా సురక్షిత సర్వర్ ద్వారా) కు పంపబడతాయి. వ్యక్తిగత AI సంభాషణలు డిఫాల్ట్‌గా పరికరంలో సేవ్ చేయబడవు."
                    } else {
                        "Only with your opt-in consent will the calculated astrology fields below be sent via our secure server to Google Gemini for interpretation. Personalized chats are NOT persisted by default, and you may revoke consent anytime."
                    },
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
                HorizontalDivider()
                Text(
                    text = if (isTe) "పంపబడే ఖచ్చితమైన డేటా:" else "Exact structured data to be sent:",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth().testTag("ai_pandit_consent_preview_box"),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (previewLines.isEmpty()) {
                            Text(
                                text = if (isTe) "సారాంశం సిద్ధమవుతోంది..." else "Preparing preview from selected profile...",
                                fontSize = 11.sp,
                            )
                        } else {
                            previewLines.forEach { line ->
                                Text(text = "• $line", fontSize = 11.sp, lineHeight = 15.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("ai_pandit_consent_accept_btn"),
            ) {
                Text(if (isTe) "సమ్మతిస్తున్నాను" else "I Consent")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDecline,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("ai_pandit_consent_decline_btn"),
            ) {
                Text(if (isTe) "వద్దు" else "Decline")
            }
        },
    )
}

@Composable
internal fun PanditProfilePickerDialog(
    language: Language,
    profiles: List<BirthProfile>,
    selectedProfileId: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val isTe = language == Language.TELUGU
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isTe) "జన్మ ప్రొఫైల్ ఎంచుకోండి" else "Select Birth Profile",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isTe) {
                        "ప్రొఫైల్ మార్చినప్పుడు మునుపటి వ్యక్తిగత AI సంభాషణ వేరుగా ఉంచబడుతుంది మరియు సమ్మతి రీసెట్ అవుతుంది."
                    } else {
                        "Switching profiles isolates conversation history and cancels any in-flight request to prevent cross-profile leakage."
                    },
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                profiles.forEach { profile ->
                    val isSelected = profile.id == selectedProfileId
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onSelect(profile.id) }
                            .testTag("ai_pandit_profile_opt_${profile.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = profile.displayName,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = profile.birthTimeAccuracy.name,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (isTe) "మూసివేయి" else "Close")
            }
        },
    )
}
