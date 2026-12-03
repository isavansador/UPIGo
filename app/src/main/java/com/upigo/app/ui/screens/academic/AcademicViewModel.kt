package com.upigo.app.ui.screens.academic

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upigo.app.domain.model.AcademicRecord
import com.upigo.app.domain.model.AcademicStats
import com.upigo.app.domain.model.SemesterStats
import com.upigo.app.domain.repository.AcademicRepository
import com.upigo.app.domain.usecase.academic.CalculateAcademicStatsUseCase
import com.upigo.app.domain.usecase.validation.ValidateGradeUseCase
import com.upigo.app.domain.usecase.validation.ValidateRequiredFieldUseCase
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AcademicSemesterGroup(
    val stats: SemesterStats,
    val records: List<AcademicRecord>
)

data class AcademicContent(
    val stats: AcademicStats,
    val semesterGroups: List<AcademicSemesterGroup>
)

data class AcademicFormState(
    val isOpen: Boolean = false,
    val editingId: String? = null,
    val subjectName: String = "",
    val semesterText: String = "1",
    val periodLabel: String = "",
    val gradeText: String = "",
    val creditsText: String = "",
    val isInProgress: Boolean = false,
    val subjectError: String? = null,
    val semesterError: String? = null,
    val gradeError: String? = null,
    val creditsError: String? = null,
    val isSaving: Boolean = false
)

@HiltViewModel
class AcademicViewModel @Inject constructor(
    private val academicRepository: AcademicRepository,
    private val calculateAcademicStats: CalculateAcademicStatsUseCase,
    private val validateRequiredField: ValidateRequiredFieldUseCase,
    private val validateGrade: ValidateGradeUseCase,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)

    private val _formState = MutableStateFlow(
        AcademicFormState(
            isOpen = savedStateHandle.get<Boolean>(KEY_FORM_OPEN) ?: false,
            editingId = savedStateHandle.get<String>(KEY_EDITING_ID),
            subjectName = savedStateHandle.get<String>(KEY_SUBJECT_NAME).orEmpty(),
            semesterText = savedStateHandle.get<String>(KEY_SEMESTER_TEXT) ?: "1",
            periodLabel = savedStateHandle.get<String>(KEY_PERIOD_LABEL).orEmpty(),
            gradeText = savedStateHandle.get<String>(KEY_GRADE_TEXT).orEmpty(),
            creditsText = savedStateHandle.get<String>(KEY_CREDITS_TEXT).orEmpty(),
            isInProgress = savedStateHandle.get<Boolean>(KEY_IS_IN_PROGRESS) ?: false
        )
    )
    val formState: StateFlow<AcademicFormState> = _formState.asStateFlow()

    private val _feedbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedbackMessages: SharedFlow<String> = _feedbackMessages.asSharedFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<UiState<AcademicContent>> = retryTrigger
        .flatMapLatest {
            academicRepository.observeRecords()
                .map { records ->
                    if (records.isEmpty()) {
                        UiState.Empty(
                            title = "Historial académico vacío",
                            message = "Registra tus materias cursadas o en curso para calcular tu promedio y gráficas en tiempo real.",
                            ctaLabel = "Agregar materia",
                            onCta = ::openCreateForm
                        )
                    } else {
                        val stats = calculateAcademicStats(records)
                        val recordsBySemester = records
                            .sortedWith(compareBy<AcademicRecord> { it.semester }.thenBy { it.subjectName })
                            .groupBy { it.semester }
                        val groups = stats.semesterStats.map { semStats ->
                            AcademicSemesterGroup(
                                stats = semStats,
                                records = recordsBySemester[semStats.semester].orEmpty()
                            )
                        }
                        UiState.Content(
                            AcademicContent(
                                stats = stats,
                                semesterGroups = groups
                            )
                        )
                    }
                }
                .catch { err ->
                    emit(
                        UiState.Error(
                            message = err.message ?: "No se pudo cargar el historial académico.",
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

    fun openCreateForm() {
        savedStateHandle[KEY_FORM_OPEN] = true
        savedStateHandle[KEY_EDITING_ID] = null
        savedStateHandle[KEY_SUBJECT_NAME] = ""
        savedStateHandle[KEY_SEMESTER_TEXT] = "1"
        savedStateHandle[KEY_PERIOD_LABEL] = ""
        savedStateHandle[KEY_GRADE_TEXT] = ""
        savedStateHandle[KEY_CREDITS_TEXT] = ""
        savedStateHandle[KEY_IS_IN_PROGRESS] = false

        _formState.value = AcademicFormState(isOpen = true)
    }

    fun openEditForm(record: AcademicRecord) {
        val semesterStr = record.semester.toString()
        val gradeStr = record.grade?.toString().orEmpty()
        val creditsStr = record.credits?.toString().orEmpty()

        savedStateHandle[KEY_FORM_OPEN] = true
        savedStateHandle[KEY_EDITING_ID] = record.id
        savedStateHandle[KEY_SUBJECT_NAME] = record.subjectName
        savedStateHandle[KEY_SEMESTER_TEXT] = semesterStr
        savedStateHandle[KEY_PERIOD_LABEL] = record.periodLabel
        savedStateHandle[KEY_GRADE_TEXT] = gradeStr
        savedStateHandle[KEY_CREDITS_TEXT] = creditsStr
        savedStateHandle[KEY_IS_IN_PROGRESS] = record.isInProgress

        _formState.value = AcademicFormState(
            isOpen = true,
            editingId = record.id,
            subjectName = record.subjectName,
            semesterText = semesterStr,
            periodLabel = record.periodLabel,
            gradeText = gradeStr,
            creditsText = creditsStr,
            isInProgress = record.isInProgress
        )
    }

    fun closeForm() {
        savedStateHandle[KEY_FORM_OPEN] = false
        _formState.update { it.copy(isOpen = false, isSaving = false) }
    }

    fun onSubjectNameChanged(value: String) {
        savedStateHandle[KEY_SUBJECT_NAME] = value
        _formState.update { it.copy(subjectName = value, subjectError = null) }
    }

    fun onSemesterChanged(value: String) {
        savedStateHandle[KEY_SEMESTER_TEXT] = value
        _formState.update { it.copy(semesterText = value, semesterError = null) }
    }

    fun onPeriodLabelChanged(value: String) {
        savedStateHandle[KEY_PERIOD_LABEL] = value
        _formState.update { it.copy(periodLabel = value) }
    }

    fun onGradeChanged(value: String) {
        savedStateHandle[KEY_GRADE_TEXT] = value
        _formState.update { it.copy(gradeText = value, gradeError = null) }
    }

    fun onCreditsChanged(value: String) {
        savedStateHandle[KEY_CREDITS_TEXT] = value
        _formState.update { it.copy(creditsText = value, creditsError = null) }
    }

    fun onInProgressChanged(inProgress: Boolean) {
        savedStateHandle[KEY_IS_IN_PROGRESS] = inProgress
        if (inProgress) {
            savedStateHandle[KEY_GRADE_TEXT] = ""
        }
        _formState.update {
            it.copy(
                isInProgress = inProgress,
                gradeText = if (inProgress) "" else it.gradeText,
                gradeError = null
            )
        }
    }

    fun saveRecord() {
        val form = _formState.value
        if (form.isSaving) return

        val subjectError = validateRequiredField(form.subjectName, "La materia").errorOrNull
        val parsedSemester = form.semesterText.trim().toIntOrNull()
        val semesterError = if (parsedSemester == null || parsedSemester !in 1..20) {
            "Ingresa un semestre válido (1 a 20)"
        } else {
            null
        }

        val gradeResult = validateGrade(form.gradeText, form.isInProgress)
        val gradeError = gradeResult.errorOrNull
        val normalizedGrade = gradeResult.parsedGrade?.let { g -> if (g == 0.0) 0.0 else g }

        val trimmedCredits = form.creditsText.trim().replace(',', '.')
        val parsedCredits: Double?
        val creditsError: String?
        if (trimmedCredits.isEmpty()) {
            parsedCredits = null
            creditsError = null
        } else {
            val value = trimmedCredits.toDoubleOrNull()
            if (value == null || !value.isFinite() || value <= 0.0) {
                parsedCredits = null
                creditsError = "Los créditos deben ser mayores a 0"
            } else {
                parsedCredits = value
                creditsError = null
            }
        }

        if (
            subjectError != null ||
            semesterError != null ||
            gradeError != null ||
            creditsError != null
        ) {
            _formState.update {
                it.copy(
                    subjectError = subjectError,
                    semesterError = semesterError,
                    gradeError = gradeError,
                    creditsError = creditsError
                )
            }
            return
        }

        val safeSemester = parsedSemester!!
        val period = form.periodLabel.trim().ifEmpty { "Semestre $safeSemester" }

        _formState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val record = AcademicRecord(
                id = form.editingId.orEmpty(),
                subjectName = form.subjectName.trim(),
                semester = safeSemester,
                periodLabel = period,
                grade = if (form.isInProgress) null else normalizedGrade,
                credits = parsedCredits,
                isInProgress = form.isInProgress
            )
            academicRepository.upsertRecord(record).onSuccess {
                savedStateHandle[KEY_FORM_OPEN] = false
                _formState.update { it.copy(isOpen = false, isSaving = false) }
                _feedbackMessages.tryEmit("Materia guardada en tu historial")
            }.onFailure { err ->
                _formState.update { it.copy(isSaving = false) }
                _feedbackMessages.tryEmit(err.message ?: "No se pudo guardar la materia")
            }
        }
    }

    fun deleteRecord(id: String) {
        viewModelScope.launch {
            academicRepository.deleteRecord(id).onSuccess {
                _feedbackMessages.tryEmit("Materia eliminada del historial")
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.message ?: "No se pudo eliminar la materia")
            }
        }
    }

    companion object {
        const val KEY_FORM_OPEN = "academic_form_open"
        const val KEY_EDITING_ID = "academic_editing_id"
        const val KEY_SUBJECT_NAME = "academic_subject_name"
        const val KEY_SEMESTER_TEXT = "academic_semester_text"
        const val KEY_PERIOD_LABEL = "academic_period_label"
        const val KEY_GRADE_TEXT = "academic_grade_text"
        const val KEY_CREDITS_TEXT = "academic_credits_text"
        const val KEY_IS_IN_PROGRESS = "academic_is_in_progress"
    }
}
