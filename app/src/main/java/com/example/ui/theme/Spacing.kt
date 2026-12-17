package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Centralized 8dp-grid spacing scale for Shubhodaya screens and cards. */
object ShubhodayaSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val sectionGap = 14.dp
    val screenHorizontal = 16.dp
    val cardPadding = 16.dp
    val minTouchTarget = 48.dp
}

/** Centralized corner radii matching the soft Temple Teal & Gold card hierarchy. */
object ShubhodayaRadius {
    val xs = 6.dp
    val sm = 10.dp
    val md = 14.dp
    val lg = 18.dp
    val xl = 22.dp
    val pill = 50.dp
}

val ShubhodayaShapes = Shapes(
    extraSmall = RoundedCornerShape(ShubhodayaRadius.xs),
    small = RoundedCornerShape(ShubhodayaRadius.sm),
    medium = RoundedCornerShape(ShubhodayaRadius.md),
    large = RoundedCornerShape(ShubhodayaRadius.lg),
    extraLarge = RoundedCornerShape(ShubhodayaRadius.xl)
)
