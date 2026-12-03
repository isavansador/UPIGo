package com.upigo.app.data.repository

import com.upigo.app.data.local.dao.ClassScheduleDao
import com.upigo.app.data.local.entity.SyncStatus
import com.upigo.app.data.sync.SyncCoordinator
import com.upigo.app.domain.model.ClassSchedule
import com.upigo.app.domain.repository.ScheduleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScheduleRepositoryImpl @Inject constructor(
    private val classScheduleDao: ClassScheduleDao,
    private val syncCoordinator: SyncCoordinator
) : ScheduleRepository {

    override fun observeAllSchedules(): Flow<List<ClassSchedule>> =
        classScheduleDao.observeAllActive().map { list -> list.map { it.toDomain() } }

    override fun observeSchedulesByDay(dayOfWeek: Int): Flow<List<ClassSchedule>> =
        classScheduleDao.observeByDay(dayOfWeek).map { list -> list.map { it.toDomain() } }

    override suspend fun getScheduleById(id: String): ClassSchedule? =
        withContext(Dispatchers.IO) {
            classScheduleDao.getById(id)?.takeIf { !it.isDeleted }?.toDomain()
        }

    override suspend fun upsertSchedule(schedule: ClassSchedule): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                val resolvedId = schedule.id.ifBlank { UUID.randomUUID().toString() }
                val entity = schedule.copy(id = resolvedId).toEntity(
                    syncStatusOverride = SyncStatus.PENDING,
                    updatedAtOverride = now,
                    isDeleted = false
                )
                classScheduleDao.upsert(entity)
                syncCoordinator.scheduleSync()
                Result.success(Unit)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun deleteSchedule(id: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                classScheduleDao.softDelete(id = id, updatedAt = now, status = SyncStatus.PENDING)
                syncCoordinator.scheduleSync()
                Result.success(Unit)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
