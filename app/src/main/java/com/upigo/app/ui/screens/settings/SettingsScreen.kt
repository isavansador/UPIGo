package com.upigo.app.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upigo.app.domain.model.ThemeMode
import com.upigo.app.domain.model.UpigoDemoStudents
import com.upigo.app.ui.components.ConnectivityBanner
import com.upigo.app.ui.components.InstitutionalCrest
import com.upigo.app.ui.components.StateScaffold
import com.upigo.app.ui.screens.auth.demoAvatarResId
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

                    // Quick Demo User Switcher for Classroom Showcase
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
                                text = "Usuarios de Prueba (Demostración)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Alterna al instante entre perfiles estudiantiles de UPIICSA con datos completos precargados.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            UpigoDemoStudents.all.forEach { student ->
                                val isCurrent = content.authSession.userId == student.id
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isCurrent) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                        }
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(UpigoSpacing.sm),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                                    ) {
                                        Image(
                                            painter = painterResource(
                                                id = demoAvatarResId(student.avatarDrawableName)
                                            ),
                                            contentDescription = student.shortName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(MaterialTheme.shapes.small)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = student.shortName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${student.boleta} • ${student.career}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        FilledTonalButton(
                                            onClick = { viewModel.switchDemoStudent(student.id) },
                                            enabled = !isCurrent,
                                            contentPadding = PaddingValues(horizontal = UpigoSpacing.md, vertical = 0.dp),
                                            modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                                        ) {
                                            Text(if (isCurrent) "Activo" else "Activar")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Academic Delivery Card (School Presentation Metadata)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(UpigoSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.xs)
                        ) {
                            Text(
                                text = "Ficha de Entrega Académica",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Institución: Instituto Politécnico Nacional — UPIICSA",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Arquitectura: MVVM + Clean Domain + Offline-First SSOT (Room v2 + DataStore + WorkManager)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Stack: Kotlin • Jetpack Compose Material 3 • Hilt • CameraX • ZXing QR/Code128",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
}
