package com.upigo.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "class_schedules",
    indices = [
        Index(value = ["dayOfWeek"]),
        Index(value = ["syncStatus"])
    ]
)
data class ClassScheduleEntity(
    @PrimaryKey val id: String,
    val subjectName: String,
    val dayOfWeek: Int,
    val startMinutes: Int,
    val endMinutes: Int,
    val classroom: String,
    val building: String,
    val professor: String,
    val colorHex: Long,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val ownerUserId: String = ""
)
