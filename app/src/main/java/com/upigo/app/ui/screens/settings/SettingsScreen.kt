package com.upigo.app.ui.screens.settings

import android.Manifest
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upigo.app.core.hardware.PermissionState
import com.upigo.app.core.hardware.PermissionUtils
import com.upigo.app.domain.model.ThemeMode
import com.upigo.app.ui.components.ConnectivityBanner
import com.upigo.app.ui.components.InstitutionalCrest
import com.upigo.app.ui.components.PermissionRationaleDialog
import com.upigo.app.ui.components.StateScaffold
import com.upigo.app.ui.theme.UpigoSpacing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onReplayIntro: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showSignOutDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    var permissionRefreshTrigger by remember { mutableIntStateOf(0) }
    var hasRequestedNotifications by rememberSaveable { mutableStateOf(false) }
    var hasRequestedCamera by rememberSaveable { mutableStateOf(false) }
    var hasRequestedMedia by rememberSaveable { mutableStateOf(false) }
    var activeRationale by remember { mutableStateOf<SettingsPermissionKind?>(null) }
    var activePermanentlyDenied by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionRefreshTrigger++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasRequestedNotifications = true
        permissionRefreshTrigger++
        if (!granted) {
            val resolved = PermissionUtils.resolveNotificationPermissionState(
                context = context,
                activity = activity,
                hasRequestedBefore = true
            )
            if (resolved == PermissionState.RATIONALE_REQUIRED || resolved == PermissionState.PERMANENTLY_DENIED) {
                activePermanentlyDenied = resolved == PermissionState.PERMANENTLY_DENIED
                activeRationale = SettingsPermissionKind.NOTIFICATIONS
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasRequestedCamera = true
        permissionRefreshTrigger++
        if (!granted) {
            val resolved = PermissionUtils.resolveCameraPermissionState(
                context = context,
                activity = activity,
                hasRequestedBefore = true
            )
            if (resolved == PermissionState.RATIONALE_REQUIRED || resolved == PermissionState.PERMANENTLY_DENIED) {
                activePermanentlyDenied = resolved == PermissionState.PERMANENTLY_DENIED
                activeRationale = SettingsPermissionKind.CAMERA
            }
        }
    }

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        hasRequestedMedia = true
        permissionRefreshTrigger++
        if (!PermissionUtils.isMediaImagesPermissionGranted(context)) {
            val resolved = PermissionUtils.resolveMediaImagesPermissionState(
                context = context,
                activity = activity,
                hasRequestedBefore = true
            )
            if (resolved == PermissionState.RATIONALE_REQUIRED || resolved == PermissionState.PERMANENTLY_DENIED) {
                activePermanentlyDenied = resolved == PermissionState.PERMANENTLY_DENIED
                activeRationale = SettingsPermissionKind.MEDIA_IMAGES
            }
        }
    }

    val syncFormatter = remember {
        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale("es", "MX"))
            .withZone(ZoneId.systemDefault())
    }

    LaunchedEffect(viewModel) {
        viewModel.feedbackMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Ajustes y Preferencias") })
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
                emptyIcon = Icons.Outlined.Settings,
                onErrorRetryOverride = viewModel::retry
            ) { content ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .padding(UpigoSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(UpigoSpacing.lg)
                ) {
                    ConnectivityBanner(
                        syncSummary = content.syncSummary,
                        isSyncing = content.isSyncing,
                        onSyncNow = viewModel::triggerManualSync
                    )

                    // Cloud & Account Status Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(UpigoSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.xs)
                        ) {
                            Text(
                                text = "Cuenta y sincronización",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Correo: ${content.authSession.email.ifBlank { "Sin sesión" }}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = if (content.syncSummary.isCloudConfigured) {
                                    "Firebase Cloud configurado"
                                } else {
                                    "Modo Local activo (sin google-services.json)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val lastSyncText = if (content.syncSummary.lastSyncTimestamp > 0L) {
                                syncFormatter.format(Instant.ofEpochMilli(content.syncSummary.lastSyncTimestamp))
                            } else {
                                "Aún sin sincronización en la nube"
                            }
                            Text(
                                text = "Última sincronización: $lastSyncText",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Institution Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(UpigoSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                        ) {
                            Text(
                                text = "Institución educativa",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                            ) {
                                FilterChip(
                                    selected = content.institutionDraft == SettingsViewModel.DEFAULT_IPN_INSTITUTION,
                                    onClick = viewModel::selectIpnInstitution,
                                    label = { Text("IPN - UPIICSA") },
                                    modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                                )
                            }
                            OutlinedTextField(
                                value = content.institutionDraft,
                                onValueChange = viewModel::onInstitutionDraftChanged,
                                label = { Text("Nombre de institución") },
                                isError = content.institutionError != null,
                                supportingText = content.institutionError?.let { err -> { Text(err) } },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = viewModel::saveInstitution,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                            ) {
                                Text("Guardar institución")
                            }
                        }
                    }

                    // Theme Selection Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(UpigoSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                        ) {
                            Text(
                                text = "Apariencia (Material 3)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                            ) {
                                listOf(
                                    ThemeMode.LIGHT to "Claro",
                                    ThemeMode.DARK to "Oscuro",
                                    ThemeMode.SYSTEM to "Sistema"
                                ).forEach { (mode, label) ->
                                    FilterChip(
                                        selected = content.settings.themeMode == mode,
                                        onClick = { viewModel.selectThemeMode(mode) },
                                        label = { Text(label) },
                                        modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                                    )
                                }
                            }
                        }
                    }

                    // Reminder Lead Time Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(UpigoSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                        ) {
                            Text(
                                text = "Anticipación de recordatorios",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                            ) {
                                SettingsViewModel.REMINDER_LEAD_OPTIONS.forEach { minutes ->
                                    val label = if (minutes >= 60) "${minutes / 60} h" else "$minutes min"
                                    FilterChip(
                                        selected = content.settings.reminderLeadMinutes == minutes,
                                        onClick = { viewModel.selectReminderLeadMinutes(minutes) },
                                        label = { Text(label) },
                                        modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                                    )
                                }
                            }
                        }
                    }

                    // Identity & Intro Replay Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(UpigoSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.md)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.md),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                InstitutionalCrest(
                                    modifier = Modifier.size(52.dp),
                                    institution = content.settings.institutionName,
                                    isIpn = content.settings.institutionName.contains("IPN", ignoreCase = true) ||
                                        content.settings.institutionName.contains("UPIICSA", ignoreCase = true)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Identidad Institucional y Presentación",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = content.settings.institutionName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onReplayIntro,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PlayCircleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(UpigoSpacing.sm))
                                Text("Reproducir video introductorio")
                            }
                        }
                    }

                    // Device Permissions Card
                    val notificationsGranted = remember(permissionRefreshTrigger) {
                        PermissionUtils.isNotificationPermissionGranted(context)
                    }
                    val cameraGranted = remember(permissionRefreshTrigger) {
                        PermissionUtils.isCameraPermissionGranted(context)
                    }
                    val mediaGranted = remember(permissionRefreshTrigger) {
                        PermissionUtils.isMediaImagesPermissionGranted(context)
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(UpigoSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                        ) {
                            Text(
                                text = "Permisos del dispositivo",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Administra el acceso para recordatorios en la barra superior, cámara y galería.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            PermissionStatusRow(
                                title = "Notificaciones en barra superior",
                                subtitle = "Recordatorios de tareas y exámenes antes de la fecha límite",
                                isGranted = notificationsGranted,
                                onRequestClick = {
                                    when (
                                        PermissionUtils.resolveNotificationPermissionState(
                                            context = context,
                                            activity = activity,
                                            hasRequestedBefore = hasRequestedNotifications
                                        )
                                    ) {
                                        PermissionState.GRANTED -> permissionRefreshTrigger++
                                        PermissionState.PERMANENTLY_DENIED -> {
                                            activePermanentlyDenied = true
                                            activeRationale = SettingsPermissionKind.NOTIFICATIONS
                                        }
                                        PermissionState.RATIONALE_REQUIRED,
                                        PermissionState.NOT_REQUESTED -> {
                                            if (PermissionUtils.requiresNotificationPermission()) {
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        }
                                    }
                                }
                            )
                            PermissionStatusRow(
                                title = "Imágenes y galería",
                                subtitle = "Cargar fotografía en credencial y adjuntar apuntes",
                                isGranted = mediaGranted,
                                onRequestClick = {
                                    when (
                                        PermissionUtils.resolveMediaImagesPermissionState(
                                            context = context,
                                            activity = activity,
                                            hasRequestedBefore = hasRequestedMedia
                                        )
                                    ) {
                                        PermissionState.GRANTED -> permissionRefreshTrigger++
                                        PermissionState.PERMANENTLY_DENIED -> {
                                            activePermanentlyDenied = true
                                            activeRationale = SettingsPermissionKind.MEDIA_IMAGES
                                        }
                                        PermissionState.RATIONALE_REQUIRED,
                                        PermissionState.NOT_REQUESTED -> {
                                            mediaPermissionLauncher.launch(PermissionUtils.mediaImagesPermission())
                                        }
                                    }
                                }
                            )
                            PermissionStatusRow(
                                title = "Cámara",
                                subtitle = "Tomar fotografía para credencial o apuntes",
                                isGranted = cameraGranted,
                                onRequestClick = {
                                    when (
                                        PermissionUtils.resolveCameraPermissionState(
                                            context = context,
                                            activity = activity,
                                            hasRequestedBefore = hasRequestedCamera
                                        )
                                    ) {
                                        PermissionState.GRANTED -> permissionRefreshTrigger++
                                        PermissionState.PERMANENTLY_DENIED -> {
                                            activePermanentlyDenied = true
                                            activeRationale = SettingsPermissionKind.CAMERA
                                        }
                                        PermissionState.RATIONALE_REQUIRED,
                                        PermissionState.NOT_REQUESTED -> {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    }
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(UpigoSpacing.xs))

                    OutlinedButton(
                        onClick = { showSignOutDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = null
                        )
                        Text(
                            text = "Cerrar sesión",
                            modifier = Modifier.padding(start = UpigoSpacing.sm)
                        )
                    }
                }
            }
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Cerrar sesión") },
            text = { Text("Tus datos locales permanecerán seguros en este dispositivo. ¿Deseas cerrar sesión?") },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        viewModel.signOut()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Text("Cerrar sesión")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSignOutDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    activeRationale?.let { kind ->
        val (title, message) = when (kind) {
            SettingsPermissionKind.NOTIFICATIONS ->
                "Permiso de notificaciones requerido" to
                    "Activa las notificaciones para recibir alertas en la barra superior antes de tus exámenes y entregas."
            SettingsPermissionKind.MEDIA_IMAGES ->
                "Permiso de imágenes requerido" to
                    "Activa el acceso a tus imágenes para cargar tu foto de credencial y adjuntar apuntes."
            SettingsPermissionKind.CAMERA ->
                "Permiso de cámara requerido" to
                    "Activa el acceso a la cámara para tomar fotografías de tu credencial y apuntes."
        }
        PermissionRationaleDialog(
            title = title,
            message = message,
            isPermanentlyDenied = activePermanentlyDenied,
            onRequestPermission = {
                activeRationale = null
                when (kind) {
                    SettingsPermissionKind.NOTIFICATIONS ->
                        if (PermissionUtils.requiresNotificationPermission()) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    SettingsPermissionKind.MEDIA_IMAGES ->
                        mediaPermissionLauncher.launch(PermissionUtils.mediaImagesPermission())
                    SettingsPermissionKind.CAMERA ->
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onOpenSettings = {
                activeRationale = null
                PermissionUtils.openAppSettings(context)
            },
            onDismiss = { activeRationale = null }
        )
    }
}

private enum class SettingsPermissionKind {
    NOTIFICATIONS,
    MEDIA_IMAGES,
    CAMERA
}

@Composable
private fun PermissionStatusRow(
    title: String,
    subtitle: String,
    isGranted: Boolean,
    onRequestClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        OutlinedButton(
            onClick = onRequestClick,
            enabled = !isGranted,
            modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
        ) {
            Text(if (isGranted) "Permitido" else "Permitir")
        }
    }
}
