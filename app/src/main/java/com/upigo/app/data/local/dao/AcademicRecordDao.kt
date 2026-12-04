package com.upigo.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.upigo.app.data.local.entity.AcademicRecordEntity
import com.upigo.app.data.local.entity.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface AcademicRecordDao {
    @Query("SELECT * FROM academic_records WHERE isDeleted = 0 ORDER BY semester ASC, subjectName ASC")
    fun observeAllActive(): Flow<List<AcademicRecordEntity>>

    @Query("SELECT * FROM academic_records WHERE isDeleted = 0 AND ownerUserId = :ownerUserId ORDER BY semester ASC, subjectName ASC")
    fun observeAllActiveByUser(ownerUserId: String): Flow<List<AcademicRecordEntity>>

    @Query("SELECT * FROM academic_records WHERE isDeleted = 0 AND semester = :semester ORDER BY subjectName ASC")
    fun observeBySemester(semester: Int): Flow<List<AcademicRecordEntity>>

    @Query("SELECT * FROM academic_records WHERE isDeleted = 0 AND ownerUserId = :ownerUserId AND semester = :semester ORDER BY subjectName ASC")
    fun observeBySemesterAndUser(semester: Int, ownerUserId: String): Flow<List<AcademicRecordEntity>>

    @Query("SELECT * FROM academic_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AcademicRecordEntity?

    @Upsert
    suspend fun upsert(entity: AcademicRecordEntity)

    @Query("UPDATE academic_records SET isDeleted = 1, syncStatus = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: String, updatedAt: Long, status: SyncStatus = SyncStatus.PENDING)

    @Query("UPDATE academic_records SET isDeleted = 1, syncStatus = 'SYNCED', updatedAt = :updatedAt WHERE id = :id")
    suspend fun applyRemoteSoftDelete(id: String, updatedAt: Long)

    @Query("SELECT * FROM academic_records WHERE syncStatus != 'SYNCED'")
    suspend fun getPendingForSync(): List<AcademicRecordEntity>

    @Query("SELECT COUNT(*) FROM academic_records WHERE syncStatus != 'SYNCED'")
    fun observePendingCount(): Flow<Int>

    @Query("UPDATE academic_records SET syncStatus = 'SYNCED' WHERE id = :id AND updatedAt = :expectedUpdatedAt")
    suspend fun markSynced(id: String, expectedUpdatedAt: Long)

    @Query("UPDATE academic_records SET syncStatus = 'ERROR' WHERE id = :id")
    suspend fun markError(id: String)
}
