package com.upigo.app.data.sync

import com.upigo.app.data.local.dao.AcademicRecordDao
import com.upigo.app.data.local.dao.ClassScheduleDao
import com.upigo.app.data.local.dao.ExamDao
import com.upigo.app.data.local.dao.StudentProfileDao
import com.upigo.app.data.local.dao.TaskDao
import com.upigo.app.data.local.entity.AcademicRecordEntity
import com.upigo.app.data.local.entity.ClassScheduleEntity
import com.upigo.app.data.local.entity.ExamEntity
import com.upigo.app.data.local.entity.StudentProfileEntity
import com.upigo.app.data.local.entity.SyncStatus
import com.upigo.app.data.local.entity.TaskEntity
import com.upigo.app.data.local.entity.TaskPriority
import com.upigo.app.data.remote.CloudConfigProvider
import com.upigo.app.data.remote.RemoteAuthDataSource
import com.upigo.app.data.remote.RemoteMediaDataSource
import com.upigo.app.data.remote.RemoteSyncDataSource
import com.upigo.app.data.remote.dto.RemoteAcademicRecordDto
import com.upigo.app.data.remote.dto.RemoteClassScheduleDto
import com.upigo.app.data.remote.dto.RemoteExamDto
import com.upigo.app.data.remote.dto.RemoteStudentProfileDto
import com.upigo.app.data.remote.dto.RemoteTaskDto
import com.upigo.app.domain.model.SyncOutcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SyncCoordinator @Inject constructor(
    private val syncWorkScheduler: SyncWorkScheduler,
    private val syncPreferences: SyncPreferences,
    private val cloudConfigProvider: CloudConfigProvider,
    private val remoteAuthDataSource: RemoteAuthDataSource,
    private val remoteSyncDataSource: RemoteSyncDataSource,
    private val remoteMediaDataSource: RemoteMediaDataSource,
    private val studentProfileDao: StudentProfileDao,
    private val classScheduleDao: ClassScheduleDao,
    private val examDao: ExamDao,
    private val taskDao: TaskDao,
    private val academicRecordDao: AcademicRecordDao
) {
    private val syncMutex = Mutex()
    private val _lastOutcome = MutableStateFlow<SyncOutcome?>(null)
    val lastOutcome: StateFlow<SyncOutcome?> = _lastOutcome.asStateFlow()

    fun scheduleSync() {
        syncWorkScheduler.enqueueConnectedSync()
    }

    suspend fun syncPending(): SyncOutcome = syncMutex.withLock {
        val pendingProfiles = studentProfileDao.getPendingForSync()
        val pendingSchedules = classScheduleDao.getPendingForSync()
        val pendingExams = examDao.getPendingForSync()
        val pendingTasks = taskDao.getPendingForSync()
        val pendingAcademic = academicRecordDao.getPendingForSync()

        val totalPending = pendingProfiles.size +
            pendingSchedules.size +
            pendingExams.size +
            pendingTasks.size +
            pendingAcademic.size

        if (!cloudConfigProvider.isCloudConfigured) {
            val localOnly = SyncOutcome.LocalOnly(pendingCount = totalPending)
            _lastOutcome.value = localOnly
            return@withLock localOnly
        }

        val userId = remoteAuthDataSource.currentRemoteUserId()
        if (userId == null) {
            _lastOutcome.value = SyncOutcome.AuthRequired
            return@withLock SyncOutcome.AuthRequired
        }

        var pushedCount = 0
        var pulledCount = 0
        var mediaUploadedCount = 0
        var failureCount = 0
        var firstError: String? = null

        // 1. Push pending profiles (with media-first upload)
        for (profile in pendingProfiles) {
            try {
                var current = profile
                if (!current.isDeleted) {
                    var changed = false
                    val avatarLocalPath = current.avatarLocalPath
                    if (avatarLocalPath != null && current.avatarRemoteUrl == null) {
                        val url = remoteMediaDataSource.uploadImage(
                            userId = userId,
                            category = "avatars",
                            itemId = "${current.id}_avatar",
                            localFilePath = avatarLocalPath
                        )
                        if (url != null) {
                            current = current.copy(avatarRemoteUrl = url)
                            mediaUploadedCount++
                            changed = true
                        }
                    }
                    val frontLocalPath = current.credentialFrontLocalPath
                    if (frontLocalPath != null && current.credentialFrontRemoteUrl == null) {
                        val url = remoteMediaDataSource.uploadImage(
                            userId = userId,
                            category = "credentials",
                            itemId = "${current.id}_front",
                            localFilePath = frontLocalPath
                        )
                        if (url != null) {
                            current = current.copy(credentialFrontRemoteUrl = url)
                            mediaUploadedCount++
                            changed = true
                        }
                    }
                    val backLocalPath = current.credentialBackLocalPath
                    if (backLocalPath != null && current.credentialBackRemoteUrl == null) {
                        val url = remoteMediaDataSource.uploadImage(
                            userId = userId,
                            category = "credentials",
                            itemId = "${current.id}_back",
                            localFilePath = backLocalPath
                        )
                        if (url != null) {
                            current = current.copy(credentialBackRemoteUrl = url)
                            mediaUploadedCount++
                            changed = true
                        }
                    }
                    if (changed) {
                        studentProfileDao.upsert(current)
                    }
                }
                remoteSyncDataSource.pushProfile(userId, current.toRemoteDto())
                studentProfileDao.markSynced(current.id, current.updatedAt)
                pushedCount++
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                studentProfileDao.markError(profile.id)
                failureCount++
                if (firstError == null) firstError = e.localizedMessage
            }
        }

        // 2. Push pending schedules
        for (schedule in pendingSchedules.filter { it.ownerUserId.isBlank() || it.ownerUserId == userId }) {
            try {
                remoteSyncDataSource.pushSchedule(userId, schedule.toRemoteDto())
                classScheduleDao.markSynced(schedule.id, schedule.updatedAt)
                pushedCount++
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                classScheduleDao.markError(schedule.id)
                failureCount++
                if (firstError == null) firstError = e.localizedMessage
            }
        }

        // 3. Push pending exams
        for (exam in pendingExams.filter { it.ownerUserId.isBlank() || it.ownerUserId == userId }) {
            try {
                remoteSyncDataSource.pushExam(userId, exam.toRemoteDto())
                examDao.markSynced(exam.id, exam.updatedAt)
                pushedCount++
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                examDao.markError(exam.id)
                failureCount++
                if (firstError == null) firstError = e.localizedMessage
            }
        }

        // 4. Push pending tasks (with media-first note photo upload)
        for (task in pendingTasks.filter { it.ownerUserId.isBlank() || it.ownerUserId == userId }) {
            try {
                var current = task
                val notePhotoLocalPath = current.notePhotoLocalPath
                if (!current.isDeleted &&
                    notePhotoLocalPath != null &&
                    current.notePhotoRemoteUrl == null
                ) {
                    val url = remoteMediaDataSource.uploadImage(
                        userId = userId,
                        category = "task_notes",
                        itemId = current.id,
                        localFilePath = notePhotoLocalPath
                    )
                    if (url != null) {
                        current = current.copy(notePhotoRemoteUrl = url)
                        taskDao.upsert(current)
                        mediaUploadedCount++
                    }
                }
                remoteSyncDataSource.pushTask(userId, current.toRemoteDto())
                taskDao.markSynced(current.id, current.updatedAt)
                pushedCount++
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                taskDao.markError(task.id)
                failureCount++
                if (firstError == null) firstError = e.localizedMessage
            }
        }

        // 5. Push pending academic records
        for (record in pendingAcademic.filter { it.ownerUserId.isBlank() || it.ownerUserId == userId }) {
            try {
                remoteSyncDataSource.pushAcademicRecord(userId, record.toRemoteDto())
                academicRecordDao.markSynced(record.id, record.updatedAt)
                pushedCount++
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                academicRecordDao.markError(record.id)
                failureCount++
                if (firstError == null) firstError = e.localizedMessage
            }
        }

        // 6. Pull remote changes since last watermark (schedules before exams/tasks for FK order)
        val lastSync = syncPreferences.getLastSyncTimestamp()
        var maxObservedUpdatedAt = lastSync
        try {
            val remoteProfiles = remoteSyncDataSource.pullProfilesSince(userId, lastSync)
            for (remote in remoteProfiles) {
                maxObservedUpdatedAt = maxOf(maxObservedUpdatedAt, remote.updatedAt)
                val local = studentProfileDao.getById(remote.id)
                if (local == null || remote.updatedAt > local.updatedAt) {
                    if (remote.isDeleted) {
                        if (local != null) {
                            studentProfileDao.applyRemoteSoftDelete(remote.id, remote.updatedAt)
                            pulledCount++
                        }
                    } else {
                        studentProfileDao.upsert(remote.toEntity(local))
                        pulledCount++
                    }
                }
            }

            val remoteSchedules = remoteSyncDataSource.pullSchedulesSince(userId, lastSync)
            for (remote in remoteSchedules) {
                maxObservedUpdatedAt = maxOf(maxObservedUpdatedAt, remote.updatedAt)
                val local = classScheduleDao.getById(remote.id)
                if (local == null || remote.updatedAt > local.updatedAt) {
                    if (remote.isDeleted) {
                        if (local != null) {
                            classScheduleDao.applyRemoteSoftDelete(remote.id, remote.updatedAt)
                            pulledCount++
                        }
                    } else {
                        classScheduleDao.upsert(remote.toEntity(ownerUserId = userId))
                        pulledCount++
                    }
                }
            }

            val remoteExams = remoteSyncDataSource.pullExamsSince(userId, lastSync)
            for (remote in remoteExams) {
                maxObservedUpdatedAt = maxOf(maxObservedUpdatedAt, remote.updatedAt)
                val local = examDao.getById(remote.id)
                if (local == null || remote.updatedAt > local.updatedAt) {
                    if (remote.isDeleted) {
                        if (local != null) {
                            examDao.applyRemoteSoftDelete(remote.id, remote.updatedAt)
                            pulledCount++
                        }
                    } else {
                        val validScheduleId = remote.scheduleId?.takeIf {
                            classScheduleDao.getById(it) != null
                        }
                        examDao.upsert(remote.toEntity(validScheduleId = validScheduleId, ownerUserId = userId))
                        pulledCount++
                    }
                }
            }

            val remoteTasks = remoteSyncDataSource.pullTasksSince(userId, lastSync)
            for (remote in remoteTasks) {
                maxObservedUpdatedAt = maxOf(maxObservedUpdatedAt, remote.updatedAt)
                val local = taskDao.getById(remote.id)
                if (local == null || remote.updatedAt > local.updatedAt) {
                    if (remote.isDeleted) {
                        if (local != null) {
                            taskDao.applyRemoteSoftDelete(remote.id, remote.updatedAt)
                            pulledCount++
                        }
                    } else {
                        val validScheduleId = remote.scheduleId?.takeIf {
                            classScheduleDao.getById(it) != null
                        }
                        taskDao.upsert(remote.toEntity(local = local, validScheduleId = validScheduleId, ownerUserId = userId))
                        pulledCount++
                    }
                }
            }

            val remoteRecords = remoteSyncDataSource.pullAcademicRecordsSince(userId, lastSync)
            for (remote in remoteRecords) {
                maxObservedUpdatedAt = maxOf(maxObservedUpdatedAt, remote.updatedAt)
                val local = academicRecordDao.getById(remote.id)
                if (local == null || remote.updatedAt > local.updatedAt) {
                    if (remote.isDeleted) {
                        if (local != null) {
                            academicRecordDao.applyRemoteSoftDelete(remote.id, remote.updatedAt)
                            pulledCount++
                        }
                    } else {
                        academicRecordDao.upsert(remote.toEntity(ownerUserId = userId))
                        pulledCount++
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            failureCount++
            if (firstError == null) firstError = e.localizedMessage
        }

        if (failureCount > 0) {
            val failure = SyncOutcome.Failure(
                message = firstError ?: "No se pudieron sincronizar $failureCount elementos",
                retryable = true
            )
            _lastOutcome.value = failure
            return@withLock failure
        }

        val timestamp = maxOf(lastSync, maxObservedUpdatedAt, System.currentTimeMillis())
        syncPreferences.setLastSyncTimestamp(timestamp)
        val success = SyncOutcome.Success(
            pushedCount = pushedCount,
            pulledCount = pulledCount,
            mediaUploadedCount = mediaUploadedCount,
            timestamp = timestamp
        )
        _lastOutcome.value = success
        return@withLock success
    }
}

private fun StudentProfileEntity.toRemoteDto() = RemoteStudentProfileDto(
    id = id,
    userId = userId,
    fullName = fullName,
    boleta = boleta,
    email = email,
    career = career,
    institution = institution,
    curp = curp,
    modality = modality,
    avatarRemoteUrl = avatarRemoteUrl,
    credentialFrontRemoteUrl = credentialFrontRemoteUrl,
    credentialBackRemoteUrl = credentialBackRemoteUrl,
    updatedAt = updatedAt,
    isDeleted = isDeleted
)

private fun RemoteStudentProfileDto.toEntity(local: StudentProfileEntity?) = StudentProfileEntity(
    id = id,
    userId = userId,
    fullName = fullName,
    boleta = boleta,
    email = email,
    career = career,
    institution = institution,
    curp = curp,
    modality = modality,
    avatarLocalPath = if (local?.avatarRemoteUrl == avatarRemoteUrl) local?.avatarLocalPath else null,
    avatarRemoteUrl = avatarRemoteUrl,
    credentialFrontLocalPath = if (local?.credentialFrontRemoteUrl == credentialFrontRemoteUrl) {
        local?.credentialFrontLocalPath
    } else {
        null
    },
    credentialFrontRemoteUrl = credentialFrontRemoteUrl,
    credentialBackLocalPath = if (local?.credentialBackRemoteUrl == credentialBackRemoteUrl) {
        local?.credentialBackLocalPath
    } else {
        null
    },
    credentialBackRemoteUrl = credentialBackRemoteUrl,
    syncStatus = SyncStatus.SYNCED,
    updatedAt = updatedAt,
    isDeleted = isDeleted
)

private fun ClassScheduleEntity.toRemoteDto() = RemoteClassScheduleDto(
    id = id,
    subjectName = subjectName,
    dayOfWeek = dayOfWeek,
    startMinutes = startMinutes,
    endMinutes = endMinutes,
    classroom = classroom,
    building = building,
    professor = professor,
    colorHex = colorHex,
    updatedAt = updatedAt,
    isDeleted = isDeleted
)

private fun RemoteClassScheduleDto.toEntity(ownerUserId: String = "") = ClassScheduleEntity(
    id = id,
    subjectName = subjectName,
    dayOfWeek = dayOfWeek,
    startMinutes = startMinutes,
    endMinutes = endMinutes,
    classroom = classroom,
    building = building,
    professor = professor,
    colorHex = colorHex,
    syncStatus = SyncStatus.SYNCED,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    ownerUserId = ownerUserId
)

private fun ExamEntity.toRemoteDto() = RemoteExamDto(
    id = id,
    subjectName = subjectName,
    scheduleId = scheduleId,
    examDateEpochDay = examDateEpochDay,
    examTimeMinutes = examTimeMinutes,
    classroom = classroom,
    topics = topics,
    reminderScheduledAt = reminderScheduledAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted
)

private fun RemoteExamDto.toEntity(
    validScheduleId: String?,
    ownerUserId: String = ""
) = ExamEntity(
    id = id,
    subjectName = subjectName,
    scheduleId = validScheduleId,
    examDateEpochDay = examDateEpochDay,
    examTimeMinutes = examTimeMinutes,
    classroom = classroom,
    topics = topics,
    reminderScheduledAt = reminderScheduledAt,
    syncStatus = SyncStatus.SYNCED,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    ownerUserId = ownerUserId
)

private fun TaskEntity.toRemoteDto() = RemoteTaskDto(
    id = id,
    title = title,
    description = description,
    subjectName = subjectName,
    scheduleId = scheduleId,
    dueDateEpochDay = dueDateEpochDay,
    dueTimeMinutes = dueTimeMinutes,
    priority = priority.name,
    isCompleted = isCompleted,
    notePhotoRemoteUrl = notePhotoRemoteUrl,
    reminderScheduledAt = reminderScheduledAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted
)

private fun RemoteTaskDto.toEntity(
    local: TaskEntity?,
    validScheduleId: String?,
    ownerUserId: String = ""
) = TaskEntity(
    id = id,
    title = title,
    description = description,
    subjectName = subjectName,
    scheduleId = validScheduleId,
    dueDateEpochDay = dueDateEpochDay,
    dueTimeMinutes = dueTimeMinutes,
    priority = enumValues<TaskPriority>().firstOrNull { it.name == priority } ?: TaskPriority.MEDIUM,
    isCompleted = isCompleted,
    notePhotoLocalPath = if (local?.notePhotoRemoteUrl == notePhotoRemoteUrl) {
        local?.notePhotoLocalPath
    } else {
        null
    },
    notePhotoRemoteUrl = notePhotoRemoteUrl,
    reminderScheduledAt = reminderScheduledAt,
    syncStatus = SyncStatus.SYNCED,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    ownerUserId = ownerUserId
)

private fun AcademicRecordEntity.toRemoteDto() = RemoteAcademicRecordDto(
    id = id,
    subjectName = subjectName,
    semester = semester,
    periodLabel = periodLabel,
    grade = grade,
    credits = credits,
    isInProgress = isInProgress,
    updatedAt = updatedAt,
    isDeleted = isDeleted
)

private fun RemoteAcademicRecordDto.toEntity(ownerUserId: String = "") = AcademicRecordEntity(
    id = id,
    subjectName = subjectName,
    semester = semester,
    periodLabel = periodLabel,
    grade = grade,
    credits = credits,
    isInProgress = isInProgress,
    syncStatus = SyncStatus.SYNCED,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    ownerUserId = ownerUserId
)
