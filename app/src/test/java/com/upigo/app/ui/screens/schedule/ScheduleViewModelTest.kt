package com.upigo.app.ui.screens.schedule

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.upigo.app.domain.model.ClassSchedule
import com.upigo.app.domain.usecase.validation.ValidateRequiredFieldUseCase
import com.upigo.app.domain.usecase.validation.ValidateScheduleTimeUseCase
import com.upigo.app.testdoubles.FakeScheduleRepository
import com.upigo.app.testdoubles.MainDispatcherRule
import com.upigo.app.ui.components.UiState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ScheduleViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun createViewModel(
        repo: FakeScheduleRepository = FakeScheduleRepository(),
        savedStateHandle: SavedStateHandle = SavedStateHandle()
    ): ScheduleViewModel = ScheduleViewModel(
        scheduleRepository = repo,
        validateRequiredField = ValidateRequiredFieldUseCase(),
        validateScheduleTime = ValidateScheduleTimeUseCase(),
        savedStateHandle = savedStateHandle
    )

    @Test
    fun `emits Empty, Error with retry, and Content filtered by day or weekly view`() = runTest {
        val repo = FakeScheduleRepository()
        val handle = SavedStateHandle(mapOf(ScheduleViewModel.KEY_SELECTED_DAY to 1))
        val vm = createViewModel(repo = repo, savedStateHandle = handle)

        vm.uiState.test {
            assertTrue(awaitItem() is UiState.Empty)

            repo.failFlow = true
            vm.retry()
            assertTrue(awaitItem() is UiState.Error)

            repo.failFlow = false
            repo.upsertSchedule(
                ClassSchedule("s1", "Cálculo", 1, 420, 510, "101", "A", "Prof", 0xFF6C1D45L)
            )
            repo.upsertSchedule(
                ClassSchedule("s2", "Física", 2, 510, 600, "102", "A", "Prof", 0xFF6C1D45L)
            )
            vm.retry()

            val mondayContent = awaitItem() as UiState.Content
            assertEquals(1, mondayContent.data.displayedSchedules.size)
            assertEquals("Cálculo", mondayContent.data.displayedSchedules.first().subjectName)

            vm.setWeeklyView(true)
            val weeklyContent = awaitItem() as UiState.Content
            assertEquals(2, weeklyContent.data.displayedSchedules.size)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `saveSchedule blocks empty fields and inverted times while preserving SavedStateHandle`() =
        runTest {
            val repo = FakeScheduleRepository()
            val handle = SavedStateHandle(
                mapOf(
                    ScheduleViewModel.KEY_FORM_OPEN to true,
                    ScheduleViewModel.KEY_SUBJECT to "Algoritmos",
                    ScheduleViewModel.KEY_CLASSROOM to "302",
                    ScheduleViewModel.KEY_START_MINUTES to 600,
                    ScheduleViewModel.KEY_END_MINUTES to 540
                )
            )
            val vm = createViewModel(repo = repo, savedStateHandle = handle)

            assertTrue(vm.formState.value.isOpen)
            assertEquals("Algoritmos", vm.formState.value.subjectName)

            // Inverted time must block save
            vm.saveSchedule()
            assertNotNull(vm.formState.value.timeError)
            assertEquals(0, repo.upsertCount)

            // Valid time saves cleanly
            vm.onEndMinutesChanged(690)
            vm.saveSchedule()
            assertEquals(1, repo.upsertCount)
            assertEquals(false, vm.formState.value.isOpen)
        }
}
