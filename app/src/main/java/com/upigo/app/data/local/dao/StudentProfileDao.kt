package com.upigo.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.upigo.app.data.local.entity.StudentProfileEntity
import com.upigo.app.data.local.entity.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface StudentProfileDao {
    @Query("SELECT * FROM student_profiles WHERE isDeleted = 0 AND userId = :userId ORDER BY updatedAt DESC LIMIT 1")
    fun observeByUserId(userId: String): Flow<StudentProfileEntity?>

    @Query("SELECT * FROM student_profiles WHERE isDeleted = 0 ORDER BY updatedAt DESC LIMIT 1")
    fun observeActiveProfile(): Flow<StudentProfileEntity?>

    @Query("SELECT * FROM student_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): StudentProfileEntity?

    @Query("SELECT * FROM student_profiles WHERE isDeleted = 0 AND userId = :userId ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getByUserId(userId: String): StudentProfileEntity?

    @Upsert
    suspend fun upsert(entity: StudentProfileEntity)

    @Query("UPDATE student_profiles SET isDeleted = 1, syncStatus = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: String, updatedAt: Long, status: SyncStatus = SyncStatus.PENDING)

    @Query("UPDATE student_profiles SET isDeleted = 1, syncStatus = 'SYNCED', updatedAt = :updatedAt WHERE id = :id")
    suspend fun applyRemoteSoftDelete(id: String, updatedAt: Long)

    @Query("SELECT * FROM student_profiles WHERE syncStatus != 'SYNCED'")
    suspend fun getPendingForSync(): List<StudentProfileEntity>

    @Query("SELECT COUNT(*) FROM student_profiles WHERE syncStatus != 'SYNCED'")
    fun observePendingCount(): Flow<Int>

    @Query("UPDATE student_profiles SET syncStatus = 'SYNCED' WHERE id = :id AND updatedAt = :expectedUpdatedAt")
    suspend fun markSynced(id: String, expectedUpdatedAt: Long)

    @Query("UPDATE student_profiles SET syncStatus = 'ERROR' WHERE id = :id")
    suspend fun markError(id: String)
}
