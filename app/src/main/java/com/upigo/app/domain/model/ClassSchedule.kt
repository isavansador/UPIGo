package com.upigo.app.domain.model

data class ClassSchedule(
    val id: String,
    val subjectName: String,
    val dayOfWeek: Int,
    val startMinutes: Int,
    val endMinutes: Int,
    val classroom: String,
    val building: String,
    val professor: String,
    val colorHex: Long,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val updatedAt: Long = 0L
)
