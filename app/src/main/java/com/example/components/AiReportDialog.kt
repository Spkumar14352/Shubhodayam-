package com.example.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Language
import com.example.services.AiReportFeature
import com.example.services.AiReportReason
import com.example.services.AiReportResult
import com.example.services.AiReportService
import com.example.ui.theme.muhurthamColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiReportDialog(
    language: Language,
    feature: AiReportFeature,
    responseExcerpt: String,
    isOfflineFallback: Boolean,
    onDismiss: () -> Unit,
    onResultMessage: (String) -> Unit,
    isPersonalized: Boolean = false
) {
    val isTelugu = language == Language.TELUGU
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val muhurtham = MaterialTheme.muhurthamColors
    val reportService = remember(context) { AiReportService(context) }

    var selectedReason by remember { mutableStateOf(AiReportReason.INACCURATE) }
    var note by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (isTelugu) "AI సమాధానంపై నివేదిక" else "Report AI Response",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isTelugu) {
                        "ఈ సమాధానం తప్పుగా లేదా అనుచితంగా ఉంటే కారణాన్ని ఎంచుకోండి."
                    } else {
                        "Select a reason if this response is inaccurate, misleading, or inappropriate."
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = muhurtham.goldSoftBg,
                    border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isPersonalized) {
                            if (isTelugu) "గోప్యత కోసం మీ వ్యక్తిగత జ్యోతిష్య సమాధానం పంపబడదు (నివేదిక కారణం మరియు మీ ఐచ్ఛిక గమనిక మాత్రమే పంపబడతాయి)."
                            else "Privacy-safe report: your personalized astrology response is redacted and NOT sent. Only the reason and any note you type are submitted."
                        } else {
                            responseExcerpt.take(180)
                        },
                        fontSize = 11.5.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(8.dp).testTag("ai_report_excerpt_preview")
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AiReportReason.entries.forEach { reason ->
                        val selected = selectedReason == reason
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedReason = reason }
                                .testTag("ai_report_reason_${reason.key}")
                        ) {
                            Text(
                                text = if (isTelugu) reason.labelTe else reason.labelEn,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(AiReportService.MAX_NOTE_LEN) },
                    label = {
                        Text(
                            text = if (isTelugu) "అదనపు వివరాలు (ఐచ్ఛికం)" else "Additional details (optional)",
                            fontSize = 12.sp
                        )
                    },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_report_note_input")
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !submitting,
                modifier = Modifier.testTag("ai_report_cancel_btn")
            ) {
                Text(if (isTelugu) "రద్దు" else "Cancel")
            }
        },
        confirmButton = {
            Button(
                enabled = !submitting,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("ai_report_submit_btn"),
                onClick = {
                    submitting = true
                    scope.launch {
                        val result = reportService.submitReport(
                            feature = feature,
                            reason = selectedReason,
                            excerpt = responseExcerpt,
                            note = note,
                            language = language,
                            isOfflineFallback = isOfflineFallback,
                            isPersonalized = isPersonalized
                        )
                        submitting = false
                        val msg = when (result) {
                            is AiReportResult.Submitted ->
                                if (result.deduplicated) {
                                    if (isTelugu) "ఈ నివేదిక ఇప్పటికే సమీక్ష కోసం స్వీకరించబడింది." else "This report was already received for review."
                                } else {
                                    if (isTelugu) "మీ నివేదిక సమీక్ష కోసం పంపబడింది." else "Report submitted for review."
                                }
                            is AiReportResult.QueuedLocally ->
                                if (isTelugu) {
                                    "నివేదిక సురక్షితంగా ఈ పరికరంలో సేవ్ చేయబడింది; ఇంటర్నెట్ ఉన్నప్పుడు స్వయంచాలకంగా పంపబడుతుంది."
                                } else {
                                    "Report saved encrypted on this device and queued to sync when online."
                                }
                            is AiReportResult.Failed ->
                                if (isTelugu) {
                                    "నివేదికను పంపలేకపోయాము. దయచేసి మళ్ళీ ప్రయత్నించండి."
                                } else {
                                    result.message
                                }
                            is AiReportResult.Invalid -> result.message
                        }
                        onResultMessage(msg)
                        onDismiss()
                    }
                }
            ) {
                if (submitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(if (isTelugu) "నివేదించండి" else "Submit")
            }
        }
    )
}
