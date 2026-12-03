package com.upigo.app.ui.screens.dashboard

import androidx.annotation.VisibleForTesting
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upigo.app.domain.model.AcademicStats
import com.upigo.app.domain.model.ClassSchedule
import com.upigo.app.domain.model.Exam
import com.upigo.app.domain.model.StudyTask
import com.upigo.app.domain.model.SyncOutcome
import com.upigo.app.domain.model.SyncSummary
import com.upigo.app.domain.repository.AcademicRepository
import com.upigo.app.domain.repository.AgendaRepository
import com.upigo.app.domain.repository.CredentialRepository
import com.upigo.app.domain.repository.ScheduleRepository
import com.upigo.app.domain.repository.SettingsRepository
import com.upigo.app.domain.usecase.academic.CalculateAcademicStatsUseCase
import com.upigo.app.domain.usecase.sync.TriggerSyncUseCase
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class DashboardHeaderState(
    val studentName: String = "",
    val institution: String = "IPN - UPIICSA",
    val syncSummary: SyncSummary = SyncSummary(
        pendingCount = 0,
        lastSyncTimestamp = 0L,
        isCloudConfigured = false,
        isOnline = false
    ),
    val isSyncing: Boolean = false
)

data class DashboardSummary(
    val todayDayOfWeek: Int,
    val todayClasses: List<ClassSchedule>,
    val upcomingExams: List<Exam>,
    val urgentTasks: List<StudyTask>,
    val academicStats: AcademicStats
)

@HiltViewModel
class DashboardViewModel @VisibleForTesting internal constructor(
    private val credentialRepository: CredentialRepository,
    private val scheduleRepository: ScheduleRepository,
    private val agendaRepository: AgendaRepository,
    private val academicRepository: AcademicRepository,
    private val settingsRepository: SettingsRepository,
    private val calculateAcademicStatsUseCase: CalculateAcademicStatsUseCase,
    private val triggerSyncUseCase: TriggerSyncUseCase,
    private val todayProvider: () -> LocalDate
) : ViewModel() {

    @Inject
    constructor(
        credentialRepository: CredentialRepository,
        scheduleRepository: ScheduleRepository,
        agendaRepository: AgendaRepository,
        academicRepository: AcademicRepository,
        settingsRepository: SettingsRepository,
        calculateAcademicStatsUseCase: CalculateAcademicStatsUseCase,
        triggerSyncUseCase: TriggerSyncUseCase
    ) : this(
        credentialRepository = credentialRepository,
        scheduleRepository = scheduleRepository,
        agendaRepository = agendaRepository,
        academicRepository = academicRepository,
        settingsRepository = settingsRepository,
        calculateAcademicStatsUseCase = calculateAcademicStatsUseCase,
        triggerSyncUseCase = triggerSyncUseCase,
        todayProvider = LocalDate::now
    )

    private val retryTrigger = MutableStateFlow(0)
    private val isSyncingFlow = MutableStateFlow(false)

    private val _feedbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedbackMessages: SharedFlow<String> = _feedbackMessages.asSharedFlow()

    val headerState: StateFlow<DashboardHeaderState> = combine(
        credentialRepository.observeCredential().catch { emit(null) },
        settingsRepository.observeSyncSummary().catch {
            emit(
                SyncSummary(
                    pendingCount = 0,
                    lastSyncTimestamp = 0L,
                    isCloudConfigured = false,
                    isOnline = false
                )
            )
        },
        settingsRepository.observeSettings().catch {
            emit(com.upigo.app.domain.model.UserSettings())
        },
        isSyncingFlow
    ) { credential, syncSummary, settings, isSyncing ->
        DashboardHeaderState(
            studentName = credential?.fullName?.trim().orEmpty(),
            institution = credential?.institution?.takeIf { it.isNotBlank() } ?: settings.institutionName,
            syncSummary = syncSummary,
            isSyncing = isSyncing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DashboardHeaderState()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<UiState<DashboardSummary>> = retryTrigger
        .flatMapLatest {
            val today = todayProvider()
            val dayOfWeek = today.dayOfWeek.value
            val epochDay = today.toEpochDay()

            combine(
                scheduleRepository.observeSchedulesByDay(dayOfWeek),
                agendaRepository.observeUpcomingExams(epochDay),
                agendaRepository.observePendingTasks(),
                academicRepository.observeRecords()
            ) { schedules, exams, tasks, records ->
                val stats = calculateAcademicStatsUseCase(records)
                val sortedClasses = schedules.sortedBy { it.startMinutes }.take(4)
                val sortedExams = exams
                    .sortedWith(compareBy<Exam> { it.examDateEpochDay }.thenBy { it.examTimeMinutes })
                    .take(3)
                val sortedTasks = tasks
                    .sortedWith(
                        compareByDescending<StudyTask> { it.priority.ordinal }
                            .thenBy { it.dueDateEpochDay }
                            .thenBy { it.dueTimeMinutes }
                    )
                    .take(3)

                if (
                    sortedClasses.isEmpty() &&
                    sortedExams.isEmpty() &&
                    sortedTasks.isEmpty() &&
                    stats.totalSubjects == 0
                ) {
                    UiState.Empty(
                        title = "Tu resumen está listo para empezar",
                        message = "Agrega tus clases, exámenes o materias para ver tu avance diario.",
                        ctaLabel = "Ir a Horario"
                    )
                } else {
                    UiState.Content(
                        DashboardSummary(
                            todayDayOfWeek = dayOfWeek,
                            todayClasses = sortedClasses,
                            upcomingExams = sortedExams,
                            urgentTasks = sortedTasks,
                            academicStats = stats
                        )
                    )
                }
            }.catch { err ->
                emit(
                    UiState.Error(
                        message = err.message ?: "No se pudo cargar el resumen académico.",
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

    fun triggerManualSync() {
        if (isSyncingFlow.value) return
        isSyncingFlow.value = true
        viewModelScope.launch {
            try {
                val message = when (val outcome = triggerSyncUseCase()) {
                    is SyncOutcome.Success ->
                        "Sincronizado: ${outcome.pushedCount} enviados, ${outcome.pulledCount} recibidos."
                    is SyncOutcome.LocalOnly ->
                        "Modo Local activo (${outcome.pendingCount} cambios guardados en el dispositivo)."
                    SyncOutcome.Offline ->
                        "Sin conexión. Tus cambios se enviarán al recuperar red."
                    SyncOutcome.AuthRequired ->
                        "Inicia sesión en la nube para sincronizar."
                    is SyncOutcome.Failure ->
                        outcome.message
                }
                _feedbackMessages.tryEmit(message)
            } finally {
                isSyncingFlow.value = false
            }
        }
    }
}
