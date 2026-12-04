package com.upigo.app.data.repository

import androidx.annotation.VisibleForTesting
import com.upigo.app.data.local.dao.ClassScheduleDao
import com.upigo.app.data.local.entity.SyncStatus
import com.upigo.app.data.local.preferences.UserPreferencesDataStore
import com.upigo.app.data.sync.SyncCoordinator
import com.upigo.app.domain.model.ClassSchedule
import com.upigo.app.domain.repository.ScheduleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScheduleRepositoryImpl @Inject constructor(
    private val classScheduleDao: ClassScheduleDao,
    private val userPreferencesDataStore: UserPreferencesDataStore?,
    private val syncCoordinator: SyncCoordinator
) : ScheduleRepository {

    @VisibleForTesting
    internal constructor(
        classScheduleDao: ClassScheduleDao,
        syncCoordinator: SyncCoordinator
    ) : this(
        classScheduleDao = classScheduleDao,
        userPreferencesDataStore = null,
        syncCoordinator = syncCoordinator
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeAllSchedules(): Flow<List<ClassSchedule>> =
        userPreferencesDataStore?.authStateFlow
            ?.map { it.isLoggedIn to it.localUserId }
            ?.distinctUntilChanged()
            ?.flatMapLatest { (isLoggedIn, userId) ->
                if (!isLoggedIn || userId.isBlank()) {
                    flowOf(emptyList())
                } else {
                    classScheduleDao.observeAllActiveByUser(userId).map { list ->
                        list.map { it.toDomain() }
                    }
                }
            }
            ?: classScheduleDao.observeAllActive().map { list -> list.map { it.toDomain() } }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeSchedulesByDay(dayOfWeek: Int): Flow<List<ClassSchedule>> =
        userPreferencesDataStore?.authStateFlow
            ?.map { it.isLoggedIn to it.localUserId }
            ?.distinctUntilChanged()
            ?.flatMapLatest { (isLoggedIn, userId) ->
                if (!isLoggedIn || userId.isBlank()) {
                    flowOf(emptyList())
                } else {
                    classScheduleDao.observeByDayAndUser(dayOfWeek, userId).map { list ->
                        list.map { it.toDomain() }
                    }
                }
            }
            ?: classScheduleDao.observeByDay(dayOfWeek).map { list -> list.map { it.toDomain() } }

    override suspend fun getScheduleById(id: String): ClassSchedule? =
        withContext(Dispatchers.IO) {
            val currentUserId = userPreferencesDataStore?.getStoredAuthState()?.localUserId.orEmpty()
            classScheduleDao.getById(id)
                ?.takeIf { !it.isDeleted && (currentUserId.isBlank() || it.ownerUserId == currentUserId) }
                ?.toDomain()
        }

    override suspend fun upsertSchedule(schedule: ClassSchedule): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                val resolvedId = schedule.id.ifBlank { UUID.randomUUID().toString() }
                val ownerUserId = userPreferencesDataStore?.getStoredAuthState()?.localUserId.orEmpty()
                val entity = schedule.copy(id = resolvedId).toEntity(
                    syncStatusOverride = SyncStatus.PENDING,
                    updatedAtOverride = now,
                    isDeleted = false,
                    ownerUserId = ownerUserId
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
