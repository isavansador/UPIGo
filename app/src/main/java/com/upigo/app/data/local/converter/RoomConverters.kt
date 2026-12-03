package com.upigo.app.data.local.converter

import androidx.room.TypeConverter
import com.upigo.app.data.local.entity.SyncStatus
import com.upigo.app.data.local.entity.TaskPriority

class RoomConverters {

    @TypeConverter
    fun fromSyncStatus(status: SyncStatus): String = status.name

    @TypeConverter
    fun toSyncStatus(raw: String): SyncStatus =
        enumValues<SyncStatus>().firstOrNull { it.name == raw } ?: SyncStatus.PENDING

    @TypeConverter
    fun fromTaskPriority(priority: TaskPriority): String = priority.name

    @TypeConverter
    fun toTaskPriority(raw: String): TaskPriority =
        enumValues<TaskPriority>().firstOrNull { it.name == raw } ?: TaskPriority.MEDIUM
}
