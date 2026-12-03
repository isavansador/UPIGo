package com.upigo.app.data.repository

import com.upigo.app.data.local.dao.AcademicRecordDao
import com.upigo.app.data.local.entity.SyncStatus
import com.upigo.app.data.sync.SyncCoordinator
import com.upigo.app.domain.model.AcademicRecord
import com.upigo.app.domain.repository.AcademicRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AcademicRepositoryImpl @Inject constructor(
    private val academicRecordDao: AcademicRecordDao,
    private val syncCoordinator: SyncCoordinator
) : AcademicRepository {

    override fun observeRecords(): Flow<List<AcademicRecord>> =
        academicRecordDao.observeAllActive().map { list -> list.map { it.toDomain() } }

    override suspend fun getRecordById(id: String): AcademicRecord? =
        withContext(Dispatchers.IO) {
            academicRecordDao.getById(id)?.takeIf { !it.isDeleted }?.toDomain()
        }

    override suspend fun upsertRecord(record: AcademicRecord): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                val resolvedId = record.id.ifBlank { UUID.randomUUID().toString() }
                val sanitizedGrade = if (record.isInProgress) null else record.grade
                val entity = record.copy(
                    id = resolvedId,
                    grade = sanitizedGrade
                ).toEntity(
                    syncStatusOverride = SyncStatus.PENDING,
                    updatedAtOverride = now,
                    isDeleted = false
                )
                academicRecordDao.upsert(entity)
                syncCoordinator.scheduleSync()
                Result.success(Unit)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun deleteRecord(id: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                academicRecordDao.softDelete(id = id, updatedAt = now, status = SyncStatus.PENDING)
                syncCoordinator.scheduleSync()
                Result.success(Unit)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
