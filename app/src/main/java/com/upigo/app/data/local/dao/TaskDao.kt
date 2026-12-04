package com.upigo.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.upigo.app.data.local.entity.SyncStatus
import com.upigo.app.data.local.entity.TaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE isDeleted = 0 ORDER BY isCompleted ASC, dueDateEpochDay ASC, dueTimeMinutes ASC")
    fun observeAllActive(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE isDeleted = 0 AND ownerUserId = :ownerUserId ORDER BY isCompleted ASC, dueDateEpochDay ASC, dueTimeMinutes ASC")
    fun observeAllActiveByUser(ownerUserId: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE isDeleted = 0 AND isCompleted = 0 ORDER BY dueDateEpochDay ASC, dueTimeMinutes ASC")
    fun observePendingTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE isDeleted = 0 AND ownerUserId = :ownerUserId AND isCompleted = 0 ORDER BY dueDateEpochDay ASC, dueTimeMinutes ASC")
    fun observePendingTasksByUser(ownerUserId: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE isDeleted = 0 AND dueDateEpochDay = :epochDay ORDER BY isCompleted ASC, dueTimeMinutes ASC")
    fun observeByDate(epochDay: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TaskEntity?

    @Upsert
    suspend fun upsert(entity: TaskEntity)

    @Query("UPDATE tasks SET isCompleted = :isCompleted, syncStatus = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateCompletion(
        id: String,
        isCompleted: Boolean,
        updatedAt: Long,
        status: SyncStatus = SyncStatus.PENDING
    )

    @Query("UPDATE tasks SET isDeleted = 1, syncStatus = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: String, updatedAt: Long, status: SyncStatus = SyncStatus.PENDING)

    @Query("UPDATE tasks SET isDeleted = 1, syncStatus = 'SYNCED', updatedAt = :updatedAt WHERE id = :id")
    suspend fun applyRemoteSoftDelete(id: String, updatedAt: Long)

    @Query("SELECT * FROM tasks WHERE syncStatus != 'SYNCED'")
    suspend fun getPendingForSync(): List<TaskEntity>

    @Query("SELECT COUNT(*) FROM tasks WHERE syncStatus != 'SYNCED'")
    fun observePendingCount(): Flow<Int>

    @Query("UPDATE tasks SET syncStatus = 'SYNCED' WHERE id = :id AND updatedAt = :expectedUpdatedAt")
    suspend fun markSynced(id: String, expectedUpdatedAt: Long)

    @Query("UPDATE tasks SET syncStatus = 'ERROR' WHERE id = :id")
    suspend fun markError(id: String)
}
