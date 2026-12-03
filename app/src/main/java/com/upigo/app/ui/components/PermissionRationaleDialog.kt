package com.upigo.app.ui.components

import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.upigo.app.ui.theme.UpigoSpacing

@Composable
fun PermissionRationaleDialog(
    title: String,
    message: String,
    isPermanentlyDenied: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = if (isPermanentlyDenied) onOpenSettings else onRequestPermission,
                modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
            ) {
                Text(
                    text = if (isPermanentlyDenied) "Abrir Ajustes" else "Conceder permiso"
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
            ) {
                Text(text = "Cancelar")
            }
        }
    )
}
