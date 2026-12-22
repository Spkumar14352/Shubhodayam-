package com.example.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.example.data.model.Language
import com.example.data.phase4c.HomeDashboardConfig
import com.example.data.phase4c.HomeSectionId

@Composable
fun CustomizeHomeDialog(
    language: Language,
    config: HomeDashboardConfig,
    onMoveUp: (HomeSectionId) -> Unit,
    onMoveDown: (HomeSectionId) -> Unit,
    onToggleVisibility: (HomeSectionId) -> Unit,
    onResetDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    val isTelugu = language == Language.TELUGU
    val normalized = config.normalized()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isTelugu) "హోమ్ స్క్రీన్ అనుకూలీకరణ" else "Customize Home Dashboard",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isTelugu) {
                        "ఐచ్ఛిక విభాగాల క్రమాన్ని మార్చండి లేదా దాచండి. నేటి పంచాంగం మరియు దిగువ నావిగేషన్ ఎప్పుడూ అందుబాటులో ఉంటాయి. విభాగాన్ని దాచడం రిమైండర్లను ఆపదు."
                    } else {
                        "Reorder or hide optional sections. Essential Panchangam and bottom navigation remain visible. Hiding a card never disables its reminders."
                    },
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                normalized.orderedSections.forEachIndexed { index, section ->
                    val isVisible = section !in normalized.hiddenSections
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customize_section_${section.name}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = section.label(language),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isVisible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onMoveUp(section) },
                                enabled = index > 0,
                                modifier = Modifier.testTag("customize_up_${section.name}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowUpward,
                                    contentDescription = if (isTelugu) "పైకి జరుపు" else "Move up",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onMoveDown(section) },
                                enabled = index < normalized.orderedSections.lastIndex,
                                modifier = Modifier.testTag("customize_down_${section.name}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowDownward,
                                    contentDescription = if (isTelugu) "కిందికి జరుపు" else "Move down",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Switch(
                                checked = isVisible,
                                onCheckedChange = { onToggleVisibility(section) },
                                modifier = Modifier.testTag("customize_toggle_${section.name}")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = onResetDefault,
                    modifier = Modifier.testTag("customize_reset_default_btn")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(if (isTelugu) "డిఫాల్ట్ లేఅవుట్‌కి రీసెట్" else "Reset to Default Layout")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("customize_done_btn")
            ) {
                Text(if (isTelugu) "పూర్తయింది" else "Done")
            }
        }
    )
}
