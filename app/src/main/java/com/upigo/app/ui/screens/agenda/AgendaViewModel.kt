package com.upigo.app.ui.screens.agenda

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upigo.app.core.hardware.ImageCompressor
import com.upigo.app.domain.model.Exam
import com.upigo.app.domain.model.StudyTask
import com.upigo.app.domain.model.TaskPriority
import com.upigo.app.domain.repository.AgendaRepository
import com.upigo.app.domain.repository.ScheduleRepository
import com.upigo.app.domain.usecase.validation.ValidateRequiredFieldUseCase
import com.upigo.app.ui.components.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class AgendaContent(
    val selectedEpochDay: Long,
    val displayedMonth: YearMonth,
    val isWeeklyCalendar: Boolean,
    val activeTab: Int,
    val examMarkerDays: Set<Long>,
    val taskMarkerDays: Set<Long>,
    val examsForSelectedDate: List<Exam>,
    val tasksForSelectedDate: List<StudyTask>,
    val allExams: List<Exam>,
    val allTasks: List<StudyTask>,
    val availableSubjects: List<Pair<String, String>>
)

data class ExamFormState(
    val isOpen: Boolean = false,
    val editingId: String? = null,
    val subjectName: String = "",
    val scheduleId: String? = null,
    val examDateEpochDay: Long = LocalDate.now().toEpochDay(),
    val examTimeMinutes: Int = 540,
    val classroom: String = "",
    val topics: String = "",
    val reminderEnabled: Boolean = true,
    val subjectError: String? = null,
    val timeError: String? = null,
    val isSaving: Boolean = false
)

data class TaskFormState(
    val isOpen: Boolean = false,
    val editingId: String? = null,
    val title: String = "",
    val description: String = "",
    val subjectName: String = "",
    val scheduleId: String? = null,
    val dueDateEpochDay: Long = LocalDate.now().toEpochDay(),
    val dueTimeMinutes: Int = 1439,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val isCompleted: Boolean = false,
    val notePhotoLocalPath: String? = null,
    val notePhotoRemoteUrl: String? = null,
    val reminderEnabled: Boolean = true,
    val titleError: String? = null,
    val subjectError: String? = null,
    val isProcessingPhoto: Boolean = false,
    val isSaving: Boolean = false
)

@HiltViewModel
class AgendaViewModel @Inject constructor(
    private val agendaRepository: AgendaRepository,
    private val scheduleRepository: ScheduleRepository,
    private val validateRequiredField: ValidateRequiredFieldUseCase,
    private val imageCompressor: ImageCompressor,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)
    private val todayEpochDay: Long = LocalDate.now().toEpochDay()
    private val currentYearMonthString: String = YearMonth.now().toString()

    private val selectedEpochDayFlow = savedStateHandle.getStateFlow(KEY_SELECTED_EPOCH_DAY, todayEpochDay)
    private val displayedMonthFlow = savedStateHandle.getStateFlow(KEY_DISPLAYED_MONTH, currentYearMonthString)
    private val isWeeklyCalendarFlow = savedStateHandle.getStateFlow(KEY_WEEKLY_CALENDAR, false)
    private val activeTabFlow = savedStateHandle.getStateFlow(KEY_ACTIVE_TAB, 0)

    private val _examFormState = MutableStateFlow(
        ExamFormState(
            isOpen = savedStateHandle.get<Boolean>(KEY_EXAM_FORM_OPEN) ?: false,
            editingId = savedStateHandle.get<String>(KEY_EXAM_ID),
            subjectName = savedStateHandle.get<String>(KEY_EXAM_SUBJECT).orEmpty(),
            scheduleId = savedStateHandle.get<String>(KEY_EXAM_SCHEDULE_ID),
            examDateEpochDay = savedStateHandle.get<Long>(KEY_EXAM_DATE_DAY) ?: todayEpochDay,
            examTimeMinutes = savedStateHandle.get<Int>(KEY_EXAM_TIME_MIN) ?: 540,
            classroom = savedStateHandle.get<String>(KEY_EXAM_CLASSROOM).orEmpty(),
            topics = savedStateHandle.get<String>(KEY_EXAM_TOPICS).orEmpty(),
            reminderEnabled = savedStateHandle.get<Boolean>(KEY_EXAM_REMINDER_ENABLED) ?: true
        )
    )
    val examFormState: StateFlow<ExamFormState> = _examFormState.asStateFlow()

    private val _taskFormState = MutableStateFlow(
        TaskFormState(
            isOpen = savedStateHandle.get<Boolean>(KEY_TASK_FORM_OPEN) ?: false,
            editingId = savedStateHandle.get<String>(KEY_TASK_ID),
            title = savedStateHandle.get<String>(KEY_TASK_TITLE).orEmpty(),
            description = savedStateHandle.get<String>(KEY_TASK_DESC).orEmpty(),
            subjectName = savedStateHandle.get<String>(KEY_TASK_SUBJECT).orEmpty(),
            scheduleId = savedStateHandle.get<String>(KEY_TASK_SCHEDULE_ID),
            dueDateEpochDay = savedStateHandle.get<Long>(KEY_TASK_DATE_DAY) ?: todayEpochDay,
            dueTimeMinutes = savedStateHandle.get<Int>(KEY_TASK_TIME_MIN) ?: 1439,
            priority = savedStateHandle.get<String>(KEY_TASK_PRIORITY)
                ?.let { raw -> enumValues<TaskPriority>().firstOrNull { it.name == raw } }
                ?: TaskPriority.MEDIUM,
            isCompleted = savedStateHandle.get<Boolean>(KEY_TASK_COMPLETED) ?: false,
            notePhotoLocalPath = savedStateHandle.get<String>(KEY_TASK_PHOTO_LOCAL),
            notePhotoRemoteUrl = savedStateHandle.get<String>(KEY_TASK_PHOTO_REMOTE),
            reminderEnabled = savedStateHandle.get<Boolean>(KEY_TASK_REMINDER_ENABLED) ?: true
        )
    )
    val taskFormState: StateFlow<TaskFormState> = _taskFormState.asStateFlow()

    private val _feedbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedbackMessages: SharedFlow<String> = _feedbackMessages.asSharedFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<UiState<AgendaContent>> = retryTrigger
        .flatMapLatest {
            val dataFlow = combine(
                agendaRepository.observeExams(),
                agendaRepository.observeTasks(),
                scheduleRepository.observeAllSchedules()
            ) { exams, tasks, schedules ->
                Triple(exams, tasks, schedules)
            }
            val filterFlow = combine(
                selectedEpochDayFlow,
                displayedMonthFlow,
                isWeeklyCalendarFlow,
                activeTabFlow
            ) { selectedDay, monthRaw, isWeekly, tab ->
                CalendarFilters(
                    selectedDay = selectedDay,
                    month = runCatching { YearMonth.parse(monthRaw) }.getOrElse { YearMonth.now() },
                    isWeekly = isWeekly,
                    activeTab = tab
                )
            }

            combine(dataFlow, filterFlow) { (exams, tasks, schedules), filters ->
                if (exams.isEmpty() && tasks.isEmpty()) {
                    UiState.Empty(
                        title = "Agenda académica vacía",
                        message = "Programa tus próximos exámenes y tareas con recordatorios locales.",
                        ctaLabel = "Nueva tarea",
                        onCta = ::openCreateTaskForm
                    )
                } else {
                    val sortedExams = exams.sortedWith(
                        compareBy<Exam> { it.examDateEpochDay }.thenBy { it.examTimeMinutes }
                    )
                    val sortedTasks = tasks.sortedWith(
                        compareBy<StudyTask> { it.isCompleted }
                            .thenByDescending { it.priority.ordinal }
                            .thenBy { it.dueDateEpochDay }
                            .thenBy { it.dueTimeMinutes }
                    )
                    val availableSubjects = schedules
                        .distinctBy { it.subjectName.trim().lowercase() }
                        .map { it.id to it.subjectName }

                    UiState.Content(
                        AgendaContent(
                            selectedEpochDay = filters.selectedDay,
                            displayedMonth = filters.month,
                            isWeeklyCalendar = filters.isWeekly,
                            activeTab = filters.activeTab,
                            examMarkerDays = sortedExams.map { it.examDateEpochDay }.toSet(),
                            taskMarkerDays = sortedTasks.filter { !it.isCompleted }.map { it.dueDateEpochDay }.toSet(),
                            examsForSelectedDate = sortedExams.filter { it.examDateEpochDay == filters.selectedDay },
                            tasksForSelectedDate = sortedTasks.filter { it.dueDateEpochDay == filters.selectedDay },
                            allExams = sortedExams,
                            allTasks = sortedTasks,
                            availableSubjects = availableSubjects
                        )
                    )
                }
            }.catch { err ->
                emit(
                    UiState.Error(
                        message = err.message ?: "No se pudo cargar la agenda.",
                        onRetry = ::retry
                    )
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UiState.Loading
        )

    fun retry() {
        retryTrigger.value += 1
    }

    fun selectDate(epochDay: Long) {
        savedStateHandle[KEY_SELECTED_EPOCH_DAY] = epochDay
        val date = LocalDate.ofEpochDay(epochDay)
        savedStateHandle[KEY_DISPLAYED_MONTH] = YearMonth.from(date).toString()
    }

    fun changeMonth(deltaMonths: Long) {
        val current = runCatching {
            YearMonth.parse(savedStateHandle.get<String>(KEY_DISPLAYED_MONTH) ?: currentYearMonthString)
        }.getOrElse { YearMonth.now() }
        savedStateHandle[KEY_DISPLAYED_MONTH] = current.plusMonths(deltaMonths).toString()
    }

    fun shiftWeek(deltaWeeks: Long) {
        val currentDay = savedStateHandle.get<Long>(KEY_SELECTED_EPOCH_DAY) ?: todayEpochDay
        val nextDay = currentDay + deltaWeeks * 7L
        selectDate(nextDay)
    }

    fun setWeeklyCalendar(weekly: Boolean) {
        savedStateHandle[KEY_WEEKLY_CALENDAR] = weekly
    }

    fun setActiveTab(tab: Int) {
        savedStateHandle[KEY_ACTIVE_TAB] = tab.coerceIn(0, 2)
    }

    // Exam form
    fun openCreateExamForm() {
        val day = savedStateHandle.get<Long>(KEY_SELECTED_EPOCH_DAY) ?: todayEpochDay
        savedStateHandle[KEY_EXAM_FORM_OPEN] = true
        savedStateHandle[KEY_EXAM_ID] = null
        savedStateHandle[KEY_EXAM_SUBJECT] = ""
        savedStateHandle[KEY_EXAM_SCHEDULE_ID] = null
        savedStateHandle[KEY_EXAM_DATE_DAY] = day
        savedStateHandle[KEY_EXAM_TIME_MIN] = 540
        savedStateHandle[KEY_EXAM_CLASSROOM] = ""
        savedStateHandle[KEY_EXAM_TOPICS] = ""
        savedStateHandle[KEY_EXAM_REMINDER_ENABLED] = true

        _examFormState.value = ExamFormState(isOpen = true, examDateEpochDay = day)
    }

    fun openEditExamForm(exam: Exam) {
        val reminderOn = exam.reminderScheduledAt == null || exam.reminderScheduledAt > 0L
        savedStateHandle[KEY_EXAM_FORM_OPEN] = true
        savedStateHandle[KEY_EXAM_ID] = exam.id
        savedStateHandle[KEY_EXAM_SUBJECT] = exam.subjectName
        savedStateHandle[KEY_EXAM_SCHEDULE_ID] = exam.scheduleId
        savedStateHandle[KEY_EXAM_DATE_DAY] = exam.examDateEpochDay
        savedStateHandle[KEY_EXAM_TIME_MIN] = exam.examTimeMinutes
        savedStateHandle[KEY_EXAM_CLASSROOM] = exam.classroom
        savedStateHandle[KEY_EXAM_TOPICS] = exam.topics
        savedStateHandle[KEY_EXAM_REMINDER_ENABLED] = reminderOn

        _examFormState.value = ExamFormState(
            isOpen = true,
            editingId = exam.id,
            subjectName = exam.subjectName,
            scheduleId = exam.scheduleId,
            examDateEpochDay = exam.examDateEpochDay,
            examTimeMinutes = exam.examTimeMinutes,
            classroom = exam.classroom,
            topics = exam.topics,
            reminderEnabled = reminderOn
        )
    }

    fun closeExamForm() {
        savedStateHandle[KEY_EXAM_FORM_OPEN] = false
        _examFormState.update { it.copy(isOpen = false, isSaving = false) }
    }

    fun onExamSubjectChanged(value: String, scheduleId: String? = null) {
        savedStateHandle[KEY_EXAM_SUBJECT] = value
        savedStateHandle[KEY_EXAM_SCHEDULE_ID] = scheduleId
        _examFormState.update {
            it.copy(subjectName = value, scheduleId = scheduleId, subjectError = null)
        }
    }

    fun onExamDateChanged(epochDay: Long) {
        savedStateHandle[KEY_EXAM_DATE_DAY] = epochDay
        _examFormState.update { it.copy(examDateEpochDay = epochDay) }
    }

    fun onExamTimeChanged(minutes: Int) {
        savedStateHandle[KEY_EXAM_TIME_MIN] = minutes
        _examFormState.update { it.copy(examTimeMinutes = minutes, timeError = null) }
    }

    fun onExamClassroomChanged(value: String) {
        savedStateHandle[KEY_EXAM_CLASSROOM] = value
        _examFormState.update { it.copy(classroom = value) }
    }

    fun onExamTopicsChanged(value: String) {
        savedStateHandle[KEY_EXAM_TOPICS] = value
        _examFormState.update { it.copy(topics = value) }
    }

    fun onExamReminderEnabledChanged(enabled: Boolean) {
        savedStateHandle[KEY_EXAM_REMINDER_ENABLED] = enabled
        _examFormState.update { it.copy(reminderEnabled = enabled) }
    }

    fun saveExam() {
        val form = _examFormState.value
        if (form.isSaving) return

        val subjectError = validateRequiredField(form.subjectName, "La materia").errorOrNull
        val timeError = if (form.examTimeMinutes !in 0..1439) "Hora inválida" else null

        if (subjectError != null || timeError != null) {
            _examFormState.update { it.copy(subjectError = subjectError, timeError = timeError) }
            return
        }

        _examFormState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val exam = Exam(
                id = form.editingId.orEmpty(),
                subjectName = form.subjectName.trim(),
                scheduleId = form.scheduleId,
                examDateEpochDay = form.examDateEpochDay,
                examTimeMinutes = form.examTimeMinutes,
                classroom = form.classroom.trim(),
                topics = form.topics.trim(),
                reminderScheduledAt = if (form.reminderEnabled) null else 0L
            )
            agendaRepository.upsertExam(exam).onSuccess {
                savedStateHandle[KEY_EXAM_FORM_OPEN] = false
                selectDate(exam.examDateEpochDay)
                _examFormState.update { it.copy(isOpen = false, isSaving = false) }
                _feedbackMessages.tryEmit("Examen guardado en tu agenda")
            }.onFailure { err ->
                _examFormState.update { it.copy(isSaving = false) }
                _feedbackMessages.tryEmit(err.message ?: "No se pudo guardar el examen")
            }
        }
    }

    fun deleteExam(examId: String) {
        viewModelScope.launch {
            agendaRepository.deleteExam(examId).onSuccess {
                _feedbackMessages.tryEmit("Examen eliminado")
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.message ?: "No se pudo eliminar el examen")
            }
        }
    }

    // Task form
    fun openCreateTaskForm() {
        val day = savedStateHandle.get<Long>(KEY_SELECTED_EPOCH_DAY) ?: todayEpochDay
        savedStateHandle[KEY_TASK_FORM_OPEN] = true
        savedStateHandle[KEY_TASK_ID] = null
        savedStateHandle[KEY_TASK_TITLE] = ""
        savedStateHandle[KEY_TASK_DESC] = ""
        savedStateHandle[KEY_TASK_SUBJECT] = ""
        savedStateHandle[KEY_TASK_SCHEDULE_ID] = null
        savedStateHandle[KEY_TASK_DATE_DAY] = day
        savedStateHandle[KEY_TASK_TIME_MIN] = 1439
        savedStateHandle[KEY_TASK_PRIORITY] = TaskPriority.MEDIUM.name
        savedStateHandle[KEY_TASK_COMPLETED] = false
        savedStateHandle[KEY_TASK_PHOTO_LOCAL] = null
        savedStateHandle[KEY_TASK_PHOTO_REMOTE] = null
        savedStateHandle[KEY_TASK_REMINDER_ENABLED] = true

        _taskFormState.value = TaskFormState(isOpen = true, dueDateEpochDay = day)
    }

    fun openEditTaskForm(task: StudyTask) {
        val reminderOn = task.reminderScheduledAt == null || task.reminderScheduledAt > 0L
        savedStateHandle[KEY_TASK_FORM_OPEN] = true
        savedStateHandle[KEY_TASK_ID] = task.id
        savedStateHandle[KEY_TASK_TITLE] = task.title
        savedStateHandle[KEY_TASK_DESC] = task.description
        savedStateHandle[KEY_TASK_SUBJECT] = task.subjectName
        savedStateHandle[KEY_TASK_SCHEDULE_ID] = task.scheduleId
        savedStateHandle[KEY_TASK_DATE_DAY] = task.dueDateEpochDay
        savedStateHandle[KEY_TASK_TIME_MIN] = task.dueTimeMinutes
        savedStateHandle[KEY_TASK_PRIORITY] = task.priority.name
        savedStateHandle[KEY_TASK_COMPLETED] = task.isCompleted
        savedStateHandle[KEY_TASK_PHOTO_LOCAL] = task.notePhotoLocalPath
        savedStateHandle[KEY_TASK_PHOTO_REMOTE] = task.notePhotoRemoteUrl
        savedStateHandle[KEY_TASK_REMINDER_ENABLED] = reminderOn

        _taskFormState.value = TaskFormState(
            isOpen = true,
            editingId = task.id,
            title = task.title,
            description = task.description,
            subjectName = task.subjectName,
            scheduleId = task.scheduleId,
            dueDateEpochDay = task.dueDateEpochDay,
            dueTimeMinutes = task.dueTimeMinutes,
            priority = task.priority,
            isCompleted = task.isCompleted,
            notePhotoLocalPath = task.notePhotoLocalPath,
            notePhotoRemoteUrl = task.notePhotoRemoteUrl,
            reminderEnabled = reminderOn
        )
    }

    fun closeTaskForm() {
        savedStateHandle[KEY_TASK_FORM_OPEN] = false
        _taskFormState.update { it.copy(isOpen = false, isSaving = false, isProcessingPhoto = false) }
    }

    fun onTaskTitleChanged(value: String) {
        savedStateHandle[KEY_TASK_TITLE] = value
        _taskFormState.update { it.copy(title = value, titleError = null) }
    }

    fun onTaskDescriptionChanged(value: String) {
        savedStateHandle[KEY_TASK_DESC] = value
        _taskFormState.update { it.copy(description = value) }
    }

    fun onTaskSubjectChanged(value: String, scheduleId: String? = null) {
        savedStateHandle[KEY_TASK_SUBJECT] = value
        savedStateHandle[KEY_TASK_SCHEDULE_ID] = scheduleId
        _taskFormState.update {
            it.copy(subjectName = value, scheduleId = scheduleId, subjectError = null)
        }
    }

    fun onTaskDateChanged(epochDay: Long) {
        savedStateHandle[KEY_TASK_DATE_DAY] = epochDay
        _taskFormState.update { it.copy(dueDateEpochDay = epochDay) }
    }

    fun onTaskTimeChanged(minutes: Int) {
        val clamped = minutes.coerceIn(0, 1439)
        savedStateHandle[KEY_TASK_TIME_MIN] = clamped
        _taskFormState.update { it.copy(dueTimeMinutes = clamped) }
    }

    fun onTaskPriorityChanged(priority: TaskPriority) {
        savedStateHandle[KEY_TASK_PRIORITY] = priority.name
        _taskFormState.update { it.copy(priority = priority) }
    }

    fun onTaskReminderEnabledChanged(enabled: Boolean) {
        savedStateHandle[KEY_TASK_REMINDER_ENABLED] = enabled
        _taskFormState.update { it.copy(reminderEnabled = enabled) }
    }

    fun onTaskCameraPhotoCaptured(localPath: String) {
        val previousPath = _taskFormState.value.notePhotoLocalPath
        savedStateHandle[KEY_TASK_PHOTO_LOCAL] = localPath
        savedStateHandle[KEY_TASK_PHOTO_REMOTE] = null
        _taskFormState.update {
            it.copy(notePhotoLocalPath = localPath, notePhotoRemoteUrl = null)
        }
        if (!previousPath.isNullOrBlank() && previousPath != localPath) {
            viewModelScope.launch(Dispatchers.IO) {
                imageCompressor.deleteOwnedMediaFile(previousPath)
            }
        }
    }

    fun onTaskGalleryImageSelected(uri: Uri) {
        if (_taskFormState.value.isProcessingPhoto) return
        _taskFormState.update { it.copy(isProcessingPhoto = true) }
        viewModelScope.launch {
            try {
                imageCompressor.compressToLocalFile(uri, "task_note")
                    .onSuccess { localPath ->
                        onTaskCameraPhotoCaptured(localPath)
                    }
                    .onFailure { err ->
                        _feedbackMessages.tryEmit(
                            err.message ?: "No se pudo comprimir la foto de apuntes."
                        )
                    }
            } finally {
                _taskFormState.update { it.copy(isProcessingPhoto = false) }
            }
        }
    }

    fun removeTaskPhoto() {
        val previousPath = _taskFormState.value.notePhotoLocalPath
        savedStateHandle[KEY_TASK_PHOTO_LOCAL] = null
        savedStateHandle[KEY_TASK_PHOTO_REMOTE] = null
        _taskFormState.update {
            it.copy(notePhotoLocalPath = null, notePhotoRemoteUrl = null)
        }
        if (!previousPath.isNullOrBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                imageCompressor.deleteOwnedMediaFile(previousPath)
            }
        }
    }

    fun saveTask() {
        val form = _taskFormState.value
        if (form.isSaving) return

        val titleError = validateRequiredField(form.title, "El título").errorOrNull
        val subjectError = validateRequiredField(form.subjectName, "La materia").errorOrNull

        if (titleError != null || subjectError != null) {
            _taskFormState.update { it.copy(titleError = titleError, subjectError = subjectError) }
            return
        }

        _taskFormState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val task = StudyTask(
                id = form.editingId.orEmpty(),
                title = form.title.trim(),
                description = form.description.trim(),
                subjectName = form.subjectName.trim(),
                scheduleId = form.scheduleId,
                dueDateEpochDay = form.dueDateEpochDay,
                dueTimeMinutes = form.dueTimeMinutes,
                priority = form.priority,
                isCompleted = form.isCompleted,
                notePhotoLocalPath = form.notePhotoLocalPath,
                notePhotoRemoteUrl = form.notePhotoRemoteUrl,
                reminderScheduledAt = if (form.reminderEnabled) null else 0L
            )
            agendaRepository.upsertTask(task).onSuccess {
                savedStateHandle[KEY_TASK_FORM_OPEN] = false
                selectDate(task.dueDateEpochDay)
                _taskFormState.update { it.copy(isOpen = false, isSaving = false) }
                _feedbackMessages.tryEmit("Tarea guardada")
            }.onFailure { err ->
                _taskFormState.update { it.copy(isSaving = false) }
                _feedbackMessages.tryEmit(err.message ?: "No se pudo guardar la tarea")
            }
        }
    }

    fun toggleTaskCompleted(taskId: String, completed: Boolean) {
        viewModelScope.launch {
            agendaRepository.toggleTaskCompleted(taskId, completed).onFailure { err ->
                _feedbackMessages.tryEmit(err.message ?: "No se pudo actualizar la tarea")
            }
        }
    }

    fun deleteTask(task: StudyTask) {
        viewModelScope.launch {
            agendaRepository.deleteTask(task.id).onSuccess {
                val photoPath = task.notePhotoLocalPath
                if (!photoPath.isNullOrBlank()) {
                    withContext(Dispatchers.IO) {
                        imageCompressor.deleteOwnedMediaFile(photoPath)
                    }
                }
                _feedbackMessages.tryEmit("Tarea eliminada")
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.message ?: "No se pudo eliminar la tarea")
            }
        }
    }

    private data class CalendarFilters(
        val selectedDay: Long,
        val month: YearMonth,
        val isWeekly: Boolean,
        val activeTab: Int
    )

    companion object {
        const val KEY_SELECTED_EPOCH_DAY = "agenda_selected_epoch_day"
        const val KEY_DISPLAYED_MONTH = "agenda_displayed_month"
        const val KEY_WEEKLY_CALENDAR = "agenda_weekly_calendar"
        const val KEY_ACTIVE_TAB = "agenda_active_tab"

        const val KEY_EXAM_FORM_OPEN = "agenda_exam_form_open"
        const val KEY_EXAM_ID = "agenda_exam_id"
        const val KEY_EXAM_SUBJECT = "agenda_exam_subject"
        const val KEY_EXAM_SCHEDULE_ID = "agenda_exam_schedule_id"
        const val KEY_EXAM_DATE_DAY = "agenda_exam_date_day"
        const val KEY_EXAM_TIME_MIN = "agenda_exam_time_min"
        const val KEY_EXAM_CLASSROOM = "agenda_exam_classroom"
        const val KEY_EXAM_TOPICS = "agenda_exam_topics"
        const val KEY_EXAM_REMINDER_ENABLED = "agenda_exam_reminder_enabled"

        const val KEY_TASK_FORM_OPEN = "agenda_task_form_open"
        const val KEY_TASK_ID = "agenda_task_id"
        const val KEY_TASK_TITLE = "agenda_task_title"
        const val KEY_TASK_DESC = "agenda_task_desc"
        const val KEY_TASK_SUBJECT = "agenda_task_subject"
        const val KEY_TASK_SCHEDULE_ID = "agenda_task_schedule_id"
        const val KEY_TASK_DATE_DAY = "agenda_task_date_day"
        const val KEY_TASK_TIME_MIN = "agenda_task_time_min"
        const val KEY_TASK_PRIORITY = "agenda_task_priority"
        const val KEY_TASK_COMPLETED = "agenda_task_completed"
        const val KEY_TASK_PHOTO_LOCAL = "agenda_task_photo_local"
        const val KEY_TASK_PHOTO_REMOTE = "agenda_task_photo_remote"
        const val KEY_TASK_REMINDER_ENABLED = "agenda_task_reminder_enabled"
    }
}
