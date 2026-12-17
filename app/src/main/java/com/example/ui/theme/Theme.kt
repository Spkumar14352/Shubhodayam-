package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// Light Theme — Temple Teal & Gold ("Morning Sanctum")
val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightInauspiciousRed,
    onError = Color.White,
    errorContainer = LightInauspiciousRedBg,
    onErrorContainer = LightInauspiciousRed
)

// Dark Theme — Temple Teal & Gold ("Sanctum at Night")
val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkInauspiciousRed,
    onError = DarkBackground,
    errorContainer = DarkInauspiciousRedBg,
    onErrorContainer = DarkInauspiciousRed
)

/** Semantic status & devotional colors tailored for WCAG contrast in both Light and Dark themes. */
data class MuhurthamColors(
    val auspiciousGreen: Color,
    val auspiciousGreenBg: Color,
    val auspiciousGreenBorder: Color,
    val inauspiciousRed: Color,
    val inauspiciousRedBg: Color,
    val inauspiciousRedBorder: Color,
    val liveGreen: Color,
    val liveGreenBg: Color,
    val offlineGrey: Color,
    val offlineGreyBg: Color,
    val goldAccent: Color,
    val goldSoftBg: Color,
    val softMintBg: Color,
    val softBlushBg: Color,
    val isDark: Boolean
)

val LocalMuhurthamColors = staticCompositionLocalOf {
    MuhurthamColors(
        auspiciousGreen = LightAuspiciousGreen,
        auspiciousGreenBg = LightAuspiciousGreenBg,
        auspiciousGreenBorder = LightAuspiciousGreenBorder,
        inauspiciousRed = LightInauspiciousRed,
        inauspiciousRedBg = LightInauspiciousRedBg,
        inauspiciousRedBorder = LightInauspiciousRedBorder,
        liveGreen = LightLiveGreen,
        liveGreenBg = LightLiveGreenBg,
        offlineGrey = LightOfflineGrey,
        offlineGreyBg = LightOfflineGreyBg,
        goldAccent = LightSecondary,
        goldSoftBg = Color(0xFFFFF7E6),
        softMintBg = Color(0xFFE7F5F2),
        softBlushBg = Color(0xFFFDF0E8),
        isDark = false
    )
}

val MaterialTheme.muhurthamColors: MuhurthamColors
    @Composable
    @ReadOnlyComposable
    get() = LocalMuhurthamColors.current

@Composable
fun ShubhodayaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Dynamic color intentionally disabled to preserve the Temple Teal & Gold brand palette
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val muhurthamColors = if (darkTheme) {
        MuhurthamColors(
            auspiciousGreen = DarkAuspiciousGreen,
            auspiciousGreenBg = DarkAuspiciousGreenBg,
            auspiciousGreenBorder = DarkAuspiciousGreenBorder,
            inauspiciousRed = DarkInauspiciousRed,
            inauspiciousRedBg = DarkInauspiciousRedBg,
            inauspiciousRedBorder = DarkInauspiciousRedBorder,
            liveGreen = DarkLiveGreen,
            liveGreenBg = DarkLiveGreenBg,
            offlineGrey = DarkOfflineGrey,
            offlineGreyBg = DarkOfflineGreyBg,
            goldAccent = DarkSecondary,
            goldSoftBg = Color(0xFF1F2B21),
            softMintBg = Color(0xFF122C2A),
            softBlushBg = Color(0xFF1F2427),
            isDark = true
        )
    } else {
        MuhurthamColors(
            auspiciousGreen = LightAuspiciousGreen,
            auspiciousGreenBg = LightAuspiciousGreenBg,
            auspiciousGreenBorder = LightAuspiciousGreenBorder,
            inauspiciousRed = LightInauspiciousRed,
            inauspiciousRedBg = LightInauspiciousRedBg,
            inauspiciousRedBorder = LightInauspiciousRedBorder,
            liveGreen = LightLiveGreen,
            liveGreenBg = LightLiveGreenBg,
            offlineGrey = LightOfflineGrey,
            offlineGreyBg = LightOfflineGreyBg,
            goldAccent = LightSecondary,
            goldSoftBg = Color(0xFFFFF7E6),
            softMintBg = Color(0xFFE7F5F2),
            softBlushBg = Color(0xFFFDF0E8),
            isDark = false
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalMuhurthamColors provides muhurthamColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ShubhodayaTypography,
            shapes = ShubhodayaShapes,
            content = content
        )
    }
}
