package com.upigo.app.ui.screens.credential

import android.Manifest
import android.app.Activity
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upigo.app.core.hardware.CameraCaptureHelper
import com.upigo.app.core.hardware.PermissionState
import com.upigo.app.core.hardware.PermissionUtils
import com.upigo.app.ui.components.CameraCaptureDialog
import com.upigo.app.ui.components.PermissionRationaleDialog
import com.upigo.app.ui.components.StateScaffold
import com.upigo.app.ui.components.SyncStatusBadge
import com.upigo.app.ui.theme.UpigoSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val IpnHeaderGuinda = Color(0xFF6B183E)
private val IpnSubHeaderGuinda = Color(0xFF53102F)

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
    var hasRequestedMediaBefore by rememberSaveable { mutableStateOf(false) }
    var showMediaRationale by rememberSaveable { mutableStateOf(false) }
    var isMediaPermanentlyDenied by rememberSaveable { mutableStateOf(false) }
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

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        hasRequestedMediaBefore = true
        val target = galleryTarget
        if (PermissionUtils.isMediaImagesPermissionGranted(context) && target != null) {
            galleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } else {
            val resolved = PermissionUtils.resolveMediaImagesPermissionState(
                context = context,
                activity = activity,
                hasRequestedBefore = true
            )
            isMediaPermanentlyDenied = resolved == PermissionState.PERMANENTLY_DENIED
            showMediaRationale = true
        }
    }

    fun requestGalleryFor(target: CredentialPhotoTarget) {
        when (
            PermissionUtils.resolveMediaImagesPermissionState(
                context = context,
                activity = activity,
                hasRequestedBefore = hasRequestedMediaBefore
            )
        ) {
            PermissionState.GRANTED -> {
                galleryTarget = target
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
            PermissionState.NOT_REQUESTED -> {
                galleryTarget = target
                mediaPermissionLauncher.launch(PermissionUtils.mediaImagesPermission())
            }
            PermissionState.RATIONALE_REQUIRED -> {
                galleryTarget = target
                isMediaPermanentlyDenied = false
                showMediaRationale = true
            }
            PermissionState.PERMANENTLY_DENIED -> {
                galleryTarget = target
                isMediaPermanentlyDenied = true
                showMediaRationale = true
            }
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

    val readyData = (uiState as? com.upigo.app.ui.components.UiState.Content)?.data

    Scaffold(
        topBar = {
            OfficialIpnCredentialTopHeader(
                data = readyData,
                onEditClick = viewModel::openEditor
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

                    OfficialIpnCredentialCard(
                        data = data,
                        onToggleFlip = viewModel::toggleFlip,
                        onSelectPage = viewModel::setFlipped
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
                            Text(if (data.isFlipped) "Ver frente (1/2)" else "Ver reverso (2/2)")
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
                            onGalleryClick = { requestGalleryFor(target) }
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
            onCurpChanged = viewModel::onCurpChanged,
            onModalityChanged = viewModel::onModalityChanged,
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

    if (showMediaRationale) {
        PermissionRationaleDialog(
            title = "Permiso de imágenes y galería",
            message = if (isMediaPermanentlyDenied) {
                "El permiso de acceso a imágenes fue rechazado permanentemente. Habilítalo en Ajustes de la aplicación para cargar fotografías desde tu galería."
            } else {
                "UPIGo necesita acceso a tus imágenes para seleccionar la fotografía de tu credencial estudiantil."
            },
            isPermanentlyDenied = isMediaPermanentlyDenied,
            onRequestPermission = {
                showMediaRationale = false
                mediaPermissionLauncher.launch(PermissionUtils.mediaImagesPermission())
            },
            onOpenSettings = {
                showMediaRationale = false
                PermissionUtils.openAppSettings(context)
            },
            onDismiss = {
                showMediaRationale = false
                galleryTarget = null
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
private fun OfficialIpnCredentialTopHeader(
    data: CredentialUiData?,
    onEditClick: () -> Unit
) {
    val avatarThumb by rememberLocalImageBitmap(data?.credential?.avatarLocalPath)
    val institution = data?.credential?.institution.orEmpty()
    val isIpn = institution.isBlank() ||
        institution.contains("IPN", ignoreCase = true) ||
        institution.contains("UPIICSA", ignoreCase = true)

    Column(modifier = Modifier.fillMaxWidth()) {
        // Primary IPN Guinda bar matching official IPN mobile header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(IpnHeaderGuinda)
                .statusBarsPadding()
                .padding(horizontal = UpigoSpacing.md, vertical = UpigoSpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
            ) {
                ClassicIpnCrest(
                    modifier = Modifier.size(width = 32.dp, height = 36.dp),
                    tint = Color.White
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isIpn) "IPN" else institution.substringBefore(" "),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isIpn) "Instituto Politécnico Nacional" else institution,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.defaultMinSize(
                        minWidth = UpigoSpacing.minTouchTarget,
                        minHeight = UpigoSpacing.minTouchTarget
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Editar credencial",
                        tint = Color.White
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .border(BorderStroke(1.5.dp, Color.White), CircleShape)
                        .background(Color.White.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (avatarThumb != null) {
                        Image(
                            bitmap = avatarThumb!!,
                            contentDescription = "Avatar estudiantil",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Sub-header "Credencial Escolar" + Sync status pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(IpnSubHeaderGuinda)
                .padding(horizontal = UpigoSpacing.md, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
        ) {
            Text(
                text = "Credencial Escolar",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            data?.credential?.let { cred ->
                SyncStatusBadge(status = cred.syncStatus)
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
    onCurpChanged: (String) -> Unit,
    onModalityChanged: (String) -> Unit,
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
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Next
                ),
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
                value = formState.curp,
                onValueChange = onCurpChanged,
                label = { Text("CURP (opcional, 18 caracteres)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(UpigoSpacing.xs)) {
                Text(
                    text = "Modalidad",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                ) {
                    CredentialFormState.MODALITY_OPTIONS.forEach { option ->
                        FilterChip(
                            selected = formState.modality.equals(option, ignoreCase = true),
                            onClick = { onModalityChanged(option) },
                            label = { Text(option.removePrefix("MODALIDAD ")) },
                            modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = formState.career,
                onValueChange = onCareerChanged,
                label = { Text("Programa Académico / Carrera") },
                isError = formState.careerError != null,
                supportingText = formState.careerError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Next
                ),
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
