package com.upigo.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.upigo.app.data.local.entity.ClassScheduleEntity
import com.upigo.app.data.local.entity.SubjectScheduleWithAssessments
import com.upigo.app.data.local.entity.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface ClassScheduleDao {
    @Query("SELECT * FROM class_schedules WHERE isDeleted = 0 ORDER BY dayOfWeek ASC, startMinutes ASC")
    fun observeAllActive(): Flow<List<ClassScheduleEntity>>

    @Query("SELECT * FROM class_schedules WHERE isDeleted = 0 AND ownerUserId = :ownerUserId ORDER BY dayOfWeek ASC, startMinutes ASC")
    fun observeAllActiveByUser(ownerUserId: String): Flow<List<ClassScheduleEntity>>

    @Query("SELECT * FROM class_schedules WHERE isDeleted = 0 AND dayOfWeek = :dayOfWeek ORDER BY startMinutes ASC")
    fun observeByDay(dayOfWeek: Int): Flow<List<ClassScheduleEntity>>

    @Query("SELECT * FROM class_schedules WHERE isDeleted = 0 AND ownerUserId = :ownerUserId AND dayOfWeek = :dayOfWeek ORDER BY startMinutes ASC")
    fun observeByDayAndUser(dayOfWeek: Int, ownerUserId: String): Flow<List<ClassScheduleEntity>>

    @Transaction
    @Query("SELECT * FROM class_schedules WHERE isDeleted = 0 ORDER BY dayOfWeek ASC, startMinutes ASC")
    fun observeSchedulesWithAssessments(): Flow<List<SubjectScheduleWithAssessments>>

    @Query("SELECT * FROM class_schedules WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ClassScheduleEntity?

    @Upsert
    suspend fun upsert(entity: ClassScheduleEntity)

    @Query("UPDATE class_schedules SET isDeleted = 1, syncStatus = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: String, updatedAt: Long, status: SyncStatus = SyncStatus.PENDING)

    @Query("UPDATE class_schedules SET isDeleted = 1, syncStatus = 'SYNCED', updatedAt = :updatedAt WHERE id = :id")
    suspend fun applyRemoteSoftDelete(id: String, updatedAt: Long)

    @Query("SELECT * FROM class_schedules WHERE syncStatus != 'SYNCED'")
    suspend fun getPendingForSync(): List<ClassScheduleEntity>

    @Query("SELECT COUNT(*) FROM class_schedules WHERE syncStatus != 'SYNCED'")
    fun observePendingCount(): Flow<Int>

    @Query("UPDATE class_schedules SET syncStatus = 'SYNCED' WHERE id = :id AND updatedAt = :expectedUpdatedAt")
    suspend fun markSynced(id: String, expectedUpdatedAt: Long)

    @Query("UPDATE class_schedules SET syncStatus = 'ERROR' WHERE id = :id")
    suspend fun markError(id: String)
}
