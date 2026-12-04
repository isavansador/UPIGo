package com.upigo.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "exams",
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
        Index(value = ["examDateEpochDay"]),
        Index(value = ["syncStatus"])
    ]
)
data class ExamEntity(
    @PrimaryKey val id: String,
    val subjectName: String,
    val scheduleId: String? = null,
    val examDateEpochDay: Long,
    val examTimeMinutes: Int,
    val classroom: String,
    val topics: String,
    val reminderScheduledAt: Long? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val ownerUserId: String = ""
)
