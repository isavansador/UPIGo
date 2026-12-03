package com.upigo.app.data.repository

import com.upigo.app.data.local.dao.ExamDao
import com.upigo.app.data.local.dao.TaskDao
import com.upigo.app.data.local.entity.SyncStatus
import com.upigo.app.data.sync.SyncCoordinator
import com.upigo.app.domain.model.Exam
import com.upigo.app.domain.model.StudyTask
import com.upigo.app.domain.repository.AgendaRepository
import com.upigo.app.domain.repository.ReminderHook
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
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
    private val syncCoordinator: SyncCoordinator
) : AgendaRepository {

    override fun observeExams(): Flow<List<Exam>> =
        examDao.observeAllActive().map { list -> list.map { it.toDomain() } }

    override fun observeUpcomingExams(fromEpochDay: Long): Flow<List<Exam>> =
        examDao.observeUpcoming(fromEpochDay).map { list -> list.map { it.toDomain() } }

    override suspend fun getExamById(id: String): Exam? =
        withContext(Dispatchers.IO) {
            examDao.getById(id)?.takeIf { !it.isDeleted }?.toDomain()
        }

    override suspend fun upsertExam(exam: Exam): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                val resolvedId = exam.id.ifBlank { UUID.randomUUID().toString() }
                val entity = exam.copy(id = resolvedId).toEntity(
                    syncStatusOverride = SyncStatus.PENDING,
                    updatedAtOverride = now,
                    isDeleted = false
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

    override fun observeTasks(): Flow<List<StudyTask>> =
        taskDao.observeAllActive().map { list -> list.map { it.toDomain() } }

    override fun observePendingTasks(): Flow<List<StudyTask>> =
        taskDao.observePendingTasks().map { list -> list.map { it.toDomain() } }

    override suspend fun getTaskById(id: String): StudyTask? =
        withContext(Dispatchers.IO) {
            taskDao.getById(id)?.takeIf { !it.isDeleted }?.toDomain()
        }

    override suspend fun upsertTask(task: StudyTask): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                val resolvedId = task.id.ifBlank { UUID.randomUUID().toString() }
                val existing = taskDao.getById(resolvedId)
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
                    isDeleted = false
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
