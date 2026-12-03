package com.upigo.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.upigo.app.domain.model.SyncStatus
import com.upigo.app.ui.theme.UpigoSpacing
import com.upigo.app.ui.theme.semanticColors

@Composable
fun SyncStatusBadge(
    status: SyncStatus,
    modifier: Modifier = Modifier
) {
    val semantic = MaterialTheme.semanticColors
    val isSynced = status == SyncStatus.SYNCED
    val containerColor = if (isSynced) semantic.syncedGreenContainer else semantic.pendingOrangeContainer
    val contentColor = if (isSynced) semantic.onSyncedGreenContainer else semantic.onPendingOrangeContainer
    val iconColor = if (isSynced) semantic.syncedGreen else semantic.pendingOrange
    val icon = if (isSynced) Icons.Outlined.CloudDone else Icons.Outlined.CloudUpload
    val label = if (isSynced) "Sincronizado" else "Pendiente"

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = UpigoSpacing.sm,
                vertical = UpigoSpacing.xs
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.xs)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}
