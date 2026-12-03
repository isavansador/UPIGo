package com.upigo.app.domain.model

data class Exam(
    val id: String,
    val subjectName: String,
    val scheduleId: String? = null,
    val examDateEpochDay: Long,
    val examTimeMinutes: Int,
    val classroom: String,
    val topics: String,
    val reminderScheduledAt: Long? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val updatedAt: Long = 0L
)
