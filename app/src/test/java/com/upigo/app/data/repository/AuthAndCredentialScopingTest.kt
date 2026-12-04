package com.upigo.app.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.cash.turbine.test
import com.upigo.app.data.local.entity.AcademicRecordEntity
import com.upigo.app.data.local.entity.ClassScheduleEntity
import com.upigo.app.data.local.entity.ExamEntity
import com.upigo.app.data.local.entity.SyncStatus
import com.upigo.app.data.local.entity.TaskEntity
import com.upigo.app.data.local.preferences.UserPreferencesDataStore
import com.upigo.app.data.sync.SyncCoordinator
import com.upigo.app.domain.model.AcademicRecord
import com.upigo.app.domain.model.ClassSchedule
import com.upigo.app.domain.model.Exam
import com.upigo.app.domain.model.StudyTask
import com.upigo.app.testdoubles.FakeAcademicRecordDao
import com.upigo.app.testdoubles.FakeClassScheduleDao
import com.upigo.app.testdoubles.FakeCloudConfigProvider
import com.upigo.app.testdoubles.FakeExamDao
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
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AuthAndCredentialScopingTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `register rejects blank fields and short password before inserting into DAO`() = runTest {
        val profileDao = FakeStudentProfileDao()
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempFolder.root, "auth_val_${System.nanoTime()}.preferences_pb") }
        )
        val prefs = UserPreferencesDataStore(dataStore)
        val coordinator = SyncCoordinator(
            syncWorkScheduler = FakeSyncWorkScheduler(),
            syncPreferences = FakeSyncPreferences(),
            cloudConfigProvider = FakeCloudConfigProvider(false),
            remoteAuthDataSource = FakeRemoteAuthDataSource(),
            remoteSyncDataSource = FakeRemoteSyncDataSource(),
            remoteMediaDataSource = FakeRemoteMediaDataSource(),
            studentProfileDao = profileDao,
            classScheduleDao = FakeClassScheduleDao(),
            examDao = FakeExamDao(),
            taskDao = FakeTaskDao(),
            academicRecordDao = FakeAcademicRecordDao()
        )
        val authRepo = AuthRepositoryImpl(
            remoteAuthDataSource = FakeRemoteAuthDataSource(isCloudAvailable = false),
            cloudConfigProvider = FakeCloudConfigProvider(false),
            studentProfileDao = profileDao,
            userPreferencesDataStore = prefs,
            syncCoordinator = coordinator
        )

        assertTrue(authRepo.register("", "2023600001", "a@ipn.mx", "123456", "Ing").isFailure)
        assertTrue(authRepo.register("Ana", "", "a@ipn.mx", "123456", "Ing").isFailure)
        assertTrue(authRepo.register("Ana", "2023600001", "", "123456", "Ing").isFailure)
        assertTrue(authRepo.register("Ana", "2023600001", "a@ipn.mx", "12345", "Ing").isFailure)
        assertTrue(authRepo.register("Ana", "2023600001", "a@ipn.mx", "123456", "").isFailure)
        assertTrue(profileDao.getPendingForSync().isEmpty())
    }

    @Test
    fun `multi-account local register rejects duplicates and scopes observeCredential to active user`() =
        runTest {
            val profileDao = FakeStudentProfileDao()
            val dataStore = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { File(tempFolder.root, "auth_scope_${System.nanoTime()}.preferences_pb") }
            )
            val prefs = UserPreferencesDataStore(dataStore)
            val coordinator = SyncCoordinator(
                syncWorkScheduler = FakeSyncWorkScheduler(),
                syncPreferences = FakeSyncPreferences(),
                cloudConfigProvider = FakeCloudConfigProvider(false),
                remoteAuthDataSource = FakeRemoteAuthDataSource(),
                remoteSyncDataSource = FakeRemoteSyncDataSource(),
                remoteMediaDataSource = FakeRemoteMediaDataSource(),
                studentProfileDao = profileDao,
                classScheduleDao = FakeClassScheduleDao(),
                examDao = FakeExamDao(),
                taskDao = FakeTaskDao(),
                academicRecordDao = FakeAcademicRecordDao()
            )
            val authRepo = AuthRepositoryImpl(
                remoteAuthDataSource = FakeRemoteAuthDataSource(isCloudAvailable = false),
                cloudConfigProvider = FakeCloudConfigProvider(false),
                studentProfileDao = profileDao,
                userPreferencesDataStore = prefs,
                syncCoordinator = coordinator
            )
            val credRepo = CredentialRepositoryImpl(
                studentProfileDao = profileDao,
                userPreferencesDataStore = prefs,
                syncCoordinator = coordinator
            )

            credRepo.observeCredential().test {
                assertNull(awaitItem())

                val sessionA = authRepo.register(
                    fullName = "Ana López",
                    boleta = "2023600001",
                    email = "ana@ipn.mx",
                    password = "password1",
                    career = "Ing. Industrial"
                ).getOrThrow()
                val credA = awaitItem()
                assertEquals("Ana López", credA?.fullName)
                assertEquals(sessionA.userId, credA?.userId)

                // Duplicate email registration must fail
                assertTrue(
                    authRepo.register(
                        fullName = "Ana Duplicada",
                        boleta = "2023600009",
                        email = "ANA@ipn.mx",
                        password = "password1",
                        career = "Ing"
                    ).isFailure
                )

                authRepo.signOut()
                assertNull(awaitItem())

                val sessionB = authRepo.register(
                    fullName = "Luis Pérez",
                    boleta = "2023600002",
                    email = "luis@ipn.mx",
                    password = "password2",
                    career = "Ciencias de la Informática"
                ).getOrThrow()
                assertNotEquals(sessionA.userId, sessionB.userId)
                val credB = awaitItem()
                assertEquals("Luis Pérez", credB?.fullName)

                // Sign back into Ana: must restore Ana's credential, not Luis's
                authRepo.signOut()
                assertNull(awaitItem())
                val reloginA = authRepo.login("ana@ipn.mx", "password1").getOrThrow()
                assertEquals(sessionA.userId, reloginA.userId)
                val restoredA = awaitItem()
                assertEquals("Ana López", restoredA?.fullName)
                assertEquals("2023600001", restoredA?.boleta)
                assertEquals(2, profileDao.getPendingForSync().size)

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `newly registered account starts empty and does not inherit demo or other users academic data`() =
        runTest {
            val profileDao = FakeStudentProfileDao()
            val scheduleDao = FakeClassScheduleDao()
            val examDao = FakeExamDao()
            val taskDao = FakeTaskDao()
            val academicDao = FakeAcademicRecordDao()
            val dataStore = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { File(tempFolder.root, "user_iso_${System.nanoTime()}.preferences_pb") }
            )
            val prefs = UserPreferencesDataStore(dataStore)
            val coordinator = SyncCoordinator(
                syncWorkScheduler = FakeSyncWorkScheduler(),
                syncPreferences = FakeSyncPreferences(),
                cloudConfigProvider = FakeCloudConfigProvider(false),
                remoteAuthDataSource = FakeRemoteAuthDataSource(),
                remoteSyncDataSource = FakeRemoteSyncDataSource(),
                remoteMediaDataSource = FakeRemoteMediaDataSource(),
                studentProfileDao = profileDao,
                classScheduleDao = scheduleDao,
                examDao = examDao,
                taskDao = taskDao,
                academicRecordDao = academicDao
            )
            val authRepo = AuthRepositoryImpl(
                remoteAuthDataSource = FakeRemoteAuthDataSource(isCloudAvailable = false),
                cloudConfigProvider = FakeCloudConfigProvider(false),
                studentProfileDao = profileDao,
                userPreferencesDataStore = prefs,
                syncCoordinator = coordinator
            )
            val scheduleRepo = ScheduleRepositoryImpl(scheduleDao, prefs, coordinator)
            val agendaRepo = AgendaRepositoryImpl(examDao, taskDao, FakeReminderHook(), prefs, coordinator)
            val academicRepo = AcademicRepositoryImpl(academicDao, prefs, coordinator)

            // Seed demo data owned by demo_ciencias in Room DAOs
            scheduleDao.upsert(
                ClassScheduleEntity(
                    id = "demo_sched_1",
                    subjectName = "Ing. de Software",
                    dayOfWeek = 1,
                    startMinutes = 480,
                    endMinutes = 600,
                    classroom = "204",
                    building = "CI",
                    professor = "Prof Demo",
                    colorHex = 0xFF6C1D45L,
                    syncStatus = SyncStatus.SYNCED,
                    updatedAt = 1000L,
                    ownerUserId = "demo_ciencias"
                )
            )
            examDao.upsert(
                ExamEntity(
                    id = "demo_exam_1",
                    subjectName = "Ing. de Software",
                    scheduleId = null,
                    examDateEpochDay = 20000L,
                    examTimeMinutes = 540,
                    classroom = "204",
                    topics = "Parcial 1",
                    updatedAt = 1000L,
                    ownerUserId = "demo_ciencias"
                )
            )
            taskDao.upsert(
                TaskEntity(
                    id = "demo_task_1",
                    title = "Tarea Demo",
                    description = "Desc",
                    subjectName = "Ing. de Software",
                    dueDateEpochDay = 20000L,
                    dueTimeMinutes = 1200,
                    updatedAt = 1000L,
                    ownerUserId = "demo_ciencias"
                )
            )
            academicDao.upsert(
                AcademicRecordEntity(
                    id = "demo_acad_1",
                    subjectName = "Algoritmos",
                    semester = 1,
                    periodLabel = "2024-1",
                    grade = 9.5,
                    credits = 8.0,
                    updatedAt = 1000L,
                    ownerUserId = "demo_ciencias"
                )
            )

            // Register brand-new account -> all flows must emit empty lists
            authRepo.register(
                fullName = "Cuenta Nueva",
                boleta = "2024609999",
                email = "nueva@ipn.mx",
                password = "password1",
                career = "Ingeniería en Informática"
            ).getOrThrow()

            scheduleRepo.observeAllSchedules().test {
                assertTrue(awaitItem().isEmpty())
                assertTrue(scheduleRepo.upsertSchedule(
                    ClassSchedule(
                        id = "new_sch_1",
                        subjectName = "Mi Materia",
                        dayOfWeek = 1,
                        startMinutes = 420,
                        endMinutes = 540,
                        classroom = "101",
                        building = "CI",
                        professor = "Mi Prof",
                        colorHex = 0xFF6C1D45L
                    )
                ).isSuccess)
                assertEquals(1, awaitItem().size)
                cancelAndIgnoreRemainingEvents()
            }

            agendaRepo.observeExams().test {
                assertTrue(awaitItem().isEmpty())
                assertTrue(agendaRepo.upsertExam(
                    Exam(
                        id = "new_ex_1",
                        subjectName = "Mi Materia",
                        examDateEpochDay = 20500L,
                        examTimeMinutes = 600,
                        classroom = "101",
                        topics = "Tema 1"
                    )
                ).isSuccess)
                assertEquals(1, awaitItem().size)
                cancelAndIgnoreRemainingEvents()
            }

            agendaRepo.observeTasks().test {
                assertTrue(awaitItem().isEmpty())
                assertTrue(agendaRepo.upsertTask(
                    StudyTask(
                        id = "new_task_1",
                        title = "Mi Tarea",
                        description = "",
                        subjectName = "Mi Materia",
                        dueDateEpochDay = 20500L,
                        dueTimeMinutes = 900
                    )
                ).isSuccess)
                assertEquals(1, awaitItem().size)
                cancelAndIgnoreRemainingEvents()
            }

            academicRepo.observeRecords().test {
                assertTrue(awaitItem().isEmpty())
                assertTrue(academicRepo.upsertRecord(
                    AcademicRecord(
                        id = "new_acad_1",
                        subjectName = "Mi Materia",
                        semester = 1,
                        periodLabel = "2026-1",
                        grade = 10.0,
                        credits = 8.0
                    )
                ).isSuccess)
                assertEquals(1, awaitItem().size)
                cancelAndIgnoreRemainingEvents()
            }

            // Second new account sees zero of first user's records too
            authRepo.signOut()
            authRepo.register(
                fullName = "Segunda Cuenta",
                boleta = "2024608888",
                email = "segunda@ipn.mx",
                password = "password2",
                career = "Ingeniería Industrial"
            ).getOrThrow()

            scheduleRepo.observeAllSchedules().test {
                assertTrue(awaitItem().isEmpty())
                cancelAndIgnoreRemainingEvents()
            }
            agendaRepo.observeExams().test {
                assertTrue(awaitItem().isEmpty())
                cancelAndIgnoreRemainingEvents()
            }
            agendaRepo.observeTasks().test {
                assertTrue(awaitItem().isEmpty())
                cancelAndIgnoreRemainingEvents()
            }
            academicRepo.observeRecords().test {
                assertTrue(awaitItem().isEmpty())
                cancelAndIgnoreRemainingEvents()
            }
        }
}
