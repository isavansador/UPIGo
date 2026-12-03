package com.upigo.app.ui.screens.intro

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upigo.app.ui.components.InstitutionalCrest
import com.upigo.app.ui.components.InstitutionalHeroBackground
import com.upigo.app.ui.theme.PolytechnicGold
import com.upigo.app.ui.theme.PolytechnicGoldLight
import com.upigo.app.ui.theme.UpigoSpacing
import com.upigo.app.ui.theme.UpiicsaEmeraldLight
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val INTRO_TOTAL_DURATION_MS = 4200

@Composable
fun UpigoIntroScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnFinished by rememberUpdatedState(onFinished)

    val timelineProgress = remember { Animatable(0f) }
    val kenBurnsScale = remember { Animatable(1.0f) }
    val orbitDrawFraction = remember { Animatable(0f) }
    val crestScale = remember { Animatable(0.6f) }
    val crestAlpha = remember { Animatable(0f) }
    val crestShimmer = remember { Animatable(-0.2f) }

    var showInstitutionBadge by remember { mutableStateOf(false) }
    var showTitle by remember { mutableStateOf(false) }
    var showMotto by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "intro_continuous_motion")
    val gearRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gear_rotation"
    )
    val particlePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_phase"
    )

    LaunchedEffect(Unit) {
        // Video-style master timeline & Ken Burns background zoom
        launch {
            timelineProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = INTRO_TOTAL_DURATION_MS, easing = LinearEasing)
            )
        }
        launch {
            kenBurnsScale.animateTo(
                targetValue = 1.12f,
                animationSpec = tween(durationMillis = INTRO_TOTAL_DURATION_MS, easing = FastOutSlowInEasing)
            )
        }
        // Act 1: Architectural orbital lines trace in
        launch {
            orbitDrawFraction.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing)
            )
        }

        // Act 2: Crest spring reveal + specular sweep
        delay(550L)
        launch {
            crestAlpha.animateTo(1f, animationSpec = tween(durationMillis = 450))
        }
        launch {
            crestScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        delay(550L)
        launch {
            crestShimmer.animateTo(
                targetValue = 1.2f,
                animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing)
            )
        }

        // Act 3: Kinetic typography reveals
        delay(500L)
        showInstitutionBadge = true
        delay(300L)
        showTitle = true
        delay(400L)
        showMotto = true

        delay(1900L)
        currentOnFinished()
    }

    InstitutionalHeroBackground(
        modifier = modifier.fillMaxSize(),
        showCampusArt = true,
        artAlpha = 0.42f,
        artScale = kenBurnsScale.value
    ) {
        // Animated architectural orbits and floating particles
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.41f)
            val sweep = 360f * orbitDrawFraction.value

            drawArc(
                color = PolytechnicGold.copy(alpha = 0.28f),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(center.x - 130.dp.toPx(), center.y - 130.dp.toPx()),
                size = androidx.compose.ui.geometry.Size(260.dp.toPx(), 260.dp.toPx()),
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = UpiicsaEmeraldLight.copy(alpha = 0.26f),
                startAngle = 90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(center.x - 102.dp.toPx(), center.y - 102.dp.toPx()),
                size = androidx.compose.ui.geometry.Size(204.dp.toPx(), 204.dp.toPx()),
                style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
            )

            // Luminous drifting particles
            val particleCount = 12
            for (i in 0 until particleCount) {
                val angle = particlePhase + (i * (2f * PI.toFloat() / particleCount))
                val radiusX = size.width * (0.24f + (i % 3) * 0.11f)
                val radiusY = size.height * (0.14f + (i % 4) * 0.07f)
                val px = center.x + cos(angle) * radiusX
                val py = center.y + sin(angle * 1.2f) * radiusY
                val dotColor = if (i % 2 == 0) PolytechnicGoldLight else Color.White
                drawCircle(
                    color = dotColor.copy(alpha = 0.28f + (i % 3) * 0.12f),
                    radius = (2.dp + (i % 3).dp).toPx(),
                    center = Offset(px, py)
                )
            }
        }

        // Top bar with Skip button (48.dp+ touch target)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = UpigoSpacing.lg, vertical = UpigoSpacing.md)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.25f),
                shape = CircleShape,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = UpigoSpacing.md, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        tint = PolytechnicGoldLight,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "INTRO UPIGO",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        letterSpacing = 1.sp
                    )
                }
            }

            TextButton(
                onClick = currentOnFinished,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .defaultMinSize(
                        minWidth = UpigoSpacing.minTouchTarget,
                        minHeight = UpigoSpacing.minTouchTarget
                    )
            ) {
                Text(
                    text = "Omitir",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Center Showcase: Crest + Kinetic Institutional Typography
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = UpigoSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = crestScale.value
                        scaleY = crestScale.value
                        alpha = crestAlpha.value
                    }
            ) {
                InstitutionalCrest(
                    modifier = Modifier.size(136.dp),
                    institution = "IPN - UPIICSA",
                    isIpn = true,
                    gearRotationDegrees = gearRotation,
                    shimmerProgress = crestShimmer.value
                )
            }

            Spacer(modifier = Modifier.height(UpigoSpacing.xl))

            AnimatedVisibility(
                visible = showInstitutionBadge,
                enter = fadeIn(tween(450)) + slideInVertically(tween(450)) { it / 3 }
            ) {
                Surface(
                    color = PolytechnicGold.copy(alpha = 0.18f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, PolytechnicGoldLight.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = "INSTITUTO POLITÉCNICO NACIONAL • UPIICSA",
                        style = MaterialTheme.typography.labelSmall,
                        color = PolytechnicGoldLight,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(UpigoSpacing.md))

            AnimatedVisibility(
                visible = showTitle,
                enter = fadeIn(tween(500)) + slideInVertically(tween(500)) { it / 3 }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "UPIGo",
                        fontSize = 44.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.5.sp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(UpigoSpacing.xs))
                    Text(
                        text = "Plataforma Académica Estudiantil",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.90f),
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(UpigoSpacing.lg))

            AnimatedVisibility(
                visible = showMotto,
                enter = fadeIn(tween(550)) + slideInVertically(tween(550)) { it / 3 }
            ) {
                Text(
                    text = "«La Técnica al Servicio de la Patria»",
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic,
                    color = PolytechnicGoldLight.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center
                )
            }
        }

        // Bottom video timeline bar
        val elapsedSec = ((timelineProgress.value * INTRO_TOTAL_DURATION_MS) / 1000f)
            .toInt()
            .coerceIn(0, 4)

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = UpigoSpacing.xl, vertical = UpigoSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.xs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "00:0$elapsedSec",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
                Text(
                    text = "00:04",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
            LinearProgressIndicator(
                progress = { timelineProgress.value },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
                color = PolytechnicGoldLight,
                trackColor = Color.White.copy(alpha = 0.22f),
                strokeCap = StrokeCap.Round
            )
        }
    }
}
