package com.upigo.app.ui.components

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.upigo.app.core.hardware.CameraCaptureHelper
import com.upigo.app.core.hardware.PermissionUtils
import com.upigo.app.ui.theme.UpigoSpacing
import kotlinx.coroutines.launch

@Composable
fun CameraCaptureDialog(
    cameraCaptureHelper: CameraCaptureHelper,
    filePrefix: String,
    initialLensFacing: Int = CameraSelector.LENS_FACING_BACK,
    onPhotoCaptured: (String) -> Unit,
    onError: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    val hasCameraPermission = remember(context) {
        PermissionUtils.isCameraPermissionGranted(context)
    }

    if (!hasCameraPermission) {
        LaunchedEffect(Unit) {
            onError("Se requiere permiso de cámara para capturar fotografías.")
            onDismiss()
        }
        return
    }

    var lensFacing by remember(initialLensFacing) { mutableIntStateOf(initialLensFacing) }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var isCapturing by remember { mutableStateOf(false) }

    LaunchedEffect(previewView, lensFacing, lifecycleOwner) {
        val view = previewView ?: return@LaunchedEffect
        val providerResult = cameraCaptureHelper.getCameraProvider()
        providerResult.onFailure { err ->
            onError(err.message ?: "No se pudo inicializar la cámara.")
            onDismiss()
        }.onSuccess { provider ->
            cameraProvider = provider
            cameraCaptureHelper.bindPreviewAndCapture(
                cameraProvider = provider,
                lifecycleOwner = lifecycleOwner,
                previewView = view,
                lensFacing = lensFacing
            ).onSuccess { capture ->
                imageCapture = capture
            }.onFailure { err ->
                onError(err.message ?: "No se pudo enlazar la vista previa de cámara.")
                onDismiss()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraCaptureHelper.unbindAll(cameraProvider)
        }
    }

    Dialog(
        onDismissRequest = { if (!isCapturing) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                        }.also { view ->
                            previewView = view
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(UpigoSpacing.lg),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (!isCapturing) onDismiss() },
                        modifier = Modifier
                            .defaultMinSize(
                                minWidth = UpigoSpacing.minTouchTarget,
                                minHeight = UpigoSpacing.minTouchTarget
                            )
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Cerrar cámara",
                            tint = Color.White
                        )
                    }

                    Text(
                        text = "Capturar foto",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )

                    IconButton(
                        onClick = {
                            if (!isCapturing) {
                                lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                    CameraSelector.LENS_FACING_FRONT
                                } else {
                                    CameraSelector.LENS_FACING_BACK
                                }
                            }
                        },
                        modifier = Modifier
                            .defaultMinSize(
                                minWidth = UpigoSpacing.minTouchTarget,
                                minHeight = UpigoSpacing.minTouchTarget
                            )
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Cameraswitch,
                            contentDescription = "Cambiar cámara",
                            tint = Color.White
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(vertical = UpigoSpacing.xl, horizontal = UpigoSpacing.lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                ) {
                    FilledIconButton(
                        onClick = {
                            val capture = imageCapture ?: return@FilledIconButton
                            if (isCapturing) return@FilledIconButton
                            isCapturing = true
                            coroutineScope.launch {
                                cameraCaptureHelper.captureAndCompress(
                                    imageCapture = capture,
                                    filePrefix = filePrefix
                                ).onSuccess { localPath ->
                                    isCapturing = false
                                    onPhotoCaptured(localPath)
                                }.onFailure { err ->
                                    isCapturing = false
                                    onError(err.message ?: "Error al capturar o comprimir la imagen.")
                                }
                            }
                        },
                        enabled = !isCapturing && imageCapture != null,
                        modifier = Modifier.size(72.dp),
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        if (isCapturing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = "Tomar fotografía",
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    Text(
                        text = if (isCapturing) "Comprimiendo imagen..." else "Toca para capturar",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White
                    )
                }
            }
        }
    }
}
