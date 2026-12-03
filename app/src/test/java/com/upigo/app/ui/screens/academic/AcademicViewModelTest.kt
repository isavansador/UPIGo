package com.upigo.app.ui.screens.academic

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.upigo.app.domain.model.AcademicRecord
import com.upigo.app.domain.usecase.academic.CalculateAcademicStatsUseCase
import com.upigo.app.domain.usecase.validation.ValidateGradeUseCase
import com.upigo.app.domain.usecase.validation.ValidateRequiredFieldUseCase
import com.upigo.app.testdoubles.FakeAcademicRepository
import com.upigo.app.testdoubles.MainDispatcherRule
import com.upigo.app.ui.components.UiState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AcademicViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun createViewModel(
        repo: FakeAcademicRepository = FakeAcademicRepository(),
        savedStateHandle: SavedStateHandle = SavedStateHandle()
    ): AcademicViewModel = AcademicViewModel(
        academicRepository = repo,
        calculateAcademicStats = CalculateAcademicStatsUseCase(),
        validateRequiredField = ValidateRequiredFieldUseCase(),
        validateGrade = ValidateGradeUseCase(),
        savedStateHandle = savedStateHandle
    )

    @Test
    fun `emits Empty, Error with retry, and Content with real-time GPA stats and semester groups`() =
        runTest {
            val repo = FakeAcademicRepository()
            val vm = createViewModel(repo = repo)

            vm.uiState.test {
                assertTrue(awaitItem() is UiState.Empty)

                repo.failFlow = true
                vm.retry()
                assertTrue(awaitItem() is UiState.Error)

                repo.failFlow = false
                repo.upsertRecord(AcademicRecord("r1", "Álgebra", 1, "2025-1", 8.0, 6.0, false))
                repo.upsertRecord(AcademicRecord("r2", "Física", 1, "2025-1", 5.0, 6.0, false))
                repo.upsertRecord(AcademicRecord("r3", "Compiladores", 2, "2025-2", null, 8.0, true))
                vm.retry()

                val content = awaitItem() as UiState.Content
                assertEquals(6.5, content.data.stats.overallGpa, 0.001)
                assertEquals(1, content.data.stats.approvedCount)
                assertEquals(1, content.data.stats.failedCount)
                assertEquals(1, content.data.stats.inProgressCount)
                assertEquals(2, content.data.semesterGroups.size)

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `saveRecord enforces 0_0 to 10_0 grade bounds and restores SavedStateHandle`() = runTest {
        val repo = FakeAcademicRepository()
        val handle = SavedStateHandle(
            mapOf(
                AcademicViewModel.KEY_FORM_OPEN to true,
                AcademicViewModel.KEY_SUBJECT_NAME to "Bases de Datos",
                AcademicViewModel.KEY_SEMESTER_TEXT to "4",
                AcademicViewModel.KEY_GRADE_TEXT to "10.5",
                AcademicViewModel.KEY_IS_IN_PROGRESS to false
            )
        )
        val vm = createViewModel(repo = repo, savedStateHandle = handle)

        assertTrue(vm.formState.value.isOpen)
        assertEquals("Bases de Datos", vm.formState.value.subjectName)

        // > 10.0 blocked
        vm.saveRecord()
        assertNotNull(vm.formState.value.gradeError)
        assertEquals(0, repo.upsertCount)

        // Negative blocked
        vm.onGradeChanged("-0.5")
        vm.saveRecord()
        assertNotNull(vm.formState.value.gradeError)
        assertEquals(0, repo.upsertCount)

        // Non-numeric blocked
        vm.onGradeChanged("abc")
        vm.saveRecord()
        assertNotNull(vm.formState.value.gradeError)
        assertEquals(0, repo.upsertCount)

        // Valid grade succeeds
        vm.onGradeChanged("9.5")
        vm.onCreditsChanged("8.0")
        vm.saveRecord()
        assertNull(vm.formState.value.gradeError)
        assertEquals(1, repo.upsertCount)
    }
}
