package com.upigo.app.domain.usecase.academic

import com.upigo.app.domain.model.AcademicRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculateAcademicStatsUseCaseTest {

    private val calculateStats = CalculateAcademicStatsUseCase()

    @Test
    fun `empty record list returns zeroed statistics`() {
        val stats = calculateStats(emptyList())
        assertEquals(0.0, stats.overallGpa, 0.001)
        assertEquals(0, stats.totalSubjects)
        assertEquals(0, stats.completedCount)
        assertEquals(0, stats.approvedCount)
        assertEquals(0, stats.failedCount)
        assertEquals(0, stats.inProgressCount)
        assertEquals(0.0, stats.totalCreditsCompleted, 0.001)
        assertTrue(stats.semesterStats.isEmpty())
    }

    @Test
    fun `computes credit weighted gpa when all graded subjects have positive credits`() {
        val records = listOf(
            AcademicRecord("1", "Estructuras de Datos", 2, "2024-2", grade = 9.0, credits = 8.0),
            AcademicRecord("2", "Administración", 2, "2024-2", grade = 6.0, credits = 4.0),
            AcademicRecord("3", "Compiladores", 2, "2024-2", grade = null, credits = 8.0, isInProgress = true)
        )

        val stats = calculateStats(records)

        // Weighted GPA = (9*8 + 6*4) / (8 + 4) = 96 / 12 = 8.0
        assertEquals(8.0, stats.overallGpa, 0.001)
        assertEquals(3, stats.totalSubjects)
        assertEquals(2, stats.completedCount)
        assertEquals(2, stats.approvedCount)
        assertEquals(0, stats.failedCount)
        assertEquals(1, stats.inProgressCount)
        assertEquals(12.0, stats.totalCreditsCompleted, 0.001)
    }

    @Test
    fun `falls back to arithmetic average when any graded subject has null credits and counts approved vs failed`() {
        val records = listOf(
            AcademicRecord("1", "Matemáticas Discretas", 1, "2024-1", grade = 6.0, credits = 8.0),
            AcademicRecord("2", "Física", 1, "2024-1", grade = 5.0, credits = null),
            AcademicRecord("3", "Redes", 3, "2025-1", grade = 10.0, credits = 6.0),
            AcademicRecord("4", "IA", 3, "2025-1", grade = 8.0, credits = 6.0)
        )

        val stats = calculateStats(records)

        // Overall falls back to arithmetic: (6 + 5 + 10 + 8) / 4 = 7.25
        assertEquals(7.25, stats.overallGpa, 0.001)
        assertEquals(3, stats.approvedCount) // 6.0, 10.0, 8.0 (>= 6.0)
        assertEquals(1, stats.failedCount)   // 5.0 (< 6.0)
        assertEquals(0, stats.inProgressCount)
        assertEquals(20.0, stats.totalCreditsCompleted, 0.001) // 8 + 6 + 6

        // Per-semester check: Sem 1 arithmetic (5.5), Sem 3 weighted ((10*6 + 8*6)/12 = 9.0)
        assertEquals(2, stats.semesterStats.size)
        val sem1 = stats.semesterStats[0]
        assertEquals(1, sem1.semester)
        assertEquals(5.5, sem1.averageGpa, 0.001)
        assertEquals(1, sem1.approvedCount)
        assertEquals(1, sem1.failedCount)

        val sem3 = stats.semesterStats[1]
        assertEquals(3, sem3.semester)
        assertEquals(9.0, sem3.averageGpa, 0.001)
        assertEquals(2, sem3.approvedCount)
        assertEquals(0, sem3.failedCount)
        assertEquals(12.0, sem3.totalCredits, 0.001)
    }
}
