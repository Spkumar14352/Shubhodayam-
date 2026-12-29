package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.billing.SubscriptionAccessStatus
import com.example.data.model.Language
import com.example.ui.theme.BrandAntiqueGold
import com.example.ui.theme.BrandDeepTeal
import com.example.ui.theme.muhurthamColors

/**
 * Compact reusable Gold badge aligned with Shubhodayam's teal/gold palette.
 */
@Composable
fun GoldBadge(
    label: String = "GOLD",
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("gold_badge"),
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.muhurthamColors.goldAccent.copy(alpha = 0.2f),
        border = BorderStroke(1.dp, MaterialTheme.muhurthamColors.goldAccent.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.WorkspacePremium,
                contentDescription = null,
                tint = MaterialTheme.muhurthamColors.goldAccent,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Reusable non-aggressive contextual Gold preview card. Shows the feature summary clearly,
 * keeps navigation open, and routes cleanly to `PremiumSubScreen` without fake checkout.
 */
@Composable
fun LockedFeatureCard(
    language: Language,
    title: String,
    previewSummary: String,
    onViewPlans: () -> Unit,
    modifier: Modifier = Modifier,
    primaryButtonLabel: String? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    testTag: String = "locked_feature_card"
) {
    val isTe = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = muhurtham.goldAccent.copy(alpha = 0.16f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = muhurtham.goldAccent,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                GoldBadge(label = if (isTe) "గోల్డ్" else "GOLD")
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = previewSummary,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onViewPlans,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandAntiqueGold,
                        contentColor = BrandDeepTeal
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("${testTag}_unlock_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.WorkspacePremium,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = primaryButtonLabel
                            ?: if (isTe) "గోల్డ్ ప్లాన్‌లు చూడండి" else "View Premium Plans",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    TextButton(
                        onClick = onSecondaryAction,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = secondaryActionLabel,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Reusable status banner for Pending, Verification Unavailable, Expired/Revoked, or Active Gold.
 */
@Composable
fun SubscriptionStatusBanner(
    language: Language,
    status: SubscriptionAccessStatus,
    modifier: Modifier = Modifier,
    customMessage: String? = null
) {
    val isTe = language == Language.TELUGU
    val (bg, accent, text) = when (status) {
        SubscriptionAccessStatus.GOLD -> Triple(
            Color(0xFF143C38),
            BrandAntiqueGold,
            customMessage ?: if (isTe) {
                "శుభోదయం గోల్డ్ సక్రియంగా ఉంది • ధృవీకరించబడింది"
            } else {
                "Shubhodayam Gold Active • Verified"
            }
        )
        SubscriptionAccessStatus.PENDING -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            customMessage ?: if (isTe) {
                "మీ కొనుగోలు Google Play ధృవీకరణలో ఉంది. ధృవీకరణ పూర్తయిన వెంటనే గోల్డ్ యాక్సెస్ ప్రారంభమవుతుంది."
            } else {
                "Your purchase is pending confirmation from Google Play. Gold unlocks once verified."
            }
        )
        SubscriptionAccessStatus.VERIFICATION_UNAVAILABLE -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            customMessage ?: if (isTe) {
                "సబ్‌స్క్రిప్షన్ ధృవీకరణ సేవ తాత్కాలికంగా అందుబాటులో లేదు. అన్ని ఉచిత ఫీచర్లు పనిచేస్తాయి."
            } else {
                "Subscription verification is temporarily unavailable. All Free features remain available."
            }
        )
        SubscriptionAccessStatus.EXPIRED_OR_REVOKED -> Triple(
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
            MaterialTheme.colorScheme.onErrorContainer,
            customMessage ?: if (isTe) {
                "మీ గోల్డ్ ప్లాన్ గడువు ముగిసింది. మీ సేవ్ చేసిన డేటా సురక్షితంగా ఉంది."
            } else {
                "Your Gold plan has expired or ended. Your saved profiles and data remain safe."
            }
        )
        SubscriptionAccessStatus.FREE -> return
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(bg, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("subscription_status_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.WorkspacePremium,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            color = accent,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 17.sp
        )
    }
}
