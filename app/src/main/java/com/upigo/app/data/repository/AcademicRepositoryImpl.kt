package com.upigo.app.data.repository

import androidx.annotation.VisibleForTesting
import com.upigo.app.data.local.dao.AcademicRecordDao
import com.upigo.app.data.local.entity.SyncStatus
import com.upigo.app.data.local.preferences.UserPreferencesDataStore
import com.upigo.app.data.sync.SyncCoordinator
import com.upigo.app.domain.model.AcademicRecord
import com.upigo.app.domain.repository.AcademicRepository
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
class AcademicRepositoryImpl @Inject constructor(
    private val academicRecordDao: AcademicRecordDao,
    private val userPreferencesDataStore: UserPreferencesDataStore?,
    private val syncCoordinator: SyncCoordinator
) : AcademicRepository {

    @VisibleForTesting
    internal constructor(
        academicRecordDao: AcademicRecordDao,
        syncCoordinator: SyncCoordinator
    ) : this(
        academicRecordDao = academicRecordDao,
        userPreferencesDataStore = null,
        syncCoordinator = syncCoordinator
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeRecords(): Flow<List<AcademicRecord>> =
        userPreferencesDataStore?.authStateFlow
            ?.map { it.isLoggedIn to it.localUserId }
            ?.distinctUntilChanged()
            ?.flatMapLatest { (isLoggedIn, userId) ->
                if (!isLoggedIn || userId.isBlank()) {
                    flowOf(emptyList())
                } else {
                    academicRecordDao.observeAllActiveByUser(userId).map { list ->
                        list.map { it.toDomain() }
                    }
                }
            }
            ?: academicRecordDao.observeAllActive().map { list -> list.map { it.toDomain() } }

    override suspend fun getRecordById(id: String): AcademicRecord? =
        withContext(Dispatchers.IO) {
            val currentUserId = userPreferencesDataStore?.getStoredAuthState()?.localUserId.orEmpty()
            academicRecordDao.getById(id)
                ?.takeIf { !it.isDeleted && (currentUserId.isBlank() || it.ownerUserId == currentUserId) }
                ?.toDomain()
        }

    override suspend fun upsertRecord(record: AcademicRecord): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                val resolvedId = record.id.ifBlank { UUID.randomUUID().toString() }
                val ownerUserId = userPreferencesDataStore?.getStoredAuthState()?.localUserId.orEmpty()
                val sanitizedGrade = if (record.isInProgress) null else record.grade
                val entity = record.copy(
                    id = resolvedId,
                    grade = sanitizedGrade
                ).toEntity(
                    syncStatusOverride = SyncStatus.PENDING,
                    updatedAtOverride = now,
                    isDeleted = false,
                    ownerUserId = ownerUserId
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
