package com.upigo.app.domain.model

data class SemesterStats(
    val semester: Int,
    val periodLabel: String,
    val averageGpa: Double,
    val subjectCount: Int,
    val approvedCount: Int,
    val failedCount: Int,
    val inProgressCount: Int,
    val totalCredits: Double
)

data class AcademicStats(
    val overallGpa: Double,
    val totalSubjects: Int,
    val completedCount: Int,
    val approvedCount: Int,
    val failedCount: Int,
    val inProgressCount: Int,
    val totalCreditsCompleted: Double,
    val semesterStats: List<SemesterStats>
)
