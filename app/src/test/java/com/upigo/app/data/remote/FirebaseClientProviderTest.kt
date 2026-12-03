package com.upigo.app.data.remote

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.cash.turbine.test
import com.upigo.app.data.local.entity.SyncStatus
import com.upigo.app.data.local.preferences.UserPreferencesDataStore
import com.upigo.app.data.repository.AuthRepositoryImpl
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
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FirebaseClientProviderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `FirebaseClientProvider and FirebaseAuthDataSource degrade safely without google-services json`() =
        runTest {
            val context = mockk<Context>(relaxed = true)
            val provider = FirebaseClientProvider(context)

            assertFalse(provider.isCloudConfigured)
            assertNull(provider.getAuthOrNull())
            assertNull(provider.getFirestoreOrNull())
            assertNull(provider.getStorageOrNull())

            val authDataSource = FirebaseAuthDataSource(provider)
            assertFalse(authDataSource.isCloudAvailable)
            assertNull(authDataSource.currentRemoteUserId())
            assertNull(authDataSource.currentRemoteUserEmail())
            assertEquals(RemoteAuthResult.CloudUnavailable, authDataSource.signIn("a@ipn.mx", "123456"))
            assertEquals(
                RemoteAuthResult.CloudUnavailable,
                authDataSource.register("Isaac", "a@ipn.mx", "123456")
            )
            authDataSource.signOut()
        }

    @Test
    fun `AuthRepositoryImpl supports Local Mode register signOut and login without Firebase`() =
        runTest {
            val dataStore = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { File(tempFolder.root, "auth_local_${System.nanoTime()}.preferences_pb") }
            )
            val prefs = UserPreferencesDataStore(dataStore)
            val profileDao = FakeStudentProfileDao()
            val cloudConfig = FakeCloudConfigProvider(isCloudConfigured = false)
            val remoteAuth = FakeRemoteAuthDataSource(isCloudAvailable = false, userId = null)
            val scheduler = FakeSyncWorkScheduler()
            val coordinator = SyncCoordinator(
                syncWorkScheduler = scheduler,
                syncPreferences = FakeSyncPreferences(),
                cloudConfigProvider = cloudConfig,
                remoteAuthDataSource = remoteAuth,
                remoteSyncDataSource = FakeRemoteSyncDataSource(),
                remoteMediaDataSource = FakeRemoteMediaDataSource(),
                studentProfileDao = profileDao,
                classScheduleDao = FakeClassScheduleDao(),
                examDao = FakeExamDao(),
                taskDao = FakeTaskDao(),
                academicRecordDao = FakeAcademicRecordDao()
            )
            val repo = AuthRepositoryImpl(
                remoteAuthDataSource = remoteAuth,
                cloudConfigProvider = cloudConfig,
                studentProfileDao = profileDao,
                userPreferencesDataStore = prefs,
                syncCoordinator = coordinator
            )

            assertFalse(repo.isCloudConfigured)
            assertTrue(repo.login("nobody@ipn.mx", "secret").isFailure)

            val registerResult = repo.register(
                fullName = "Isaac Rivera",
                boleta = "2023601234",
                email = "Isaac@Alumno.IPN.mx",
                password = "MyPassword123",
                career = "Ingeniería en Informática",
                institution = "IPN - UPIICSA"
            )
            assertTrue(registerResult.isSuccess)
            val session = registerResult.getOrThrow()
            assertTrue(session.isLoggedIn)
            assertTrue(session.isLocalMode)
            assertFalse(session.isCloudConfigured)
            assertEquals("isaac@alumno.ipn.mx", session.email)

            val savedProfile = profileDao.getByUserId(session.userId)!!
            assertEquals("2023601234", savedProfile.boleta)
            assertEquals(SyncStatus.PENDING, savedProfile.syncStatus)

            repo.signOut()
            repo.observeSession().test {
                assertFalse(awaitItem().isLoggedIn)
                cancelAndIgnoreRemainingEvents()
            }

            assertTrue(repo.login("isaac@alumno.ipn.mx", "WrongPassword").isFailure)
            val reLogin = repo.login("isaac@alumno.ipn.mx", "MyPassword123")
            assertTrue(reLogin.isSuccess)
            assertTrue(reLogin.getOrThrow().isLoggedIn)
            assertTrue(reLogin.getOrThrow().isLocalMode)
        }
}
