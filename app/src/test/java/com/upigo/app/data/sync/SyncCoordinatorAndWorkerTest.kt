package com.upigo.app.data.sync

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import com.upigo.app.data.local.entity.AcademicRecordEntity
import com.upigo.app.data.local.entity.ClassScheduleEntity
import com.upigo.app.data.local.entity.ExamEntity
import com.upigo.app.data.local.entity.StudentProfileEntity
import com.upigo.app.data.local.entity.SyncStatus
import com.upigo.app.data.local.entity.TaskEntity
import com.upigo.app.data.remote.dto.RemoteClassScheduleDto
import com.upigo.app.domain.model.SyncOutcome
import com.upigo.app.testdoubles.FakeAcademicRecordDao
import com.upigo.app.testdoubles.FakeClassScheduleDao
import com.upigo.app.testdoubles.FakeCloudConfigProvider
import com.upigo.app.testdoubles.FakeExamDao
import com.upigo.app.testdoubles.FakeRemoteAuthDataSource
import com.upigo.app.testdoubles.FakeRemoteMediaDataSource
import com.upigo.app.testdoubles.FakeRemoteSyncDataSource
import com.upigo.app.testdoubles.FakeStudentProfileDao
import com.upigo.app.testdoubles.FakeSyncPreferences
import com.upigo.app.testdoubles.FakeTaskDao
import com.upigo.app.testdoubles.FakeSyncWorkScheduler
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SyncCoordinatorAndWorkerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class Harness(
        cloudConfigured: Boolean = true,
        remoteUserId: String? = "user-123"
    ) {
        val scheduler = FakeSyncWorkScheduler()
        val prefs = FakeSyncPreferences(initialTimestamp = 100L)
        val cloudConfig = FakeCloudConfigProvider(cloudConfigured)
        val remoteAuth = FakeRemoteAuthDataSource(cloudConfigured, userId = remoteUserId)
        val remoteSync = FakeRemoteSyncDataSource()
        val remoteMedia = FakeRemoteMediaDataSource()
        val profileDao = FakeStudentProfileDao()
        val scheduleDao = FakeClassScheduleDao()
        val examDao = FakeExamDao()
        val taskDao = FakeTaskDao()
        val academicDao = FakeAcademicRecordDao()

        val coordinator = SyncCoordinator(
            syncWorkScheduler = scheduler,
            syncPreferences = prefs,
            cloudConfigProvider = cloudConfig,
            remoteAuthDataSource = remoteAuth,
            remoteSyncDataSource = remoteSync,
            remoteMediaDataSource = remoteMedia,
            studentProfileDao = profileDao,
            classScheduleDao = scheduleDao,
            examDao = examDao,
            taskDao = taskDao,
            academicRecordDao = academicDao
        )
    }

    @Test
    fun `LocalOnly leaves pending records untouched and returns pendingCount`() = runTest {
        val h = Harness(cloudConfigured = false)
        h.scheduleDao.upsert(
            ClassScheduleEntity("s1", "Álgebra", 1, 420, 510, "101", "A", "Prof", 0xFF6C1D45L, SyncStatus.PENDING, 200L)
        )

        val outcome = h.coordinator.syncPending()
        assertEquals(SyncOutcome.LocalOnly(pendingCount = 1), outcome)
        assertEquals(SyncStatus.PENDING, h.scheduleDao.getById("s1")!!.syncStatus)
        assertEquals(100L, h.prefs.getLastSyncTimestamp())
    }

    @Test
    fun `AuthRequired returned when cloud configured but remote user signed out`() = runTest {
        val h = Harness(cloudConfigured = true, remoteUserId = null)
        assertEquals(SyncOutcome.AuthRequired, h.coordinator.syncPending())
    }

    @Test
    fun `media-first upload updates remoteUrl before pushing entity and marks SYNCED`() = runTest {
        val h = Harness()
        val avatarFile = tempFolder.newFile("avatar.jpg")
        val noteFile = tempFolder.newFile("note.jpg")

        h.profileDao.upsert(
            StudentProfileEntity(
                id = "p1",
                userId = "user-123",
                fullName = "Isaac",
                boleta = "2023601234",
                email = "isaac@ipn.mx",
                career = "Informática",
                avatarLocalPath = avatarFile.absolutePath,
                avatarRemoteUrl = null,
                syncStatus = SyncStatus.PENDING,
                updatedAt = 500L
            )
        )
        h.taskDao.upsert(
            TaskEntity(
                id = "t1",
                title = "Apuntes",
                description = "Revisar",
                subjectName = "Cálculo",
                dueDateEpochDay = 20000L,
                dueTimeMinutes = 600,
                notePhotoLocalPath = noteFile.absolutePath,
                notePhotoRemoteUrl = null,
                syncStatus = SyncStatus.PENDING,
                updatedAt = 510L
            )
        )

        val outcome = h.coordinator.syncPending()
        assertTrue(outcome is SyncOutcome.Success)
        val success = outcome as SyncOutcome.Success
        assertEquals(2, success.pushedCount)
        assertEquals(2, success.mediaUploadedCount)
        assertEquals(2, h.remoteMedia.uploads.size)

        val syncedProfile = h.profileDao.getById("p1")!!
        assertEquals(SyncStatus.SYNCED, syncedProfile.syncStatus)
        assertNotNull(syncedProfile.avatarRemoteUrl)
        assertEquals(syncedProfile.avatarRemoteUrl, h.remoteSync.profiles["p1"]!!.avatarRemoteUrl)

        val syncedTask = h.taskDao.getById("t1")!!
        assertEquals(SyncStatus.SYNCED, syncedTask.syncStatus)
        assertNotNull(syncedTask.notePhotoRemoteUrl)
        assertEquals(syncedTask.notePhotoRemoteUrl, h.remoteSync.tasks["t1"]!!.notePhotoRemoteUrl)
        assertTrue(h.prefs.getLastSyncTimestamp() >= 510L)
    }

    @Test
    fun `soft-delete tombstone is pushed and marked SYNCED while transient failure marks ERROR then recovers`() =
        runTest {
            val h = Harness()
            h.examDao.upsert(
                ExamEntity(
                    id = "ex-del",
                    subjectName = "Redes",
                    examDateEpochDay = 20010L,
                    examTimeMinutes = 540,
                    classroom = "302",
                    topics = "TCP/IP",
                    syncStatus = SyncStatus.PENDING,
                    updatedAt = 600L,
                    isDeleted = true
                )
            )
            h.scheduleDao.upsert(
                ClassScheduleEntity(
                    id = "sch-fail",
                    subjectName = "Química",
                    dayOfWeek = 2,
                    startMinutes = 500,
                    endMinutes = 590,
                    classroom = "Lab 1",
                    building = "B",
                    professor = "Dra. Luz",
                    colorHex = 0xFF000000L,
                    syncStatus = SyncStatus.PENDING,
                    updatedAt = 605L
                )
            )
            h.remoteSync.failNextScheduleId = "sch-fail"

            val firstOutcome = h.coordinator.syncPending()
            assertTrue(firstOutcome is SyncOutcome.Failure)
            assertEquals(SyncStatus.SYNCED, h.examDao.getById("ex-del")!!.syncStatus)
            assertTrue(h.remoteSync.exams["ex-del"]!!.isDeleted)
            assertEquals(SyncStatus.ERROR, h.scheduleDao.getById("sch-fail")!!.syncStatus)
            // Watermark must NOT advance on partial failure
            assertEquals(100L, h.prefs.getLastSyncTimestamp())

            // Retry recovers ERROR item -> SYNCED
            val retryOutcome = h.coordinator.syncPending()
            assertTrue(retryOutcome is SyncOutcome.Success)
            assertEquals(SyncStatus.SYNCED, h.scheduleDao.getById("sch-fail")!!.syncStatus)
            assertNotNull(h.remoteSync.schedules["sch-fail"])
            assertTrue(h.prefs.getLastSyncTimestamp() >= 605L)
        }

    @Test
    fun `LWW pull applies newer remote and remote soft-delete while protecting newer local pending edit`() =
        runTest {
            val h = Harness()
            // Local record newer than remote -> must NOT be overwritten on pull, and will be pushed
            h.academicDao.upsert(
                AcademicRecordEntity("a-local-newer", "Local Newer", 1, "2024-1", 9.5, 8.0, false, SyncStatus.PENDING, 900L)
            )
            h.remoteSync.records["a-local-newer"] =
                com.upigo.app.data.remote.dto.RemoteAcademicRecordDto("a-local-newer", "Stale Remote", 1, "2024-1", 7.0, 8.0, false, 400L)

            // Remote newer than local -> local updated as SYNCED
            h.scheduleDao.upsert(
                ClassScheduleEntity("s-old", "Old Name", 1, 480, 540, "A1", "Ed1", "P1", 1L, SyncStatus.SYNCED, 200L)
            )
            h.remoteSync.schedules["s-old"] =
                RemoteClassScheduleDto("s-old", "Updated Remote", 1, 480, 540, "A2", "Ed2", "P2", 1L, 800L)

            // Remote tombstone newer than local -> local soft-deleted as SYNCED
            h.scheduleDao.upsert(
                ClassScheduleEntity("s-tomb", "To Delete", 3, 600, 660, "B1", "Ed1", "P1", 1L, SyncStatus.SYNCED, 250L)
            )
            h.remoteSync.schedules["s-tomb"] =
                RemoteClassScheduleDto("s-tomb", "To Delete", 3, 600, 660, "B1", "Ed1", "P1", 1L, 850L, isDeleted = true)

            val outcome = h.coordinator.syncPending()
            assertTrue(outcome is SyncOutcome.Success)
            assertEquals("Local Newer", h.academicDao.getById("a-local-newer")!!.subjectName)
            assertEquals("Updated Remote", h.scheduleDao.getById("s-old")!!.subjectName)
            assertEquals(SyncStatus.SYNCED, h.scheduleDao.getById("s-old")!!.syncStatus)
            assertTrue(h.scheduleDao.getById("s-tomb")!!.isDeleted)
            assertEquals(SyncStatus.SYNCED, h.scheduleDao.getById("s-tomb")!!.syncStatus)
        }

    @Test
    fun `race-safe markSynced ignores stale updatedAt`() = runTest {
        val dao = FakeClassScheduleDao()
        dao.upsert(
            ClassScheduleEntity("s-race", "Mat", 1, 480, 540, "1", "A", "P", 1L, SyncStatus.PENDING, updatedAt = 1000L)
        )
        // Simulate newer edit while sync was in-flight
        dao.upsert(
            ClassScheduleEntity("s-race", "Mat Edit", 1, 480, 540, "1", "A", "P", 1L, SyncStatus.PENDING, updatedAt = 2000L)
        )
        // Old sync finishes with expectedUpdatedAt = 1000L -> must NOT mark SYNCED
        dao.markSynced("s-race", expectedUpdatedAt = 1000L)
        assertEquals(SyncStatus.PENDING, dao.getById("s-race")!!.syncStatus)

        // Sync with matching updatedAt = 2000L -> marks SYNCED
        dao.markSynced("s-race", expectedUpdatedAt = 2000L)
        assertEquals(SyncStatus.SYNCED, dao.getById("s-race")!!.syncStatus)
    }

    @Test
    fun `SyncWorker doWork maps Success LocalOnly AuthRequired and Retryable Failure accurately`() =
        runTest {
            val context = mockk<Context>(relaxed = true)

            // 1. LocalOnly -> Result.success()
            val localHarness = Harness(cloudConfigured = false)
            val paramsAttempt0 = mockk<WorkerParameters>(relaxed = true) {
                every { runAttemptCount } returns 0
            }
            assertEquals(
                ListenableWorker.Result.success(),
                SyncWorker(context, paramsAttempt0, localHarness.coordinator).doWork()
            )

            // 2. AuthRequired -> Result.success()
            val authHarness = Harness(cloudConfigured = true, remoteUserId = null)
            assertEquals(
                ListenableWorker.Result.success(),
                SyncWorker(context, paramsAttempt0, authHarness.coordinator).doWork()
            )

            // 3. Success -> Result.success()
            val okHarness = Harness(cloudConfigured = true, remoteUserId = "u1")
            assertEquals(
                ListenableWorker.Result.success(),
                SyncWorker(context, paramsAttempt0, okHarness.coordinator).doWork()
            )

            // 4. Retryable failure with attempt < 3 -> Result.retry(), attempt >= 3 -> Result.failure()
            val failHarness = Harness(cloudConfigured = true, remoteUserId = "u1")
            failHarness.remoteSync.failPull = true
            assertEquals(
                ListenableWorker.Result.retry(),
                SyncWorker(context, paramsAttempt0, failHarness.coordinator).doWork()
            )

            val paramsAttempt3 = mockk<WorkerParameters>(relaxed = true) {
                every { runAttemptCount } returns 3
            }
            assertEquals(
                ListenableWorker.Result.failure(),
                SyncWorker(context, paramsAttempt3, failHarness.coordinator).doWork()
            )
        }
}
