package com.upigo.app.ui.screens.agenda

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upigo.app.core.hardware.CameraCaptureHelper
import com.upigo.app.core.hardware.PermissionState
import com.upigo.app.core.hardware.PermissionUtils
import com.upigo.app.core.notifications.ReminderTimeCalculator
import com.upigo.app.domain.model.Exam
import com.upigo.app.domain.model.StudyTask
import com.upigo.app.domain.model.TaskPriority
import com.upigo.app.ui.components.CameraCaptureDialog
import com.upigo.app.ui.components.PermissionRationaleDialog
import com.upigo.app.ui.components.StateScaffold
import com.upigo.app.ui.components.UiState
import com.upigo.app.ui.screens.credential.rememberLocalImageBitmap
import com.upigo.app.ui.screens.schedule.TimePickerDialogWrapper
import com.upigo.app.ui.theme.UpigoSpacing
import com.upigo.app.ui.theme.semanticColors
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgendaScreen(
    viewModel: AgendaViewModel,
    cameraCaptureHelper: CameraCaptureHelper,
    onOpenSchoolCalendar: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val examForm by viewModel.examFormState.collectAsStateWithLifecycle()
    val taskForm by viewModel.taskFormState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val activity = context as? Activity

    var hasRequestedNotifBefore by rememberSaveable { mutableStateOf(false) }
    var showNotifRationale by rememberSaveable { mutableStateOf(false) }
    var isNotifPermanentlyDenied by rememberSaveable { mutableStateOf(false) }

    var hasRequestedCameraBefore by rememberSaveable { mutableStateOf(false) }
    var showCameraDialog by rememberSaveable { mutableStateOf(false) }
    var showCameraRationale by rememberSaveable { mutableStateOf(false) }
    var isCameraPermanentlyDenied by rememberSaveable { mutableStateOf(false) }

    var hasRequestedMediaBefore by rememberSaveable { mutableStateOf(false) }
    var showMediaRationale by rememberSaveable { mutableStateOf(false) }
    var isMediaPermanentlyDenied by rememberSaveable { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasRequestedNotifBefore = true
        if (!granted) {
            val resolved = PermissionUtils.resolveNotificationPermissionState(
                context = context,
                activity = activity,
                hasRequestedBefore = true
            )
            isNotifPermanentlyDenied = resolved == PermissionState.PERMANENTLY_DENIED
            showNotifRationale = true
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasRequestedCameraBefore = true
        if (granted) {
            showCameraDialog = true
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
        if (uri != null) {
            viewModel.onTaskGalleryImageSelected(uri)
        }
    }

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        hasRequestedMediaBefore = true
        if (PermissionUtils.isMediaImagesPermissionGranted(context)) {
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

    fun requestGalleryForTaskNote() {
        when (
            PermissionUtils.resolveMediaImagesPermissionState(
                context = context,
                activity = activity,
                hasRequestedBefore = hasRequestedMediaBefore
            )
        ) {
            PermissionState.GRANTED -> galleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
            PermissionState.NOT_REQUESTED -> mediaPermissionLauncher.launch(
                PermissionUtils.mediaImagesPermission()
            )
            PermissionState.RATIONALE_REQUIRED -> {
                isMediaPermanentlyDenied = false
                showMediaRationale = true
            }
            PermissionState.PERMANENTLY_DENIED -> {
                isMediaPermanentlyDenied = true
                showMediaRationale = true
            }
        }
    }

    fun ensureNotificationPermissionIfNeeded() {
        if (!PermissionUtils.requiresNotificationPermission()) return
        when (
            PermissionUtils.resolveNotificationPermissionState(
                context = context,
                activity = activity,
                hasRequestedBefore = hasRequestedNotifBefore
            )
        ) {
            PermissionState.GRANTED -> Unit
            PermissionState.NOT_REQUESTED -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            PermissionState.RATIONALE_REQUIRED -> {
                isNotifPermanentlyDenied = false
                showNotifRationale = true
            }
            PermissionState.PERMANENTLY_DENIED -> {
                isNotifPermanentlyDenied = true
                showNotifRationale = true
            }
        }
    }

    fun requestCameraForTaskNote() {
        when (
            PermissionUtils.resolveCameraPermissionState(
                context = context,
                activity = activity,
                hasRequestedBefore = hasRequestedCameraBefore
            )
        ) {
            PermissionState.GRANTED -> showCameraDialog = true
            PermissionState.NOT_REQUESTED -> cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            PermissionState.RATIONALE_REQUIRED -> {
                isCameraPermanentlyDenied = false
                showCameraRationale = true
            }
            PermissionState.PERMANENTLY_DENIED -> {
                isCameraPermanentlyDenied = true
                showCameraRationale = true
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.feedbackMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("EEE dd MMM", Locale("es", "MX"))
    }
    val monthFormatter = remember {
        DateTimeFormatter.ofPattern("MMMM yyyy", Locale("es", "MX"))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Exámenes y Tareas") },
                actions = {
                    IconButton(
                        onClick = onOpenSchoolCalendar,
                        modifier = Modifier.defaultMinSize(
                            minWidth = UpigoSpacing.minTouchTarget,
                            minHeight = UpigoSpacing.minTouchTarget
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = "Calendario Escolar IPN"
                        )
                    }
                    TextButton(
                        onClick = viewModel::openCreateExamForm,
                        modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("Examen")
                    }
                    TextButton(
                        onClick = viewModel::openCreateTaskForm,
                        modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("Tarea")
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
            if (PermissionUtils.requiresNotificationPermission() &&
                !PermissionUtils.isNotificationPermissionGranted(context)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = UpigoSpacing.lg, vertical = UpigoSpacing.xs),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = UpigoSpacing.md, vertical = UpigoSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Activa las notificaciones para recibir tus recordatorios.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { ensureNotificationPermissionIfNeeded() },
                            modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                        ) {
                            Text("Activar")
                        }
                    }
                }
            }

            StateScaffold(
                state = uiState,
                emptyIcon = Icons.AutoMirrored.Outlined.EventNote,
                onEmptyCtaOverride = viewModel::openCreateTaskForm,
                onErrorRetryOverride = viewModel::retry
            ) { content ->
                val showExams = content.activeTab == 0 || content.activeTab == 1
                val showTasks = content.activeTab == 0 || content.activeTab == 2

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(UpigoSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(UpigoSpacing.md)
                ) {
                    item(key = "calendar_card") {
                        AgendaCalendarCard(
                            content = content,
                            monthFormatter = monthFormatter,
                            onToggleWeekly = viewModel::setWeeklyCalendar,
                            onPrev = {
                                if (content.isWeeklyCalendar) viewModel.shiftWeek(-1)
                                else viewModel.changeMonth(-1)
                            },
                            onNext = {
                                if (content.isWeeklyCalendar) viewModel.shiftWeek(1)
                                else viewModel.changeMonth(1)
                            },
                            onSelectDay = viewModel::selectDate
                        )
                    }

                    item(key = "quick_actions_and_tabs") {
                        Column(verticalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                            ) {
                                OutlinedButton(
                                    onClick = viewModel::openCreateExamForm,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                                ) {
                                    Icon(Icons.Outlined.Event, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(UpigoSpacing.xs))
                                    Text("Nuevo examen")
                                }
                                Button(
                                    onClick = viewModel::openCreateTaskForm,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.Assignment, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(UpigoSpacing.xs))
                                    Text("Nueva tarea")
                                }
                            }

                            TabRow(selectedTabIndex = content.activeTab) {
                                Tab(
                                    selected = content.activeTab == 0,
                                    onClick = { viewModel.setActiveTab(0) },
                                    text = { Text("Todos") }
                                )
                                Tab(
                                    selected = content.activeTab == 1,
                                    onClick = { viewModel.setActiveTab(1) },
                                    text = { Text("Exámenes (${content.allExams.size})") }
                                )
                                Tab(
                                    selected = content.activeTab == 2,
                                    onClick = { viewModel.setActiveTab(2) },
                                    text = { Text("Tareas (${content.allTasks.size})") }
                                )
                            }
                        }
                    }

                    val selectedDateFormatted = LocalDate.ofEpochDay(content.selectedEpochDay).format(dateFormatter)
                    item(key = "selected_day_header") {
                        Text(
                            text = "Actividad del $selectedDateFormatted",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    val hasSelectedItems = (showExams && content.examsForSelectedDate.isNotEmpty()) ||
                        (showTasks && content.tasksForSelectedDate.isNotEmpty())

                    if (!hasSelectedItems) {
                        item(key = "selected_day_empty") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Text(
                                    text = "No hay eventos para este día. Consulta tus pendientes generales abajo.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(UpigoSpacing.md)
                                )
                            }
                        }
                    } else {
                        if (showExams) {
                            items(
                                items = content.examsForSelectedDate,
                                key = { "sel_exam_${it.id}" }
                            ) { exam ->
                                ExamItemCard(
                                    exam = exam,
                                    dateFormatter = dateFormatter,
                                    onEdit = { viewModel.openEditExamForm(exam) },
                                    onDelete = { viewModel.deleteExam(exam.id) }
                                )
                            }
                        }
                        if (showTasks) {
                            items(
                                items = content.tasksForSelectedDate,
                                key = { "sel_task_${it.id}" }
                            ) { task ->
                                TaskItemCard(
                                    task = task,
                                    dateFormatter = dateFormatter,
                                    onToggleCompleted = { checked ->
                                        viewModel.toggleTaskCompleted(task.id, checked)
                                    },
                                    onEdit = { viewModel.openEditTaskForm(task) },
                                    onDelete = { viewModel.deleteTask(task) }
                                )
                            }
                        }
                    }

                    item(key = "all_items_header") {
                        Text(
                            text = "Listado completo",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    if (showExams) {
                        items(
                            items = content.allExams,
                            key = { "all_exam_${it.id}" }
                        ) { exam ->
                            ExamItemCard(
                                exam = exam,
                                dateFormatter = dateFormatter,
                                onEdit = { viewModel.openEditExamForm(exam) },
                                onDelete = { viewModel.deleteExam(exam.id) }
                            )
                        }
                    }
                    if (showTasks) {
                        items(
                            items = content.allTasks,
                            key = { "all_task_${it.id}" }
                        ) { task ->
                            TaskItemCard(
                                task = task,
                                dateFormatter = dateFormatter,
                                onToggleCompleted = { checked ->
                                    viewModel.toggleTaskCompleted(task.id, checked)
                                },
                                onEdit = { viewModel.openEditTaskForm(task) },
                                onDelete = { viewModel.deleteTask(task) }
                            )
                        }
                    }
                }
            }
        }
    }

    val availableSubjects = (uiState as? UiState.Content)?.data?.availableSubjects.orEmpty()

    if (examForm.isOpen) {
        ExamFormBottomSheet(
            formState = examForm,
            availableSubjects = availableSubjects,
            onDismiss = viewModel::closeExamForm,
            onSubjectChanged = viewModel::onExamSubjectChanged,
            onDateChanged = viewModel::onExamDateChanged,
            onTimeChanged = viewModel::onExamTimeChanged,
            onClassroomChanged = viewModel::onExamClassroomChanged,
            onTopicsChanged = viewModel::onExamTopicsChanged,
            onReminderToggle = { enabled ->
                viewModel.onExamReminderEnabledChanged(enabled)
                if (enabled) ensureNotificationPermissionIfNeeded()
            },
            onSave = viewModel::saveExam
        )
    }

    if (taskForm.isOpen) {
        TaskFormBottomSheet(
            formState = taskForm,
            availableSubjects = availableSubjects,
            onDismiss = viewModel::closeTaskForm,
            onTitleChanged = viewModel::onTaskTitleChanged,
            onDescriptionChanged = viewModel::onTaskDescriptionChanged,
            onSubjectChanged = viewModel::onTaskSubjectChanged,
            onDateChanged = viewModel::onTaskDateChanged,
            onTimeChanged = viewModel::onTaskTimeChanged,
            onPriorityChanged = viewModel::onTaskPriorityChanged,
            onReminderToggle = { enabled ->
                viewModel.onTaskReminderEnabledChanged(enabled)
                if (enabled) ensureNotificationPermissionIfNeeded()
            },
            onTakePhotoClick = ::requestCameraForTaskNote,
            onPickGalleryClick = ::requestGalleryForTaskNote,
            onRemovePhotoClick = viewModel::removeTaskPhoto,
            onSave = viewModel::saveTask
        )
    }

    if (showNotifRationale) {
        PermissionRationaleDialog(
            title = "Permiso de notificaciones",
            message = if (isNotifPermanentlyDenied) {
                "Las notificaciones están desactivadas permanentemente. Actívalas en Ajustes de la aplicación para recibir recordatorios de exámenes y tareas."
            } else {
                "UPIGo usa notificaciones para avisarte antes de cada examen o entrega."
            },
            isPermanentlyDenied = isNotifPermanentlyDenied,
            onRequestPermission = {
                showNotifRationale = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onOpenSettings = {
                showNotifRationale = false
                PermissionUtils.openAppSettings(context)
            },
            onDismiss = { showNotifRationale = false }
        )
    }

    if (showCameraRationale) {
        PermissionRationaleDialog(
            title = "Permiso de cámara",
            message = if (isCameraPermanentlyDenied) {
                "El permiso de cámara fue rechazado permanentemente. Habilítalo en Ajustes para adjuntar fotos de apuntes."
            } else {
                "Necesitamos permiso de cámara para tomar fotografías de tus apuntes."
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
            onDismiss = { showCameraRationale = false }
        )
    }

    if (showMediaRationale) {
        PermissionRationaleDialog(
            title = "Permiso de imágenes y galería",
            message = if (isMediaPermanentlyDenied) {
                "El permiso de acceso a imágenes fue rechazado permanentemente. Habilítalo en Ajustes para adjuntar fotos de tus apuntes."
            } else {
                "Necesitamos permiso de acceso a imágenes para adjuntar fotografías de tus apuntes desde la galería."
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
            onDismiss = { showMediaRationale = false }
        )
    }

    if (showCameraDialog) {
        CameraCaptureDialog(
            cameraCaptureHelper = cameraCaptureHelper,
            filePrefix = "task_note",
            initialLensFacing = CameraSelector.LENS_FACING_BACK,
            onPhotoCaptured = { localPath ->
                showCameraDialog = false
                viewModel.onTaskCameraPhotoCaptured(localPath)
            },
            onError = { message ->
                showCameraDialog = false
                coroutineScope.launch { snackbarHostState.showSnackbar(message) }
            },
            onDismiss = { showCameraDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AgendaCalendarCard(
    content: AgendaContent,
    monthFormatter: DateTimeFormatter,
    onToggleWeekly: (Boolean) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSelectDay: (Long) -> Unit
) {
    val selectedDate = LocalDate.ofEpochDay(content.selectedEpochDay)
    val weekdayHeaders = listOf("L", "M", "X", "J", "V", "S", "D")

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
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !content.isWeeklyCalendar,
                    onClick = { onToggleWeekly(false) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text("Mensual")
                }
                SegmentedButton(
                    selected = content.isWeeklyCalendar,
                    onClick = { onToggleWeekly(true) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text("Semanal")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onPrev,
                    modifier = Modifier.defaultMinSize(
                        minWidth = UpigoSpacing.minTouchTarget,
                        minHeight = UpigoSpacing.minTouchTarget
                    )
                ) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Anterior")
                }
                Text(
                    text = content.displayedMonth.format(monthFormatter)
                        .replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.titleMedium
                )
                IconButton(
                    onClick = onNext,
                    modifier = Modifier.defaultMinSize(
                        minWidth = UpigoSpacing.minTouchTarget,
                        minHeight = UpigoSpacing.minTouchTarget
                    )
                ) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Siguiente")
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                weekdayHeaders.forEach { header ->
                    Text(
                        text = header,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }

            val dayCells: List<LocalDate?> = remember(
                content.displayedMonth,
                content.selectedEpochDay,
                content.isWeeklyCalendar
            ) {
                if (content.isWeeklyCalendar) {
                    val monday = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    (0L..6L).map { monday.plusDays(it) }
                } else {
                    val firstDay = content.displayedMonth.atDay(1)
                    val leadingEmpty = firstDay.dayOfWeek.value - 1
                    val daysInMonth = content.displayedMonth.lengthOfMonth()
                    buildList {
                        repeat(leadingEmpty) { add(null) }
                        for (day in 1..daysInMonth) {
                            add(content.displayedMonth.atDay(day))
                        }
                        while (size % 7 != 0) add(null)
                    }
                }
            }

            dayCells.chunked(7).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { date ->
                        if (date == null) {
                            Spacer(modifier = Modifier.weight(1f).height(UpigoSpacing.minTouchTarget))
                        } else {
                            val epoch = date.toEpochDay()
                            val isSelected = epoch == content.selectedEpochDay
                            val hasExam = epoch in content.examMarkerDays
                            val hasTask = epoch in content.taskMarkerDays

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                                    .clip(MaterialTheme.shapes.small)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceContainerLow
                                    )
                                    .clickable { onSelectDay(epoch) }
                                    .padding(vertical = UpigoSpacing.xs),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = date.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.height(6.dp)
                                ) {
                                    if (hasExam) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.error
                                                )
                                        )
                                    }
                                    if (hasTask) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.tertiary
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamItemCard(
    exam: Exam,
    dateFormatter: DateTimeFormatter,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.xs),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Event,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = exam.subjectName,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }

            val dateText = LocalDate.ofEpochDay(exam.examDateEpochDay).format(dateFormatter)
            val timeText = ReminderTimeCalculator.formatMinutesAsTime(exam.examTimeMinutes)
            val classroomText = if (exam.classroom.isNotBlank()) " • Salón ${exam.classroom}" else ""
            Text(
                text = "$dateText • $timeText hrs$classroomText",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (exam.topics.isNotBlank()) {
                Text(
                    text = "Temas: ${exam.topics}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.defaultMinSize(
                        minWidth = UpigoSpacing.minTouchTarget,
                        minHeight = UpigoSpacing.minTouchTarget
                    )
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Editar examen")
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
                        contentDescription = "Eliminar examen",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskItemCard(
    task: StudyTask,
    dateFormatter: DateTimeFormatter,
    onToggleCompleted: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val thumb by rememberLocalImageBitmap(task.notePhotoLocalPath)
    val semantic = MaterialTheme.semanticColors
    val (priorityLabel, priorityBg, priorityText) = when (task.priority) {
        TaskPriority.HIGH -> Triple(
            "Alta",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        TaskPriority.MEDIUM -> Triple(
            "Media",
            semantic.warningAmberContainer,
            semantic.onWarningAmberContainer
        )
        TaskPriority.LOW -> Triple(
            "Baja",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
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
            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.xs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.xs)
            ) {
                Checkbox(
                    checked = task.isCompleted,
                    onCheckedChange = onToggleCompleted,
                    modifier = Modifier.defaultMinSize(
                        minWidth = UpigoSpacing.minTouchTarget,
                        minHeight = UpigoSpacing.minTouchTarget
                    )
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleSmall,
                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null
                    )
                    Text(
                        text = task.subjectName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
            ) {
                Surface(color = priorityBg, shape = MaterialTheme.shapes.extraSmall) {
                    Text(
                        text = "Prioridad $priorityLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = priorityText,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                val dateText = LocalDate.ofEpochDay(task.dueDateEpochDay).format(dateFormatter)
                val timeText = ReminderTimeCalculator.formatMinutesAsTime(task.dueTimeMinutes)
                Text(
                    text = "$dateText • $timeText hrs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (task.description.isNotBlank()) {
                Text(
                    text = task.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (thumb != null) {
                Image(
                    bitmap = thumb!!,
                    contentDescription = "Foto de apuntes",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(MaterialTheme.shapes.small)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.defaultMinSize(
                        minWidth = UpigoSpacing.minTouchTarget,
                        minHeight = UpigoSpacing.minTouchTarget
                    )
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Editar tarea")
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
                        contentDescription = "Eliminar tarea",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExamFormBottomSheet(
    formState: ExamFormState,
    availableSubjects: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onSubjectChanged: (String, String?) -> Unit,
    onDateChanged: (Long) -> Unit,
    onTimeChanged: (Int) -> Unit,
    onClassroomChanged: (String) -> Unit,
    onTopicsChanged: (String) -> Unit,
    onReminderToggle: (Boolean) -> Unit,
    onSave: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = UpigoSpacing.xl, vertical = UpigoSpacing.md),
            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.md)
        ) {
            Text(
                text = if (formState.editingId == null) "Nuevo examen" else "Editar examen",
                style = MaterialTheme.typography.titleLarge
            )

            if (availableSubjects.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                ) {
                    availableSubjects.forEach { (scheduleId, name) ->
                        FilterChip(
                            selected = formState.subjectName == name,
                            onClick = { onSubjectChanged(name, scheduleId) },
                            label = { Text(name) },
                            modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = formState.subjectName,
                onValueChange = { onSubjectChanged(it, null) },
                label = { Text("Materia *") },
                isError = formState.subjectError != null,
                supportingText = formState.subjectError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Text(LocalDate.ofEpochDay(formState.examDateEpochDay).toString())
                }
                OutlinedButton(
                    onClick = { showTimePicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Text(ReminderTimeCalculator.formatMinutesAsTime(formState.examTimeMinutes))
                }
            }

            OutlinedTextField(
                value = formState.classroom,
                onValueChange = onClassroomChanged,
                label = { Text("Salón (opcional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = formState.topics,
                onValueChange = onTopicsChanged,
                label = { Text("Temas o notas") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Programar recordatorio", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = formState.reminderEnabled,
                    onCheckedChange = onReminderToggle
                )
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

    if (showDatePicker) {
        AgendaDatePickerDialog(
            initialEpochDay = formState.examDateEpochDay,
            onDismiss = { showDatePicker = false },
            onConfirm = { epochDay ->
                onDateChanged(epochDay)
                showDatePicker = false
            }
        )
    }

    if (showTimePicker) {
        TimePickerDialogWrapper(
            initialMinutes = formState.examTimeMinutes,
            title = "Hora del examen",
            onDismiss = { showTimePicker = false },
            onConfirm = { minutes ->
                onTimeChanged(minutes)
                showTimePicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskFormBottomSheet(
    formState: TaskFormState,
    availableSubjects: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onTitleChanged: (String) -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onSubjectChanged: (String, String?) -> Unit,
    onDateChanged: (Long) -> Unit,
    onTimeChanged: (Int) -> Unit,
    onPriorityChanged: (TaskPriority) -> Unit,
    onReminderToggle: (Boolean) -> Unit,
    onTakePhotoClick: () -> Unit,
    onPickGalleryClick: () -> Unit,
    onRemovePhotoClick: () -> Unit,
    onSave: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val photoBitmap by rememberLocalImageBitmap(formState.notePhotoLocalPath)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = UpigoSpacing.xl, vertical = UpigoSpacing.md),
            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.md)
        ) {
            Text(
                text = if (formState.editingId == null) "Nueva tarea" else "Editar tarea",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = formState.title,
                onValueChange = onTitleChanged,
                label = { Text("Título *") },
                isError = formState.titleError != null,
                supportingText = formState.titleError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )

            if (availableSubjects.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                ) {
                    availableSubjects.forEach { (scheduleId, name) ->
                        FilterChip(
                            selected = formState.subjectName == name,
                            onClick = { onSubjectChanged(name, scheduleId) },
                            label = { Text(name) },
                            modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = formState.subjectName,
                onValueChange = { onSubjectChanged(it, null) },
                label = { Text("Materia *") },
                isError = formState.subjectError != null,
                supportingText = formState.subjectError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = formState.description,
                onValueChange = onDescriptionChanged,
                label = { Text("Descripción") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Text(LocalDate.ofEpochDay(formState.dueDateEpochDay).toString())
                }
                OutlinedButton(
                    onClick = { showTimePicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Text(ReminderTimeCalculator.formatMinutesAsTime(formState.dueTimeMinutes))
                }
            }

            Text(text = "Prioridad", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
            ) {
                listOf(
                    TaskPriority.LOW to "Baja",
                    TaskPriority.MEDIUM to "Media",
                    TaskPriority.HIGH to "Alta"
                ).forEach { (priority, label) ->
                    FilterChip(
                        selected = formState.priority == priority,
                        onClick = { onPriorityChanged(priority) },
                        label = { Text(label) },
                        modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Programar recordatorio", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = formState.reminderEnabled,
                    onCheckedChange = onReminderToggle
                )
            }

            Text(text = "Foto de apuntes (opcional)", style = MaterialTheme.typography.labelLarge)
            if (formState.isProcessingPhoto) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
            ) {
                OutlinedButton(
                    onClick = onTakePhotoClick,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(UpigoSpacing.xs))
                    Text("Cámara")
                }
                OutlinedButton(
                    onClick = onPickGalleryClick,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(UpigoSpacing.xs))
                    Text("Galería")
                }
            }

            if (photoBitmap != null) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        bitmap = photoBitmap!!,
                        contentDescription = "Foto de apuntes adjunta",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(MaterialTheme.shapes.medium)
                    )
                    IconButton(
                        onClick = onRemovePhotoClick,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(UpigoSpacing.xs)
                            .defaultMinSize(
                                minWidth = UpigoSpacing.minTouchTarget,
                                minHeight = UpigoSpacing.minTouchTarget
                            )
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f), CircleShape)
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Quitar foto")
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
                    enabled = !formState.isSaving && !formState.isProcessingPhoto,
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

    if (showDatePicker) {
        AgendaDatePickerDialog(
            initialEpochDay = formState.dueDateEpochDay,
            onDismiss = { showDatePicker = false },
            onConfirm = { epochDay ->
                onDateChanged(epochDay)
                showDatePicker = false
            }
        )
    }

    if (showTimePicker) {
        TimePickerDialogWrapper(
            initialMinutes = formState.dueTimeMinutes,
            title = "Hora de entrega",
            onDismiss = { showTimePicker = false },
            onConfirm = { minutes ->
                onTimeChanged(minutes)
                showTimePicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AgendaDatePickerDialog(
    initialEpochDay: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val initialMillis = remember(initialEpochDay) {
        LocalDate.ofEpochDay(initialEpochDay).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    val millis = pickerState.selectedDateMillis ?: initialMillis
                    val selectedDay = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    onConfirm(selectedDay)
                },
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
    ) {
        DatePicker(state = pickerState)
    }
}
