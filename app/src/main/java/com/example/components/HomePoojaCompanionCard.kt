package com.example.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Language
import com.example.data.pooja.PoojaCatalog
import com.example.data.repository.PoojaCompanionState
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.ShubhodayaSpacing
import com.example.ui.theme.muhurthamColors
import java.time.LocalDate

/**
 * Compact Home dashboard card for Phase 4B Pooja, Vratham & Festival Companion.
 * Highlights today's weekday-appropriate pooja, lets users resume an incomplete guided
 * session in one tap, and links directly to Pooja Vidhanam and Vrathams (ad-free).
 */
@Composable
fun HomePoojaCompanionCard(
    today: LocalDate,
    language: Language,
    companionState: PoojaCompanionState,
    onOpenPooja: (String, Boolean) -> Unit,
    onOpenPoojaHub: () -> Unit,
    onOpenVrathams: () -> Unit,
    upcomingObservanceLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors
    val suggested = remember(today) { PoojaCatalog.suggestedForDate(today) }
    val activeEntry = remember(companionState.activeSession) {
        companionState.activeSession?.let { PoojaCatalog.getById(it.poojaId) }
    }
    val activeSession = companionState.activeSession

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ShubhodayaSpacing.screenHorizontal)
            .testTag("home_pooja_companion_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = if (muhurtham.isDark) 0.dp else 1.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.SelfImprovement,
                        contentDescription = null,
                        tint = muhurtham.goldAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isTelugu) "నేటి పూజా సహాయకుడు" else "Today's Pooja Companion",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = muhurtham.goldAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onOpenPoojaHub,
                    modifier = Modifier.testTag("home_pooja_hub_btn")
                ) {
                    Text(
                        text = if (isTelugu) "అన్నీ" else "All",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (activeSession != null && activeEntry != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = muhurtham.goldSoftBg,
                    border = BorderStroke(0.8.dp, muhurtham.goldAccent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenPooja(activeEntry.id, true) }
                        .testTag("home_pooja_resume_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = if (isTelugu) "కొనసాగించు" else "Resume",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isTelugu) "కొనసాగించండి: ${activeEntry.titleTe}" else "Resume: ${activeEntry.titleEn}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isTelugu) {
                                    "దశ ${activeSession.currentStepIndex + 1} / ${activeEntry.steps.size}"
                                } else {
                                    "Step ${activeSession.currentStepIndex + 1} of ${activeEntry.steps.size}"
                                },
                                fontFamily = RobotoFontFamily,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Suggested pooja for today's weekday
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenPooja(suggested.id, false) }
                    .testTag("home_pooja_today_btn")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = suggested.title(language),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${suggested.durationLabel(language)} • ${suggested.category.label(language)}",
                            fontFamily = RobotoFontFamily,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (isTelugu) "చూడండి" else "Open",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Upcoming observance + Vrathams shortcut
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = upcomingObservanceLabel ?: if (isTelugu) {
                        "వ్రతాలు & పర్వదినాల మార్గదర్శిని"
                    } else {
                        "Vrathams & observance traditions"
                    },
                    fontFamily = RobotoFontFamily,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(
                    onClick = onOpenVrathams,
                    modifier = Modifier.testTag("home_vrathams_btn")
                ) {
                    Text(
                        text = if (isTelugu) "వ్రతాలు" else "Vrathams",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(modifier = Modifier.height(0.dp))
        }
    }
}
