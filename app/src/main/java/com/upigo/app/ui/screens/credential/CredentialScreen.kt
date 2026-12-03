package com.upigo.app.ui.screens.credential

import android.Manifest
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FlipCameraAndroid
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upigo.app.core.hardware.CameraCaptureHelper
import com.upigo.app.core.hardware.PermissionState
import com.upigo.app.core.hardware.PermissionUtils
import com.upigo.app.domain.model.StudentCredential
import com.upigo.app.ui.components.CameraCaptureDialog
import com.upigo.app.ui.components.ElectronicChipGraphic
import com.upigo.app.ui.components.GuillochePatternOverlay
import com.upigo.app.ui.components.InstitutionalCrest
import com.upigo.app.ui.components.InstitutionalHeroBackground
import com.upigo.app.ui.components.PermissionRationaleDialog
import com.upigo.app.ui.components.StateScaffold
import com.upigo.app.ui.components.SyncStatusBadge
import com.upigo.app.ui.theme.PolytechnicGold
import com.upigo.app.ui.theme.UpigoSpacing
import com.upigo.app.ui.theme.UpiicsaEmerald
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CredentialScreen(
    viewModel: CredentialViewModel,
    cameraCaptureHelper: CameraCaptureHelper
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var hasRequestedCameraBefore by rememberSaveable { mutableStateOf(false) }
    var activeCameraTarget by rememberSaveable { mutableStateOf<CredentialPhotoTarget?>(null) }
    var pendingCaptureTarget by rememberSaveable { mutableStateOf<CredentialPhotoTarget?>(null) }
    var showCameraRationale by rememberSaveable { mutableStateOf(false) }
    var isCameraPermanentlyDenied by rememberSaveable { mutableStateOf(false) }
    var galleryTarget by rememberSaveable { mutableStateOf<CredentialPhotoTarget?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasRequestedCameraBefore = true
        val target = pendingCaptureTarget
        pendingCaptureTarget = null
        if (granted && target != null) {
            activeCameraTarget = target
        } else {
            val resolved = PermissionUtils.resolveCameraPermissionState(
                context = context,
                activity = activity,
                hasRequestedBefore = true
            )
            isCameraPermanentlyDenied = resolved == PermissionState.PERMANENTLY_DENIED
            showCameraRationale = true
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = galleryTarget
        galleryTarget = null
        if (uri != null && target != null) {
            viewModel.onGalleryImageSelected(uri, target)
        }
    }

    fun requestCameraFor(target: CredentialPhotoTarget) {
        when (
            PermissionUtils.resolveCameraPermissionState(
                context = context,
                activity = activity,
                hasRequestedBefore = hasRequestedCameraBefore
            )
        ) {
            PermissionState.GRANTED -> activeCameraTarget = target
            PermissionState.NOT_REQUESTED -> {
                pendingCaptureTarget = target
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
            PermissionState.RATIONALE_REQUIRED -> {
                pendingCaptureTarget = target
                isCameraPermanentlyDenied = false
                showCameraRationale = true
            }
            PermissionState.PERMANENTLY_DENIED -> {
                pendingCaptureTarget = target
                isCameraPermanentlyDenied = true
                showCameraRationale = true
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.feedbackMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Credencial Digital") },
                actions = {
                    IconButton(
                        onClick = viewModel::openEditor,
                        modifier = Modifier.defaultMinSize(
                            minWidth = UpigoSpacing.minTouchTarget,
                            minHeight = UpigoSpacing.minTouchTarget
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Editar credencial"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            StateScaffold(
                state = uiState,
                emptyIcon = Icons.Outlined.Badge,
                onEmptyCtaOverride = viewModel::openEditor,
                onErrorRetryOverride = viewModel::retry
            ) { data ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(UpigoSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(UpigoSpacing.lg)
                ) {
                    if (data.isProcessingPhoto) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    FlipCredentialCard(
                        data = data,
                        onToggleFlip = viewModel::toggleFlip
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                    ) {
                        OutlinedButton(
                            onClick = viewModel::toggleFlip,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FlipCameraAndroid,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(UpigoSpacing.xs))
                            Text(if (data.isFlipped) "Ver frente" else "Ver reverso")
                        }
                        Button(
                            onClick = viewModel::openEditor,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(UpigoSpacing.xs))
                            Text("Editar datos")
                        }
                    }

                    Text(
                        text = "Digitalización de fotografías",
                        style = MaterialTheme.typography.titleMedium
                    )

                    CredentialPhotoTarget.entries.forEach { target ->
                        val localPath = when (target) {
                            CredentialPhotoTarget.AVATAR -> data.credential.avatarLocalPath
                            CredentialPhotoTarget.FRONT -> data.credential.credentialFrontLocalPath
                            CredentialPhotoTarget.BACK -> data.credential.credentialBackLocalPath
                        }
                        PhotoCaptureOptionCard(
                            target = target,
                            localPath = localPath,
                            onCameraClick = { requestCameraFor(target) },
                            onGalleryClick = {
                                galleryTarget = target
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    if (formState.isOpen) {
        CredentialEditBottomSheet(
            formState = formState,
            onDismiss = viewModel::closeEditor,
            onFullNameChanged = viewModel::onFullNameChanged,
            onBoletaChanged = viewModel::onBoletaChanged,
            onEmailChanged = viewModel::onEmailChanged,
            onCareerChanged = viewModel::onCareerChanged,
            onInstitutionChanged = viewModel::onInstitutionChanged,
            onIsIpnChanged = viewModel::onIsIpnChanged,
            onSave = viewModel::saveEditedCredential
        )
    }

    if (showCameraRationale) {
        PermissionRationaleDialog(
            title = "Permiso de cámara",
            message = if (isCameraPermanentlyDenied) {
                "El permiso de cámara fue rechazado permanentemente. Habilítalo en Ajustes de la aplicación para tomar fotos de tu credencial."
            } else {
                "UPIGo necesita acceso a la cámara para digitalizar tu fotografía y credencial estudiantil con compresión local."
            },
            isPermanentlyDenied = isCameraPermanentlyDenied,
            onRequestPermission = {
                showCameraRationale = false
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            },
            onOpenSettings = {
                showCameraRationale = false
                PermissionUtils.openAppSettings(context)
            },
            onDismiss = {
                showCameraRationale = false
                pendingCaptureTarget = null
            }
        )
    }

    activeCameraTarget?.let { target ->
        CameraCaptureDialog(
            cameraCaptureHelper = cameraCaptureHelper,
            filePrefix = target.filePrefix,
            initialLensFacing = if (target == CredentialPhotoTarget.AVATAR) {
                CameraSelector.LENS_FACING_FRONT
            } else {
                CameraSelector.LENS_FACING_BACK
            },
            onPhotoCaptured = { path ->
                activeCameraTarget = null
                viewModel.onCameraPhotoCaptured(path, target)
            },
            onError = { message ->
                activeCameraTarget = null
                coroutineScope.launch { snackbarHostState.showSnackbar(message) }
            },
            onDismiss = { activeCameraTarget = null }
        )
    }
}

@Composable
private fun FlipCredentialCard(
    data: CredentialUiData,
    onToggleFlip: () -> Unit
) {
    val rotation by animateFloatAsState(
        targetValue = if (data.isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "credential_card_flip"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 12f * density
            }
            .clickable(onClick = onToggleFlip)
    ) {
        if (rotation <= 90f) {
            CredentialFrontCard(credential = data.credential)
        } else {
            Box(modifier = Modifier.graphicsLayer { rotationY = 180f }) {
                CredentialBackCard(
                    credential = data.credential,
                    qrBitmap = data.qrBitmap,
                    barcodeBitmap = data.barcodeBitmap
                )
            }
        }
    }
}

@Composable
private fun CredentialFrontCard(credential: StudentCredential) {
    val avatarBitmap by rememberLocalImageBitmap(credential.avatarLocalPath)
    val isIpnInstitution = credential.institution.contains("IPN", ignoreCase = true) ||
        credential.institution.contains("UPIICSA", ignoreCase = true)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            InstitutionalHeroBackground(
                modifier = Modifier.fillMaxWidth(),
                showCampusArt = false
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = UpigoSpacing.lg, vertical = UpigoSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InstitutionalCrest(
                        modifier = Modifier.size(46.dp),
                        institution = credential.institution.ifBlank { "IPN - UPIICSA" },
                        isIpn = isIpnInstitution
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = credential.institution.ifBlank { "IPN - UPIICSA" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Credencial Estudiantil Digital",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                    SyncStatusBadge(status = credential.syncStatus)
                }
            }

            // Tricolor institutional accent bar (Gold + UPIICSA Emerald)
            Row(modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)) {
                Box(
                    modifier = Modifier
                        .weight(0.65f)
                        .height(4.dp)
                        .background(PolytechnicGold)
                )
                Box(
                    modifier = Modifier
                        .weight(0.35f)
                        .height(4.dp)
                        .background(UpiicsaEmerald)
                )
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                GuillochePatternOverlay(
                    modifier = Modifier.matchParentSize(),
                    lineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
                )

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = UpigoSpacing.lg, vertical = UpigoSpacing.md),
                        horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.lg),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(88.dp)
                                    .clip(MaterialTheme.shapes.medium)
                                    .border(
                                        width = 1.5.dp,
                                        color = PolytechnicGold.copy(alpha = 0.7f),
                                        shape = MaterialTheme.shapes.medium
                                    )
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                if (avatarBitmap != null) {
                                    Image(
                                        bitmap = avatarBitmap!!,
                                        contentDescription = "Foto del estudiante",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                            }
                            ElectronicChipGraphic()
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.xs)
                        ) {
                            Text(
                                text = credential.fullName.ifBlank { "Estudiante UPIGo" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "BOLETA / MATRÍCULA",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                letterSpacing = 0.6.sp
                            )
                            Text(
                                text = credential.boleta.ifBlank { "Sin boleta" },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "PROGRAMA ACADÉMICO",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                letterSpacing = 0.6.sp
                            )
                            Text(
                                text = credential.career.ifBlank { "Carrera por definir" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = credential.email,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = UpigoSpacing.lg,
                                end = UpigoSpacing.lg,
                                bottom = UpigoSpacing.md
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Toca la tarjeta para ver QR y código de barras",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CredentialBackCard(
    credential: StudentCredential,
    qrBitmap: Bitmap?,
    barcodeBitmap: Bitmap?
) {
    val frontThumb by rememberLocalImageBitmap(credential.credentialFrontLocalPath)
    val backThumb by rememberLocalImageBitmap(credential.credentialBackLocalPath)
    val isIpnInstitution = credential.institution.contains("IPN", ignoreCase = true) ||
        credential.institution.contains("UPIICSA", ignoreCase = true)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle security watermark crest behind verification codes
            InstitutionalCrest(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(164.dp)
                    .alpha(0.06f),
                institution = credential.institution.ifBlank { "IPN - UPIICSA" },
                isIpn = isIpnInstitution
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(UpigoSpacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(UpigoSpacing.md)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Códigos de verificación",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    SyncStatusBadge(status = credential.syncStatus)
                }

                Surface(
                    color = Color.White,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(UpigoSpacing.md),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                    ) {
                        if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "Código QR de boleta ${credential.boleta}",
                                modifier = Modifier.size(144.dp)
                            )
                        } else {
                            Text(
                                text = "Agrega tu boleta para generar el QR",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Black
                            )
                        }

                        if (barcodeBitmap != null) {
                            Image(
                                bitmap = barcodeBitmap.asImageBitmap(),
                                contentDescription = "Código de barras Code 128",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                            )
                        }

                        Text(
                            text = credential.boleta.ifBlank { "---" },
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.Black,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (frontThumb != null || backThumb != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                    ) {
                        frontThumb?.let { img ->
                            Image(
                                bitmap = img,
                                contentDescription = "Credencial frente digitalizada",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(64.dp)
                                    .clip(MaterialTheme.shapes.small)
                            )
                        }
                        backThumb?.let { img ->
                            Image(
                                bitmap = img,
                                contentDescription = "Credencial reverso digitalizada",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(64.dp)
                                    .clip(MaterialTheme.shapes.small)
                            )
                        }
                    }
                }

                Text(
                    text = if (isIpnInstitution) {
                        "«La Técnica al Servicio de la Patria»"
                    } else {
                        credential.institution.ifBlank { "Credencial Estudiantil Digital" }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PhotoCaptureOptionCard(
    target: CredentialPhotoTarget,
    localPath: String?,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit
) {
    val thumb by rememberLocalImageBitmap(localPath)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(UpigoSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb!!,
                        contentDescription = target.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.PhotoCamera,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = target.label,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = if (localPath.isNullOrBlank()) "Sin capturar" else "Guardada localmente",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onCameraClick,
                modifier = Modifier
                    .defaultMinSize(
                        minWidth = UpigoSpacing.minTouchTarget,
                        minHeight = UpigoSpacing.minTouchTarget
                    )
                    .clip(CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhotoCamera,
                    contentDescription = "Capturar ${target.label} con cámara"
                )
            }
            IconButton(
                onClick = onGalleryClick,
                modifier = Modifier
                    .defaultMinSize(
                        minWidth = UpigoSpacing.minTouchTarget,
                        minHeight = UpigoSpacing.minTouchTarget
                    )
                    .clip(CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = "Importar ${target.label} desde galería"
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CredentialEditBottomSheet(
    formState: CredentialFormState,
    onDismiss: () -> Unit,
    onFullNameChanged: (String) -> Unit,
    onBoletaChanged: (String) -> Unit,
    onEmailChanged: (String) -> Unit,
    onCareerChanged: (String) -> Unit,
    onInstitutionChanged: (String) -> Unit,
    onIsIpnChanged: (Boolean) -> Unit,
    onSave: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = UpigoSpacing.xl, vertical = UpigoSpacing.md),
            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.md)
        ) {
            Text(
                text = "Datos de la credencial",
                style = MaterialTheme.typography.titleLarge
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Institución IPN", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = if (formState.isIpnInstitution) "Boleta de 10 dígitos" else "Otra institución",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = formState.isIpnInstitution,
                    onCheckedChange = onIsIpnChanged
                )
            }

            OutlinedTextField(
                value = formState.fullName,
                onValueChange = onFullNameChanged,
                label = { Text("Nombre completo") },
                isError = formState.fullNameError != null,
                supportingText = formState.fullNameError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = formState.boleta,
                onValueChange = onBoletaChanged,
                label = { Text(if (formState.isIpnInstitution) "Boleta IPN" else "Matrícula") },
                isError = formState.boletaError != null,
                supportingText = formState.boletaError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (formState.isIpnInstitution) KeyboardType.Number else KeyboardType.Text,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = formState.career,
                onValueChange = onCareerChanged,
                label = { Text("Carrera") },
                isError = formState.careerError != null,
                supportingText = formState.careerError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = formState.institution,
                onValueChange = onInstitutionChanged,
                label = { Text("Institución") },
                enabled = !formState.isIpnInstitution,
                isError = formState.institutionError != null,
                supportingText = formState.institutionError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = formState.email,
                onValueChange = onEmailChanged,
                label = { Text("Correo electrónico") },
                isError = formState.emailError != null,
                supportingText = formState.emailError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Text("Cancelar")
                }
                Button(
                    onClick = onSave,
                    enabled = !formState.isSaving,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Text("Guardar")
                }
            }

            Spacer(modifier = Modifier.height(UpigoSpacing.md))
        }
    }
}

@Composable
internal fun rememberLocalImageBitmap(localPath: String?) =
    produceState<ImageBitmap?>(initialValue = null, key1 = localPath) {
        value = if (localPath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                val file = File(localPath)
                if (!file.exists()) {
                    null
                } else {
                    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, options)
                    var sampleSize = 1
                    val maxDim = 960
                    while (options.outWidth / sampleSize > maxDim || options.outHeight / sampleSize > maxDim) {
                        sampleSize *= 2
                    }
                    val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    BitmapFactory.decodeFile(file.absolutePath, decodeOptions)?.asImageBitmap()
                }
            }
        }
    }
