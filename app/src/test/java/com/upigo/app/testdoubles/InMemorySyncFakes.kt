package com.upigo.app.testdoubles

import com.upigo.app.data.local.dao.AcademicRecordDao
import com.upigo.app.data.local.dao.ClassScheduleDao
import com.upigo.app.data.local.dao.ExamDao
import com.upigo.app.data.local.dao.StudentProfileDao
import com.upigo.app.data.local.dao.TaskDao
import com.upigo.app.data.local.entity.AcademicRecordEntity
import com.upigo.app.data.local.entity.ClassScheduleEntity
import com.upigo.app.data.local.entity.ExamEntity
import com.upigo.app.data.local.entity.StudentProfileEntity
import com.upigo.app.data.local.entity.SubjectScheduleWithAssessments
import com.upigo.app.data.local.entity.SyncStatus
import com.upigo.app.data.local.entity.TaskEntity
import com.upigo.app.data.remote.CloudConfigProvider
import com.upigo.app.data.remote.RemoteAuthDataSource
import com.upigo.app.data.remote.RemoteAuthResult
import com.upigo.app.data.remote.RemoteMediaDataSource
import com.upigo.app.data.remote.RemoteSyncDataSource
import com.upigo.app.data.remote.dto.RemoteAcademicRecordDto
import com.upigo.app.data.remote.dto.RemoteClassScheduleDto
import com.upigo.app.data.remote.dto.RemoteExamDto
import com.upigo.app.data.remote.dto.RemoteStudentProfileDto
import com.upigo.app.data.remote.dto.RemoteTaskDto
import com.upigo.app.data.sync.NetworkMonitor
import com.upigo.app.data.sync.SyncPreferences
import com.upigo.app.data.sync.SyncWorkScheduler
import com.upigo.app.domain.model.Exam
import com.upigo.app.domain.model.StudyTask
import com.upigo.app.domain.repository.ReminderHook
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

class FakeStudentProfileDao : StudentProfileDao {
    private val store = MutableStateFlow<Map<String, StudentProfileEntity>>(emptyMap())

    override fun observeByUserId(userId: String): Flow<StudentProfileEntity?> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted && it.userId == userId }
                .maxByOrNull { it.updatedAt }
        }

    override fun observeActiveProfile(): Flow<StudentProfileEntity?> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted }
                .maxByOrNull { it.updatedAt }
        }

    override suspend fun getById(id: String): StudentProfileEntity? = store.value[id]

    override suspend fun getByUserId(userId: String): StudentProfileEntity? =
        store.value.values
            .filter { !it.isDeleted && it.userId == userId }
            .maxByOrNull { it.updatedAt }

    override suspend fun upsert(entity: StudentProfileEntity) {
        store.value = store.value + (entity.id to entity)
    }

    override suspend fun softDelete(id: String, updatedAt: Long, status: SyncStatus) {
        val current = store.value[id] ?: return
        store.value = store.value + (id to current.copy(isDeleted = true, syncStatus = status, updatedAt = updatedAt))
    }

    override suspend fun applyRemoteSoftDelete(id: String, updatedAt: Long) {
        val current = store.value[id] ?: return
        store.value = store.value + (id to current.copy(isDeleted = true, syncStatus = SyncStatus.SYNCED, updatedAt = updatedAt))
    }

    override suspend fun getPendingForSync(): List<StudentProfileEntity> =
        store.value.values.filter { it.syncStatus != SyncStatus.SYNCED }

    override fun observePendingCount(): Flow<Int> =
        store.map { map -> map.values.count { it.syncStatus != SyncStatus.SYNCED } }

    override suspend fun markSynced(id: String, expectedUpdatedAt: Long) {
        val current = store.value[id] ?: return
        if (current.updatedAt == expectedUpdatedAt) {
            store.value = store.value + (id to current.copy(syncStatus = SyncStatus.SYNCED))
        }
    }

    override suspend fun markError(id: String) {
        val current = store.value[id] ?: return
        store.value = store.value + (id to current.copy(syncStatus = SyncStatus.ERROR))
    }
}

class FakeClassScheduleDao : ClassScheduleDao {
    private val store = MutableStateFlow<Map<String, ClassScheduleEntity>>(emptyMap())

    override fun observeAllActive(): Flow<List<ClassScheduleEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted }
                .sortedWith(compareBy({ it.dayOfWeek }, { it.startMinutes }))
        }

    override fun observeAllActiveByUser(ownerUserId: String): Flow<List<ClassScheduleEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted && it.ownerUserId == ownerUserId }
                .sortedWith(compareBy({ it.dayOfWeek }, { it.startMinutes }))
        }

    override fun observeByDay(dayOfWeek: Int): Flow<List<ClassScheduleEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted && it.dayOfWeek == dayOfWeek }
                .sortedBy { it.startMinutes }
        }

    override fun observeByDayAndUser(dayOfWeek: Int, ownerUserId: String): Flow<List<ClassScheduleEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted && it.ownerUserId == ownerUserId && it.dayOfWeek == dayOfWeek }
                .sortedBy { it.startMinutes }
        }

    override fun observeSchedulesWithAssessments(): Flow<List<SubjectScheduleWithAssessments>> =
        observeAllActive().map { list ->
            list.map { SubjectScheduleWithAssessments(it, emptyList(), emptyList()) }
        }

    override suspend fun getById(id: String): ClassScheduleEntity? = store.value[id]

    override suspend fun upsert(entity: ClassScheduleEntity) {
        store.value = store.value + (entity.id to entity)
    }

    override suspend fun softDelete(id: String, updatedAt: Long, status: SyncStatus) {
        val current = store.value[id] ?: return
        store.value = store.value + (id to current.copy(isDeleted = true, syncStatus = status, updatedAt = updatedAt))
    }

    override suspend fun applyRemoteSoftDelete(id: String, updatedAt: Long) {
        val current = store.value[id] ?: return
        store.value = store.value + (id to current.copy(isDeleted = true, syncStatus = SyncStatus.SYNCED, updatedAt = updatedAt))
    }

    override suspend fun getPendingForSync(): List<ClassScheduleEntity> =
        store.value.values.filter { it.syncStatus != SyncStatus.SYNCED }

    override fun observePendingCount(): Flow<Int> =
        store.map { map -> map.values.count { it.syncStatus != SyncStatus.SYNCED } }

    override suspend fun markSynced(id: String, expectedUpdatedAt: Long) {
        val current = store.value[id] ?: return
        if (current.updatedAt == expectedUpdatedAt) {
            store.value = store.value + (id to current.copy(syncStatus = SyncStatus.SYNCED))
        }
    }

    override suspend fun markError(id: String) {
        val current = store.value[id] ?: return
        store.value = store.value + (id to current.copy(syncStatus = SyncStatus.ERROR))
    }
}

class FakeExamDao : ExamDao {
    private val store = MutableStateFlow<Map<String, ExamEntity>>(emptyMap())

    override fun observeAllActive(): Flow<List<ExamEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted }
                .sortedWith(compareBy({ it.examDateEpochDay }, { it.examTimeMinutes }))
        }

    override fun observeAllActiveByUser(ownerUserId: String): Flow<List<ExamEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted && it.ownerUserId == ownerUserId }
                .sortedWith(compareBy({ it.examDateEpochDay }, { it.examTimeMinutes }))
        }

    override fun observeUpcoming(fromEpochDay: Long): Flow<List<ExamEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted && it.examDateEpochDay >= fromEpochDay }
                .sortedWith(compareBy({ it.examDateEpochDay }, { it.examTimeMinutes }))
        }

    override fun observeUpcomingByUser(fromEpochDay: Long, ownerUserId: String): Flow<List<ExamEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted && it.ownerUserId == ownerUserId && it.examDateEpochDay >= fromEpochDay }
                .sortedWith(compareBy({ it.examDateEpochDay }, { it.examTimeMinutes }))
        }

    override fun observeByDate(epochDay: Long): Flow<List<ExamEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted && it.examDateEpochDay == epochDay }
                .sortedBy { it.examTimeMinutes }
        }

    override suspend fun getById(id: String): ExamEntity? = store.value[id]

    override suspend fun upsert(entity: ExamEntity) {
        store.value = store.value + (entity.id to entity)
    }

    override suspend fun softDelete(id: String, updatedAt: Long, status: SyncStatus) {
        val current = store.value[id] ?: return
        store.value = store.value + (id to current.copy(isDeleted = true, syncStatus = status, updatedAt = updatedAt))
    }

    override suspend fun applyRemoteSoftDelete(id: String, updatedAt: Long) {
        val current = store.value[id] ?: return
        store.value = store.value + (id to current.copy(isDeleted = true, syncStatus = SyncStatus.SYNCED, updatedAt = updatedAt))
    }

    override suspend fun getPendingForSync(): List<ExamEntity> =
        store.value.values.filter { it.syncStatus != SyncStatus.SYNCED }

    override fun observePendingCount(): Flow<Int> =
        store.map { map -> map.values.count { it.syncStatus != SyncStatus.SYNCED } }

    override suspend fun markSynced(id: String, expectedUpdatedAt: Long) {
        val current = store.value[id] ?: return
        if (current.updatedAt == expectedUpdatedAt) {
            store.value = store.value + (id to current.copy(syncStatus = SyncStatus.SYNCED))
        }
    }

    override suspend fun markError(id: String) {
        val current = store.value[id] ?: return
        store.value = store.value + (id to current.copy(syncStatus = SyncStatus.ERROR))
    }
}

class FakeTaskDao : TaskDao {
    private val store = MutableStateFlow<Map<String, TaskEntity>>(emptyMap())

    override fun observeAllActive(): Flow<List<TaskEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted }
                .sortedWith(compareBy({ it.isCompleted }, { it.dueDateEpochDay }, { it.dueTimeMinutes }))
        }

    override fun observeAllActiveByUser(ownerUserId: String): Flow<List<TaskEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted && it.ownerUserId == ownerUserId }
                .sortedWith(compareBy({ it.isCompleted }, { it.dueDateEpochDay }, { it.dueTimeMinutes }))
        }

    override fun observePendingTasks(): Flow<List<TaskEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted && !it.isCompleted }
                .sortedWith(compareBy({ it.dueDateEpochDay }, { it.dueTimeMinutes }))
        }

    override fun observePendingTasksByUser(ownerUserId: String): Flow<List<TaskEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted && it.ownerUserId == ownerUserId && !it.isCompleted }
                .sortedWith(compareBy({ it.dueDateEpochDay }, { it.dueTimeMinutes }))
        }

    override fun observeByDate(epochDay: Long): Flow<List<TaskEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted && it.dueDateEpochDay == epochDay }
                .sortedWith(compareBy({ it.isCompleted }, { it.dueTimeMinutes }))
        }

    override suspend fun getById(id: String): TaskEntity? = store.value[id]

    override suspend fun upsert(entity: TaskEntity) {
        store.value = store.value + (entity.id to entity)
    }

    override suspend fun updateCompletion(
        id: String,
        isCompleted: Boolean,
        updatedAt: Long,
        status: SyncStatus
    ) {
        val current = store.value[id] ?: return
        store.value = store.value + (id to current.copy(isCompleted = isCompleted, syncStatus = status, updatedAt = updatedAt))
    }

    override suspend fun softDelete(id: String, updatedAt: Long, status: SyncStatus) {
        val current = store.value[id] ?: return
        store.value = store.value + (id to current.copy(isDeleted = true, syncStatus = status, updatedAt = updatedAt))
    }

    override suspend fun applyRemoteSoftDelete(id: String, updatedAt: Long) {
        val current = store.value[id] ?: return
        store.value = store.value + (id to current.copy(isDeleted = true, syncStatus = SyncStatus.SYNCED, updatedAt = updatedAt))
    }

    override suspend fun getPendingForSync(): List<TaskEntity> =
        store.value.values.filter { it.syncStatus != SyncStatus.SYNCED }

    override fun observePendingCount(): Flow<Int> =
        store.map { map -> map.values.count { it.syncStatus != SyncStatus.SYNCED } }

    override suspend fun markSynced(id: String, expectedUpdatedAt: Long) {
        val current = store.value[id] ?: return
        if (current.updatedAt == expectedUpdatedAt) {
            store.value = store.value + (id to current.copy(syncStatus = SyncStatus.SYNCED))
        }
    }

    override suspend fun markError(id: String) {
        val current = store.value[id] ?: return
        store.value = store.value + (id to current.copy(syncStatus = SyncStatus.ERROR))
    }
}

class FakeAcademicRecordDao : AcademicRecordDao {
    private val store = MutableStateFlow<Map<String, AcademicRecordEntity>>(emptyMap())

    override fun observeAllActive(): Flow<List<AcademicRecordEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted }
                .sortedWith(compareBy({ it.semester }, { it.subjectName }))
        }

    override fun observeAllActiveByUser(ownerUserId: String): Flow<List<AcademicRecordEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted && it.ownerUserId == ownerUserId }
                .sortedWith(compareBy({ it.semester }, { it.subjectName }))
        }

    override fun observeBySemester(semester: Int): Flow<List<AcademicRecordEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted && it.semester == semester }
                .sortedBy { it.subjectName }
        }

    override fun observeBySemesterAndUser(semester: Int, ownerUserId: String): Flow<List<AcademicRecordEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted && it.ownerUserId == ownerUserId && it.semester == semester }
                .sortedBy { it.subjectName }
        }

    override suspend fun getById(id: String): AcademicRecordEntity? = store.value[id]

    override suspend fun upsert(entity: AcademicRecordEntity) {
        store.value = store.value + (entity.id to entity)
    }

    override suspend fun softDelete(id: String, updatedAt: Long, status: SyncStatus) {
        val current = store.value[id] ?: return
        store.value = store.value + (id to current.copy(isDeleted = true, syncStatus = status, updatedAt = updatedAt))
    }

    override suspend fun applyRemoteSoftDelete(id: String, updatedAt: Long) {
        val current = store.value[id] ?: return
        store.value = store.value + (id to current.copy(isDeleted = true, syncStatus = SyncStatus.SYNCED, updatedAt = updatedAt))
    }

    override suspend fun getPendingForSync(): List<AcademicRecordEntity> =
        store.value.values.filter { it.syncStatus != SyncStatus.SYNCED }

    override fun observePendingCount(): Flow<Int> =
        store.map { map -> map.values.count { it.syncStatus != SyncStatus.SYNCED } }

    override suspend fun markSynced(id: String, expectedUpdatedAt: Long) {
        val current = store.value[id] ?: return
        if (current.updatedAt == expectedUpdatedAt) {
            store.value = store.value + (id to current.copy(syncStatus = SyncStatus.SYNCED))
        }
    }

    override suspend fun markError(id: String) {
        val current = store.value[id] ?: return
        store.value = store.value + (id to current.copy(syncStatus = SyncStatus.ERROR))
    }
}

class FakeSyncWorkScheduler : SyncWorkScheduler {
    var enqueueCount: Int = 0
        private set

    override fun enqueueConnectedSync() {
        enqueueCount++
    }
}

class FakeSyncPreferences(initialTimestamp: Long = 0L) : SyncPreferences {
    var timestamp: Long = initialTimestamp
    override suspend fun getLastSyncTimestamp(): Long = timestamp
    override suspend fun setLastSyncTimestamp(timestampMillis: Long) {
        timestamp = timestampMillis
    }
}

class FakeCloudConfigProvider(override var isCloudConfigured: Boolean = false) : CloudConfigProvider

class FakeNetworkMonitor(initialOnline: Boolean = true) : NetworkMonitor {
    private val _isOnline = MutableStateFlow(initialOnline)
    override val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    fun setOnline(online: Boolean) {
        _isOnline.value = online
    }

    override fun isCurrentlyOnline(): Boolean = _isOnline.value
}

class FakeReminderHook : ReminderHook {
    val events = mutableListOf<String>()

    override suspend fun onExamUpserted(exam: Exam) {
        events += "exam_upsert:${exam.id}"
    }

    override suspend fun onExamDeleted(examId: String) {
        events += "exam_delete:$examId"
    }

    override suspend fun onTaskUpserted(task: StudyTask) {
        events += "task_upsert:${task.id}"
    }

    override suspend fun onTaskDeleted(taskId: String) {
        events += "task_delete:$taskId"
    }
}

class FakeRemoteAuthDataSource(
    override var isCloudAvailable: Boolean = true,
    var userId: String? = "remote-user-1",
    var email: String? = "student@ipn.mx"
) : RemoteAuthDataSource {

    override fun currentRemoteUserId(): String? = userId
    override fun currentRemoteUserEmail(): String? = email

    override suspend fun signIn(email: String, password: String): RemoteAuthResult {
        if (!isCloudAvailable) return RemoteAuthResult.CloudUnavailable
        val uid = userId ?: "remote-user-1"
        this.email = email
        return RemoteAuthResult.Success(uid, email, "Estudiante")
    }

    override suspend fun register(
        fullName: String,
        email: String,
        password: String
    ): RemoteAuthResult {
        if (!isCloudAvailable) return RemoteAuthResult.CloudUnavailable
        val uid = userId ?: "remote-user-1"
        this.email = email
        return RemoteAuthResult.Success(uid, email, fullName)
    }

    override suspend fun signOut() {
        userId = null
        email = null
    }
}

class FakeRemoteMediaDataSource : RemoteMediaDataSource {
    val uploads = mutableListOf<Triple<String, String, String>>()
    var failNextUpload: Boolean = false

    override suspend fun uploadImage(
        userId: String,
        category: String,
        itemId: String,
        localFilePath: String
    ): String? {
        if (failNextUpload) {
            failNextUpload = false
            throw IllegalStateException("Storage upload failed")
        }
        uploads += Triple(category, itemId, localFilePath)
        return "https://storage.example.com/$userId/$category/$itemId.jpg"
    }
}

class FakeRemoteSyncDataSource : RemoteSyncDataSource {
    val profiles = linkedMapOf<String, RemoteStudentProfileDto>()
    val schedules = linkedMapOf<String, RemoteClassScheduleDto>()
    val exams = linkedMapOf<String, RemoteExamDto>()
    val tasks = linkedMapOf<String, RemoteTaskDto>()
    val records = linkedMapOf<String, RemoteAcademicRecordDto>()

    var failNextScheduleId: String? = null
    var failPull: Boolean = false

    override suspend fun pushProfile(userId: String, dto: RemoteStudentProfileDto) {
        val existing = profiles[dto.id]
        if (existing == null || dto.updatedAt >= existing.updatedAt) {
            profiles[dto.id] = dto
        }
    }

    override suspend fun pullProfilesSince(userId: String, sinceUpdatedAt: Long): List<RemoteStudentProfileDto> {
        if (failPull) throw IllegalStateException("Pull failed")
        return profiles.values.filter { it.updatedAt > sinceUpdatedAt }
    }

    override suspend fun pushSchedule(userId: String, dto: RemoteClassScheduleDto) {
        if (failNextScheduleId == dto.id) {
            failNextScheduleId = null
            throw IllegalStateException("Transient Firestore push failure")
        }
        val existing = schedules[dto.id]
        if (existing == null || dto.updatedAt >= existing.updatedAt) {
            schedules[dto.id] = dto
        }
    }

    override suspend fun pullSchedulesSince(userId: String, sinceUpdatedAt: Long): List<RemoteClassScheduleDto> {
        if (failPull) throw IllegalStateException("Pull failed")
        return schedules.values.filter { it.updatedAt > sinceUpdatedAt }
    }

    override suspend fun pushExam(userId: String, dto: RemoteExamDto) {
        val existing = exams[dto.id]
        if (existing == null || dto.updatedAt >= existing.updatedAt) {
            exams[dto.id] = dto
        }
    }

    override suspend fun pullExamsSince(userId: String, sinceUpdatedAt: Long): List<RemoteExamDto> {
        if (failPull) throw IllegalStateException("Pull failed")
        return exams.values.filter { it.updatedAt > sinceUpdatedAt }
    }

    override suspend fun pushTask(userId: String, dto: RemoteTaskDto) {
        val existing = tasks[dto.id]
        if (existing == null || dto.updatedAt >= existing.updatedAt) {
            tasks[dto.id] = dto
        }
    }

    override suspend fun pullTasksSince(userId: String, sinceUpdatedAt: Long): List<RemoteTaskDto> {
        if (failPull) throw IllegalStateException("Pull failed")
        return tasks.values.filter { it.updatedAt > sinceUpdatedAt }
    }

    override suspend fun pushAcademicRecord(userId: String, dto: RemoteAcademicRecordDto) {
        val existing = records[dto.id]
        if (existing == null || dto.updatedAt >= existing.updatedAt) {
            records[dto.id] = dto
        }
    }

    override suspend fun pullAcademicRecordsSince(userId: String, sinceUpdatedAt: Long): List<RemoteAcademicRecordDto> {
        if (failPull) throw IllegalStateException("Pull failed")
        return records.values.filter { it.updatedAt > sinceUpdatedAt }
    }
}
