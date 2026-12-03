package com.upigo.app.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.cash.turbine.test
import com.upigo.app.data.local.preferences.UserPreferencesDataStore
import com.upigo.app.data.sync.SyncCoordinator
import com.upigo.app.testdoubles.FakeAcademicRecordDao
import com.upigo.app.testdoubles.FakeClassScheduleDao
import com.upigo.app.testdoubles.FakeCloudConfigProvider
import com.upigo.app.testdoubles.FakeExamDao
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
}
