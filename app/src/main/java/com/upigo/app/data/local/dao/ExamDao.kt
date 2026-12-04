package com.upigo.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.upigo.app.data.local.entity.ExamEntity
import com.upigo.app.data.local.entity.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface ExamDao {
    @Query("SELECT * FROM exams WHERE isDeleted = 0 ORDER BY examDateEpochDay ASC, examTimeMinutes ASC")
    fun observeAllActive(): Flow<List<ExamEntity>>

    @Query("SELECT * FROM exams WHERE isDeleted = 0 AND ownerUserId = :ownerUserId ORDER BY examDateEpochDay ASC, examTimeMinutes ASC")
    fun observeAllActiveByUser(ownerUserId: String): Flow<List<ExamEntity>>

    @Query("SELECT * FROM exams WHERE isDeleted = 0 AND examDateEpochDay >= :fromEpochDay ORDER BY examDateEpochDay ASC, examTimeMinutes ASC")
    fun observeUpcoming(fromEpochDay: Long): Flow<List<ExamEntity>>

    @Query("SELECT * FROM exams WHERE isDeleted = 0 AND ownerUserId = :ownerUserId AND examDateEpochDay >= :fromEpochDay ORDER BY examDateEpochDay ASC, examTimeMinutes ASC")
    fun observeUpcomingByUser(fromEpochDay: Long, ownerUserId: String): Flow<List<ExamEntity>>

    @Query("SELECT * FROM exams WHERE isDeleted = 0 AND examDateEpochDay = :epochDay ORDER BY examTimeMinutes ASC")
    fun observeByDate(epochDay: Long): Flow<List<ExamEntity>>

    @Query("SELECT * FROM exams WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ExamEntity?

    @Upsert
    suspend fun upsert(entity: ExamEntity)

    @Query("UPDATE exams SET isDeleted = 1, syncStatus = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: String, updatedAt: Long, status: SyncStatus = SyncStatus.PENDING)

    @Query("UPDATE exams SET isDeleted = 1, syncStatus = 'SYNCED', updatedAt = :updatedAt WHERE id = :id")
    suspend fun applyRemoteSoftDelete(id: String, updatedAt: Long)

    @Query("SELECT * FROM exams WHERE syncStatus != 'SYNCED'")
    suspend fun getPendingForSync(): List<ExamEntity>

    @Query("SELECT COUNT(*) FROM exams WHERE syncStatus != 'SYNCED'")
    fun observePendingCount(): Flow<Int>

    @Query("UPDATE exams SET syncStatus = 'SYNCED' WHERE id = :id AND updatedAt = :expectedUpdatedAt")
    suspend fun markSynced(id: String, expectedUpdatedAt: Long)

    @Query("UPDATE exams SET syncStatus = 'ERROR' WHERE id = :id")
    suspend fun markError(id: String)
}
