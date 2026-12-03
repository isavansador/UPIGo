package com.upigo.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.PhonelinkSetup
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.upigo.app.domain.model.SyncSummary
import com.upigo.app.ui.theme.UpigoSpacing
import com.upigo.app.ui.theme.semanticColors

@Composable
fun ConnectivityBanner(
    syncSummary: SyncSummary,
    isSyncing: Boolean,
    onSyncNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = MaterialTheme.semanticColors

    val (containerColor, contentColor, icon, title, subtitle) = when {
        !syncSummary.isCloudConfigured -> BannerVisuals(
            containerColor = semantic.warningAmberContainer,
            contentColor = semantic.onWarningAmberContainer,
            icon = Icons.Outlined.PhonelinkSetup,
            title = "Modo Local",
            subtitle = if (syncSummary.pendingCount > 0) {
                "${syncSummary.pendingCount} cambios locales (sin configuración cloud)"
            } else {
                "Operando en almacenamiento local seguro"
            }
        )
        !syncSummary.isOnline -> BannerVisuals(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            icon = Icons.Outlined.CloudOff,
            title = "Modo Avión / Sin conexión",
            subtitle = if (syncSummary.pendingCount > 0) {
                "${syncSummary.pendingCount} pendientes por sincronizar"
            } else {
                "Tus cambios se guardan localmente"
            }
        )
        syncSummary.pendingCount > 0 -> BannerVisuals(
            containerColor = semantic.pendingOrangeContainer,
            contentColor = semantic.onPendingOrangeContainer,
            icon = Icons.Outlined.Sync,
            title = "En línea",
            subtitle = "${syncSummary.pendingCount} registros pendientes"
        )
        else -> BannerVisuals(
            containerColor = semantic.syncedGreenContainer,
            contentColor = semantic.onSyncedGreenContainer,
            icon = Icons.Outlined.CloudDone,
            title = "En línea",
            subtitle = "Todo sincronizado"
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = UpigoSpacing.md, vertical = UpigoSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.88f)
                )
            }
            if (isSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(horizontal = UpigoSpacing.md)
                        .size(20.dp),
                    strokeWidth = 2.dp,
                    color = contentColor
                )
            } else {
                TextButton(
                    onClick = onSyncNow,
                    modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Text(
                        text = "Sincronizar ahora",
                        color = contentColor,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

private data class BannerVisuals(
    val containerColor: androidx.compose.ui.graphics.Color,
    val contentColor: androidx.compose.ui.graphics.Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val subtitle: String
)
