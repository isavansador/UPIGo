package com.upigo.app.data.repository

import androidx.annotation.VisibleForTesting
import com.upigo.app.data.local.dao.ExamDao
import com.upigo.app.data.local.dao.TaskDao
import com.upigo.app.data.local.entity.SyncStatus
import com.upigo.app.data.local.preferences.UserPreferencesDataStore
import com.upigo.app.data.sync.SyncCoordinator
import com.upigo.app.domain.model.Exam
import com.upigo.app.domain.model.StudyTask
import com.upigo.app.domain.repository.AgendaRepository
import com.upigo.app.domain.repository.ReminderHook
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
class AgendaRepositoryImpl @Inject constructor(
    private val examDao: ExamDao,
    private val taskDao: TaskDao,
    private val reminderHook: ReminderHook,
    private val userPreferencesDataStore: UserPreferencesDataStore?,
    private val syncCoordinator: SyncCoordinator
) : AgendaRepository {

    @VisibleForTesting
    internal constructor(
        examDao: ExamDao,
        taskDao: TaskDao,
        reminderHook: ReminderHook,
        syncCoordinator: SyncCoordinator
    ) : this(
        examDao = examDao,
        taskDao = taskDao,
        reminderHook = reminderHook,
        userPreferencesDataStore = null,
        syncCoordinator = syncCoordinator
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeExams(): Flow<List<Exam>> =
        userPreferencesDataStore?.authStateFlow
            ?.map { it.isLoggedIn to it.localUserId }
            ?.distinctUntilChanged()
            ?.flatMapLatest { (isLoggedIn, userId) ->
                if (!isLoggedIn || userId.isBlank()) {
                    flowOf(emptyList())
                } else {
                    examDao.observeAllActiveByUser(userId).map { list -> list.map { it.toDomain() } }
                }
            }
            ?: examDao.observeAllActive().map { list -> list.map { it.toDomain() } }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeUpcomingExams(fromEpochDay: Long): Flow<List<Exam>> =
        userPreferencesDataStore?.authStateFlow
            ?.map { it.isLoggedIn to it.localUserId }
            ?.distinctUntilChanged()
            ?.flatMapLatest { (isLoggedIn, userId) ->
                if (!isLoggedIn || userId.isBlank()) {
                    flowOf(emptyList())
                } else {
                    examDao.observeUpcomingByUser(fromEpochDay, userId).map { list ->
                        list.map { it.toDomain() }
                    }
                }
            }
            ?: examDao.observeUpcoming(fromEpochDay).map { list -> list.map { it.toDomain() } }

    override suspend fun getExamById(id: String): Exam? =
        withContext(Dispatchers.IO) {
            val currentUserId = userPreferencesDataStore?.getStoredAuthState()?.localUserId.orEmpty()
            examDao.getById(id)
                ?.takeIf { !it.isDeleted && (currentUserId.isBlank() || it.ownerUserId == currentUserId) }
                ?.toDomain()
        }

    override suspend fun upsertExam(exam: Exam): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                val resolvedId = exam.id.ifBlank { UUID.randomUUID().toString() }
                val ownerUserId = userPreferencesDataStore?.getStoredAuthState()?.localUserId.orEmpty()
                val entity = exam.copy(id = resolvedId).toEntity(
                    syncStatusOverride = SyncStatus.PENDING,
                    updatedAtOverride = now,
                    isDeleted = false,
                    ownerUserId = ownerUserId
                )
                examDao.upsert(entity)
                reminderHook.onExamUpserted(entity.toDomain())
                syncCoordinator.scheduleSync()
                Result.success(Unit)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun deleteExam(id: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                examDao.softDelete(id = id, updatedAt = now, status = SyncStatus.PENDING)
                reminderHook.onExamDeleted(id)
                syncCoordinator.scheduleSync()
                Result.success(Unit)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeTasks(): Flow<List<StudyTask>> =
        userPreferencesDataStore?.authStateFlow
            ?.map { it.isLoggedIn to it.localUserId }
            ?.distinctUntilChanged()
            ?.flatMapLatest { (isLoggedIn, userId) ->
                if (!isLoggedIn || userId.isBlank()) {
                    flowOf(emptyList())
                } else {
                    taskDao.observeAllActiveByUser(userId).map { list -> list.map { it.toDomain() } }
                }
            }
            ?: taskDao.observeAllActive().map { list -> list.map { it.toDomain() } }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observePendingTasks(): Flow<List<StudyTask>> =
        userPreferencesDataStore?.authStateFlow
            ?.map { it.isLoggedIn to it.localUserId }
            ?.distinctUntilChanged()
            ?.flatMapLatest { (isLoggedIn, userId) ->
                if (!isLoggedIn || userId.isBlank()) {
                    flowOf(emptyList())
                } else {
                    taskDao.observePendingTasksByUser(userId).map { list -> list.map { it.toDomain() } }
                }
            }
            ?: taskDao.observePendingTasks().map { list -> list.map { it.toDomain() } }

    override suspend fun getTaskById(id: String): StudyTask? =
        withContext(Dispatchers.IO) {
            val currentUserId = userPreferencesDataStore?.getStoredAuthState()?.localUserId.orEmpty()
            taskDao.getById(id)
                ?.takeIf { !it.isDeleted && (currentUserId.isBlank() || it.ownerUserId == currentUserId) }
                ?.toDomain()
        }

    override suspend fun upsertTask(task: StudyTask): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                val resolvedId = task.id.ifBlank { UUID.randomUUID().toString() }
                val existing = taskDao.getById(resolvedId)
                val ownerUserId = userPreferencesDataStore?.getStoredAuthState()?.localUserId.orEmpty()
                val remotePhotoUrl =
                    if (task.notePhotoLocalPath != existing?.notePhotoLocalPath) {
                        null
                    } else {
                        task.notePhotoRemoteUrl ?: existing?.notePhotoRemoteUrl
                    }

                val entity = task.copy(
                    id = resolvedId,
                    notePhotoRemoteUrl = remotePhotoUrl
                ).toEntity(
                    syncStatusOverride = SyncStatus.PENDING,
                    updatedAtOverride = now,
                    isDeleted = false,
                    ownerUserId = ownerUserId
                )
                taskDao.upsert(entity)
                if (entity.isCompleted) {
                    reminderHook.onTaskDeleted(resolvedId)
                } else {
                    reminderHook.onTaskUpserted(entity.toDomain())
                }
                syncCoordinator.scheduleSync()
                Result.success(Unit)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun toggleTaskCompleted(id: String, isCompleted: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                taskDao.updateCompletion(
                    id = id,
                    isCompleted = isCompleted,
                    updatedAt = now,
                    status = SyncStatus.PENDING
                )
                val updated = taskDao.getById(id)
                if (updated != null) {
                    if (isCompleted) {
                        reminderHook.onTaskDeleted(id)
                    } else {
                        reminderHook.onTaskUpserted(updated.toDomain())
                    }
                }
                syncCoordinator.scheduleSync()
                Result.success(Unit)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun deleteTask(id: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                taskDao.softDelete(id = id, updatedAt = now, status = SyncStatus.PENDING)
                reminderHook.onTaskDeleted(id)
                syncCoordinator.scheduleSync()
                Result.success(Unit)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
