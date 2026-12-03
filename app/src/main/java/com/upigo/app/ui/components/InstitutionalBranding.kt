package com.upigo.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upigo.app.R
import com.upigo.app.ui.theme.GuindaBrand
import com.upigo.app.ui.theme.GuindaBrandAccent
import com.upigo.app.ui.theme.GuindaDeep
import com.upigo.app.ui.theme.PolytechnicGold
import com.upigo.app.ui.theme.PolytechnicGoldLight
import com.upigo.app.ui.theme.UpiicsaEmerald
import com.upigo.app.ui.theme.UpiicsaEmeraldLight
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom vector emblem for UPIGo:
 * - Renders an IPN-UPIICSA inspired polytechnic 12-tooth golden gear, heraldic guinda shield,
 *   emerald diagonal sash, architectural columns, and torch star when [isIpn] or IPN/UPIICSA is active.
 * - Adapts gracefully for custom institutions with a tailored shield and dynamic initials.
 */
@Composable
fun InstitutionalCrest(
    modifier: Modifier = Modifier,
    institution: String = "IPN - UPIICSA",
    isIpn: Boolean = true,
    gearRotationDegrees: Float = 0f,
    shimmerProgress: Float = -1f
) {
    val useIpnEmblem = remember(institution, isIpn) {
        isIpn ||
            institution.contains("IPN", ignoreCase = true) ||
            institution.contains("UPIICSA", ignoreCase = true)
    }
    val initials = remember(institution) {
        extractInstitutionInitials(institution)
    }

    Box(
        modifier = modifier.size(64.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val minDim = size.minDimension
            val center = Offset(w / 2f, h / 2f)

            if (useIpnEmblem) {
                // 1. 12-tooth Polytechnic Gold Gear
                val outerR = minDim * 0.47f
                val rootR = minDim * 0.385f
                val teeth = 12
                val gearPath = Path()
                val step = (2.0 * PI) / teeth
                for (i in 0 until teeth) {
                    val base = i * step - PI / 2.0
                    val a0 = base - step * 0.28
                    val a1 = base - step * 0.16
                    val a2 = base + step * 0.16
                    val a3 = base + step * 0.28

                    val p0 = Offset(
                        center.x + (rootR * cos(a0)).toFloat(),
                        center.y + (rootR * sin(a0)).toFloat()
                    )
                    val p1 = Offset(
                        center.x + (outerR * cos(a1)).toFloat(),
                        center.y + (outerR * sin(a1)).toFloat()
                    )
                    val p2 = Offset(
                        center.x + (outerR * cos(a2)).toFloat(),
                        center.y + (outerR * sin(a2)).toFloat()
                    )
                    val p3 = Offset(
                        center.x + (rootR * cos(a3)).toFloat(),
                        center.y + (rootR * sin(a3)).toFloat()
                    )

                    if (i == 0) {
                        gearPath.moveTo(p0.x, p0.y)
                    } else {
                        gearPath.lineTo(p0.x, p0.y)
                    }
                    gearPath.lineTo(p1.x, p1.y)
                    gearPath.lineTo(p2.x, p2.y)
                    gearPath.lineTo(p3.x, p3.y)
                }
                gearPath.close()

                rotate(degrees = gearRotationDegrees, pivot = center) {
                    drawPath(
                        path = gearPath,
                        brush = Brush.linearGradient(
                            colors = listOf(PolytechnicGoldLight, PolytechnicGold, Color(0xFFB3811E)),
                            start = Offset(0f, 0f),
                            end = Offset(w, h)
                        )
                    )
                }

                // 2. Inner deep guinda circular bezel + fine gold ring
                drawCircle(
                    color = GuindaDeep,
                    radius = minDim * 0.345f,
                    center = center
                )
                drawCircle(
                    color = PolytechnicGoldLight.copy(alpha = 0.65f),
                    radius = minDim * 0.328f,
                    center = center,
                    style = Stroke(width = (minDim * 0.015f).coerceAtLeast(1f))
                )
            } else {
                // Custom institution outer metallic medal ring
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(PolytechnicGoldLight, PolytechnicGold),
                        start = Offset(0f, 0f),
                        end = Offset(w, h)
                    ),
                    radius = minDim * 0.44f,
                    center = center,
                    style = Stroke(width = (minDim * 0.035f).coerceAtLeast(2f))
                )
                drawCircle(
                    color = GuindaDeep.copy(alpha = 0.92f),
                    radius = minDim * 0.40f,
                    center = center
                )
            }

            // 3. Central Heraldic Shield
            val shieldTop = center.y - minDim * 0.21f
            val shieldBottom = center.y + minDim * 0.25f
            val shieldHalfW = minDim * 0.21f
            val shieldMidY = center.y + minDim * 0.04f

            val shieldPath = Path().apply {
                moveTo(center.x - shieldHalfW, shieldTop)
                lineTo(center.x + shieldHalfW, shieldTop)
                lineTo(center.x + shieldHalfW, shieldMidY)
                cubicTo(
                    center.x + shieldHalfW,
                    center.y + minDim * 0.16f,
                    center.x + minDim * 0.09f,
                    center.y + minDim * 0.21f,
                    center.x,
                    shieldBottom
                )
                cubicTo(
                    center.x - minDim * 0.09f,
                    center.y + minDim * 0.21f,
                    center.x - shieldHalfW,
                    center.y + minDim * 0.16f,
                    center.x - shieldHalfW,
                    shieldMidY
                )
                close()
            }

            drawPath(
                path = shieldPath,
                brush = Brush.verticalGradient(
                    colors = listOf(GuindaBrandAccent, GuindaBrand, GuindaDeep),
                    startY = shieldTop,
                    endY = shieldBottom
                )
            )

            if (useIpnEmblem) {
                clipPath(shieldPath) {
                    // UPIICSA Emerald diagonal sash
                    val sashPath = Path().apply {
                        moveTo(center.x - shieldHalfW * 1.15f, center.y + minDim * 0.06f)
                        lineTo(center.x + shieldHalfW * 1.15f, center.y - minDim * 0.11f)
                        lineTo(center.x + shieldHalfW * 1.15f, center.y - minDim * 0.02f)
                        lineTo(center.x - shieldHalfW * 1.15f, center.y + minDim * 0.15f)
                        close()
                    }
                    drawPath(
                        path = sashPath,
                        brush = Brush.linearGradient(
                            colors = listOf(UpiicsaEmerald, UpiicsaEmeraldLight)
                        )
                    )

                    // Architectural pillars / stylized "U" columns
                    val pillarStroke = (minDim * 0.036f).coerceAtLeast(1.8f)
                    val uPath = Path().apply {
                        moveTo(center.x - minDim * 0.095f, center.y - minDim * 0.09f)
                        lineTo(center.x - minDim * 0.095f, center.y + minDim * 0.055f)
                        cubicTo(
                            center.x - minDim * 0.095f,
                            center.y + minDim * 0.145f,
                            center.x + minDim * 0.095f,
                            center.y + minDim * 0.145f,
                            center.x + minDim * 0.095f,
                            center.y + minDim * 0.055f
                        )
                        lineTo(center.x + minDim * 0.095f, center.y - minDim * 0.09f)
                    }
                    drawPath(
                        path = uPath,
                        color = Color.White,
                        style = Stroke(
                            width = pillarStroke,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    // Polytechnic diamond star / torch flame
                    val starY = center.y - minDim * 0.125f
                    val starR = minDim * 0.042f
                    val starPath = Path().apply {
                        moveTo(center.x, starY - starR)
                        lineTo(center.x + starR * 0.65f, starY)
                        lineTo(center.x, starY + starR)
                        lineTo(center.x - starR * 0.65f, starY)
                        close()
                    }
                    drawPath(path = starPath, color = PolytechnicGoldLight)

                    // Specular sweep shimmer during intro animation
                    if (shimmerProgress in 0f..1f) {
                        val sweepX = -w * 0.4f + (w * 1.8f) * shimmerProgress
                        drawLine(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.55f),
                                    Color.Transparent
                                ),
                                start = Offset(sweepX - minDim * 0.15f, 0f),
                                end = Offset(sweepX + minDim * 0.15f, h)
                            ),
                            start = Offset(sweepX - minDim * 0.12f, 0f),
                            end = Offset(sweepX + minDim * 0.12f, h),
                            strokeWidth = minDim * 0.18f
                        )
                    }
                }
            }

            // Shield metallic border
            drawPath(
                path = shieldPath,
                brush = Brush.linearGradient(
                    colors = listOf(PolytechnicGoldLight, PolytechnicGold),
                    start = Offset(center.x - shieldHalfW, shieldTop),
                    end = Offset(center.x + shieldHalfW, shieldBottom)
                ),
                style = Stroke(
                    width = (minDim * 0.025f).coerceAtLeast(1.2f),
                    join = StrokeJoin.Round
                )
            )
        }

        if (!useIpnEmblem) {
            Text(
                text = initials,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                letterSpacing = 0.8.sp
            )
        }
    }
}

private fun extractInstitutionInitials(institution: String): String {
    val words = institution
        .trim()
        .split(Regex("[\\s\\-/]+"))
        .filter { it.length >= 2 }
    val letters = when {
        words.isEmpty() -> "EDU"
        words.size == 1 -> words.first().take(3)
        else -> words.take(3).map { it.first() }.joinToString("")
    }
    return letters.uppercase(Locale.ROOT)
}

/**
 * Fine security guilloche wave and engineering drafting overlay for institutional surfaces and ID cards.
 */
@Composable
fun GuillochePatternOverlay(
    modifier: Modifier = Modifier,
    lineColor: Color = Color.White.copy(alpha = 0.08f)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Subtle architectural diagonal lines
        val step = 36.dp.toPx()
        var x = -h
        while (x < w + h) {
            drawLine(
                color = lineColor.copy(alpha = lineColor.alpha * 0.65f),
                start = Offset(x, 0f),
                end = Offset(x + h * 0.65f, h),
                strokeWidth = 0.8.dp.toPx()
            )
            x += step
        }

        // Sinusoidal security guilloche ribbons
        val ribbonCount = 5
        val path = Path()
        for (r in 0 until ribbonCount) {
            path.reset()
            val yBase = h * (0.20f + r * 0.16f)
            val amplitude = 10.dp.toPx() + r * 2.dp.toPx()
            val phase = r * 0.85f
            val segments = 32
            for (s in 0..segments) {
                val t = s.toFloat() / segments
                val px = t * w
                val py = yBase + sin(t * 2f * PI.toFloat() * 1.8f + phase) * amplitude
                if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 1.dp.toPx())
            )
        }
    }
}

/**
 * Rich layered IPN Guinda hero background combining multi-stop gradient, campus artwork,
 * radial golden/emerald ambiance, and security guilloche lines while keeping foreground text contrast high.
 */
@Composable
fun InstitutionalHeroBackground(
    modifier: Modifier = Modifier,
    showCampusArt: Boolean = true,
    artAlpha: Float = 0.26f,
    artScale: Float = 1f,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(
                    GuindaDeep,
                    GuindaBrand,
                    GuindaBrandAccent
                )
            )
        )
    ) {
        if (showCampusArt) {
            Image(
                painter = painterResource(id = R.drawable.bg_upigo_campus_hero),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        scaleX = artScale
                        scaleY = artScale
                    }
                    .alpha(artAlpha)
            )
            // Contrast scrim to guarantee crisp white/gold foreground typography
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                GuindaDeep.copy(alpha = 0.62f),
                                GuindaBrand.copy(alpha = 0.45f),
                                GuindaDeep.copy(alpha = 0.72f)
                            )
                        )
                    )
            )
        }

        Canvas(modifier = Modifier.matchParentSize()) {
            // Top-right warm polytechnic gold radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        PolytechnicGold.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.14f),
                    radius = size.maxDimension * 0.55f
                ),
                radius = size.maxDimension * 0.55f,
                center = Offset(size.width * 0.88f, size.height * 0.14f)
            )

            // Bottom-left UPIICSA emerald ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        UpiicsaEmerald.copy(alpha = 0.20f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.12f, size.height * 0.92f),
                    radius = size.maxDimension * 0.45f
                ),
                radius = size.maxDimension * 0.45f,
                center = Offset(size.width * 0.12f, size.height * 0.92f)
            )
        }

        GuillochePatternOverlay(
            modifier = Modifier.matchParentSize(),
            lineColor = Color.White.copy(alpha = 0.08f)
        )

        content()
    }
}

/**
 * Metallic EMV-style smart chip drawn in Canvas for the digital student credential.
 */
@Composable
fun ElectronicChipGraphic(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(width = 36.dp, height = 26.dp)) {
        val w = size.width
        val h = size.height
        val radius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(PolytechnicGoldLight, PolytechnicGold, Color(0xFFB3811E)),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            cornerRadius = radius
        )
        drawRoundRect(
            color = Color(0xFF6B4D0E).copy(alpha = 0.55f),
            cornerRadius = radius,
            style = Stroke(width = 1.dp.toPx())
        )
        val lineColor = Color(0xFF6B4D0E).copy(alpha = 0.6f)
        val strokeW = 1.dp.toPx()
        // Horizontal and vertical contact pad lines
        drawLine(lineColor, Offset(0f, h * 0.36f), Offset(w * 0.36f, h * 0.36f), strokeW)
        drawLine(lineColor, Offset(w * 0.64f, h * 0.36f), Offset(w, h * 0.36f), strokeW)
        drawLine(lineColor, Offset(0f, h * 0.66f), Offset(w * 0.36f, h * 0.66f), strokeW)
        drawLine(lineColor, Offset(w * 0.64f, h * 0.66f), Offset(w, h * 0.66f), strokeW)
        drawLine(lineColor, Offset(w * 0.36f, 0f), Offset(w * 0.36f, h), strokeW)
        drawLine(lineColor, Offset(w * 0.64f, 0f), Offset(w * 0.64f, h), strokeW)
    }
}

/**
 * Animated circular ring gauge displaying GPA on a 0.0 - 10.0 scale.
 */
@Composable
fun AnimatedGpaRingGauge(
    gpa: Double,
    hasCompletedSubjects: Boolean,
    modifier: Modifier = Modifier
) {
    val targetFraction = if (hasCompletedSubjects) {
        (gpa / 10.0).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "gpa_ring_progress"
    )

    Box(
        modifier = modifier.size(88.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = 8.dp.toPx()
            val inset = strokeW / 2f
            val arcSize = Size(size.width - strokeW, size.height - strokeW)
            val topLeft = Offset(inset, inset)

            // Track
            drawArc(
                color = Color.White.copy(alpha = 0.18f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )

            // Progress arc
            if (animatedFraction > 0.01f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            PolytechnicGoldLight,
                            UpiicsaEmeraldLight,
                            Color.White,
                            PolytechnicGoldLight
                        )
                    ),
                    startAngle = -90f,
                    sweepAngle = 360f * animatedFraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (hasCompletedSubjects) {
                    String.format(Locale.US, "%.2f", gpa)
                } else {
                    "--"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
            Text(
                text = "/ 10",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f)
            )
        }
    }
}
