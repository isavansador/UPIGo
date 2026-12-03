package com.upigo.app.domain.usecase.academic

import com.upigo.app.domain.model.AcademicRecord
import com.upigo.app.domain.model.AcademicStats
import com.upigo.app.domain.model.SemesterStats
import javax.inject.Inject

class CalculateAcademicStatsUseCase @Inject constructor() {

    operator fun invoke(records: List<AcademicRecord>): AcademicStats {
        val semesterStats = records
            .groupBy { it.semester }
            .toSortedMap()
            .map { (semester, group) ->
                val graded = group.filter { !it.isInProgress && it.grade != null }
                val approved = graded.count { (it.grade ?: 0.0) >= PASSING_GRADE }
                val failed = graded.count { (it.grade ?: 0.0) < PASSING_GRADE }
                val inProgress = group.count { it.isInProgress || it.grade == null }
                val periodLabel = group.firstOrNull { it.periodLabel.isNotBlank() }?.periodLabel
                    ?: "Semestre $semester"
                val creditsEarned = graded
                    .filter { (it.grade ?: 0.0) >= PASSING_GRADE }
                    .sumOf { it.credits ?: 0.0 }

                SemesterStats(
                    semester = semester,
                    periodLabel = periodLabel,
                    averageGpa = computeGpa(graded),
                    subjectCount = group.size,
                    approvedCount = approved,
                    failedCount = failed,
                    inProgressCount = inProgress,
                    totalCredits = creditsEarned
                )
            }

        val allGraded = records.filter { !it.isInProgress && it.grade != null }
        val approvedCount = allGraded.count { (it.grade ?: 0.0) >= PASSING_GRADE }
        val failedCount = allGraded.count { (it.grade ?: 0.0) < PASSING_GRADE }
        val inProgressCount = records.count { it.isInProgress || it.grade == null }
        val totalCreditsCompleted = allGraded
            .filter { (it.grade ?: 0.0) >= PASSING_GRADE }
            .sumOf { it.credits ?: 0.0 }

        return AcademicStats(
            overallGpa = computeGpa(allGraded),
            totalSubjects = records.size,
            completedCount = allGraded.size,
            approvedCount = approvedCount,
            failedCount = failedCount,
            inProgressCount = inProgressCount,
            totalCreditsCompleted = totalCreditsCompleted,
            semesterStats = semesterStats
        )
    }

    private fun computeGpa(graded: List<AcademicRecord>): Double {
        if (graded.isEmpty()) return 0.0
        val useWeighted = graded.all { it.credits != null && it.credits > 0.0 }
        return if (useWeighted) {
            val totalWeight = graded.sumOf { it.credits!! }
            if (totalWeight <= 0.0) 0.0 else graded.sumOf { it.grade!! * it.credits!! } / totalWeight
        } else {
            graded.sumOf { it.grade!! } / graded.size
        }
    }

    private companion object {
        const val PASSING_GRADE = 6.0
    }
}
