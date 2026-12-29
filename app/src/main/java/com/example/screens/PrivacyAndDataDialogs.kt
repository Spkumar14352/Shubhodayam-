package com.example.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.model.Language
import com.example.data.repository.AccountDeletionRepository
import com.example.data.repository.AccountDeletionResult
import com.example.data.repository.BackendConfigValidator
import kotlinx.coroutines.launch

/** Validated official website legal & support links for Shubhodayam. */
object OfficialLegalLinks {
    val privacyPolicyUrl: String
        get() = BackendConfigValidator.validateHttpsExternalUrl(
            runCatching { BuildConfig.PRIVACY_POLICY_URL }.getOrDefault(""),
            BackendConfigValidator.OFFICIAL_PRIVACY_POLICY_URL
        )

    val termsUrl: String
        get() = BackendConfigValidator.validateHttpsExternalUrl(
            runCatching { BuildConfig.TERMS_URL }.getOrDefault(""),
            BackendConfigValidator.OFFICIAL_TERMS_URL
        )

    val supportUrl: String
        get() = BackendConfigValidator.validateHttpsExternalUrl(
            runCatching { BuildConfig.SUPPORT_URL }.getOrDefault(""),
            BackendConfigValidator.OFFICIAL_SUPPORT_URL
        )

    val dataDeletionUrl: String
        get() = BackendConfigValidator.validateHttpsExternalUrl(
            runCatching { BuildConfig.DATA_DELETION_URL }.getOrDefault(""),
            BackendConfigValidator.OFFICIAL_DATA_DELETION_URL
        )

    val supportEmail: String
        get() = BackendConfigValidator.validateSupportEmail(
            runCatching { BuildConfig.SUPPORT_EMAIL }.getOrDefault(""),
            BackendConfigValidator.OFFICIAL_SUPPORT_EMAIL
        )

    fun openHttpsUrl(context: Context, rawUrl: String) {
        val safeUrl = BackendConfigValidator.validateHttpsExternalUrl(rawUrl, "")
        if (safeUrl.isEmpty() || !safeUrl.startsWith("https://")) {
            Toast.makeText(context, "Invalid link", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, safeUrl, Toast.LENGTH_LONG).show()
        }
    }

    fun openSupportEmail(context: Context, email: String = supportEmail) {
        val safeEmail = BackendConfigValidator.validateSupportEmail(email)
        try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:$safeEmail")
                putExtra(Intent.EXTRA_SUBJECT, "Shubhodayam App Support")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, safeEmail, Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
fun PrivacyAndDataCard(
    language: Language,
    onOpenDeleteAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isTelugu = language == Language.TELUGU

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("privacy_and_data_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isTelugu) "గోప్యత & డేటా" else "Privacy & Data",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))

            LegalActionRow(
                icon = Icons.Default.Policy,
                title = if (isTelugu) "గోప్యతా విధానం (Privacy Policy)" else "Privacy Policy",
                subtitle = "shubhodayam.prodxstore.com/privacy-policy",
                testTag = "legal_privacy_policy_row",
                onClick = { OfficialLegalLinks.openHttpsUrl(context, OfficialLegalLinks.privacyPolicyUrl) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            LegalActionRow(
                icon = Icons.Default.Description,
                title = if (isTelugu) "వినియోగ నిబంధనలు (Terms of Use)" else "Terms of Use",
                subtitle = "shubhodayam.prodxstore.com/terms",
                testTag = "legal_terms_row",
                onClick = { OfficialLegalLinks.openHttpsUrl(context, OfficialLegalLinks.termsUrl) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            LegalActionRow(
                icon = Icons.AutoMirrored.Filled.HelpOutline,
                title = if (isTelugu) "సహాయం & మద్దతు (Support)" else "Support & Help",
                subtitle = "shubhodayam.prodxstore.com/support",
                testTag = "legal_support_row",
                onClick = { OfficialLegalLinks.openHttpsUrl(context, OfficialLegalLinks.supportUrl) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            LegalActionRow(
                icon = Icons.Default.Email,
                title = if (isTelugu) "సపోర్ట్ ఇమెయిల్" else "Email Support",
                subtitle = OfficialLegalLinks.supportEmail,
                testTag = "legal_email_row",
                onClick = { OfficialLegalLinks.openSupportEmail(context) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            LegalActionRow(
                icon = Icons.Default.DeleteForever,
                title = if (isTelugu) "డేటా తొలగింపు వివరాలు" else "Data Deletion Info",
                subtitle = "shubhodayam.prodxstore.com/data-deletion",
                testTag = "legal_data_deletion_row",
                onClick = { OfficialLegalLinks.openHttpsUrl(context, OfficialLegalLinks.dataDeletionUrl) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(onClick = onOpenDeleteAccount)
                    .padding(vertical = 8.dp)
                    .testTag("setting_delete_account_btn"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteForever,
                    contentDescription = if (isTelugu) "ఖాతా మరియు డేటాను తొలగించు" else "Delete Account and Data",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isTelugu) "ఖాతా & డేటా తొలగించండి" else "Delete Account & Data",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = if (isTelugu) "క్లౌడ్ సెషన్, AI నివేదికలు మరియు స్థానిక డేటాను తొలగించండి"
                        else "Remove cloud session, AI reports, and optional local data",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LegalActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
fun DeleteAccountAndDataDialog(
    language: Language,
    onDismiss: () -> Unit,
    onDataClearedMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isTelugu = language == Language.TELUGU
    val repo = remember { AccountDeletionRepository() }

    var confirmed by remember { mutableStateOf(false) }
    var alsoClearLocal by remember { mutableStateOf(true) }
    var isWorking by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isErrorStatus by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isTelugu) "ఖాతా & డేటా తొలగింపు" else "Delete Account & Data",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isTelugu) {
                        "మీ అనామక క్లౌడ్ ఖాతా, మీ AI నివేదికలు, వినియోగదారు ఆధారిత కోటా/రేట్-లిమిట్ రికార్డులు మరియు స్థానిక సెషన్ టోకెన్‌లు శాశ్వతంగా తొలగించబడతాయి. వ్యక్తిగత గుర్తింపు లేని సారాంశ ఆడిట్ గణనలు మరియు భాగస్వామ్య క్యాష్‌లు మాత్రమే నిల్వ చేయబడతాయి."
                    } else {
                        "This permanently deletes your anonymous cloud account, submitted AI reports, user-linked rate-limit and quota records, and local session tokens. Only anonymized aggregate deletion audit counts and shared non-personal caches are retained."
                    },
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(enabled = !isWorking) { alsoClearLocal = !alsoClearLocal },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = alsoClearLocal,
                        onCheckedChange = { if (!isWorking) alsoClearLocal = it }
                    )
                    Text(
                        text = if (isTelugu) "పరికరంలోని స్థానిక డేటా (జన్మ వివరాలు, కుటుంబం, ఆలయాలు, సెట్టింగ్‌లు) కూడా తొలగించండి"
                        else "Also clear local device data (birth profiles, family, temples, saved preferences)",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(enabled = !isWorking) { confirmed = !confirmed }
                        .testTag("delete_account_confirm_checkbox"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = confirmed,
                        onCheckedChange = { if (!isWorking) confirmed = it }
                    )
                    Text(
                        text = if (isTelugu) "ఈ చర్యను రద్దు చేయలేమని నేను అర్థం చేసుకున్నాను"
                        else "I understand this permanently deletes my account and data",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                OutlinedButton(
                    onClick = {
                        val cleanup = AccountDeletionRepository.clearAllLocalData(context)
                        if (cleanup.isComplete) {
                            val msg = if (isTelugu) "స్థానిక డేటా మరియు టోకెన్‌లు తొలగించబడ్డాయి."
                            else "Local device data and session tokens cleared."
                            onDataClearedMessage(msg)
                            onDismiss()
                        } else {
                            isErrorStatus = true
                            statusMessage = if (isTelugu) {
                                "స్థానిక డేటా తొలగింపు పూర్తి కాలేదు (${cleanup.failedPrefs.size} ఫైల్స్ / కీస్టోర్: ${if (cleanup.keystoreKeyDeleted) "సరే" else "విఫలం"}). దయచేసి మళ్లీ ప్రయత్నించండి."
                            } else {
                                "Local cleanup was incomplete (${cleanup.failedPrefs.size} store(s) failed; keystore cleared=${cleanup.keystoreKeyDeleted}). Please retry."
                            }
                        }
                    },
                    enabled = !isWorking,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("clear_local_data_only_btn")
                ) {
                    Text(
                        text = if (isTelugu) "స్థానిక డేటా మాత్రమే తొలగించండి" else "Clear Local Data Only",
                        fontSize = 12.5.sp
                    )
                }

                if (isWorking) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isTelugu) "తొలగిస్తోంది..." else "Deleting account...",
                            fontSize = 12.sp
                        )
                    }
                }

                statusMessage?.let { msg ->
                    Text(
                        text = msg,
                        fontSize = 12.sp,
                        color = if (isErrorStatus) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("delete_account_status_msg")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    scope.launch {
                        isWorking = true
                        statusMessage = null
                        isErrorStatus = false
                        when (val result = repo.deleteAccountAndServerData(confirmed = true)) {
                            is AccountDeletionResult.Success -> {
                                com.example.billing.EntitlementManager.resetForAccountDeletion()
                                val cleanup = if (alsoClearLocal) AccountDeletionRepository.clearAllLocalData(context) else null
                                val msg = when {
                                    cleanup != null && !cleanup.isComplete -> {
                                        if (isTelugu) "ఖాతా తొలగించబడింది, కానీ స్థానిక డేటా తొలగింపు పూర్తి కాలేదు. 'స్థానిక డేటా మాత్రమే తొలగించండి'తో మళ్లీ ప్రయత్నించండి."
                                        else "Server account deleted, but local device cleanup was incomplete. Please retry Clear Local Data Only."
                                    }
                                    isTelugu -> "ఖాతా తొలగించబడింది. మీకు సక్రియ గోల్డ్ ప్లాన్ ఉంటే Google Play Storeలో రద్దు చేయండి."
                                    else -> "Account deleted. If subscribed to Gold, remember to cancel in Google Play Store."
                                }
                                onDataClearedMessage(msg)
                                if (cleanup == null || cleanup.isComplete) {
                                    onDismiss()
                                } else {
                                    isErrorStatus = true
                                    statusMessage = msg
                                }
                            }
                            is AccountDeletionResult.PartialFailure -> {
                                isErrorStatus = true
                                statusMessage = if (isTelugu) {
                                    when {
                                        !result.dataDeleted && !result.authAccountDeleted ->
                                            "సర్వర్ డేటా తొలగింపు పూర్తి కాలేదు. మీ ఖాతా సురక్షితంగా ఉంది — దయచేసి మళ్లీ ప్రయత్నించండి."
                                        result.dataDeleted && !result.authAccountDeleted ->
                                            "సర్వర్ డేటా తొలగించబడింది, కానీ ఖాతా తొలగింపు పూర్తి కాలేదు. దయచేసి మళ్లీ ప్రయత్నించండి."
                                        else -> "ఖాతా తొలగింపు పాక్షికంగా పూర్తయింది. దయచేసి మళ్లీ ప్రయత్నించండి."
                                    }
                                } else {
                                    result.message
                                }
                            }
                            is AccountDeletionResult.Error -> {
                                isErrorStatus = true
                                statusMessage = when (result.reason) {
                                    AccountDeletionResult.Error.Reason.NOT_CONFIGURED ->
                                        if (isTelugu) "క్లౌడ్ కనెక్షన్ అందుబాటులో లేదు. మీ ఖాతా సెషన్ మార్చబడలేదు."
                                        else "Cloud backend is not configured in this build. Use Clear Local Data Only or visit shubhodayam.prodxstore.com/data-deletion."
                                    AccountDeletionResult.Error.Reason.FUNCTION_NOT_DEPLOYED ->
                                        if (isTelugu) "ఖాతా తొలగింపు సేవ ఇంకా అందుబాటులోకి రాలేదు. మీ ఖాతా అలాగే ఉంది; shubhodayam.prodxstore.com/data-deletion ను సందర్శించండి."
                                        else "Account deletion service is not yet available on the server. Your account remains active; please retry later or visit shubhodayam.prodxstore.com/data-deletion."
                                    AccountDeletionResult.Error.Reason.NETWORK_ERROR ->
                                        if (isTelugu) "నెట్‌వర్క్ లోపం. ఇంటర్నెట్ తనిఖీ చేసి మళ్లీ ప్రయత్నించండి."
                                        else "Network error. Check your connection and retry deletion."
                                    AccountDeletionResult.Error.Reason.UNAUTHORIZED ->
                                        if (isTelugu) "సెషన్ గడువు ముగిసింది. మళ్లీ ప్రయత్నించండి."
                                        else "Session could not be verified. Please retry."
                                    AccountDeletionResult.Error.Reason.RATE_LIMITED ->
                                        if (isTelugu) "చాలా అభ్యర్థనలు. కొంత సమయం తర్వాత ప్రయత్నించండి."
                                        else "Too many requests. Please wait a minute and retry."
                                    AccountDeletionResult.Error.Reason.FORBIDDEN,
                                    AccountDeletionResult.Error.Reason.SERVER_ERROR ->
                                        if (isTelugu) "ఖాతా తొలగింపు విఫలమైంది. దయచేసి మళ్లీ ప్రయత్నించండి."
                                        else "Deletion failed. Your account remains active — please retry or visit shubhodayam.prodxstore.com/data-deletion."
                                }
                            }
                        }
                        isWorking = false
                    }
                },
                enabled = confirmed && !isWorking,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_delete_account_btn")
            ) {
                Text(if (isTelugu) "తొలగించండి" else "Delete")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isWorking,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (isTelugu) "రద్దు" else "Cancel")
            }
        }
    )
}
