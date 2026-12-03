package com.upigo.app.testdoubles

import com.upigo.app.domain.model.AcademicRecord
import com.upigo.app.domain.model.AuthSession
import com.upigo.app.domain.model.ClassSchedule
import com.upigo.app.domain.model.Exam
import com.upigo.app.domain.model.StudentCredential
import com.upigo.app.domain.model.StudyTask
import com.upigo.app.domain.model.SyncOutcome
import com.upigo.app.domain.model.SyncStatus
import com.upigo.app.domain.model.SyncSummary
import com.upigo.app.domain.model.ThemeMode
import com.upigo.app.domain.model.UserSettings
import com.upigo.app.domain.repository.AcademicRepository
import com.upigo.app.domain.repository.AgendaRepository
import com.upigo.app.domain.repository.AuthRepository
import com.upigo.app.domain.repository.CredentialRepository
import com.upigo.app.domain.repository.ScheduleRepository
import com.upigo.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class FakeAuthRepository(
    override var isCloudConfigured: Boolean = false
) : AuthRepository {

    val sessionFlow = MutableStateFlow(
        AuthSession(
            isLoggedIn = false,
            userId = "",
            email = "",
            isLocalMode = true,
            isCloudConfigured = isCloudConfigured
        )
    )
    var loginCount: Int = 0
    var registerCount: Int = 0
    var demoLoginCount: Int = 0
    var lastDemoUserId: String? = null
    var signOutCount: Int = 0
    var nextLoginFailure: Throwable? = null
    var nextRegisterFailure: Throwable? = null

    override fun observeSession(): Flow<AuthSession> = sessionFlow

    override suspend fun loginAsDemoUser(demoUserId: String): Result<AuthSession> {
        demoLoginCount++
        lastDemoUserId = demoUserId
        val session = AuthSession(
            isLoggedIn = true,
            userId = demoUserId,
            email = "$demoUserId@demo.ipn.mx",
            isLocalMode = true,
            isCloudConfigured = isCloudConfigured
        )
        sessionFlow.value = session
        return Result.success(session)
    }

    override suspend fun login(email: String, password: String): Result<AuthSession> {
        loginCount++
        nextLoginFailure?.let { return Result.failure(it) }
        val session = AuthSession(
            isLoggedIn = true,
            userId = "user-${email.hashCode()}",
            email = email,
            isLocalMode = !isCloudConfigured,
            isCloudConfigured = isCloudConfigured
        )
        sessionFlow.value = session
        return Result.success(session)
    }

    override suspend fun register(
        fullName: String,
        boleta: String,
        email: String,
        password: String,
        career: String,
        institution: String
    ): Result<AuthSession> {
        registerCount++
        nextRegisterFailure?.let { return Result.failure(it) }
        val session = AuthSession(
            isLoggedIn = true,
            userId = "user-${email.hashCode()}",
            email = email,
            isLocalMode = !isCloudConfigured,
            isCloudConfigured = isCloudConfigured
        )
        sessionFlow.value = session
        return Result.success(session)
    }

    override suspend fun signOut() {
        signOutCount++
        sessionFlow.value = sessionFlow.value.copy(isLoggedIn = false)
    }
}

class FakeCredentialRepository(
    initialCredential: StudentCredential? = null
) : CredentialRepository {

    private val store = MutableStateFlow(initialCredential)
    var failFlow: Boolean = false
    var saveCount: Int = 0
    var updatePhotosCount: Int = 0

    override fun observeCredential(): Flow<StudentCredential?> = flow {
        if (failFlow) throw IllegalStateException("Credential flow error")
        store.collect { emit(it) }
    }

    override suspend fun saveCredential(credential: StudentCredential): Result<Unit> {
        saveCount++
        val resolved = credential.copy(
            id = credential.id.ifBlank { "cred-1" },
            userId = credential.userId.ifBlank { "user-1" },
            syncStatus = SyncStatus.PENDING
        )
        store.value = resolved
        return Result.success(Unit)
    }

    override suspend fun updatePhotos(
        id: String,
        avatarLocalPath: String?,
        frontLocalPath: String?,
        backLocalPath: String?
    ): Result<Unit> {
        updatePhotosCount++
        val current = store.value ?: return Result.failure(IllegalStateException("Missing credential"))
        store.value = current.copy(
            avatarLocalPath = avatarLocalPath ?: current.avatarLocalPath,
            credentialFrontLocalPath = frontLocalPath ?: current.credentialFrontLocalPath,
            credentialBackLocalPath = backLocalPath ?: current.credentialBackLocalPath,
            syncStatus = SyncStatus.PENDING
        )
        return Result.success(Unit)
    }
}

class FakeScheduleRepository(
    initialItems: List<ClassSchedule> = emptyList()
) : ScheduleRepository {

    private val store = MutableStateFlow(initialItems)
    var failFlow: Boolean = false
    var upsertCount: Int = 0
    var deleteCount: Int = 0

    override fun observeAllSchedules(): Flow<List<ClassSchedule>> = flow {
        if (failFlow) throw IllegalStateException("Schedule flow error")
        store.collect { emit(it) }
    }

    override fun observeSchedulesByDay(dayOfWeek: Int): Flow<List<ClassSchedule>> =
        observeAllSchedules().map { list ->
            list.filter { it.dayOfWeek == dayOfWeek }.sortedBy { it.startMinutes }
        }

    override suspend fun getScheduleById(id: String): ClassSchedule? =
        store.value.firstOrNull { it.id == id }

    override suspend fun upsertSchedule(schedule: ClassSchedule): Result<Unit> {
        upsertCount++
        val resolvedId = schedule.id.ifBlank { UUID.randomUUID().toString() }
        val updated = schedule.copy(id = resolvedId, syncStatus = SyncStatus.PENDING)
        store.value = store.value.filterNot { it.id == resolvedId } + updated
        return Result.success(Unit)
    }

    override suspend fun deleteSchedule(id: String): Result<Unit> {
        deleteCount++
        store.value = store.value.filterNot { it.id == id }
        return Result.success(Unit)
    }
}

class FakeAgendaRepository(
    initialExams: List<Exam> = emptyList(),
    initialTasks: List<StudyTask> = emptyList()
) : AgendaRepository {

    private val examsStore = MutableStateFlow(initialExams)
    private val tasksStore = MutableStateFlow(initialTasks)
    var failFlow: Boolean = false
    var examUpsertCount: Int = 0
    var taskUpsertCount: Int = 0
    var examDeleteCount: Int = 0
    var taskDeleteCount: Int = 0

    override fun observeExams(): Flow<List<Exam>> = flow {
        if (failFlow) throw IllegalStateException("Exam flow error")
        examsStore.collect { emit(it) }
    }

    override fun observeUpcomingExams(fromEpochDay: Long): Flow<List<Exam>> =
        observeExams().map { list -> list.filter { it.examDateEpochDay >= fromEpochDay } }

    override suspend fun getExamById(id: String): Exam? =
        examsStore.value.firstOrNull { it.id == id }

    override suspend fun upsertExam(exam: Exam): Result<Unit> {
        examUpsertCount++
        val resolvedId = exam.id.ifBlank { UUID.randomUUID().toString() }
        val updated = exam.copy(id = resolvedId, syncStatus = SyncStatus.PENDING)
        examsStore.value = examsStore.value.filterNot { it.id == resolvedId } + updated
        return Result.success(Unit)
    }

    override suspend fun deleteExam(id: String): Result<Unit> {
        examDeleteCount++
        examsStore.value = examsStore.value.filterNot { it.id == id }
        return Result.success(Unit)
    }

    override fun observeTasks(): Flow<List<StudyTask>> = flow {
        if (failFlow) throw IllegalStateException("Task flow error")
        tasksStore.collect { emit(it) }
    }

    override fun observePendingTasks(): Flow<List<StudyTask>> =
        observeTasks().map { list -> list.filter { !it.isCompleted } }

    override suspend fun getTaskById(id: String): StudyTask? =
        tasksStore.value.firstOrNull { it.id == id }

    override suspend fun upsertTask(task: StudyTask): Result<Unit> {
        taskUpsertCount++
        val resolvedId = task.id.ifBlank { UUID.randomUUID().toString() }
        val updated = task.copy(id = resolvedId, syncStatus = SyncStatus.PENDING)
        tasksStore.value = tasksStore.value.filterNot { it.id == resolvedId } + updated
        return Result.success(Unit)
    }

    override suspend fun toggleTaskCompleted(id: String, isCompleted: Boolean): Result<Unit> {
        tasksStore.value = tasksStore.value.map {
            if (it.id == id) it.copy(isCompleted = isCompleted, syncStatus = SyncStatus.PENDING) else it
        }
        return Result.success(Unit)
    }

    override suspend fun deleteTask(id: String): Result<Unit> {
        taskDeleteCount++
        tasksStore.value = tasksStore.value.filterNot { it.id == id }
        return Result.success(Unit)
    }
}

class FakeAcademicRepository(
    initialRecords: List<AcademicRecord> = emptyList()
) : AcademicRepository {

    private val store = MutableStateFlow(initialRecords)
    var failFlow: Boolean = false
    var upsertCount: Int = 0
    var deleteCount: Int = 0

    override fun observeRecords(): Flow<List<AcademicRecord>> = flow {
        if (failFlow) throw IllegalStateException("Academic flow error")
        store.collect { emit(it) }
    }

    override suspend fun getRecordById(id: String): AcademicRecord? =
        store.value.firstOrNull { it.id == id }

    override suspend fun upsertRecord(record: AcademicRecord): Result<Unit> {
        upsertCount++
        val resolvedId = record.id.ifBlank { UUID.randomUUID().toString() }
        val updated = record.copy(
            id = resolvedId,
            grade = if (record.isInProgress) null else record.grade,
            syncStatus = SyncStatus.PENDING
        )
        store.value = store.value.filterNot { it.id == resolvedId } + updated
        return Result.success(Unit)
    }

    override suspend fun deleteRecord(id: String): Result<Unit> {
        deleteCount++
        store.value = store.value.filterNot { it.id == id }
        return Result.success(Unit)
    }
}

class FakeSettingsRepository(
    initialSettings: UserSettings = UserSettings(),
    initialSummary: SyncSummary = SyncSummary(
        pendingCount = 0,
        lastSyncTimestamp = 0L,
        isCloudConfigured = false,
        isOnline = false
    )
) : SettingsRepository {

    val settingsStore = MutableStateFlow(initialSettings)
    val summaryStore = MutableStateFlow(initialSummary)
    var failFlow: Boolean = false
    var nextSyncOutcome: SyncOutcome = SyncOutcome.LocalOnly(0)

    override fun observeSettings(): Flow<UserSettings> = flow {
        if (failFlow) throw IllegalStateException("Settings flow error")
        settingsStore.collect { emit(it) }
    }

    override fun observeSyncSummary(): Flow<SyncSummary> = flow {
        if (failFlow) throw IllegalStateException("Sync summary flow error")
        summaryStore.collect { emit(it) }
    }

    override suspend fun updateInstitutionName(name: String) {
        settingsStore.value = settingsStore.value.copy(institutionName = name.trim())
    }

    override suspend fun updateThemeMode(mode: ThemeMode) {
        settingsStore.value = settingsStore.value.copy(themeMode = mode)
    }

    override suspend fun updateReminderLeadMinutes(minutes: Int) {
        settingsStore.value = settingsStore.value.copy(reminderLeadMinutes = minutes)
    }

    override suspend fun triggerManualSync(): SyncOutcome = nextSyncOutcome
}
