package com.upigo.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = ClassScheduleEntity::class,
            parentColumns = ["id"],
            childColumns = ["scheduleId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["scheduleId"]),
        Index(value = ["dueDateEpochDay"]),
        Index(value = ["syncStatus"])
    ]
)
data class TaskEntity(
    @PrimaryKey val id: String,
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
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val ownerUserId: String = ""
)
