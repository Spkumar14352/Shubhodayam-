package com.example.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.devotional.DevotionalEntry
import com.example.data.model.Language
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.ShubhodayaRadius
import com.example.ui.theme.ShubhodayaSpacing
import com.example.ui.theme.muhurthamColors

/**
 * Compact, offline-first Daily Devotional Card displayed on HomeScreen.
 * Selects one deterministic traditional/public-domain text per calendar date
 * with zero AI/network calls and zero ads.
 */
@Composable
fun DailyDevotionalCard(
    entry: DevotionalEntry,
    language: Language,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onReadFull: () -> Unit,
    onExploreLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors

    val snippet = if (isTelugu) {
        entry.originalText.lineSequence().take(2).joinToString("\n")
    } else {
        entry.transliteration.ifBlank { entry.originalText }.lineSequence().take(2).joinToString("\n")
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ShubhodayaSpacing.screenHorizontal)
            .clip(RoundedCornerShape(ShubhodayaRadius.xl))
            .clickable(onClick = onReadFull)
            .testTag("home_daily_devotional_card"),
        shape = RoundedCornerShape(ShubhodayaRadius.xl),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (muhurtham.isDark) muhurtham.goldAccent.copy(alpha = 0.35f)
            else muhurtham.goldAccent.copy(alpha = 0.28f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (muhurtham.isDark) 0.dp else 1.5.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = muhurtham.goldSoftBg,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = null,
                                tint = muhurtham.goldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isTelugu) "నేటి భక్తి శ్లోకం" else "Daily Devotional",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${entry.category.label(language)} • ${entry.deity.label(language)}",
                            fontFamily = if (isTelugu) null else RobotoFontFamily,
                            fontSize = 11.sp,
                            color = muhurtham.goldAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.testTag("home_devotional_favorite_btn")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (isFavorite) {
                                if (isTelugu) "ఇష్టమైన వాటి నుండి తీసివేయి" else "Remove favorite"
                            } else {
                                if (isTelugu) "ఇష్టమైన వాటిలో చేర్చు" else "Add to favorites"
                            },
                            tint = if (isFavorite) muhurtham.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            val title = entry.title(language)
                            val body = if (isTelugu) {
                                "${entry.originalText}\n\nభావం: ${entry.meaningTe}"
                            } else {
                                "${entry.transliteration.ifBlank { entry.originalText }}\n\nMeaning: ${entry.meaningEn}"
                            }
                            val shareText = "$title\n\n$body\n\nSource: ${entry.sourceAttribution}\n- Shubhodayam"
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, title))
                        },
                        modifier = Modifier.testTag("home_devotional_share_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = if (isTelugu) "షేర్ చేయండి" else "Share devotional",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (isTelugu) entry.titleTe else entry.titleEn,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = snippet,
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = if (isTelugu) entry.meaningTe else entry.meaningEn,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onExploreLibrary,
                    modifier = Modifier.testTag("home_devotional_library_btn")
                ) {
                    Text(
                        text = if (isTelugu) "భక్తి గ్రంథాలయం" else "Explore Library",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                TextButton(
                    onClick = onReadFull,
                    modifier = Modifier.testTag("home_devotional_read_btn")
                ) {
                    Text(
                        text = if (isTelugu) "పూర్తిగా చదవండి" else "Read Full",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
