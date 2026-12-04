package com.upigo.app.ui.screens.schedule

import android.net.Uri
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upigo.app.data.schedule.ScheduleComprobanteImporter
import com.upigo.app.domain.model.ClassSchedule
import com.upigo.app.domain.repository.ScheduleRepository
import com.upigo.app.domain.usecase.validation.ValidateRequiredFieldUseCase
import com.upigo.app.domain.usecase.validation.ValidateScheduleTimeUseCase
import com.upigo.app.ui.components.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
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
import java.time.LocalDate
import javax.inject.Inject

data class ScheduleContent(
    val selectedDay: Int,
    val isWeeklyView: Boolean,
    val allSchedules: List<ClassSchedule>,
    val displayedSchedules: List<ClassSchedule>
)

data class ScheduleFormState(
    val isOpen: Boolean = false,
    val editingId: String? = null,
    val subjectName: String = "",
    val dayOfWeek: Int = 1,
    val startMinutes: Int = 420,
    val endMinutes: Int = 510,
    val classroom: String = "",
    val building: String = "",
    val professor: String = "",
    val colorHex: Long = DEFAULT_COLOR_HEX,
    val subjectError: String? = null,
    val classroomError: String? = null,
    val timeError: String? = null,
    val isSaving: Boolean = false
) {
    companion object {
        const val DEFAULT_COLOR_HEX = 0xFF6C1D45L
        val COLOR_PALETTE = listOf(
            0xFF6C1D45L,
            0xFF8A2B5BL,
            0xFF1E5F74L,
            0xFF2E7D32L,
            0xFF7D5700L,
            0xFF5E35B1L,
            0xFFC62828L,
            0xFF455A64L
        )
    }
}

@HiltViewModel
class ScheduleViewModel @Inject constructor(
    private val scheduleRepository: ScheduleRepository,
    private val validateRequiredField: ValidateRequiredFieldUseCase,
    private val validateScheduleTime: ValidateScheduleTimeUseCase,
    private val savedStateHandle: SavedStateHandle,
    private val comprobanteImporter: ScheduleComprobanteImporter? = null
) : ViewModel() {

    @VisibleForTesting
    internal constructor(
        scheduleRepository: ScheduleRepository,
        validateRequiredField: ValidateRequiredFieldUseCase,
        validateScheduleTime: ValidateScheduleTimeUseCase,
        savedStateHandle: SavedStateHandle
    ) : this(
        scheduleRepository = scheduleRepository,
        validateRequiredField = validateRequiredField,
        validateScheduleTime = validateScheduleTime,
        savedStateHandle = savedStateHandle,
        comprobanteImporter = null
    )

    private val retryTrigger = MutableStateFlow(0)
    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val defaultDay: Int = LocalDate.now().dayOfWeek.value.let { if (it in 1..6) it else 1 }
    private val selectedDayFlow = savedStateHandle.getStateFlow(KEY_SELECTED_DAY, defaultDay)
    private val isWeeklyViewFlow = savedStateHandle.getStateFlow(KEY_WEEKLY_VIEW, false)

    private val _formState = MutableStateFlow(
        ScheduleFormState(
            isOpen = savedStateHandle.get<Boolean>(KEY_FORM_OPEN) ?: false,
            editingId = savedStateHandle.get<String>(KEY_EDITING_ID),
            subjectName = savedStateHandle.get<String>(KEY_SUBJECT).orEmpty(),
            dayOfWeek = (savedStateHandle.get<Int>(KEY_FORM_DAY) ?: defaultDay).coerceIn(1, 6),
            startMinutes = savedStateHandle.get<Int>(KEY_START_MINUTES) ?: 420,
            endMinutes = savedStateHandle.get<Int>(KEY_END_MINUTES) ?: 510,
            classroom = savedStateHandle.get<String>(KEY_CLASSROOM).orEmpty(),
            building = savedStateHandle.get<String>(KEY_BUILDING).orEmpty(),
            professor = savedStateHandle.get<String>(KEY_PROFESSOR).orEmpty(),
            colorHex = savedStateHandle.get<Long>(KEY_COLOR_HEX) ?: ScheduleFormState.DEFAULT_COLOR_HEX
        )
    )
    val formState: StateFlow<ScheduleFormState> = _formState.asStateFlow()

    private val _feedbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedbackMessages: SharedFlow<String> = _feedbackMessages.asSharedFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<UiState<ScheduleContent>> = retryTrigger
        .flatMapLatest {
            combine(
                scheduleRepository.observeAllSchedules(),
                selectedDayFlow,
                isWeeklyViewFlow
            ) { schedules, selectedDay, isWeeklyView ->
                if (schedules.isEmpty()) {
                    UiState.Empty(
                        title = "Sin clases en tu horario",
                        message = "Registra tus materias con días L-S, salón y horario para organizar tu semana.",
                        ctaLabel = "Agregar clase",
                        onCta = ::openCreateForm
                    )
                } else {
                    val safeDay = selectedDay.coerceIn(1, 6)
                    val sortedAll = schedules.sortedWith(
                        compareBy<ClassSchedule> { it.dayOfWeek }.thenBy { it.startMinutes }
                    )
                    val displayed = if (isWeeklyView) {
                        sortedAll
                    } else {
                        sortedAll.filter { it.dayOfWeek == safeDay }
                    }
                    UiState.Content(
                        ScheduleContent(
                            selectedDay = safeDay,
                            isWeeklyView = isWeeklyView,
                            allSchedules = sortedAll,
                            displayedSchedules = displayed
                        )
                    )
                }
            }.catch { err ->
                emit(
                    UiState.Error(
                        message = err.message ?: "No se pudo cargar el horario.",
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

    fun selectDay(dayOfWeek: Int) {
        val safeDay = dayOfWeek.coerceIn(1, 6)
        savedStateHandle[KEY_SELECTED_DAY] = safeDay
    }

    fun setWeeklyView(weekly: Boolean) {
        savedStateHandle[KEY_WEEKLY_VIEW] = weekly
    }

    fun openCreateForm() {
        val currentDay = savedStateHandle.get<Int>(KEY_SELECTED_DAY)?.coerceIn(1, 6) ?: defaultDay
        savedStateHandle[KEY_FORM_OPEN] = true
        savedStateHandle[KEY_EDITING_ID] = null
        savedStateHandle[KEY_SUBJECT] = ""
        savedStateHandle[KEY_FORM_DAY] = currentDay
        savedStateHandle[KEY_START_MINUTES] = 420
        savedStateHandle[KEY_END_MINUTES] = 510
        savedStateHandle[KEY_CLASSROOM] = ""
        savedStateHandle[KEY_BUILDING] = ""
        savedStateHandle[KEY_PROFESSOR] = ""
        savedStateHandle[KEY_COLOR_HEX] = ScheduleFormState.DEFAULT_COLOR_HEX

        _formState.value = ScheduleFormState(
            isOpen = true,
            dayOfWeek = currentDay
        )
    }

    fun openEditForm(schedule: ClassSchedule) {
        savedStateHandle[KEY_FORM_OPEN] = true
        savedStateHandle[KEY_EDITING_ID] = schedule.id
        savedStateHandle[KEY_SUBJECT] = schedule.subjectName
        savedStateHandle[KEY_FORM_DAY] = schedule.dayOfWeek.coerceIn(1, 6)
        savedStateHandle[KEY_START_MINUTES] = schedule.startMinutes
        savedStateHandle[KEY_END_MINUTES] = schedule.endMinutes
        savedStateHandle[KEY_CLASSROOM] = schedule.classroom
        savedStateHandle[KEY_BUILDING] = schedule.building
        savedStateHandle[KEY_PROFESSOR] = schedule.professor
        savedStateHandle[KEY_COLOR_HEX] = schedule.colorHex

        _formState.value = ScheduleFormState(
            isOpen = true,
            editingId = schedule.id,
            subjectName = schedule.subjectName,
            dayOfWeek = schedule.dayOfWeek.coerceIn(1, 6),
            startMinutes = schedule.startMinutes,
            endMinutes = schedule.endMinutes,
            classroom = schedule.classroom,
            building = schedule.building,
            professor = schedule.professor,
            colorHex = schedule.colorHex
        )
    }

    fun closeForm() {
        savedStateHandle[KEY_FORM_OPEN] = false
        _formState.update { it.copy(isOpen = false, isSaving = false) }
    }

    fun onSubjectChanged(value: String) {
        savedStateHandle[KEY_SUBJECT] = value
        _formState.update { it.copy(subjectName = value, subjectError = null) }
    }

    fun onFormDayChanged(dayOfWeek: Int) {
        val safe = dayOfWeek.coerceIn(1, 6)
        savedStateHandle[KEY_FORM_DAY] = safe
        _formState.update { it.copy(dayOfWeek = safe) }
    }

    fun onStartMinutesChanged(minutes: Int) {
        val clamped = minutes.coerceIn(0, 1439)
        savedStateHandle[KEY_START_MINUTES] = clamped
        _formState.update { it.copy(startMinutes = clamped, timeError = null) }
    }

    fun onEndMinutesChanged(minutes: Int) {
        val clamped = minutes.coerceIn(0, 1440)
        savedStateHandle[KEY_END_MINUTES] = clamped
        _formState.update { it.copy(endMinutes = clamped, timeError = null) }
    }

    fun onClassroomChanged(value: String) {
        savedStateHandle[KEY_CLASSROOM] = value
        _formState.update { it.copy(classroom = value, classroomError = null) }
    }

    fun onBuildingChanged(value: String) {
        savedStateHandle[KEY_BUILDING] = value
        _formState.update { it.copy(building = value) }
    }

    fun onProfessorChanged(value: String) {
        savedStateHandle[KEY_PROFESSOR] = value
        _formState.update { it.copy(professor = value) }
    }

    fun onColorSelected(colorHex: Long) {
        savedStateHandle[KEY_COLOR_HEX] = colorHex
        _formState.update { it.copy(colorHex = colorHex) }
    }

    fun saveSchedule() {
        val form = _formState.value
        if (form.isSaving) return

        val subjectError = validateRequiredField(form.subjectName, "La materia").errorOrNull
        val classroomError = validateRequiredField(form.classroom, "El salón").errorOrNull
        val timeError = validateScheduleTime(form.startMinutes, form.endMinutes).errorOrNull

        if (subjectError != null || classroomError != null || timeError != null) {
            _formState.update {
                it.copy(
                    subjectError = subjectError,
                    classroomError = classroomError,
                    timeError = timeError
                )
            }
            return
        }

        _formState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val schedule = ClassSchedule(
                id = form.editingId.orEmpty(),
                subjectName = form.subjectName.trim(),
                dayOfWeek = form.dayOfWeek.coerceIn(1, 6),
                startMinutes = form.startMinutes,
                endMinutes = form.endMinutes,
                classroom = form.classroom.trim(),
                building = form.building.trim(),
                professor = form.professor.trim(),
                colorHex = form.colorHex
            )

            scheduleRepository.upsertSchedule(schedule).onSuccess {
                savedStateHandle[KEY_FORM_OPEN] = false
                savedStateHandle[KEY_SELECTED_DAY] = schedule.dayOfWeek
                _formState.update { it.copy(isOpen = false, isSaving = false) }
                _feedbackMessages.tryEmit("Clase guardada en el horario")
            }.onFailure { err ->
                _formState.update { it.copy(isSaving = false) }
                _feedbackMessages.tryEmit(err.message ?: "Error al guardar la clase")
            }
        }
    }

    fun deleteSchedule(id: String) {
        viewModelScope.launch {
            scheduleRepository.deleteSchedule(id).onSuccess {
                _feedbackMessages.tryEmit("Clase eliminada")
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.message ?: "No se pudo eliminar la clase")
            }
        }
    }

    fun importComprobanteFromUri(uri: Uri) {
        val importer = comprobanteImporter
        if (importer == null) {
            _feedbackMessages.tryEmit("Importador no disponible en este entorno")
            return
        }
        if (_isImporting.value) return
        _isImporting.value = true
        viewModelScope.launch {
            try {
                importer.importFromUri(uri).onSuccess { summary ->
                    setWeeklyView(true)
                    val msg = buildString {
                        append("Horario importado: ${summary.importedSessionsCount} sesiones ")
                        append("(${summary.distinctSubjectsCount} materias)")
                        if (summary.skippedDuplicatesCount > 0) {
                            append(" • ${summary.skippedDuplicatesCount} ya registradas")
                        }
                    }
                    _feedbackMessages.tryEmit(msg)
                }.onFailure { err ->
                    _feedbackMessages.tryEmit(
                        err.message ?: "No se pudo procesar el comprobante seleccionado"
                    )
                }
            } finally {
                _isImporting.value = false
            }
        }
    }

    companion object {
        const val KEY_SELECTED_DAY = "schedule_selected_day"
        const val KEY_WEEKLY_VIEW = "schedule_weekly_view"
        const val KEY_FORM_OPEN = "schedule_form_open"
        const val KEY_EDITING_ID = "schedule_editing_id"
        const val KEY_SUBJECT = "schedule_subject"
        const val KEY_FORM_DAY = "schedule_form_day"
        const val KEY_START_MINUTES = "schedule_start_minutes"
        const val KEY_END_MINUTES = "schedule_end_minutes"
        const val KEY_CLASSROOM = "schedule_classroom"
        const val KEY_BUILDING = "schedule_building"
        const val KEY_PROFESSOR = "schedule_professor"
        const val KEY_COLOR_HEX = "schedule_color_hex"
    }
}
