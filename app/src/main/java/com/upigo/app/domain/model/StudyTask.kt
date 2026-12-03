package com.upigo.app.domain.model

enum class TaskPriority {
    LOW,
    MEDIUM,
    HIGH
}

data class StudyTask(
    val id: String,
    val title: String,
    val description: String,
    val subjectName: String,
    val scheduleId: String? = null,
    val dueDateEpochDay: Long,
    val dueTimeMinutes: Int,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val isCompleted: Boolean = false,
    val notePhotoLocalPath: String? = null,
    val notePhotoRemoteUrl: String? = null,
    val reminderScheduledAt: Long? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val updatedAt: Long = 0L
)
