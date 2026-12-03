package com.upigo.app.domain.model

data class AcademicRecord(
    val id: String,
    val subjectName: String,
    val semester: Int,
    val periodLabel: String,
    val grade: Double?,
    val credits: Double? = null,
    val isInProgress: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val updatedAt: Long = 0L
)
