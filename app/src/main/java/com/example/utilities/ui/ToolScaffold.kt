@file:OptIn(ExperimentalLayoutApi::class)

package com.example.utilities.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Language
import com.example.screens.SubScreenHeader
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.muhurthamColors

enum class ToolNote { FINANCE, HEALTH }

/**
 * Shared layout for every utility: top bar, a card of inputs, a result card, then Share and Reset.
 * [extra] holds anything below the buttons, such as a schedule table.
 */
@Composable
fun ToolScaffold(
    title: String,
    language: Language,
    onBack: () -> Unit,
    onReset: () -> Unit,
    shareText: String?,
    note: ToolNote? = null,
    inputs: @Composable ColumnScope.() -> Unit,
    result: (@Composable ColumnScope.() -> Unit)?,
    extra: (@Composable ColumnScope.() -> Unit)? = null
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("tool_scaffold")
    ) {
        SubScreenHeader(
            title = title,
            subtitle = if (isTelugu) "కాలిక్యులేటర్ & ఉపయోగాలు" else "Utility Calculator",
            leadingIcon = Icons.Default.Calculate,
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            note?.let {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(16.dp)
                        )
                        Text(
                            text = when (it) {
                                ToolNote.FINANCE -> if (isTelugu) {
                                    "సాధారణ మార్గదర్శకం కోసం మాత్రమే. అసలు మొత్తాలు మారవచ్చు – మీ బ్యాంకు లేదా సలహాదారుతో నిర్ధారించుకోండి."
                                } else {
                                    "For general guidance only. Actual figures may differ – confirm with your bank or adviser."
                                }
                                ToolNote.HEALTH -> if (isTelugu) {
                                    "సాధారణ మార్గదర్శకం కోసం మాత్రమే. ఇది వైద్య సలహా కాదు – వైద్యుడిని సంప్రదించండి."
                                } else {
                                    "For general guidance only. This is not medical advice – please consult a doctor."
                                }
                            },
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("tool_note")
                        )
                    }
                }
            }

            ToolCard { inputs() }

            if (result != null) {
                val resultBg = if (muhurtham.isDark) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                } else {
                    muhurtham.goldSoftBg
                }
                val resultBorder = if (muhurtham.isDark) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                } else {
                    muhurtham.goldAccent.copy(alpha = 0.55f)
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_result"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = resultBg),
                    border = BorderStroke(1.2.dp, resultBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) { result() }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        val text = shareText ?: return@Button
                        context.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
                                title
                            )
                        )
                    },
                    enabled = shareText != null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("tool_share"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isTelugu) "ఫలితం షేర్" else "Share result",
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onReset,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("tool_reset"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isTelugu) "రీసెట్" else "Reset",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            extra?.invoke(this)
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun ToolCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }
}

@Composable
fun ToolNumberField(
    label: String,
    value: String,
    onValue: (String) -> Unit,
    modifier: Modifier = Modifier,
    suffix: String? = null,
    decimal: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = { text -> onValue(text.filter { it.isDigit() || it == '.' || it == ',' }) },
        label = { Text(label) },
        suffix = suffix?.let { { Text(it, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary) } },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedLabelColor = MaterialTheme.colorScheme.primary
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun <T> ToolChoices(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(value) },
                shape = RoundedCornerShape(12.dp),
                label = {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    labelColor = MaterialTheme.colorScheme.onSurface
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    selectedBorderColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    }
}

/** The main answer, shown large. */
@Composable
fun ResultHeadline(label: String, value: String) {
    val muhurtham = MaterialTheme.muhurthamColors
    Text(
        text = label,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Text(
        text = value,
        fontSize = 28.sp,
        fontFamily = RobotoFontFamily,
        fontWeight = FontWeight.ExtraBold,
        color = if (muhurtham.isDark) MaterialTheme.colorScheme.primary else Color(0xFFB34A12),
        modifier = Modifier.testTag("tool_headline")
    )
}

@Composable
fun ResultRow(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            fontSize = 14.sp,
            fontFamily = RobotoFontFamily,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** A simple scrollable table for schedules. */
@Composable
fun ToolTable(title: String, headers: List<String>, rows: List<List<String>>) {
    ToolCard {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            Row(
                modifier = Modifier
                    .background(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        RoundedCornerShape(8.dp)
                    )
                    .padding(vertical = 4.dp)
            ) {
                headers.forEach { TableCell(it, header = true) }
            }
            rows.forEachIndexed { idx, row ->
                val rowBg = if (idx % 2 == 1) {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                } else {
                    Color.Transparent
                }
                Row(
                    modifier = Modifier
                        .background(rowBg)
                        .padding(vertical = 2.dp)
                ) {
                    row.forEach { TableCell(it, header = false) }
                }
            }
        }
    }
}

@Composable
private fun TableCell(text: String, header: Boolean) {
    Text(
        text = text,
        modifier = Modifier
            .width(104.dp)
            .padding(vertical = 5.dp, horizontal = 6.dp),
        fontSize = 12.sp,
        fontFamily = if (header) null else RobotoFontFamily,
        fontWeight = if (header) FontWeight.Bold else FontWeight.Medium,
        color = if (header) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    )
}
