package com.upigo.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.upigo.app.ui.theme.PolytechnicGold
import com.upigo.app.ui.theme.PolytechnicGoldLight
import com.upigo.app.ui.theme.UpigoSpacing
import com.upigo.app.ui.theme.UpiicsaEmerald

@Composable
fun EmptyStateView(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Outlined.Inbox,
    ctaLabel: String? = null,
    onCta: (() -> Unit)? = null
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(UpigoSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(116.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                // Soft outer radial aura
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryContainer.copy(alpha = 0.55f),
                            primaryContainer.copy(alpha = 0.0f)
                        ),
                        center = center,
                        radius = size.minDimension * 0.50f
                    ),
                    radius = size.minDimension * 0.50f,
                    center = center
                )
                // Dashed orbital ring
                drawCircle(
                    color = primaryColor.copy(alpha = 0.28f),
                    radius = size.minDimension * 0.43f,
                    center = center,
                    style = Stroke(
                        width = 1.6.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                )
                // Gold and emerald accent sparkles
                drawCircle(
                    color = PolytechnicGold,
                    radius = 4.5.dp.toPx(),
                    center = Offset(size.width * 0.84f, size.height * 0.24f)
                )
                drawCircle(
                    color = PolytechnicGoldLight.copy(alpha = 0.85f),
                    radius = 2.5.dp.toPx(),
                    center = Offset(size.width * 0.19f, size.height * 0.28f)
                )
                drawCircle(
                    color = UpiicsaEmerald.copy(alpha = 0.85f),
                    radius = 3.2.dp.toPx(),
                    center = Offset(size.width * 0.22f, size.height * 0.78f)
                )
                drawCircle(
                    color = tertiaryColor.copy(alpha = 0.45f),
                    radius = 2.2.dp.toPx(),
                    center = Offset(size.width * 0.80f, size.height * 0.76f)
                )
            }

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                primaryContainer,
                                MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = primaryColor,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(UpigoSpacing.lg))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(UpigoSpacing.sm))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (!ctaLabel.isNullOrBlank() && onCta != null) {
            Spacer(modifier = Modifier.height(UpigoSpacing.lg))
            Button(
                onClick = onCta,
                modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
            ) {
                Text(text = ctaLabel)
            }
        }
    }
}
