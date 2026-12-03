package com.upigo.app.ui.screens.agenda

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.upigo.app.core.hardware.ImageCompressor
import com.upigo.app.domain.model.Exam
import com.upigo.app.domain.model.StudyTask
import com.upigo.app.domain.model.TaskPriority
import com.upigo.app.domain.usecase.validation.ValidateRequiredFieldUseCase
import com.upigo.app.testdoubles.FakeAgendaRepository
import com.upigo.app.testdoubles.FakeScheduleRepository
import com.upigo.app.testdoubles.MainDispatcherRule
import com.upigo.app.ui.components.UiState
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AgendaViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun createViewModel(
        agendaRepo: FakeAgendaRepository = FakeAgendaRepository(),
        scheduleRepo: FakeScheduleRepository = FakeScheduleRepository(),
        savedStateHandle: SavedStateHandle = SavedStateHandle()
    ): AgendaViewModel = AgendaViewModel(
        agendaRepository = agendaRepo,
        scheduleRepository = scheduleRepo,
        validateRequiredField = ValidateRequiredFieldUseCase(),
        imageCompressor = mockk(relaxed = true),
        savedStateHandle = savedStateHandle
    )

    @Test
    fun `emits Empty, Error with retry, and Content with calendar markers and date filter`() = runTest {
        val agendaRepo = FakeAgendaRepository()
        val handle = SavedStateHandle(
            mapOf(AgendaViewModel.KEY_SELECTED_EPOCH_DAY to 20100L)
        )
        val vm = createViewModel(agendaRepo = agendaRepo, savedStateHandle = handle)

        vm.uiState.test {
            assertTrue(awaitItem() is UiState.Empty)

            agendaRepo.failFlow = true
            vm.retry()
            assertTrue(awaitItem() is UiState.Error)

            agendaRepo.failFlow = false
            agendaRepo.upsertExam(
                Exam("e1", "Redes", examDateEpochDay = 20100L, examTimeMinutes = 540, classroom = "101", topics = "OSI")
            )
            agendaRepo.upsertTask(
                StudyTask("t1", "Práctica 1", "", "Redes", dueDateEpochDay = 20101L, dueTimeMinutes = 1200, priority = TaskPriority.HIGH)
            )
            vm.retry()

            val content = awaitItem() as UiState.Content
            assertTrue(20100L in content.data.examMarkerDays)
            assertTrue(20101L in content.data.taskMarkerDays)
            assertEquals(1, content.data.examsForSelectedDate.size)
            assertEquals(0, content.data.tasksForSelectedDate.size)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `saveExam and saveTask validate required fields and map reminder toggle to null vs 0L`() =
        runTest {
            val agendaRepo = FakeAgendaRepository()
            val handle = SavedStateHandle(
                mapOf(
                    AgendaViewModel.KEY_TASK_FORM_OPEN to true,
                    AgendaViewModel.KEY_TASK_TITLE to "Proyecto Final",
                    AgendaViewModel.KEY_TASK_PHOTO_LOCAL to "/files/upigo_media/note.jpg"
                )
            )
            val vm = createViewModel(agendaRepo = agendaRepo, savedStateHandle = handle)

            assertTrue(vm.taskFormState.value.isOpen)
            assertEquals("Proyecto Final", vm.taskFormState.value.title)
            assertEquals("/files/upigo_media/note.jpg", vm.taskFormState.value.notePhotoLocalPath)

            // Blank subject blocks saveTask
            vm.saveTask()
            assertNotNull(vm.taskFormState.value.subjectError)
            assertEquals(0, agendaRepo.taskUpsertCount)

            // Reminder disabled maps to 0L
            vm.onTaskSubjectChanged("Ingeniería de Software")
            vm.onTaskReminderEnabledChanged(false)
            vm.saveTask()
            assertEquals(1, agendaRepo.taskUpsertCount)

            agendaRepo.observeTasks().test {
                val savedTask = awaitItem().first()
                assertEquals(0L, savedTask.reminderScheduledAt)
                assertEquals("/files/upigo_media/note.jpg", savedTask.notePhotoLocalPath)
                cancelAndIgnoreRemainingEvents()
            }

            // Exam with reminder enabled maps to null (auto lead-time scheduling)
            vm.openCreateExamForm()
            vm.saveExam()
            assertNotNull(vm.examFormState.value.subjectError)
            assertEquals(0, agendaRepo.examUpsertCount)

            vm.onExamSubjectChanged("Compiladores")
            vm.onExamReminderEnabledChanged(true)
            vm.saveExam()
            assertEquals(1, agendaRepo.examUpsertCount)

            agendaRepo.observeExams().test {
                val savedExam = awaitItem().first()
                assertNull(savedExam.reminderScheduledAt)
                cancelAndIgnoreRemainingEvents()
            }
        }
}
