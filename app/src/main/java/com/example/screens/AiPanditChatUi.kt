package com.example.screens

import android.content.Intent
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AiPanditMessage
import com.example.components.AiReportDialog
import com.example.data.model.Language
import com.example.i18n.Translations
import com.example.services.AiPanditService
import com.example.services.AiReportFeature
import com.example.services.PanditResponseSource
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.muhurthamColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiPanditChatContent(
    language: Language,
    messages: List<AiPanditMessage>,
    isThinking: Boolean,
    contextLabel: String,
    onSendMessage: (String) -> Unit,
    onRetryMessage: (String) -> Unit,
    onRegenerateMessage: (String) -> Unit,
    onClearConversation: () -> Unit,
    onCancelRequest: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    panditMode: com.example.services.PanditMode = com.example.services.PanditMode.GENERAL,
    birthProfiles: List<com.example.astrology.birthprofile.BirthProfile> = emptyList(),
    selectedProfileId: String? = null,
    selectedCategory: com.example.services.PanditQuestionCategory? = null,
    astrologySummaryLine: String? = null,
    consentGranted: Boolean = false,
    consentPreviewLines: List<String> = emptyList(),
    onSelectMode: (com.example.services.PanditMode) -> Unit = {},
    onSelectProfile: (String) -> Unit = {},
    onSelectCategoryAndSend: (com.example.services.PanditQuestionCategory, String) -> Unit = { _, q -> onSendMessage(q) },
    onRequestConsentPreview: () -> Unit = {},
    onGrantConsent: (com.example.services.PanditMode) -> Unit = {},
    onRevokeConsent: () -> Unit = {},
    onManageProfiles: () -> Unit = {},
    onOpenPremium: () -> Unit = {},
) {
    val entitlement by com.example.billing.EntitlementManager.entitlement.collectAsStateWithLifecycle()
    val quota = entitlement.aiQuota
    val isGoldUser = com.example.billing.FeatureAccessPolicy.isGoldUnlocked(entitlement)
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    var reportingMessage by remember { mutableStateOf<AiPanditMessage?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showProfilePicker by remember { mutableStateOf(false) }
    var pendingConsentMode by remember { mutableStateOf<com.example.services.PanditMode?>(null) }

    val quickPrompts = remember {
        listOf(
            Pair("ఈ రోజు పంచాంగం ఏమిటి?", "What is today's Panchangam?"),
            Pair("రాహుకాలం ఎందుకు నివారిస్తారు?", "Why is Rahu Kalam avoided?"),
            Pair("ఏకాదశి అంటే ఏమిటి?", "What is Ekadashi?"),
            Pair("భగవద్గీతలో కర్మయోగం అంటే ఏమిటి?", "What is Karma Yoga in Bhagavad Gita?"),
            Pair("సత్యనారాయణ వ్రత సామగ్రి ఏమిటి?", "Items for Satyanarayana Vratham?"),
            Pair("తిరుమల ఆలయ విశిష్టత ఏమిటి?", "Intlo simple pooja ela cheyyali?")
        )
    }

    LaunchedEffect(messages.size, isThinking) {
        val targetIndex = messages.size + if (isThinking) 1 else 0
        if (targetIndex > 0) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
            .testTag("ai_pandit_subscreen")
    ) {
        // Header row with Clear/New conversation action
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                SubScreenHeader(
                    title = if (isTelugu) "AI వేద పండితుడు" else "AI Vedic Pandit",
                    subtitle = if (isTelugu) "AI Vedic Pandit" else "AI వేద పండితుడు",
                    leadingIcon = Icons.Default.AutoAwesome,
                    onBack = onBack
                )
            }
            if (messages.size > 1) {
                IconButton(
                    onClick = { showClearConfirm = true },
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .testTag("ai_pandit_clear_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = Translations.tr("pandit_new_chat", language),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Mode Selector (General / Personalized / Daily Guidance)
        PanditModeSelectorBar(
            currentMode = panditMode,
            language = language,
            onSelectMode = { target ->
                if (target.requiresConsent && !consentGranted && birthProfiles.isNotEmpty()) {
                    onSelectMode(target)
                    onRequestConsentPreview()
                    pendingConsentMode = target
                } else {
                    onSelectMode(target)
                }
            },
        )

        // Subtle daily question quota strip (FREE=3/day, GOLD=30/day)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp)
                .testTag("ai_pandit_quota_strip"),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isTelugu) {
                        "ఈ రోజు ప్రశ్నలు: ${quota.remaining}/${quota.limit} మిగిలాయి"
                    } else {
                        "Today's questions: ${quota.remaining}/${quota.limit} remaining"
                    },
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (!isGoldUser) {
                    Text(
                        text = if (isTelugu) "గోల్డ్: 30/రోజు" else "Gold: 30/day",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onOpenPremium() }
                            .padding(horizontal = 4.dp)
                            .testTag("ai_pandit_quota_upgrade_btn")
                    )
                }
            }
        }

        // Personalized profile indicator & horoscope summary card
        if (panditMode != com.example.services.PanditMode.GENERAL) {
            PanditPersonalizedHeaderCard(
                language = language,
                profiles = birthProfiles,
                selectedProfileId = selectedProfileId,
                summaryLine = astrologySummaryLine,
                consentGranted = consentGranted,
                onChangeProfile = { showProfilePicker = true },
                onManageProfiles = onManageProfiles,
                onReviewConsent = {
                    onRequestConsentPreview()
                    pendingConsentMode = panditMode
                },
                onRevokeConsent = onRevokeConsent,
            )
        }

        // Active Panchangam context strip
        if (contextLabel.isNotBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("ai_pandit_context_strip"),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = Translations.tr("pandit_context_label", language).format(contextLabel),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Messages & Quick Prompts
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Disclaimer + Suggested Questions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = muhurtham.goldSoftBg,
                        border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_pandit_disclaimer")
                    ) {
                        Text(
                            text = Translations.tr("pandit_disclaimer", language),
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }

                    if (panditMode != com.example.services.PanditMode.GENERAL) {
                        PanditCategoryChipsSection(
                            selectedCategory = selectedCategory,
                            language = language,
                            isThinking = isThinking,
                            onSelectCategoryAndAsk = { cat, prompt ->
                                onSelectCategoryAndSend(cat, prompt)
                            },
                        )
                    } else {
                        Text(
                            text = Translations.tr("pandit_suggested_questions", language),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        quickPrompts.chunked(2).forEach { pairRow ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pairRow.forEach { (te, en) ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(enabled = !isThinking) {
                                            onSendMessage(if (isTelugu) te else en)
                                        }
                                        .testTag("ai_pandit_prompt_chip"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = te,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            lineHeight = 16.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = en,
                                            fontFamily = RobotoFontFamily,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 14.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                PanditMessageBubble(
                    message = msg,
                    language = language,
                    isThinking = isThinking,
                    onCopy = {
                        clipboard.setText(AnnotatedString(msg.text))
                        onShowMessage(Translations.tr("pandit_copied", language))
                    },
                    onShare = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, msg.text)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(sendIntent, null))
                        }
                    },
                    onRetry = { onRetryMessage(msg.id) },
                    onRegenerate = { onRegenerateMessage(msg.id) },
                    onReport = { reportingMessage = msg }
                )
            }

            if (isThinking) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                            .testTag("ai_pandit_thinking_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = Translations.tr("pandit_preparing_answer", language),
                                fontSize = 12.sp,
                                color = muhurtham.goldAccent,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        TextButton(
                            onClick = onCancelRequest,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("ai_pandit_cancel_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(Translations.tr("pandit_stop", language), fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Chat Input Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { if (it.length <= AiPanditService.MAX_QUESTION_CHARS) inputText = it },
                    placeholder = {
                        Text(
                            text = if (isTelugu) "మీ ప్రశ్నను టైప్ చేయండి..." else Translations.tr("ai_pandit_placeholder", language),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_pandit_input"),
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    maxLines = 3
                )

                Spacer(modifier = Modifier.width(8.dp))

                val canSend = inputText.isNotBlank() && !isThinking
                IconButton(
                    onClick = {
                        if (canSend) {
                            val toSend = inputText.trim()
                            inputText = ""
                            onSendMessage(toSend)
                        }
                    },
                    enabled = canSend,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (canSend) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .testTag("ai_pandit_send_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = Translations.tr("pandit_send", language),
                        tint = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(Translations.tr("pandit_clear_title", language)) },
            text = { Text(Translations.tr("pandit_clear_confirm_desc", language)) },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearConversation()
                    },
                    modifier = Modifier.testTag("ai_pandit_clear_confirm_btn")
                ) {
                    Text(Translations.tr("pandit_clear_action", language))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(Translations.tr("cancel", language))
                }
            }
        )
    }

    pendingConsentMode?.let { targetMode ->
        PanditConsentPreviewDialog(
            language = language,
            previewLines = consentPreviewLines,
            onAccept = {
                pendingConsentMode = null
                onGrantConsent(targetMode)
            },
            onDecline = {
                pendingConsentMode = null
            },
        )
    }

    if (showProfilePicker) {
        PanditProfilePickerDialog(
            language = language,
            profiles = birthProfiles,
            selectedProfileId = selectedProfileId,
            onSelect = { id ->
                showProfilePicker = false
                onSelectProfile(id)
            },
            onDismiss = { showProfilePicker = false },
        )
    }

    reportingMessage?.let { msg ->
        AiReportDialog(
            language = language,
            feature = AiReportFeature.PANDIT,
            responseExcerpt = msg.text,
            isOfflineFallback = msg.sourceKind != PanditResponseSource.AI &&
                msg.sourceKind != PanditResponseSource.AI_WITH_HOROSCOPE,
            onDismiss = { reportingMessage = null },
            onResultMessage = onShowMessage,
            isPersonalized = msg.isPersonalized
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PanditMessageBubble(
    message: AiPanditMessage,
    language: Language,
    isThinking: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onRetry: () -> Unit,
    onRegenerate: () -> Unit,
    onReport: () -> Unit
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isUser = message.isUser
    val isUnavailable = !isUser && !message.isWelcome && message.sourceKind == PanditResponseSource.SERVICE_UNAVAILABLE
    val isVerifiedOffline = !isUser && !message.isWelcome && message.sourceKind == PanditResponseSource.VERIFIED_OFFLINE_INFO

    val borderColor = when {
        isUser -> MaterialTheme.colorScheme.primary
        isUnavailable -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
        isVerifiedOffline -> muhurtham.goldAccent.copy(alpha = 0.6f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!isUser) {
            Surface(
                modifier = Modifier.size(34.dp),
                shape = CircleShape,
                color = if (isUnavailable) MaterialTheme.colorScheme.errorContainer else muhurtham.goldSoftBg,
                border = BorderStroke(1.dp, borderColor)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when {
                            isUnavailable -> Icons.Default.ErrorOutline
                            isVerifiedOffline -> Icons.Default.Verified
                            else -> Icons.Default.AutoAwesome
                        },
                        contentDescription = null,
                        tint = if (isUnavailable) MaterialTheme.colorScheme.error else muhurtham.goldAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        Card(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            colors = CardDefaults.cardColors(
                containerColor = when {
                    isUser -> MaterialTheme.colorScheme.primary
                    isUnavailable -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                    else -> MaterialTheme.colorScheme.surface
                }
            ),
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .testTag(if (isUser) "ai_pandit_user_msg_${message.id}" else "ai_pandit_bot_msg_${message.id}")
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (!isUser && !message.isWelcome) {
                    val badgeText = when (message.sourceKind) {
                        PanditResponseSource.AI -> Translations.tr("pandit_badge_ai", language)
                        PanditResponseSource.AI_WITH_HOROSCOPE -> Translations.tr("pandit_badge_ai_horoscope", language)
                        PanditResponseSource.VERIFIED_OFFLINE_INFO -> Translations.tr("pandit_badge_verified_offline", language)
                        PanditResponseSource.OFFLINE_CURATED_GUIDANCE -> Translations.tr("pandit_badge_offline_curated", language)
                        PanditResponseSource.SERVICE_UNAVAILABLE -> Translations.tr("pandit_badge_unavailable", language)
                    }
                    val badgeColor = when (message.sourceKind) {
                        PanditResponseSource.AI,
                        PanditResponseSource.AI_WITH_HOROSCOPE -> MaterialTheme.colorScheme.primary
                        PanditResponseSource.VERIFIED_OFFLINE_INFO,
                        PanditResponseSource.OFFLINE_CURATED_GUIDANCE -> muhurtham.goldAccent
                        PanditResponseSource.SERVICE_UNAVAILABLE -> MaterialTheme.colorScheme.error
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.testTag("ai_pandit_source_badge_${message.sourceKind.name.lowercase()}")
                        )
                        message.contextLabel?.takeIf { it.isNotBlank() && !isUnavailable }?.let { ctx ->
                            Text(
                                text = ctx,
                                fontSize = 9.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                SelectionContainer {
                    Text(
                        text = message.text,
                        color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp
                    )
                }

                if (!isUser && !message.isWelcome) {
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (!isUnavailable) {
                            ActionChip(
                                icon = Icons.Default.ContentCopy,
                                label = Translations.tr("pandit_copy", language),
                                testTag = "ai_pandit_copy_btn_${message.id}",
                                onClick = onCopy
                            )
                            ActionChip(
                                icon = Icons.Default.Share,
                                label = Translations.tr("pandit_share", language),
                                testTag = "ai_pandit_share_btn_${message.id}",
                                onClick = onShare
                            )
                        }
                        if (message.replyToQuestion != null) {
                            val isAi = message.sourceKind == PanditResponseSource.AI ||
                                message.sourceKind == PanditResponseSource.AI_WITH_HOROSCOPE
                            ActionChip(
                                icon = Icons.Default.Refresh,
                                label = if (isAi) {
                                    Translations.tr("pandit_regenerate", language)
                                } else {
                                    Translations.tr("pandit_retry", language)
                                },
                                enabled = !isThinking,
                                testTag = "ai_pandit_retry_btn_${message.id}",
                                onClick = {
                                    if (isAi) onRegenerate() else onRetry()
                                }
                            )
                        }
                        if (!isUnavailable) {
                            ActionChip(
                                icon = Icons.Default.Flag,
                                label = Translations.tr("pandit_report", language),
                                testTag = "ai_pandit_report_btn_${message.id}",
                                onClick = onReport
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    testTag: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        )
    }
}
