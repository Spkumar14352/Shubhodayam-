package com.example.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.City
import com.example.data.model.CityData
import com.example.data.model.Language
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.ShubhodayaRadius
import com.example.ui.theme.muhurthamColors

/** Crisp vector-drawn golden South Indian temple gopuram brand emblem. */
@Composable
fun TempleGopuramIcon(
    modifier: Modifier = Modifier,
    goldPrimary: Color = MaterialTheme.muhurthamColors.goldAccent,
    goldHighlight: Color = Color(0xFFF6CE6B),
    accentDark: Color = Color(0xFF7D480B)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f

        // Kalasham finial
        drawCircle(color = goldHighlight, radius = w * 0.055f, center = Offset(cx, h * 0.11f))
        drawLine(
            color = goldPrimary,
            start = Offset(cx, h * 0.04f),
            end = Offset(cx, h * 0.18f),
            strokeWidth = w * 0.045f,
            cap = StrokeCap.Round
        )

        // Tiered gopuram body (4 ascending tiers)
        val tiers = listOf(
            Triple(0.19f, 0.30f, 0.28f),
            Triple(0.32f, 0.45f, 0.44f),
            Triple(0.47f, 0.62f, 0.60f),
            Triple(0.64f, 0.88f, 0.78f)
        )
        tiers.forEach { (topF, botF, widthF) ->
            val halfW = (w * widthF) / 2f
            val topHalfW = halfW * 0.84f
            val path = Path().apply {
                moveTo(cx - topHalfW, h * topF)
                lineTo(cx + topHalfW, h * topF)
                lineTo(cx + halfW, h * botF)
                lineTo(cx - halfW, h * botF)
                close()
            }
            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    colors = listOf(goldHighlight, goldPrimary),
                    startY = h * topF,
                    endY = h * botF
                )
            )
            // Subtle roof cornice line
            drawLine(
                color = accentDark.copy(alpha = 0.55f),
                start = Offset(cx - halfW, h * botF),
                end = Offset(cx + halfW, h * botF),
                strokeWidth = h * 0.024f
            )
        }

        // Temple entrance doorway arch
        val doorW = w * 0.22f
        val doorH = h * 0.22f
        drawRoundRect(
            color = accentDark,
            topLeft = Offset(cx - doorW / 2f, h * 0.88f - doorH),
            size = Size(doorW, doorH),
            cornerRadius = CornerRadius(doorW / 2f, doorW / 2f)
        )

        // Base plinth
        drawRoundRect(
            color = goldPrimary,
            topLeft = Offset(w * 0.06f, h * 0.88f),
            size = Size(w * 0.88f, h * 0.09f),
            cornerRadius = CornerRadius(h * 0.03f, h * 0.03f)
        )
    }
}

/** Delicate symmetrical golden flourish seen on Today's Panchangam header. */
@Composable
fun OrnamentalGoldFlourish(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.muhurthamColors.goldAccent
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cy = h * 0.55f
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Center lotus diamond
        val diamond = Path().apply {
            moveTo(w * 0.5f, h * 0.22f)
            lineTo(w * 0.57f, cy)
            lineTo(w * 0.5f, h * 0.84f)
            lineTo(w * 0.43f, cy)
            close()
        }
        drawPath(diamond, color = color, style = stroke)

        // Left & right curling tendrils
        val leftPath = Path().apply {
            moveTo(w * 0.41f, cy)
            cubicTo(w * 0.30f, h * 0.15f, w * 0.18f, h * 0.88f, w * 0.06f, h * 0.42f)
        }
        val rightPath = Path().apply {
            moveTo(w * 0.59f, cy)
            cubicTo(w * 0.70f, h * 0.15f, w * 0.82f, h * 0.88f, w * 0.94f, h * 0.42f)
        }
        drawPath(leftPath, color = color, style = stroke)
        drawPath(rightPath, color = color, style = stroke)

        drawCircle(color = color, radius = 1.6.dp.toPx(), center = Offset(w * 0.05f, h * 0.42f))
        drawCircle(color = color, radius = 1.6.dp.toPx(), center = Offset(w * 0.95f, h * 0.42f))
    }
}

/** Custom outline Lotus glyph used for Telugu Masam & Horoscope icons. */
@Composable
fun LotusGlyphIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.muhurthamColors.goldAccent
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val stroke = Stroke(width = (w * 0.085f).coerceAtLeast(1.4.dp.toPx()), cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Center petal
        val centerPetal = Path().apply {
            moveTo(cx, h * 0.16f)
            quadraticTo(cx + w * 0.24f, h * 0.46f, cx, h * 0.78f)
            quadraticTo(cx - w * 0.24f, h * 0.46f, cx, h * 0.16f)
        }
        // Left petal
        val leftPetal = Path().apply {
            moveTo(cx - w * 0.05f, h * 0.76f)
            quadraticTo(w * 0.06f, h * 0.62f, w * 0.14f, h * 0.34f)
            quadraticTo(w * 0.34f, h * 0.44f, cx - w * 0.02f, h * 0.76f)
        }
        // Right petal
        val rightPetal = Path().apply {
            moveTo(cx + w * 0.05f, h * 0.76f)
            quadraticTo(w * 0.94f, h * 0.62f, w * 0.86f, h * 0.34f)
            quadraticTo(w * 0.66f, h * 0.44f, cx + w * 0.02f, h * 0.76f)
        }

        drawPath(centerPetal, color = tint, style = stroke)
        drawPath(leftPetal, color = tint, style = stroke)
        drawPath(rightPetal, color = tint, style = stroke)
        drawLine(
            color = tint,
            start = Offset(w * 0.24f, h * 0.86f),
            end = Offset(w * 0.76f, h * 0.86f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round
        )
    }
}

/** Custom outline Diya lamp glyph used for Tithi rows. */
@Composable
fun DiyaGlyphIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.muhurthamColors.goldAccent
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val stroke = Stroke(width = (w * 0.085f).coerceAtLeast(1.4.dp.toPx()), cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Flame
        val flame = Path().apply {
            moveTo(cx, h * 0.14f)
            quadraticTo(cx + w * 0.17f, h * 0.36f, cx, h * 0.50f)
            quadraticTo(cx - w * 0.17f, h * 0.36f, cx, h * 0.14f)
        }
        drawPath(flame, color = tint, style = stroke)

        // Lamp bowl
        val bowl = Path().apply {
            moveTo(w * 0.14f, h * 0.56f)
            lineTo(w * 0.86f, h * 0.56f)
            quadraticTo(w * 0.78f, h * 0.84f, cx, h * 0.84f)
            quadraticTo(w * 0.22f, h * 0.84f, w * 0.14f, h * 0.56f)
            close()
        }
        drawPath(bowl, color = tint, style = stroke)
    }
}

/** Layered Canvas artwork for the Home Sunrise Temple & Lotus Hero Banner. */
@Composable
fun TempleSunriseHeroArt(
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sunCenter = Offset(w * 0.44f, h * 0.52f)

        // Warm atmospheric sunrise radial glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = if (isDark) {
                    listOf(
                        Color(0xFFFFD873).copy(alpha = 0.72f),
                        Color(0xFFE89A2E).copy(alpha = 0.34f),
                        Color(0xFF0E4742).copy(alpha = 0.12f),
                        Color.Transparent
                    )
                } else {
                    listOf(
                        Color(0xFFFFF4C2).copy(alpha = 0.95f),
                        Color(0xFFF6C65B).copy(alpha = 0.55f),
                        Color(0xFFE7B65A).copy(alpha = 0.18f),
                        Color.Transparent
                    )
                },
                center = sunCenter,
                radius = w * 0.62f
            ),
            radius = w * 0.62f,
            center = sunCenter
        )

        // Soft sun disc
        drawCircle(
            color = if (isDark) Color(0xFFFFE599) else Color(0xFFFFFCE6),
            radius = h * 0.22f,
            center = sunCenter
        )

        // Gentle foliage bank on horizon
        val hillColor = if (isDark) Color(0xFF0E332F) else Color(0xFF5D7A56).copy(alpha = 0.65f)
        val horizonY = h * 0.74f
        drawOval(
            color = hillColor,
            topLeft = Offset(w * 0.04f, horizonY - h * 0.12f),
            size = Size(w * 0.46f, h * 0.24f)
        )
        drawOval(
            color = hillColor.copy(alpha = 0.85f),
            topLeft = Offset(w * 0.58f, horizonY - h * 0.14f),
            size = Size(w * 0.46f, h * 0.26f)
        )

        // Temple gopuram silhouette on right side
        val gCx = w * 0.74f
        val gBase = horizonY + h * 0.02f
        val gGoldTop = if (isDark) Color(0xFFF0BE59) else Color(0xFFD9952B)
        val gGoldBot = if (isDark) Color(0xFF9C661A) else Color(0xFF9E6215)

        // Gopuram tiers
        val gTiers = listOf(
            Triple(0.18f, 0.29f, 0.10f),
            Triple(0.30f, 0.43f, 0.16f),
            Triple(0.44f, 0.58f, 0.22f),
            Triple(0.59f, 0.76f, 0.28f)
        )
        gTiers.forEach { (tY, bY, widthF) ->
            val hw = (w * widthF) / 2f
            val path = Path().apply {
                moveTo(gCx - hw * 0.82f, h * tY)
                lineTo(gCx + hw * 0.82f, h * tY)
                lineTo(gCx + hw, h * bY)
                lineTo(gCx - hw, h * bY)
                close()
            }
            drawPath(
                path = path,
                brush = Brush.verticalGradient(listOf(gGoldTop, gGoldBot), startY = h * tY, endY = h * bY)
            )
        }
        // Spire finial
        drawCircle(color = Color(0xFFFFE082), radius = h * 0.028f, center = Offset(gCx, h * 0.14f))

        // Serene reflective water strip at bottom
        drawRect(
            brush = Brush.verticalGradient(
                colors = if (isDark) {
                    listOf(Color(0xFF0E3E3B).copy(alpha = 0.88f), Color(0xFF091818))
                } else {
                    listOf(Color(0xFF8EC2B4).copy(alpha = 0.55f), Color(0xFFFBF9F4))
                },
                startY = horizonY,
                endY = h
            ),
            topLeft = Offset(0f, horizonY),
            size = Size(w, h - horizonY)
        )

        // Golden sun shimmer lines on water
        for (i in 0..3) {
            val y = horizonY + h * (0.05f + i * 0.045f)
            val halfSpan = w * (0.14f - i * 0.025f)
            drawLine(
                color = Color(0xFFFFE082).copy(alpha = 0.65f - i * 0.12f),
                start = Offset(sunCenter.x - halfSpan, y),
                end = Offset(sunCenter.x + halfSpan, y),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Floating pink lotus blossom in foreground water
        val lotusCx = w * 0.49f
        val lotusCy = h * 0.84f
        val padColor = if (isDark) Color(0xFF1F6E57) else Color(0xFF4CA47E)
        drawOval(
            color = padColor,
            topLeft = Offset(lotusCx - w * 0.13f, lotusCy + h * 0.01f),
            size = Size(w * 0.26f, h * 0.10f)
        )
        val petalPink = Color(0xFFF06D96)
        val petalLight = Color(0xFFFFB4CB)
        val lotusPath = Path().apply {
            moveTo(lotusCx, lotusCy - h * 0.12f)
            quadraticTo(lotusCx + w * 0.06f, lotusCy - h * 0.02f, lotusCx, lotusCy + h * 0.04f)
            quadraticTo(lotusCx - w * 0.06f, lotusCy - h * 0.02f, lotusCx, lotusCy - h * 0.12f)
        }
        val leftLotus = Path().apply {
            moveTo(lotusCx - w * 0.02f, lotusCy + h * 0.03f)
            quadraticTo(lotusCx - w * 0.11f, lotusCy - h * 0.01f, lotusCx - w * 0.08f, lotusCy - h * 0.08f)
            quadraticTo(lotusCx - w * 0.02f, lotusCy - h * 0.04f, lotusCx, lotusCy + h * 0.03f)
        }
        val rightLotus = Path().apply {
            moveTo(lotusCx + w * 0.02f, lotusCy + h * 0.03f)
            quadraticTo(lotusCx + w * 0.11f, lotusCy - h * 0.01f, lotusCx + w * 0.08f, lotusCy - h * 0.08f)
            quadraticTo(lotusCx + w * 0.02f, lotusCy - h * 0.04f, lotusCx, lotusCy + h * 0.03f)
        }
        drawPath(leftLotus, color = petalPink)
        drawPath(rightLotus, color = petalPink)
        drawPath(lotusPath, color = petalLight)

        // Two small birds gliding in the morning sky
        val birdColor = if (isDark) Color(0xFFFFE0A3).copy(alpha = 0.7f) else Color(0xFF5D4627).copy(alpha = 0.65f)
        val birdStroke = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
        listOf(Offset(w * 0.24f, h * 0.28f), Offset(w * 0.34f, h * 0.22f)).forEach { pt ->
            val bird = Path().apply {
                moveTo(pt.x - 6.dp.toPx(), pt.y + 2.dp.toPx())
                quadraticTo(pt.x - 2.dp.toPx(), pt.y - 3.dp.toPx(), pt.x, pt.y + 1.dp.toPx())
                quadraticTo(pt.x + 2.dp.toPx(), pt.y - 3.dp.toPx(), pt.x + 6.dp.toPx(), pt.y + 2.dp.toPx())
            }
            drawPath(bird, color = birdColor, style = birdStroke)
        }
    }
}

/** Sacred Brass Kalasham illustration for the Panchangam header. */
@Composable
fun SacredKalashArt(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.52f

        // Warm golden halo behind Kalash
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFD86B).copy(alpha = 0.45f), Color.Transparent),
                center = Offset(cx, h * 0.55f),
                radius = w * 0.48f
            ),
            radius = w * 0.48f,
            center = Offset(cx, h * 0.55f)
        )

        // Mango leaves fanning behind coconut
        val leafGreen = Color(0xFF2E8B57)
        val leafLight = Color(0xFF4CAF6E)
        listOf(-0.26f, -0.14f, 0.14f, 0.26f).forEachIndexed { idx, xOff ->
            val leaf = Path().apply {
                moveTo(cx, h * 0.44f)
                quadraticTo(cx + w * xOff * 1.4f, h * 0.20f, cx + w * xOff * 1.55f, h * 0.36f)
                quadraticTo(cx + w * xOff * 0.7f, h * 0.46f, cx, h * 0.46f)
            }
            drawPath(leaf, color = if (idx % 2 == 0) leafGreen else leafLight)
        }

        // Sacred coconut
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFA46334), Color(0xFF6B3A19)),
                center = Offset(cx - w * 0.04f, h * 0.24f),
                radius = w * 0.20f
            ),
            topLeft = Offset(cx - w * 0.13f, h * 0.14f),
            size = Size(w * 0.26f, h * 0.30f)
        )

        // Golden brass Kalash pot
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFE48C), Color(0xFFD68D1F), Color(0xFF8C530A)),
                center = Offset(cx - w * 0.06f, h * 0.62f),
                radius = w * 0.32f
            ),
            topLeft = Offset(cx - w * 0.24f, h * 0.44f),
            size = Size(w * 0.48f, h * 0.44f)
        )

        // Neck rim
        drawRoundRect(
            color = Color(0xFFEAB246),
            topLeft = Offset(cx - w * 0.17f, h * 0.40f),
            size = Size(w * 0.34f, h * 0.08f),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )

        // Sacred kumkum tilak dot on pot
        drawCircle(color = Color(0xFFD32F2F), radius = w * 0.04f, center = Offset(cx, h * 0.64f))
    }
}

/** Warm glowing Diya lamp art card thumbnail for the Upcoming Festival card. */
@Composable
fun GlowingDiyaArt(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF7D4910),
                        Color(0xFF3E2208),
                        Color(0xFF1E1004)
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f

            // Ambient golden glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFF1A8).copy(alpha = 0.85f),
                        Color(0xFFFFA726).copy(alpha = 0.38f),
                        Color.Transparent
                    ),
                    center = Offset(cx, h * 0.42f),
                    radius = w * 0.48f
                ),
                radius = w * 0.48f,
                center = Offset(cx, h * 0.42f)
            )

            // Outer flame
            val outerFlame = Path().apply {
                moveTo(cx, h * 0.16f)
                quadraticTo(cx + w * 0.16f, h * 0.42f, cx, h * 0.56f)
                quadraticTo(cx - w * 0.16f, h * 0.42f, cx, h * 0.16f)
            }
            drawPath(outerFlame, color = Color(0xFFFFB300))

            // Inner bright flame
            val innerFlame = Path().apply {
                moveTo(cx, h * 0.28f)
                quadraticTo(cx + w * 0.08f, h * 0.44f, cx, h * 0.54f)
                quadraticTo(cx - w * 0.08f, h * 0.44f, cx, h * 0.28f)
            }
            drawPath(innerFlame, color = Color(0xFFFFFDE7))

            // Brass diya bowl
            val bowl = Path().apply {
                moveTo(w * 0.18f, h * 0.57f)
                lineTo(w * 0.82f, h * 0.57f)
                quadraticTo(w * 0.74f, h * 0.84f, cx, h * 0.84f)
                quadraticTo(w * 0.26f, h * 0.84f, w * 0.18f, h * 0.57f)
                close()
            }
            drawPath(
                path = bowl,
                brush = Brush.horizontalGradient(
                    colors = listOf(Color(0xFF9E6215), Color(0xFFF3BF52), Color(0xFF8C510B))
                )
            )

            // Small decorative jasmine flowers at base corners
            listOf(Offset(w * 0.22f, h * 0.80f), Offset(w * 0.78f, h * 0.80f)).forEach { pt ->
                drawCircle(color = Color(0xFFFFF9EC), radius = w * 0.07f, center = pt)
                drawCircle(color = Color(0xFFF5B72F), radius = w * 0.028f, center = pt)
            }
        }
    }
}

/** Semantic green LIVE / grey OFFLINE status pill matching the reference design. */
@Composable
fun LiveStatusPill(
    isLive: Boolean,
    modifier: Modifier = Modifier,
    labelOverride: String? = null
) {
    val colors = MaterialTheme.muhurthamColors
    val bgColor = if (isLive) colors.liveGreen else colors.offlineGrey
    val textColor = Color.White

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(ShubhodayaRadius.pill),
        color = bgColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (isLive) 0.95f else 0.75f))
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = labelOverride ?: if (isLive) "LIVE" else "OFFLINE",
                color = textColor,
                fontFamily = RobotoFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp
            )
        }
    }
}

/** Soft green auspicious or soft red inauspicious timing row pill. */
@Composable
fun TimingHighlightPill(
    titlePrimary: String,
    titleSecondary: String?,
    timeText: String,
    isAuspicious: Boolean,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector = Icons.Default.Schedule
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val bgColor = if (isAuspicious) muhurtham.auspiciousGreenBg else muhurtham.inauspiciousRedBg
    val borderColor = if (isAuspicious) muhurtham.auspiciousGreenBorder else muhurtham.inauspiciousRedBorder
    val accentColor = if (isAuspicious) muhurtham.auspiciousGreen else muhurtham.inauspiciousRed

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = titlePrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!titleSecondary.isNullOrBlank()) {
                        Text(
                            text = titleSecondary,
                            fontFamily = RobotoFontFamily,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = timeText,
                fontFamily = RobotoFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
        }
    }
}

/** Consistent bilingual section header with leading icon and View All action. */
@Composable
fun ShubhodayaSectionHeader(
    titlePrimary: String,
    titleSecondary: String?,
    icon: ImageVector,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (!titleSecondary.isNullOrBlank()) "$titlePrimary / $titleSecondary" else titlePrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Text(
                    text = actionLabel,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/** Full-width Temple Teal (Light) / Mint Teal (Dark) primary button with bilingual title & subtitle. */
@Composable
fun ShubhodayaPrimaryCtaButton(
    primaryLabel: String,
    secondaryLabel: String? = null,
    leadingIcon: ImageVector,
    showTrailingChevron: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.width(if (showTrailingChevron) 20.dp else 0.dp))
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.Start) {
                    Text(
                        text = primaryLabel,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!secondaryLabel.isNullOrBlank()) {
                        Text(
                            text = secondaryLabel,
                            fontFamily = RobotoFontFamily,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (showTrailingChevron) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/** Reusable interactive City Picker dialog for TopHeaderBar and PanchangScreen. */
@Composable
fun CityPickerDialog(
    selectedCity: City,
    language: Language,
    onSelectCity: (City) -> Unit,
    onDismiss: () -> Unit
) {
    val isTelugu = language == Language.TELUGU
    val searchQueryState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    val searchQuery = searchQueryState.value
    val matchingCities = androidx.compose.runtime.remember(searchQuery) { CityData.search(searchQuery) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = if (isTelugu) "నగరాన్ని ఎంచుకోండి" else "Select Your City",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isTelugu) "సూర్యోదయం & పంచాంగ సమయాల కోసం (${CityData.cities.size} నగరాలు)" else "For sunrise & Panchangam timings (${CityData.cities.size} cities)",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQueryState.value = it },
                    placeholder = {
                        Text(if (isTelugu) "నగరం లేదా జిల్లా వెతకండి..." else "Search city or district...")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(matchingCities, key = { it.id }) { city ->
                        val isSelected = city.id == selectedCity.id
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectCity(city)
                                onDismiss()
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "${city.nameTe} (${city.nameEn})",
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isTelugu) city.stateTe else city.stateEn,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = if (isTelugu) "మూసివేయి" else "Close",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}
