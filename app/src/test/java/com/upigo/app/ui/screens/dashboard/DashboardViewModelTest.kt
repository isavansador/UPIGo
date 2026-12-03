package com.upigo.app.ui.screens.dashboard

import app.cash.turbine.test
import com.upigo.app.domain.model.AcademicRecord
import com.upigo.app.domain.model.ClassSchedule
import com.upigo.app.domain.model.Exam
import com.upigo.app.domain.model.StudyTask
import com.upigo.app.domain.model.SyncOutcome
import com.upigo.app.domain.model.TaskPriority
import com.upigo.app.domain.usecase.academic.CalculateAcademicStatsUseCase
import com.upigo.app.domain.usecase.sync.TriggerSyncUseCase
import com.upigo.app.testdoubles.FakeAcademicRepository
import com.upigo.app.testdoubles.FakeAgendaRepository
import com.upigo.app.testdoubles.FakeCredentialRepository
import com.upigo.app.testdoubles.FakeScheduleRepository
import com.upigo.app.testdoubles.FakeSettingsRepository
import com.upigo.app.testdoubles.MainDispatcherRule
import com.upigo.app.ui.components.UiState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class DashboardViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val fixedWednesday = LocalDate.of(2026, 3, 4) // dayOfWeek = 3

    @Test
    fun `emits Empty when all sources are empty and Error with retry recovery`() = runTest {
        val scheduleRepo = FakeScheduleRepository()
        val agendaRepo = FakeAgendaRepository()
        val academicRepo = FakeAcademicRepository()
        val settingsRepo = FakeSettingsRepository()
        val vm = DashboardViewModel(
            credentialRepository = FakeCredentialRepository(),
            scheduleRepository = scheduleRepo,
            agendaRepository = agendaRepo,
            academicRepository = academicRepo,
            settingsRepository = settingsRepo,
            calculateAcademicStatsUseCase = CalculateAcademicStatsUseCase(),
            triggerSyncUseCase = TriggerSyncUseCase(settingsRepo),
            todayProvider = { fixedWednesday }
        )

        vm.uiState.test {
            assertTrue(awaitItem() is UiState.Empty)

            scheduleRepo.failFlow = true
            vm.retry()
            assertTrue(awaitItem() is UiState.Error)

            scheduleRepo.failFlow = false
            vm.retry()
            assertTrue(awaitItem() is UiState.Empty)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `emits Content filtering today classes sorting urgent tasks and calculating GPA`() = runTest {
        val epochDay = fixedWednesday.toEpochDay()
        val scheduleRepo = FakeScheduleRepository(
            listOf(
                ClassSchedule("1", "Redes", 3, 600, 690, "201", "B", "Prof A", 0xFF6C1D45L),
                ClassSchedule("2", "Cálculo", 3, 420, 510, "101", "A", "Prof B", 0xFF6C1D45L),
                ClassSchedule("3", "Otro día", 1, 420, 510, "102", "A", "Prof C", 0xFF6C1D45L)
            )
        )
        val agendaRepo = FakeAgendaRepository(
            initialExams = listOf(
                Exam("e1", "Redes", examDateEpochDay = epochDay + 1, examTimeMinutes = 540, classroom = "201", topics = "TCP"),
                Exam("e_past", "Pasado", examDateEpochDay = epochDay - 1, examTimeMinutes = 540, classroom = "201", topics = "Old")
            ),
            initialTasks = listOf(
                StudyTask("t_low", "Baja", "", "Cálculo", dueDateEpochDay = epochDay, dueTimeMinutes = 600, priority = TaskPriority.LOW),
                StudyTask("t_high", "Urgente", "", "Redes", dueDateEpochDay = epochDay + 1, dueTimeMinutes = 600, priority = TaskPriority.HIGH)
            )
        )
        val academicRepo = FakeAcademicRepository(
            listOf(AcademicRecord("r1", "Cálculo", 1, "2026-1", 9.0, 8.0, false))
        )
        val settingsRepo = FakeSettingsRepository().apply {
            nextSyncOutcome = SyncOutcome.Success(pushedCount = 2, pulledCount = 1, mediaUploadedCount = 0, timestamp = 123L)
        }

        val vm = DashboardViewModel(
            credentialRepository = FakeCredentialRepository(),
            scheduleRepository = scheduleRepo,
            agendaRepository = agendaRepo,
            academicRepository = academicRepo,
            settingsRepository = settingsRepo,
            calculateAcademicStatsUseCase = CalculateAcademicStatsUseCase(),
            triggerSyncUseCase = TriggerSyncUseCase(settingsRepo),
            todayProvider = { fixedWednesday }
        )

        vm.uiState.test {
            val content = awaitItem() as UiState.Content
            assertEquals(2, content.data.todayClasses.size)
            assertEquals("Cálculo", content.data.todayClasses.first().subjectName)
            assertEquals(1, content.data.upcomingExams.size)
            assertEquals("t_high", content.data.urgentTasks.first().id)
            assertEquals(9.0, content.data.academicStats.overallGpa, 0.001)
            cancelAndIgnoreRemainingEvents()
        }

        vm.feedbackMessages.test {
            vm.triggerManualSync()
            assertTrue(awaitItem().contains("Sincronizado: 2 enviados"))
            cancelAndIgnoreRemainingEvents()
        }
    }
}
