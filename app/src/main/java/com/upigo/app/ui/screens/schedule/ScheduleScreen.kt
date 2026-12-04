package com.upigo.app.ui.screens.schedule

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarViewWeek
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upigo.app.core.notifications.ReminderTimeCalculator
import com.upigo.app.domain.model.ClassSchedule
import com.upigo.app.ui.components.EmptyStateView
import com.upigo.app.ui.components.StateScaffold
import com.upigo.app.ui.components.SyncStatusBadge
import com.upigo.app.ui.components.UiState
import com.upigo.app.ui.theme.UpigoSpacing

private val DAY_LABELS = listOf(
    1 to "Lun",
    2 to "Mar",
    3 to "Mié",
    4 to "Jue",
    5 to "Vie",
    6 to "Sáb"
)

private val FULL_DAY_NAMES = mapOf(
    1 to "Lunes",
    2 to "Martes",
    3 to "Miércoles",
    4 to "Jueves",
    5 to "Viernes",
    6 to "Sábado"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    viewModel: ScheduleViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val isImporting by viewModel.isImporting.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var deleteCandidate by remember { mutableStateOf<ClassSchedule?>(null) }

    val comprobanteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importComprobanteFromUri(uri)
        }
    }

    val launchComprobantePicker = {
        comprobanteLauncher.launch(arrayOf("application/pdf", "image/*"))
    }

    LaunchedEffect(viewModel) {
        viewModel.feedbackMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Horario de Clases") },
                actions = {
                    IconButton(
                        onClick = launchComprobantePicker,
                        enabled = !isImporting,
                        modifier = Modifier.defaultMinSize(
                            minWidth = UpigoSpacing.minTouchTarget,
                            minHeight = UpigoSpacing.minTouchTarget
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.UploadFile,
                            contentDescription = "Importar comprobante SAES"
                        )
                    }
                    IconButton(
                        onClick = viewModel::openCreateForm,
                        modifier = Modifier.defaultMinSize(
                            minWidth = UpigoSpacing.minTouchTarget,
                            minHeight = UpigoSpacing.minTouchTarget
                        )
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Agregar clase")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = viewModel::openCreateForm) {
                Icon(Icons.Outlined.Add, contentDescription = "Agregar clase")
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isImporting) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (uiState !is UiState.Loading) {
                ImportComprobanteBanner(
                    isImporting = isImporting,
                    onImportClick = launchComprobantePicker,
                    modifier = Modifier.padding(
                        start = UpigoSpacing.lg,
                        end = UpigoSpacing.lg,
                        top = UpigoSpacing.sm
                    )
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                StateScaffold(
                    state = uiState,
                    emptyIcon = Icons.Outlined.CalendarViewWeek,
                    onEmptyCtaOverride = viewModel::openCreateForm,
                    onErrorRetryOverride = viewModel::retry
                ) { content ->
                Column(modifier = Modifier.fillMaxSize()) {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = UpigoSpacing.lg, vertical = UpigoSpacing.sm)
                    ) {
                        SegmentedButton(
                            selected = !content.isWeeklyView,
                            onClick = { viewModel.setWeeklyView(false) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                        ) {
                            Text("Por día")
                        }
                        SegmentedButton(
                            selected = content.isWeeklyView,
                            onClick = { viewModel.setWeeklyView(true) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                        ) {
                            Text("Semanal")
                        }
                    }

                    if (!content.isWeeklyView) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = UpigoSpacing.lg, vertical = UpigoSpacing.xs),
                            horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                        ) {
                            DAY_LABELS.forEach { (day, label) ->
                                FilterChip(
                                    selected = content.selectedDay == day,
                                    onClick = { viewModel.selectDay(day) },
                                    label = { Text(label) },
                                    modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                                )
                            }
                        }
                    }

                    if (content.displayedSchedules.isEmpty()) {
                        EmptyStateView(
                            title = "Sin clases el ${FULL_DAY_NAMES[content.selectedDay].orEmpty()}",
                            message = "Selecciona otro día o registra una materia para este día.",
                            icon = Icons.Outlined.Schedule,
                            ctaLabel = "Agregar clase",
                            onCta = viewModel::openCreateForm,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = UpigoSpacing.lg,
                                end = UpigoSpacing.lg,
                                top = UpigoSpacing.sm,
                                bottom = 88.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.md)
                        ) {
                            items(
                                items = content.displayedSchedules,
                                key = { it.id }
                            ) { schedule ->
                                ScheduleCard(
                                    schedule = schedule,
                                    showDayBadge = content.isWeeklyView,
                                    onEdit = { viewModel.openEditForm(schedule) },
                                    onDelete = { deleteCandidate = schedule }
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (formState.isOpen) {
        ScheduleFormBottomSheet(
            formState = formState,
            onDismiss = viewModel::closeForm,
            onSubjectChanged = viewModel::onSubjectChanged,
            onDayChanged = viewModel::onFormDayChanged,
            onStartMinutesChanged = viewModel::onStartMinutesChanged,
            onEndMinutesChanged = viewModel::onEndMinutesChanged,
            onClassroomChanged = viewModel::onClassroomChanged,
            onBuildingChanged = viewModel::onBuildingChanged,
            onProfessorChanged = viewModel::onProfessorChanged,
            onColorSelected = viewModel::onColorSelected,
            onSave = viewModel::saveSchedule
        )
    }

    deleteCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Eliminar clase") },
            text = { Text("¿Seguro que deseas eliminar \"${candidate.subjectName}\" de tu horario?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSchedule(candidate.id)
                        deleteCandidate = null
                    },
                    modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteCandidate = null },
                    modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun ScheduleCard(
    schedule: ClassSchedule,
    showDayBadge: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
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
                    .width(6.dp)
                    .height(64.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(Color(schedule.colorHex))
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(UpigoSpacing.xs)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = schedule.subjectName,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    SyncStatusBadge(status = schedule.syncStatus)
                }

                val dayPrefix = if (showDayBadge) {
                    "${FULL_DAY_NAMES[schedule.dayOfWeek].orEmpty()} • "
                } else {
                    ""
                }
                val timeRange = "${ReminderTimeCalculator.formatMinutesAsTime(schedule.startMinutes)} - " +
                    ReminderTimeCalculator.formatMinutesAsTime(schedule.endMinutes)
                Text(
                    text = "$dayPrefix$timeRange hrs",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                val location = buildString {
                    append("Salón ${schedule.classroom}")
                    if (schedule.building.isNotBlank()) {
                        val buildingText = if (schedule.building.startsWith("Edificio", ignoreCase = true)) {
                            schedule.building
                        } else {
                            "Edificio ${schedule.building}"
                        }
                        append(" • $buildingText")
                    }
                }
                Text(
                    text = location,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (schedule.professor.isNotBlank()) {
                    Text(
                        text = "Prof. ${schedule.professor}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.defaultMinSize(
                        minWidth = UpigoSpacing.minTouchTarget,
                        minHeight = UpigoSpacing.minTouchTarget
                    )
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Editar clase")
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.defaultMinSize(
                        minWidth = UpigoSpacing.minTouchTarget,
                        minHeight = UpigoSpacing.minTouchTarget
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Eliminar clase",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleFormBottomSheet(
    formState: ScheduleFormState,
    onDismiss: () -> Unit,
    onSubjectChanged: (String) -> Unit,
    onDayChanged: (Int) -> Unit,
    onStartMinutesChanged: (Int) -> Unit,
    onEndMinutesChanged: (Int) -> Unit,
    onClassroomChanged: (String) -> Unit,
    onBuildingChanged: (String) -> Unit,
    onProfessorChanged: (String) -> Unit,
    onColorSelected: (Long) -> Unit,
    onSave: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pickingStartTime by remember { mutableStateOf(false) }
    var pickingEndTime by remember { mutableStateOf(false) }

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
                text = if (formState.editingId == null) "Nueva clase" else "Editar clase",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = formState.subjectName,
                onValueChange = onSubjectChanged,
                label = { Text("Materia *") },
                isError = formState.subjectError != null,
                supportingText = formState.subjectError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )

            Text(text = "Día de la semana", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
            ) {
                DAY_LABELS.forEach { (day, label) ->
                    FilterChip(
                        selected = formState.dayOfWeek == day,
                        onClick = { onDayChanged(day) },
                        label = { Text(label) },
                        modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
            ) {
                OutlinedButton(
                    onClick = { pickingStartTime = true },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Text("Inicio: ${ReminderTimeCalculator.formatMinutesAsTime(formState.startMinutes)}")
                }
                OutlinedButton(
                    onClick = { pickingEndTime = true },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Text("Fin: ${ReminderTimeCalculator.formatMinutesAsTime(formState.endMinutes)}")
                }
            }

            formState.timeError?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            OutlinedTextField(
                value = formState.classroom,
                onValueChange = onClassroomChanged,
                label = { Text("Salón *") },
                isError = formState.classroomError != null,
                supportingText = formState.classroomError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = formState.building,
                onValueChange = onBuildingChanged,
                label = { Text("Edificio (opcional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = formState.professor,
                onValueChange = onProfessorChanged,
                label = { Text("Profesor (opcional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth()
            )

            Text(text = "Color identificador", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
            ) {
                ScheduleFormState.COLOR_PALETTE.forEach { colorHex ->
                    val selected = formState.colorHex == colorHex
                    Box(
                        modifier = Modifier
                            .size(UpigoSpacing.minTouchTarget)
                            .clip(CircleShape)
                            .background(Color(colorHex))
                            .then(
                                if (selected) {
                                    Modifier.border(
                                        width = 3.dp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        shape = CircleShape
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { onColorSelected(colorHex) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Color seleccionado",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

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

    if (pickingStartTime) {
        TimePickerDialogWrapper(
            initialMinutes = formState.startMinutes,
            title = "Hora de inicio",
            onDismiss = { pickingStartTime = false },
            onConfirm = { minutes ->
                onStartMinutesChanged(minutes)
                pickingStartTime = false
            }
        )
    }

    if (pickingEndTime) {
        TimePickerDialogWrapper(
            initialMinutes = formState.endMinutes,
            title = "Hora de fin",
            onDismiss = { pickingEndTime = false },
            onConfirm = { minutes ->
                onEndMinutesChanged(minutes)
                pickingEndTime = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimePickerDialogWrapper(
    initialMinutes: Int,
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val clamped = initialMinutes.coerceIn(0, 1439)
    val state = rememberTimePickerState(
        initialHour = clamped / 60,
        initialMinute = clamped % 60,
        is24Hour = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = state) },
        confirmButton = {
            Button(
                onClick = { onConfirm(state.hour * 60 + state.minute) },
                modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
            ) {
                Text("Aceptar")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
            ) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun ImportComprobanteBanner(
    isImporting: Boolean,
    onImportClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = UpigoSpacing.md, vertical = UpigoSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
        ) {
            Icon(
                imageVector = Icons.Outlined.UploadFile,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Comprobante de horario (SAES)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Carga tu PDF o captura (LE → Pesados, CI → Ingeniería)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = onImportClick,
                enabled = !isImporting,
                contentPadding = PaddingValues(horizontal = UpigoSpacing.md, vertical = 0.dp),
                modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
            ) {
                Text(if (isImporting) "Cargando..." else "Importar")
            }
        }
    }
}
