package com.example.components

import android.animation.ValueAnimator
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.Language
import com.example.ui.theme.RobotoFontFamily
import kotlinx.coroutines.delay

/** Branded Temple Sunrise palette specified for the launch experience. */
object TempleSunriseColors {
    val DeepTeal = Color(0xFF062F30)
    val SecondaryTeal = Color(0xFF144645)
    val TempleGold = Color(0xFFD6A344)
    val WarmIvory = Color(0xFFFFF8E9)
}

/**
 * Pure, testable coordinator governing cold-launch splash visibility.
 * Never waits on network feeds, Supabase auth, or AdMob initialization.
 */
data class StartupLaunchState(
    val isSystemSplashHeld: Boolean = true,
    val showBrandOverlay: Boolean = false,
    val isTimedOut: Boolean = false,
    val skipReason: String? = null
)

class StartupCoordinator(
    private val maxSystemHoldMs: Long = DEFAULT_MAX_SYSTEM_HOLD_MS,
    private val maxOverlayDurationMs: Long = DEFAULT_MAX_OVERLAY_MS
) {
    var state: StartupLaunchState = StartupLaunchState()
        private set

    fun onLaunchEvaluated(
        isWarmLaunch: Boolean,
        isConfigurationChange: Boolean,
        hasNotificationDeepLink: Boolean,
        reducedMotion: Boolean
    ): StartupLaunchState {
        val skipReason = when {
            hasNotificationDeepLink -> "notification_deep_link"
            isWarmLaunch -> "warm_launch"
            isConfigurationChange -> "config_change"
            else -> null
        }
        state = StartupLaunchState(
            isSystemSplashHeld = skipReason == null,
            showBrandOverlay = skipReason == null && !reducedMotion,
            isTimedOut = false,
            skipReason = skipReason
        )
        return state
    }

    fun markLocalReady(): StartupLaunchState {
        state = state.copy(isSystemSplashHeld = false)
        return state
    }

    fun markOverlayCompleted(): StartupLaunchState {
        state = state.copy(isSystemSplashHeld = false, showBrandOverlay = false)
        return state
    }

    fun checkTimeout(elapsedMs: Long): StartupLaunchState {
        if (elapsedMs >= maxSystemHoldMs && state.isSystemSplashHeld) {
            state = state.copy(isSystemSplashHeld = false, isTimedOut = true)
        }
        if (elapsedMs >= maxOverlayDurationMs && state.showBrandOverlay) {
            state = state.copy(showBrandOverlay = false, isTimedOut = true)
        }
        return state
    }

    fun overlayDurationMs(reducedMotion: Boolean): Long =
        if (reducedMotion) 0L else maxOverlayDurationMs

    companion object {
        const val DEFAULT_MAX_SYSTEM_HOLD_MS = 1000L
        const val DEFAULT_MAX_OVERLAY_MS = 1250L
        const val OVERLAY_SAFETY_TIMEOUT_MS = 1850L
        const val REDUCED_MOTION_MAX_MS = 0L

        fun isReducedMotionEnabled(context: Context): Boolean {
            return runCatching {
                val animatorsEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ValueAnimator.areAnimatorsEnabled()
                } else {
                    true
                }
                val scale = Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f
                )
                !animatorsEnabled || scale == 0f
            }.getOrDefault(false)
        }
    }
}

/**
 * Temple Sunrise cold-launch screen rendered immediately on frame 1 so there is never
 * a blank frame or premature Home flash. Uses an opaque deep teal canvas, subtle sunrise
 * glow, temple medallion logo, bilingual tagline, and lightweight gold progress indicator.
 * Never blocks on Supabase, AdMob, or network requests.
 */
@Composable
fun TempleSunriseSplashOverlay(
    visible: Boolean,
    language: Language,
    onDismiss: () -> Unit,
    onFirstFrameDrawn: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) { StartupCoordinator.isReducedMotionEnabled(context) }

    var startReveal by remember { mutableStateOf(reducedMotion) }
    var firstFrameNotified by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        startReveal = true
        if (!firstFrameNotified) {
            withFrameNanos { }
            firstFrameNotified = true
            onFirstFrameDrawn()
        }
        delay(if (reducedMotion) 0L else StartupCoordinator.DEFAULT_MAX_OVERLAY_MS)
        onDismiss()
    }

    // Start partially visible from frame 1 so the branded launch is never blank.
    val logoAlpha by animateFloatAsState(
        targetValue = if (startReveal) 1f else 0.55f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 320, easing = FastOutSlowInEasing),
        label = "splash_logo_alpha"
    )
    val logoScale by animateFloatAsState(
        targetValue = if (startReveal) 1f else 0.94f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 380, easing = FastOutSlowInEasing),
        label = "splash_logo_scale"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (startReveal) 1f else 0.60f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else 360,
            delayMillis = if (reducedMotion) 0 else 60,
            easing = FastOutSlowInEasing
        ),
        label = "splash_text_alpha"
    )

    val glowPulse = if (reducedMotion) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "sunrise_glow")
        transition.animateFloat(
            initialValue = 0.90f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sunrise_glow_scale"
        ).value
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(durationMillis = if (reducedMotion) 0 else 280)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            TempleSunriseColors.DeepTeal,
                            TempleSunriseColors.SecondaryTeal,
                            TempleSunriseColors.DeepTeal
                        )
                    )
                )
                .testTag("temple_sunrise_splash")
                .semantics { contentDescription = "Shubhodayam Temple Sunrise launch screen" }
        ) {
            // Subtle sunrise radial glow behind the temple medallion
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height * 0.40f)
                val baseRadius = size.minDimension * 0.58f * glowPulse
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            TempleSunriseColors.TempleGold.copy(alpha = 0.30f),
                            TempleSunriseColors.SecondaryTeal.copy(alpha = 0.24f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = baseRadius
                    ),
                    radius = baseRadius,
                    center = center
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            TempleSunriseColors.TempleGold.copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        center = Offset(size.width / 2f, size.height * 0.98f),
                        radius = size.width * 0.72f
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width / 2f, size.height * 0.98f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 28.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Spacer(modifier = Modifier.weight(1f))

                // Circular antique-gold medallion framing the existing temple emblem
                Surface(
                    shape = CircleShape,
                    color = TempleSunriseColors.DeepTeal,
                    border = BorderStroke(2.5.dp, TempleSunriseColors.TempleGold.copy(alpha = 0.92f)),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .size(136.dp)
                        .scale(logoScale)
                        .alpha(logoAlpha)
                        .testTag("splash_logo_medallion")
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.shubhodaya_icon),
                        contentDescription = "Shubhodayam logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                            .clip(CircleShape)
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.alpha(textAlpha)
                ) {
                    Text(
                        text = "శుభోదయం",
                        color = TempleSunriseColors.TempleGold,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("splash_title_te")
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Shubhodayam",
                        fontFamily = RobotoFontFamily,
                        color = TempleSunriseColors.WarmIvory,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.1.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("splash_title_en")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "ప్రతి రోజు శుభంగా ప్రారంభించండి",
                        color = TempleSunriseColors.WarmIvory.copy(alpha = 0.94f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Panchangam · Bhakti · Daily Life",
                        fontFamily = RobotoFontFamily,
                        color = TempleSunriseColors.TempleGold.copy(alpha = 0.90f),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.6.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(34.dp))

                    LinearProgressIndicator(
                        color = TempleSunriseColors.TempleGold,
                        trackColor = TempleSunriseColors.SecondaryTeal,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .width(128.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (language == Language.TELUGU) "శుభారంభం..." else "Getting your day ready...",
                        fontFamily = if (language == Language.TELUGU) null else RobotoFontFamily,
                        color = TempleSunriseColors.WarmIvory.copy(alpha = 0.80f),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("splash_loading_label")
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Text(
                    text = "Made with devotion in India",
                    fontFamily = RobotoFontFamily,
                    color = TempleSunriseColors.WarmIvory.copy(alpha = 0.68f),
                    fontSize = 11.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(textAlpha)
                        .testTag("splash_footer")
                )
            }
        }
    }
}
