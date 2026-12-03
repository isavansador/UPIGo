package com.upigo.app.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.cash.turbine.test
import com.upigo.app.data.local.preferences.UserPreferencesDataStore
import com.upigo.app.data.sync.SyncCoordinator
import com.upigo.app.domain.model.AcademicRecord
import com.upigo.app.domain.model.ClassSchedule
import com.upigo.app.domain.model.Exam
import com.upigo.app.domain.model.StudentCredential
import com.upigo.app.domain.model.StudyTask
import com.upigo.app.domain.model.SyncOutcome
import com.upigo.app.domain.model.SyncStatus
import com.upigo.app.domain.model.TaskPriority
import com.upigo.app.testdoubles.FakeAcademicRecordDao
import com.upigo.app.testdoubles.FakeClassScheduleDao
import com.upigo.app.testdoubles.FakeCloudConfigProvider
import com.upigo.app.testdoubles.FakeExamDao
import com.upigo.app.testdoubles.FakeNetworkMonitor
import com.upigo.app.testdoubles.FakeReminderHook
import com.upigo.app.testdoubles.FakeRemoteAuthDataSource
import com.upigo.app.testdoubles.FakeRemoteMediaDataSource
import com.upigo.app.testdoubles.FakeRemoteSyncDataSource
import com.upigo.app.testdoubles.FakeStudentProfileDao
import com.upigo.app.testdoubles.FakeSyncPreferences
import com.upigo.app.testdoubles.FakeSyncWorkScheduler
import com.upigo.app.testdoubles.FakeTaskDao
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import com.upigo.app.data.local.entity.SyncStatus as EntitySyncStatus

class OfflineQueueRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createCoordinator(
        profileDao: FakeStudentProfileDao = FakeStudentProfileDao(),
        scheduleDao: FakeClassScheduleDao = FakeClassScheduleDao(),
        examDao: FakeExamDao = FakeExamDao(),
        taskDao: FakeTaskDao = FakeTaskDao(),
        academicDao: FakeAcademicRecordDao = FakeAcademicRecordDao(),
        scheduler: FakeSyncWorkScheduler = FakeSyncWorkScheduler(),
        cloudConfig: FakeCloudConfigProvider = FakeCloudConfigProvider(false)
    ): SyncCoordinator = SyncCoordinator(
        syncWorkScheduler = scheduler,
        syncPreferences = FakeSyncPreferences(),
        cloudConfigProvider = cloudConfig,
        remoteAuthDataSource = FakeRemoteAuthDataSource(),
        remoteSyncDataSource = FakeRemoteSyncDataSource(),
        remoteMediaDataSource = FakeRemoteMediaDataSource(),
        studentProfileDao = profileDao,
        classScheduleDao = scheduleDao,
        examDao = examDao,
        taskDao = taskDao,
        academicRecordDao = academicDao
    )

    @Test
    fun `schedule upsert queues PENDING and softDelete hides from Flow while remaining in sync queue`() =
        runTest {
            val scheduleDao = FakeClassScheduleDao()
            val scheduler = FakeSyncWorkScheduler()
            val repo = ScheduleRepositoryImpl(scheduleDao, createCoordinator(scheduleDao = scheduleDao, scheduler = scheduler))

            val schedule = ClassSchedule(
                id = "sch-1",
                subjectName = "Bases de Datos",
                dayOfWeek = 1,
                startMinutes = 540,
                endMinutes = 630,
                classroom = "204",
                building = "Graduados",
                professor = "Dr. Pérez",
                colorHex = 0xFF6C1D45L
            )

            repo.observeAllSchedules().test {
                assertTrue(awaitItem().isEmpty())

                assertTrue(repo.upsertSchedule(schedule).isSuccess)
                val activeAfterUpsert = awaitItem()
                assertEquals(1, activeAfterUpsert.size)
                assertEquals(SyncStatus.PENDING, activeAfterUpsert.first().syncStatus)
                assertEquals(1, scheduler.enqueueCount)

                assertTrue(repo.deleteSchedule("sch-1").isSuccess)
                assertTrue(awaitItem().isEmpty())
                assertEquals(2, scheduler.enqueueCount)

                val pending = scheduleDao.getPendingForSync()
                assertEquals(1, pending.size)
                assertTrue(pending.first().isDeleted)
                assertEquals(EntitySyncStatus.PENDING, pending.first().syncStatus)

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `agenda repository triggers reminder hooks queues PENDING and handles soft deletes`() =
        runTest {
            val examDao = FakeExamDao()
            val taskDao = FakeTaskDao()
            val scheduler = FakeSyncWorkScheduler()
            val reminderHook = FakeReminderHook()
            val repo = AgendaRepositoryImpl(
                examDao = examDao,
                taskDao = taskDao,
                reminderHook = reminderHook,
                syncCoordinator = createCoordinator(
                    examDao = examDao,
                    taskDao = taskDao,
                    scheduler = scheduler
                )
            )

            val exam = Exam(
                id = "ex-1",
                subjectName = "Sistemas Operativos",
                examDateEpochDay = 20100L,
                examTimeMinutes = 600,
                classroom = "101",
                topics = "Hilos y semáforos"
            )
            assertTrue(repo.upsertExam(exam).isSuccess)
            assertTrue(repo.deleteExam("ex-1").isSuccess)

            val task = StudyTask(
                id = "task-1",
                title = "Práctica 3",
                description = "Mutex en C",
                subjectName = "Sistemas Operativos",
                dueDateEpochDay = 20099L,
                dueTimeMinutes = 1439,
                priority = TaskPriority.HIGH
            )
            assertTrue(repo.upsertTask(task).isSuccess)
            assertTrue(repo.toggleTaskCompleted("task-1", true).isSuccess)
            assertTrue(repo.deleteTask("task-1").isSuccess)

            assertEquals(
                listOf(
                    "exam_upsert:ex-1",
                    "exam_delete:ex-1",
                    "task_upsert:task-1",
                    "task_delete:task-1",
                    "task_delete:task-1"
                ),
                reminderHook.events
            )
            assertEquals(5, scheduler.enqueueCount)
            assertEquals(1, examDao.getPendingForSync().size)
            assertEquals(1, taskDao.getPendingForSync().size)
        }

    @Test
    fun `credential updatePhotos clears remoteUrl when local path changes and academic clears grade when inProgress`() =
        runTest {
            val profileDao = FakeStudentProfileDao()
            val academicDao = FakeAcademicRecordDao()
            val scheduler = FakeSyncWorkScheduler()
            val coordinator = createCoordinator(
                profileDao = profileDao,
                academicDao = academicDao,
                scheduler = scheduler
            )
            val credRepo = CredentialRepositoryImpl(profileDao, coordinator)
            val academicRepo = AcademicRepositoryImpl(academicDao, coordinator)

            val cred = StudentCredential(
                id = "prof-1",
                userId = "u1",
                fullName = "Ana López",
                boleta = "2023600001",
                email = "ana@ipn.mx",
                career = "Ing. Industrial",
                avatarLocalPath = "/local/old_avatar.jpg",
                avatarRemoteUrl = "https://remote/old_avatar.jpg"
            )
            assertTrue(credRepo.saveCredential(cred).isSuccess)
            assertTrue(
                credRepo.updatePhotos(
                    id = "prof-1",
                    avatarLocalPath = "/local/new_avatar.jpg"
                ).isSuccess
            )
            val updatedProfile = profileDao.getById("prof-1")!!
            assertEquals("/local/new_avatar.jpg", updatedProfile.avatarLocalPath)
            assertNull(updatedProfile.avatarRemoteUrl)
            assertEquals(EntitySyncStatus.PENDING, updatedProfile.syncStatus)

            val record = AcademicRecord(
                id = "rec-1",
                subjectName = "Simulación",
                semester = 5,
                periodLabel = "2025-2",
                grade = 9.0,
                credits = 8.0,
                isInProgress = true
            )
            assertTrue(academicRepo.upsertRecord(record).isSuccess)
            val storedRecord = academicDao.getById("rec-1")!!
            assertNull(storedRecord.grade)
            assertEquals(EntitySyncStatus.PENDING, storedRecord.syncStatus)
        }

    @Test
    fun `settings repository returns Offline when cloud configured and offline else LocalOnly`() =
        runTest {
            val dataStore = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { File(tempFolder.root, "settings_${System.nanoTime()}.preferences_pb") }
            )
            val prefs = UserPreferencesDataStore(dataStore)
            val cloudConfig = FakeCloudConfigProvider(isCloudConfigured = true)
            val networkMonitor = FakeNetworkMonitor(initialOnline = false)
            val profileDao = FakeStudentProfileDao()
            val scheduleDao = FakeClassScheduleDao()
            val examDao = FakeExamDao()
            val taskDao = FakeTaskDao()
            val academicDao = FakeAcademicRecordDao()
            val coordinator = createCoordinator(
                profileDao = profileDao,
                scheduleDao = scheduleDao,
                examDao = examDao,
                taskDao = taskDao,
                academicDao = academicDao,
                cloudConfig = cloudConfig
            )

            val settingsRepo = SettingsRepositoryImpl(
                userPreferencesDataStore = prefs,
                cloudConfigProvider = cloudConfig,
                networkMonitor = networkMonitor,
                syncCoordinator = coordinator,
                studentProfileDao = profileDao,
                classScheduleDao = scheduleDao,
                examDao = examDao,
                taskDao = taskDao,
                academicRecordDao = academicDao
            )

            assertEquals(SyncOutcome.Offline, settingsRepo.triggerManualSync())

            cloudConfig.isCloudConfigured = false
            assertEquals(SyncOutcome.LocalOnly(0), settingsRepo.triggerManualSync())
        }
}
